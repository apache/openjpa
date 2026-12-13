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
package org.apache.openjpa.persistence.cache.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.apache.openjpa.persistence.JPAProperties;
import org.apache.openjpa.persistence.cache.jpa.model.CacheableEntity;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Verifies that Query.getCacheRetrieveMode() and getCacheStoreMode() report the
 * mode in effect for the query: the mode set on the query, through the setter
 * or a hint, and otherwise the mode of the entity manager.
 */
class TestQueryCacheModes extends SingleEMFTestCase {

    private static final String JPQL = "select e from CacheableEntity e";

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, CacheableEntity.class, "openjpa.DataCache", "true");
    }

    @Test
    void queryDefaultsToUse() {
        EntityManager em = emf.createEntityManager();
        try {
            Query q = em.createQuery(JPQL);
            assertEquals(CacheRetrieveMode.USE, q.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.USE, q.getCacheStoreMode());
        } finally {
            em.close();
        }
    }

    @Test
    void queryInheritsEntityManagerModes() {
        EntityManager em = emf.createEntityManager();
        try {
            em.setCacheRetrieveMode(CacheRetrieveMode.BYPASS);
            em.setCacheStoreMode(CacheStoreMode.REFRESH);
            Query q = em.createQuery(JPQL);
            assertEquals(CacheRetrieveMode.BYPASS, q.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.REFRESH, q.getCacheStoreMode());
        } finally {
            em.close();
        }
    }

    @Test
    void queryModesTakePrecedenceOverEntityManagerModes() {
        EntityManager em = emf.createEntityManager();
        try {
            em.setCacheRetrieveMode(CacheRetrieveMode.BYPASS);
            em.setCacheStoreMode(CacheStoreMode.REFRESH);
            Query q = em.createQuery(JPQL);
            q.setCacheRetrieveMode(CacheRetrieveMode.USE);
            q.setCacheStoreMode(CacheStoreMode.BYPASS);
            assertEquals(CacheRetrieveMode.USE, q.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.BYPASS, q.getCacheStoreMode());
            assertEquals(CacheRetrieveMode.BYPASS, em.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.REFRESH, em.getCacheStoreMode());
        } finally {
            em.close();
        }
    }

    @Test
    void stringHintsAreReported() {
        EntityManager em = emf.createEntityManager();
        try {
            Query q = em.createQuery(JPQL);
            q.setHint(JPAProperties.CACHE_RETRIEVE_MODE, "BYPASS");
            q.setHint(JPAProperties.CACHE_STORE_MODE, "REFRESH");
            assertEquals(CacheRetrieveMode.BYPASS, q.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.REFRESH, q.getCacheStoreMode());
        } finally {
            em.close();
        }
    }

    @Test
    void nullHintFallsBackToEntityManagerModes() {
        EntityManager em = emf.createEntityManager();
        try {
            em.setCacheRetrieveMode(CacheRetrieveMode.BYPASS);
            em.setCacheStoreMode(CacheStoreMode.REFRESH);
            Query q = em.createQuery(JPQL);
            q.setCacheRetrieveMode(CacheRetrieveMode.USE);
            q.setCacheStoreMode(CacheStoreMode.BYPASS);
            q.setHint(JPAProperties.CACHE_RETRIEVE_MODE, null);
            q.setHint(JPAProperties.CACHE_STORE_MODE, null);
            assertEquals(CacheRetrieveMode.BYPASS, q.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.REFRESH, q.getCacheStoreMode());
        } finally {
            em.close();
        }
    }

    @Test
    void invalidStringHintIsRejected() {
        EntityManager em = emf.createEntityManager();
        try {
            Query q = em.createQuery(JPQL);
            assertThrows(IllegalArgumentException.class,
                () -> q.setHint(JPAProperties.CACHE_RETRIEVE_MODE, "NOPE"));
            assertThrows(IllegalArgumentException.class,
                () -> q.setHint(JPAProperties.CACHE_STORE_MODE, "NOPE"));
            assertEquals(CacheRetrieveMode.USE, q.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.USE, q.getCacheStoreMode());
        } finally {
            em.close();
        }
    }

    /**
     * The retrieve mode set on the query decides whether the query reads the
     * data cache, also when the entity manager uses another mode.
     */
    @Test
    void queryRetrieveModeAppliesToExecution() {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            CacheableEntity ce = new CacheableEntity();
            ce.setId(1);
            ce.setName("a");
            em.persist(ce);
            em.getTransaction().commit();
            assertTrue(emf.getCache().contains(CacheableEntity.class, 1));

            // change the row behind the back of the data cache
            em.getTransaction().begin();
            em.createNativeQuery("UPDATE CacheableEntity SET NAME = 'b' WHERE ID = 1").executeUpdate();
            em.getTransaction().commit();
        } finally {
            em.close();
        }

        em = emf.createEntityManager();
        try {
            Query q = em.createQuery(JPQL);
            assertEquals("a", ((CacheableEntity) q.getSingleResult()).getName());
        } finally {
            em.close();
        }

        em = emf.createEntityManager();
        try {
            Query q = em.createQuery(JPQL);
            q.setHint(JPAProperties.CACHE_RETRIEVE_MODE, "BYPASS");
            assertEquals("b", ((CacheableEntity) q.getSingleResult()).getName());
        } finally {
            em.close();
        }

        em = emf.createEntityManager();
        try {
            em.setCacheRetrieveMode(CacheRetrieveMode.BYPASS);
            Query q = em.createQuery(JPQL);
            q.setCacheRetrieveMode(CacheRetrieveMode.USE);
            assertEquals("a", ((CacheableEntity) q.getSingleResult()).getName());
        } finally {
            em.close();
        }
    }

    /**
     * The store mode set on the query is the one the query executes with,
     * also when the entity manager uses another mode.
     */
    @Test
    void queryStoreModeAppliesToExecution() {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            CacheableEntity ce = new CacheableEntity();
            ce.setId(1);
            ce.setName("a");
            em.persist(ce);
            em.getTransaction().commit();
        } finally {
            em.close();
        }

        emf.getCache().evictAll();
        em = emf.createEntityManager();
        try {
            Query q = em.createQuery(JPQL);
            q.setHint(JPAProperties.CACHE_STORE_MODE, "BYPASS");
            assertEquals(1, q.getResultList().size());
            assertFalse(emf.getCache().contains(CacheableEntity.class, 1));
        } finally {
            em.close();
        }

        em = emf.createEntityManager();
        try {
            em.setCacheStoreMode(CacheStoreMode.BYPASS);
            Query q = em.createQuery(JPQL);
            q.setCacheStoreMode(CacheStoreMode.USE);
            assertEquals(1, q.getResultList().size());
            assertTrue(emf.getCache().contains(CacheableEntity.class, 1));
        } finally {
            em.close();
        }
    }
}
