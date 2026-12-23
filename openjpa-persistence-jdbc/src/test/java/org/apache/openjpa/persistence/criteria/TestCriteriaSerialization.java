/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.openjpa.persistence.criteria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.CriteriaSelect;
import jakarta.persistence.criteria.CriteriaUpdate;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.ParameterExpression;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.Metamodel;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that criteria queries, updates and deletes are serializable and that a
 * deserialized one executes as the original (JPA 3.2 section 6.7).
 */
class TestCriteriaSerialization extends SingleEMFTestCase {
    private CriteriaBuilder cb;

    @BeforeEach
    public void setUp() {
        super.setUp(CLEAR_TABLES, SerialOwner.class, SerialItem.class, SerialAddress.class);
        cb = emf.getCriteriaBuilder();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            SerialOwner ana = new SerialOwner(1, "Ana", 3, "Berlin");
            SerialOwner ben = new SerialOwner(2, "Ben", 1, "Paris");
            SerialOwner cy = new SerialOwner(3, "Cy", 2, "Berlin");
            em.persist(ana);
            em.persist(ben);
            em.persist(cy);
            em.persist(new SerialItem(11, "a1", 5, ana));
            em.persist(new SerialItem(12, "a2", 25, ana));
            em.persist(new SerialItem(21, "b1", 30, ben));
            em.persist(new SerialItem(31, "c1", 8, cy));
            em.getTransaction().commit();
        }
    }

    @Test
    void selectWithJoinParameterAndEmbeddedPath() throws Exception {
        CriteriaQuery<String> q = cb.createQuery(String.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        Join<SerialOwner, SerialItem> i = o.join("items");
        ParameterExpression<String> city = cb.parameter(String.class, "city");
        q.select(i.get("label"))
                .where(cb.equal(o.get("address").get("city"), city), cb.gt(i.get("price"), 6))
                .orderBy(cb.desc(i.get("label")));
        List<String> expected = List.of("c1", "a2");
        assertEquals(expected, execute(q, "city", "Berlin"));

        CriteriaQuery<String> copy = roundtrip(q);
        assertNotSame(q, copy);
        assertEquals(expected, execute(copy, "city", "Berlin"));
        assertEquals(List.of("b1"), execute(copy, "city", "Paris"));
    }

    @Test
    void deserializedQueryUsesTheMetamodelOfTheFactory() throws Exception {
        CriteriaQuery<SerialOwner> q = cb.createQuery(SerialOwner.class);
        q.from(SerialOwner.class);
        CriteriaQuery<SerialOwner> copy = roundtrip(q);
        Root<?> root = copy.getRoots().iterator().next();
        assertSame(emf.getMetamodel().entity(SerialOwner.class), root.getModel());
        assertSame(
                emf.getMetamodel().entity(SerialOwner.class).getAttribute("name"),
                root.get("name").getModel());
    }

    @Test
    void constructAndTupleSelections() throws Exception {
        CriteriaQuery<NameRank> q = cb.createQuery(NameRank.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        q.select(cb.construct(NameRank.class, o.get("name"), o.get("rank"))).orderBy(cb.asc(o.get("rank")));
        List<String> names = new ArrayList<>();
        try (EntityManager em = emf.createEntityManager()) {
            for (NameRank r : em.createQuery(roundtrip(q)).getResultList()) {
                names.add(r.name + r.rank);
            }
        }
        assertEquals(List.of("Ben1", "Cy2", "Ana3"), names);

        CriteriaQuery<Tuple> t = cb.createTupleQuery();
        Root<SerialOwner> to = t.from(SerialOwner.class);
        t.multiselect(
                        to.get("name").alias("n"),
                        cb.upper(to.get("address").get("city")).alias("c"))
                .orderBy(cb.asc(to.get("name")));
        List<String> rows = new ArrayList<>();
        try (EntityManager em = emf.createEntityManager()) {
            for (Tuple row : em.createQuery(roundtrip(t)).getResultList()) {
                rows.add(row.get("n") + "@" + row.get("c"));
            }
        }
        assertEquals(List.of("Ana@BERLIN", "Ben@PARIS", "Cy@BERLIN"), rows);
    }

    @Test
    void groupByHavingAndCase() throws Exception {
        CriteriaQuery<Object[]> q = cb.createQuery(Object[].class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        Join<SerialOwner, SerialItem> i = o.join("items");
        Expression<Integer> cheap =
                cb.<Integer>selectCase().when(cb.lt(i.get("price"), 10), 1).otherwise(0);
        q.multiselect(o.get("name"), cb.count(i), cb.sum(cheap))
                .groupBy(o.get("name"))
                .having(cb.gt(cb.count(i), 1L));
        List<Object[]> rows = execute(roundtrip(q));
        assertEquals(1, rows.size());
        assertEquals("Ana", rows.get(0)[0]);
        assertEquals(2L, ((Number) rows.get(0)[1]).longValue());
        assertEquals(1L, ((Number) rows.get(0)[2]).longValue());
    }

    @Test
    void correlatedSubquery() throws Exception {
        CriteriaQuery<String> q = cb.createQuery(String.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        Subquery<Long> sq = q.subquery(Long.class);
        Root<SerialItem> i = sq.from(SerialItem.class);
        sq.select(i.get("id")).where(cb.equal(i.get("owner"), o), cb.gt(i.get("price"), 20));
        q.select(o.get("name")).where(cb.exists(sq)).orderBy(cb.asc(o.get("name")));
        assertEquals(List.of("Ana", "Ben"), execute(roundtrip(q)));
    }

    @Test
    void fetchAndExpressions() throws Exception {
        CriteriaQuery<SerialOwner> q = cb.createQuery(SerialOwner.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        o.fetch("items", JoinType.LEFT);
        q.select(o)
                .distinct(true)
                .where(
                        cb.like(cb.lower(o.get("name")), "%n%"),
                        o.get("rank").in(1, 2, 3),
                        cb.between(o.get("rank"), 1, 3),
                        cb.ge(cb.size(o.<List<SerialItem>>get("items")), 1),
                        cb.equal(cb.substring(cb.trim(o.get("address").get("city")), 1, 1), cb.literal("B")),
                        cb.isNotNull(cb.coalesce(o.get("name"), "x")),
                        cb.gt(cb.locate(o.get("name"), "n"), 0),
                        cb.not(cb.isEmpty(o.<List<SerialItem>>get("items"))),
                        cb.or(cb.isTrue(cb.literal(true)), cb.disjunction()));
        List<SerialOwner> owners = execute(roundtrip(q));
        assertEquals(1, owners.size());
        assertEquals("Ana", owners.get(0).getName());
    }

    @Test
    void setOperation() throws Exception {
        CriteriaSelect<String> union = cb.union(namesInCity("Paris"), namesWithRankAbove(2));
        CriteriaSelect<String> copy = roundtrip(union);
        try (EntityManager em = emf.createEntityManager()) {
            List<String> names = new ArrayList<>(em.createQuery(copy).getResultList());
            names.sort(null);
            assertEquals(List.of("Ana", "Ben"), names);
        }
    }

    @Test
    void criteriaUpdate() throws Exception {
        CriteriaUpdate<SerialOwner> u = cb.createCriteriaUpdate(SerialOwner.class);
        Root<SerialOwner> o = u.from(SerialOwner.class);
        u.set(o.<String>get("name"), cb.concat(o.get("name"), "!"))
                .where(cb.equal(o.get("address").get("city"), cb.parameter(String.class, "city")));
        CriteriaUpdate<SerialOwner> copy = roundtrip(u);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(2, em.createQuery(copy).setParameter("city", "Berlin").executeUpdate());
            em.getTransaction().commit();
        }
        assertEquals(List.of("Ana!", "Ben", "Cy!"), allNames());
    }

    @Test
    void criteriaDelete() throws Exception {
        CriteriaDelete<SerialItem> d = cb.createCriteriaDelete(SerialItem.class);
        Root<SerialItem> i = d.from(SerialItem.class);
        d.where(cb.lt(i.get("price"), 10));
        CriteriaDelete<SerialItem> copy = roundtrip(d);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(2, em.createQuery(copy).executeUpdate());
            em.getTransaction().commit();
        }
    }

    @Test
    void deserializedInAnotherFactoryOfTheUnit() throws Exception {
        EntityManagerFactory other = createFactory(SerialOwner.class, SerialItem.class, SerialAddress.class);
        byte[] bytes;
        try {
            CriteriaBuilder ocb = other.getCriteriaBuilder();
            CriteriaQuery<String> q = ocb.createQuery(String.class);
            Root<SerialOwner> o = q.from(SerialOwner.class);
            q.select(o.get("name")).where(ocb.equal(o.get("address").get("city"), "Paris"));
            bytes = serialize(q);
        } finally {
            closeEMF(other);
        }
        CriteriaQuery<String> copy = deserialize(bytes);
        assertEquals(List.of("Ben"), execute(copy));
    }

    @Test
    void deserializedQueryPrefersTheMetamodelItWasWrittenFrom() throws Exception {
        EntityManagerFactory other = createFactory(SerialOwner.class, SerialItem.class, SerialAddress.class);
        try {
            CriteriaQuery<SerialOwner> q = cb.createQuery(SerialOwner.class);
            q.from(SerialOwner.class);
            assertSame(emf.getMetamodel(), rootModelOf(roundtrip(q)));

            CriteriaQuery<SerialOwner> oq = other.getCriteriaBuilder().createQuery(SerialOwner.class);
            oq.from(SerialOwner.class);
            assertSame(other.getMetamodel(), rootModelOf(roundtrip(oq)));
        } finally {
            closeEMF(other);
        }
    }

    @Test
    void deserializedQueryResolvesToAFactoryThatManagesItsTypes() throws Exception {
        EntityManagerFactory writer = createFactory(SerialOwner.class, SerialItem.class, SerialAddress.class);
        byte[] bytes;
        try {
            CriteriaBuilder wcb = writer.getCriteriaBuilder();
            CriteriaQuery<String> q = wcb.createQuery(String.class);
            Root<SerialOwner> o = q.from(SerialOwner.class);
            q.select(o.get("name")).where(wcb.equal(o.get("address").get("city"), "Paris"));
            bytes = serialize(q);
        } finally {
            closeEMF(writer);
        }
        // the most recently created factory of the unit does not manage the types of the query
        EntityManagerFactory unrelated = createFactory(Semester.class);
        try {
            unrelated.getMetamodel();
            CriteriaQuery<String> copy = deserialize(bytes);
            assertSame(emf.getMetamodel(), rootModelOf(copy));
            assertEquals(List.of("Ben"), execute(copy));
        } finally {
            closeEMF(unrelated);
        }
    }

    @Test
    void criteriaObjectsAreSerializable() {
        assertInstanceOf(Serializable.class, cb.createQuery(SerialOwner.class));
        assertInstanceOf(Serializable.class, cb.createCriteriaUpdate(SerialOwner.class));
        assertInstanceOf(Serializable.class, cb.createCriteriaDelete(SerialOwner.class));
    }

    // not cached, the test cache may close the factory of this test when it evicts one
    private EntityManagerFactory createFactory(Class<?>... types) {
        return Persistence.createEntityManagerFactory(getPersistenceUnitName(), getPropertiesMap((Object[]) types));
    }

    private static Metamodel rootModelOf(CriteriaQuery<?> q) {
        return ((CriteriaQueryImpl<?>) q).getMetamodel();
    }

    private CriteriaQuery<String> namesInCity(String city) {
        CriteriaQuery<String> q = cb.createQuery(String.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        return q.select(o.get("name")).where(cb.equal(o.get("address").get("city"), city));
    }

    private CriteriaQuery<String> namesWithRankAbove(int rank) {
        CriteriaQuery<String> q = cb.createQuery(String.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        return q.select(o.get("name")).where(cb.gt(o.get("rank"), rank));
    }

    private List<String> allNames() {
        CriteriaQuery<String> q = cb.createQuery(String.class);
        Root<SerialOwner> o = q.from(SerialOwner.class);
        return execute(q.select(o.get("name")).orderBy(cb.asc(o.get("name"))));
    }

    private <T> List<T> execute(CriteriaQuery<T> q, Object... params) {
        try (EntityManager em = emf.createEntityManager()) {
            var query = em.createQuery(q);
            for (int k = 0; k < params.length; k += 2) {
                query.setParameter((String) params[k], params[k + 1]);
            }
            return query.getResultList();
        }
    }

    private static byte[] serialize(Object o) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(o);
        }
        return bytes.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static <T> T deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (T) in.readObject();
        }
    }

    public static class NameRank {
        final String name;
        final int rank;

        public NameRank(String name, int rank) {
            this.name = name;
            this.rank = rank;
        }
    }
}
