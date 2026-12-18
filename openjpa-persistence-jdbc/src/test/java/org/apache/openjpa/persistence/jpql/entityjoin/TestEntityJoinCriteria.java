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
package org.apache.openjpa.persistence.jpql.entityjoin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.EntityType;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Joins to an entity with the Criteria {@code From.join(Class)} and
 * {@code From.join(EntityType)}.
 */
class TestEntityJoinCriteria extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(EJEmployee.class, EJDepartment.class, EJSpecialDepartment.class,
            EJLocation.class, EJAddress.class, DROP_TABLES);

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            EJLocation berlin = new EJLocation(1, "Berlin");
            em.persist(berlin);
            em.persist(new EJDepartment(1, 10, "Sales", berlin));
            em.persist(new EJSpecialDepartment(2, 20, "Research", null));
            em.persist(new EJEmployee(1, "Smith", 10));
            em.persist(new EJEmployee(2, "Jones", 20));
            em.persist(new EJEmployee(3, "Brown", 90));
            em.persist(new EJEmployee(4, "Miller", 10));
            em.getTransaction().commit();
        }
    }

    @Test
    void joinModel() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Tuple> q = cb.createTupleQuery();
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e.join(EJDepartment.class,
                JoinType.LEFT);
            assertSame(e, d.getParent());
            assertNull(d.getAttribute());
            assertEquals(JoinType.LEFT, d.getJoinType());
            assertEquals(EJDepartment.class, d.getJavaType());
            assertEquals(em.getMetamodel().entity(EJDepartment.class),
                d.getModel());
            assertTrue(e.getJoins().contains(d));
        }
    }

    @Test
    void innerJoin() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Tuple> q = cb.createTupleQuery();
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e.join(EJDepartment.class);
            d.on(cb.equal(d.get("code"), e.get("deptCode")));
            q.multiselect(e.get("name"), d.get("name"));
            q.orderBy(cb.asc(e.get("name")));
            assertEquals(List.of("Jones Research", "Miller Sales",
                "Smith Sales"), rows(em, q));
        }
    }

    @Test
    void innerJoinOfEntityType() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> q = cb.createQuery(String.class);
            Root<EJEmployee> e = q.from(EJEmployee.class);
            EntityType<EJDepartment> type =
                em.getMetamodel().entity(EJDepartment.class);
            Join<EJEmployee, EJDepartment> d = e.join(type);
            d.on(cb.equal(d.get("code"), e.get("deptCode")),
                cb.equal(d.get("name"), "Sales"));
            q.select(e.get("name"));
            q.orderBy(cb.asc(e.get("name")));
            assertEquals(List.of("Miller", "Smith"),
                em.createQuery(q).getResultList());
        }
    }

    @Test
    void innerJoinWithoutOn() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> q = cb.createQuery(Long.class);
            Root<EJEmployee> e = q.from(EJEmployee.class);
            e.join(EJDepartment.class);
            q.select(cb.count(e));
            assertEquals(8L, em.createQuery(q).getSingleResult());
        }
    }

    @Test
    void leftJoin() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Tuple> q = cb.createTupleQuery();
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e.join(
                em.getMetamodel().entity(EJDepartment.class), JoinType.LEFT);
            d.on(cb.equal(d.get("code"), e.get("deptCode")),
                cb.equal(d.get("name"), "Sales"));
            q.multiselect(e.get("name"), d.get("name"));
            q.orderBy(cb.asc(e.get("name")));
            assertEquals(List.of("Brown null", "Jones null", "Miller Sales",
                "Smith Sales"), rows(em, q));
        }
    }

    @Test
    void leftJoinWithWhere() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> q = cb.createQuery(String.class);
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e.join(EJDepartment.class,
                JoinType.LEFT);
            d.on(cb.equal(d.get("code"), e.get("deptCode")));
            q.select(e.get("name")).where(cb.isNull(d.get("id")));
            assertEquals(List.of("Brown"), em.createQuery(q).getResultList());
        }
    }

    @Test
    void joinPathOfJoinedEntity() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Tuple> q = cb.createTupleQuery();
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e.join(EJDepartment.class,
                JoinType.LEFT);
            d.on(cb.equal(d.get("code"), e.get("deptCode")));
            Join<EJDepartment, EJLocation> l = d.join("location",
                JoinType.LEFT);
            q.multiselect(e.get("name"), l.get("name"));
            q.orderBy(cb.asc(e.get("name")));
            assertEquals(List.of("Brown null", "Jones null", "Miller Berlin",
                "Smith Berlin"), rows(em, q));
        }
    }

    @Test
    void selectJoinedEntity() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<EJDepartment> q = cb.createQuery(EJDepartment.class);
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e.join(EJDepartment.class);
            d.on(cb.equal(d.get("code"), e.get("deptCode")));
            q.select(d).where(cb.equal(e.get("name"), "Jones"));
            List<EJDepartment> r = em.createQuery(q).getResultList();
            assertEquals(1, r.size());
            assertEquals("Research", r.get(0).getName());
        }
    }

    @Test
    void entityJoinInSubquery() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> q = cb.createQuery(String.class);
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Subquery<Integer> sq = q.subquery(Integer.class);
            Root<EJEmployee> e2 = sq.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d = e2.join(EJDepartment.class);
            d.on(cb.equal(d.get("code"), e2.get("deptCode")));
            sq.select(d.get("id")).where(cb.equal(e2.get("id"), e.get("id")));
            q.select(e.get("name")).where(cb.exists(sq));
            q.orderBy(cb.asc(e.get("name")));
            assertEquals(List.of("Jones", "Miller", "Smith"),
                em.createQuery(q).getResultList());
        }
    }

    @Test
    void leftEntityJoinInSubquery() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> q = cb.createQuery(String.class);
            Root<EJEmployee> e = q.from(EJEmployee.class);
            Subquery<Long> sq = q.subquery(Long.class);
            Root<EJEmployee> e2 = sq.from(EJEmployee.class);
            Join<EJEmployee, EJDepartment> d =
                e2.join(EJDepartment.class, JoinType.LEFT);
            d.on(cb.equal(d.get("code"), e2.get("deptCode")));
            sq.select(cb.count(d)).where(cb.equal(e2.get("id"), e.get("id")));
            q.select(e.get("name")).where(cb.equal(sq, 0L));
            assertEquals(List.of("Brown"), em.createQuery(q).getResultList());
        }
    }

    @Test
    void joinNonEntity() {
        try (EntityManager em = emf.createEntityManager()) {
            Root<EJEmployee> e = em.getCriteriaBuilder().createQuery()
                .from(EJEmployee.class);
            assertThrows(IllegalArgumentException.class,
                () -> e.join(String.class));
            assertThrows(IllegalArgumentException.class,
                () -> e.join(EJAddress.class));
        }
    }

    private static List<String> rows(EntityManager em, CriteriaQuery<Tuple> q) {
        List<String> result = new ArrayList<>();
        for (Tuple t : em.createQuery(q).getResultList()) {
            result.add(t.get(0) + " " + t.get(1));
        }
        return result;
    }
}
