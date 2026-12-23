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
package org.apache.openjpa.persistence.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQueryReference;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;

import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.meta.QueryMetaData;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.TypedQueryReferenceImpl;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the JPA 3.2 {@code EntityManagerFactory.getNamedQueries(Class)} and the
 * {@code @NamedQuery.resultClass()} support it relies on.
 */
class TestGetNamedQueries extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(NamedQueryRefEntity.class, CLEAR_TABLES);
    }

    /**
     * Regression test for @NamedQuery.resultClass() being parsed at all.
     */
    @Test
    void annotationResultClassParsed() {
        MetaDataRepository mdr = emf.getConfiguration().getMetaDataRepositoryInstance();

        QueryMetaData all = mdr.getQueryMetaData(null, "NQRef.all", null, true);
        assertEquals(NamedQueryRefEntity.class, all.getCandidateType());
        assertNull(all.getResultType());

        QueryMetaData names = mdr.getQueryMetaData(null, "NQRef.names", null, true);
        assertEquals(String.class, names.getResultType());
        assertNull(names.getCandidateType());

        // resultClass() defaults to void.class - it must not leak into the metadata
        QueryMetaData untyped = mdr.getQueryMetaData(null, "NQRef.untyped", null, true);
        assertNull(untyped.getCandidateType());
        assertNull(untyped.getResultType());
    }

    @Test
    void entityResultType() {
        Map<String, TypedQueryReference<NamedQueryRefEntity>> refs = emf.getNamedQueries(NamedQueryRefEntity.class);
        assertTrue(refs.containsKey("NQRef.all"));
        assertTrue(refs.containsKey("NQRef.native"));
        assertFalse(refs.containsKey("NQRef.names"));
        assertFalse(refs.containsKey("NQRef.untyped"));

        TypedQueryReference<NamedQueryRefEntity> ref = refs.get("NQRef.all");
        assertEquals("NQRef.all", ref.getName());
        assertEquals(NamedQueryRefEntity.class, ref.getResultType());
    }

    @Test
    void scalarResultType() {
        Map<String, TypedQueryReference<String>> refs = emf.getNamedQueries(String.class);
        assertTrue(refs.containsKey("NQRef.names"));
        assertEquals(String.class, refs.get("NQRef.names").getResultType());
        assertFalse(refs.containsKey("NQRef.all"));
        assertFalse(refs.containsKey("NQRef.untyped"));
    }

    /**
     * Queries without a declared result type are not returned for a specific result type.
     */
    @Test
    void supertypeIsAssignable() {
        Map<String, TypedQueryReference<Object>> refs = emf.getNamedQueries(Object.class);
        assertTrue(refs.containsKey("NQRef.all"));
        assertTrue(refs.containsKey("NQRef.names"));
        assertTrue(refs.containsKey("NQRef.native"));
        assertEquals(NamedQueryRefEntity.class, refs.get("NQRef.all").getResultType());
        assertEquals(String.class, refs.get("NQRef.names").getResultType());

        Map<String, TypedQueryReference<Comparable>> comparables = emf.getNamedQueries(Comparable.class);
        assertTrue(comparables.containsKey("NQRef.names"));
        assertFalse(comparables.containsKey("NQRef.untyped"));
        assertFalse(comparables.containsKey("NQRef.untypedPairs"));
    }

    /**
     * Object.class means all queries, so queries without a declared result type are returned
     * with Object as their result type.
     */
    @Test
    void objectReturnsQueriesWithoutResultType() {
        Map<String, TypedQueryReference<Object>> refs = emf.getNamedQueries(Object.class);
        assertTrue(refs.containsKey("NQRef.untyped"), refs.keySet().toString());
        assertTrue(refs.containsKey("NQRef.untypedPairs"), refs.keySet().toString());
        assertEquals(Object.class, refs.get("NQRef.untyped").getResultType());
        assertTrue(refs.containsKey("NQRef.nativeUntyped"), refs.keySet().toString());
        assertTrue(refs.containsKey("NQRef.rename"), refs.keySet().toString());
        assertEquals(Object.class, refs.get("NQRef.untypedPairs").getResultType());
        assertEquals(Object.class, refs.get("NQRef.nativeUntyped").getResultType());
    }

    /**
     * A reference with Object as result type must run the named query as declared, also when
     * the query selects more than one item, is a native query or is a bulk update.
     */
    @Test
    void createQueryFromUntypedReference() {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            NamedQueryRefEntity e = new NamedQueryRefEntity();
            e.setId(1);
            e.setName("x");
            em.persist(e);
            em.getTransaction().commit();
            em.clear();

            Map<String, TypedQueryReference<Object>> refs = emf.getNamedQueries(Object.class);
            List<Object> untyped = em.createQuery(refs.get("NQRef.untyped")).getResultList();
            assertEquals(1, untyped.size());
            assertTrue(untyped.get(0) instanceof NamedQueryRefEntity);

            List<Object> pairs = em.createQuery(refs.get("NQRef.untypedPairs")).getResultList();
            assertEquals(1, pairs.size());
            Object[] pair = (Object[]) pairs.get(0);
            assertEquals(1, ((Number) pair[0]).intValue());
            assertEquals("x", pair[1]);

            List<Object> nativePairs =
                    em.createQuery(refs.get("NQRef.nativeUntyped")).getResultList();
            assertEquals(1, nativePairs.size());
            Object[] nativePair = (Object[]) nativePairs.get(0);
            assertEquals(1, ((Number) nativePair[0]).intValue());
            assertEquals("x", nativePair[1]);

            em.getTransaction().begin();
            assertEquals(1, em.createQuery(refs.get("NQRef.rename")).executeUpdate());
            em.getTransaction().commit();
            em.clear();
            assertEquals("y", em.find(NamedQueryRefEntity.class, 1).getName());
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            em.close();
        }
    }

    @Test
    void hints() {
        Map<String, Object> hints =
                emf.getNamedQueries(NamedQueryRefEntity.class).get("NQRef.all").getHints();
        assertEquals("2", hints.get("openjpa.FetchPlan.MaxFetchDepth"));
        try {
            hints.put("x", "y");
            fail("hints must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
    }

    /**
     * The hints of a {@link TypedQueryReference} must keep the declaration order they have in the
     * metadata, because {@link jakarta.persistence.EntityManager#createQuery(TypedQueryReference)}
     * replays them in iteration order and OpenJPA has aliased hint keys writing the same setting.
     */
    @Test
    void hintsKeepDeclarationOrder() {
        Map<String, Object> declared = new LinkedHashMap<>();
        declared.put("openjpa.FetchPlan.LockTimeout", "1000");
        declared.put("jakarta.persistence.lock.timeout", "2000");
        declared.put("openjpa.FetchPlan.MaxFetchDepth", "2");
        Map<String, Object> hints =
                new TypedQueryReferenceImpl<>("NQRef.all", NamedQueryRefEntity.class, declared).getHints();
        assertEquals(new ArrayList<>(declared.keySet()), new ArrayList<>(hints.keySet()));
    }

    @Test
    void returnedMapIsACopy() {
        Map<String, TypedQueryReference<NamedQueryRefEntity>> refs = emf.getNamedQueries(NamedQueryRefEntity.class);
        refs.clear();
        assertTrue(emf.getNamedQueries(NamedQueryRefEntity.class).containsKey("NQRef.all"));
    }

    @Test
    void nullResultTypeRejected() {
        try {
            emf.getNamedQueries(null);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    /**
     * getNamedQueries() must work as the very first operation on a factory, i.e. before any
     * entity manager forced the metadata repository to load the persistent types.
     */
    @Test
    void coldRepository() {
        OpenJPAEntityManagerFactorySPI emf2 = createEMF(NamedQueryRefEntity.class);
        try {
            assertTrue(emf2.getNamedQueries(NamedQueryRefEntity.class).containsKey("NQRef.all"));
        } finally {
            closeEMF(emf2);
        }
    }

    @Test
    void dynamicallyAddedNamedQuery() {
        EntityManager em = emf.createEntityManager();
        try {
            Query q = em.createQuery("select o from NamedQueryRefEntity o");
            emf.addNamedQuery("NQRef.dyn", q);
            assertTrue(emf.getNamedQueries(NamedQueryRefEntity.class).containsKey("NQRef.dyn"));
        } finally {
            em.close();
        }
    }

    /**
     * A criteria query registered by {@code addNamedQuery()} has no query string
     * its candidate type could be recovered from, so the candidate type has to
     * be captured from the compiled query. Without it the registered query is
     * invisible to {@code getNamedQueries(Class)}, unlike a JPQL one.
     */
    @Test
    void dynamicallyAddedCriteriaNamedQuery() {
        EntityManager em = emf.createEntityManager();
        try {
            CriteriaBuilder cb = emf.getCriteriaBuilder();
            CriteriaQuery<NamedQueryRefEntity> cquery = cb.createQuery(NamedQueryRefEntity.class);
            cquery.select(cquery.from(NamedQueryRefEntity.class));
            emf.addNamedQuery("NQRef.dynCriteria", em.createQuery(cquery));

            Map<String, TypedQueryReference<NamedQueryRefEntity>> refs = emf.getNamedQueries(NamedQueryRefEntity.class);
            assertTrue(refs.containsKey("NQRef.dynCriteria"), refs.keySet().toString());
            assertEquals(
                    NamedQueryRefEntity.class, refs.get("NQRef.dynCriteria").getResultType());
            assertNotNull(em.createQuery(refs.get("NQRef.dynCriteria")).getResultList());
        } finally {
            em.close();
        }
    }

    /**
     * The declared result class must not break execution of the named queries.
     */
    @Test
    void createNamedQueryWithDeclaredResultClassStillWorks() {
        EntityManager em = emf.createEntityManager();
        try {
            assertNotNull(em.createNamedQuery("NQRef.all").getResultList());
            assertNotNull(em.createNamedQuery("NQRef.names", String.class).getResultList());
            assertNotNull(em.createQuery(
                            emf.getNamedQueries(NamedQueryRefEntity.class).get("NQRef.all"))
                    .getResultList());
        } finally {
            em.close();
        }
    }
}
