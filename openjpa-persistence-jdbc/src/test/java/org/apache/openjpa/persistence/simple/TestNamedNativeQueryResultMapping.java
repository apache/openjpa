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
package org.apache.openjpa.persistence.simple;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests JPA 3.2 inline result set mapping on @NamedNativeQuery
 * via entities(), classes(), and columns() members.
 */
class TestNamedNativeQueryResultMapping extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, NativeQueryResultEntity.class);

        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        NativeQueryResultEntity e1 = new NativeQueryResultEntity();
        e1.setId(1);
        e1.setName("Alice");
        em.persist(e1);
        NativeQueryResultEntity e2 = new NativeQueryResultEntity();
        e2.setId(2);
        e2.setName("Bob");
        em.persist(e2);
        em.getTransaction().commit();
        em.close();
    }

    @Test
    void entityResultMapping() {
        EntityManager em = emf.createEntityManager();
        @SuppressWarnings("unchecked")
        List<NativeQueryResultEntity> results =
                em.createNamedQuery("NativeQueryResultEntity.findAll").getResultList();
        assertNotNull(results);
        assertEquals(2, results.size());
        // verify they are managed entities
        for (NativeQueryResultEntity e : results) {
            assertNotNull(e.getName());
            assertTrue(em.contains(e));
        }
        em.close();
    }

    @Test
    void columnResultMapping() {
        EntityManager em = emf.createEntityManager();
        @SuppressWarnings("unchecked")
        List<Object> results =
                em.createNamedQuery("NativeQueryResultEntity.findNames").getResultList();
        assertNotNull(results);
        assertEquals(2, results.size());
        em.close();
    }

    @Test
    void entityResultLockMode() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                Object result = em.createNamedQuery("NativeQueryResultEntity.findLocked")
                        .getSingleResult();
                assertInstanceOf(NativeQueryResultEntity.class, result);
                assertEquals(LockModeType.PESSIMISTIC_WRITE, em.getLockMode(result));
            } finally {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void entityResultDefaultLockMode() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                List<?> results =
                        em.createNamedQuery("NativeQueryResultEntity.findAll").getResultList();
                assertEquals(2, results.size());
                for (Object result : results) {
                    // the default lock mode OPTIMISTIC is not obtained by default
                    assertEquals(LockModeType.NONE, em.getLockMode(result));
                }
            } finally {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void entityResultNoneLockMode() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                Object result = em.createNamedQuery("NativeQueryResultEntity.findUnlocked")
                        .getSingleResult();
                assertInstanceOf(NativeQueryResultEntity.class, result);
                assertEquals(LockModeType.NONE, em.getLockMode(result));
            } finally {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void entityResultLockModeOutsideTransaction() {
        try (EntityManager em = emf.createEntityManager()) {
            Object result =
                    em.createNamedQuery("NativeQueryResultEntity.findLocked").getSingleResult();
            NativeQueryResultEntity entity = assertInstanceOf(NativeQueryResultEntity.class, result);
            assertEquals("Alice", entity.getName());
        }
    }

    @Test
    void columnResultType() {
        try (EntityManager em = emf.createEntityManager()) {
            List<?> results =
                    em.createNamedQuery("NativeQueryResultEntity.findTypedIds").getResultList();
            assertEquals(2, results.size());
            for (Object result : results) {
                assertInstanceOf(Integer.class, result);
            }
        }
    }

    @Test
    void columnResultTypes() {
        try (EntityManager em = emf.createEntityManager()) {
            Object[] result = (Object[]) em.createNamedQuery("NativeQueryResultEntity.findTypedColumns")
                    .getSingleResult();
            assertEquals(2, result.length);
            assertInstanceOf(BigDecimal.class, result[0]);
            assertEquals(0, BigDecimal.ONE.compareTo((BigDecimal) result[0]));
            assertEquals("Alice", result[1]);
        }
    }

    @Test
    void sqlResultSetMappingLockModeAndColumnResultType() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                Object[] result = (Object[]) em.createNativeQuery(
                                "SELECT id, name FROM NativeQueryResultEntity WHERE id = 1",
                                "NativeQueryResultEntity.lockedWithTypedId")
                        .getSingleResult();
                assertEquals(2, result.length);
                assertInstanceOf(NativeQueryResultEntity.class, result[0]);
                assertEquals(LockModeType.PESSIMISTIC_WRITE, em.getLockMode(result[0]));
                assertEquals(Integer.valueOf(1), result[1]);
            } finally {
                em.getTransaction().rollback();
            }
        }
    }
}
