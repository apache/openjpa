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

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests JPA 3.2 inline result set mapping on named-native-query in ORM XML.
 */
class TestNamedNativeQueryResultMappingXml extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(DROP_TABLES, NativeQueryResultEntity.class);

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

    @Override
    protected String getPersistenceUnitName() {
        return "native-query-inline-result";
    }

    @Test
    void entityResultMappingXml() {
        EntityManager em = emf.createEntityManager();
        @SuppressWarnings("unchecked")
        List<NativeQueryResultEntity> results =
                em.createNamedQuery("NativeQueryResultEntity.xmlFindAll").getResultList();
        assertNotNull(results);
        assertEquals(2, results.size());
        for (NativeQueryResultEntity e : results) {
            assertNotNull(e.getName());
            assertTrue(em.contains(e));
        }
        em.close();
    }

    @Test
    void columnResultMappingXml() {
        EntityManager em = emf.createEntityManager();
        @SuppressWarnings("unchecked")
        List<Object> results =
                em.createNamedQuery("NativeQueryResultEntity.xmlFindNames").getResultList();
        assertNotNull(results);
        assertEquals(2, results.size());
        em.close();
    }

    @Test
    void entityResultLockModeXml() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                resetSQL();
                Object result = em.createNamedQuery("NativeQueryResultEntity.xmlFindLocked")
                        .getSingleResult();
                assertInstanceOf(NativeQueryResultEntity.class, result);
                assertEquals(LockModeType.PESSIMISTIC_WRITE, em.getLockMode(result));
                DBDictionary dict = getDBDictionary();
                if (dict.supportsSelectForUpdate && !dict.simulateLocking) {
                    // the native query itself and the statement that locks the row
                    assertEquals(2, getSQLCount(), toString(sql));
                }
            } finally {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void entityResultDefaultLockModeXml() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                resetSQL();
                List<?> results = em.createNamedQuery("NativeQueryResultEntity.xmlFindAll")
                        .getResultList();
                assertEquals(2, results.size());
                for (Object result : results) {
                    // the default lock mode OPTIMISTIC is not obtained by default
                    assertEquals(LockModeType.NONE, em.getLockMode(result));
                }
                assertEquals(1, getSQLCount(), toString(sql));
            } finally {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void entityResultNoneLockModeXml() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                resetSQL();
                Object result = em.createNamedQuery("NativeQueryResultEntity.xmlFindUnlocked")
                        .getSingleResult();
                assertInstanceOf(NativeQueryResultEntity.class, result);
                assertEquals(LockModeType.NONE, em.getLockMode(result));
                assertEquals(1, getSQLCount(), toString(sql));
            } finally {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void entityResultLockModeOutsideTransactionXml() {
        try (EntityManager em = emf.createEntityManager()) {
            Object result =
                    em.createNamedQuery("NativeQueryResultEntity.xmlFindLocked").getSingleResult();
            NativeQueryResultEntity entity = assertInstanceOf(NativeQueryResultEntity.class, result);
            assertEquals("Alice", entity.getName());
        }
    }

    @Test
    void columnResultTypeXml() {
        try (EntityManager em = emf.createEntityManager()) {
            List<?> results = em.createNamedQuery("NativeQueryResultEntity.xmlFindTypedIds")
                    .getResultList();
            assertEquals(2, results.size());
            for (Object result : results) {
                assertInstanceOf(Integer.class, result);
            }
        }
    }

    @Test
    void columnResultTypesXml() {
        try (EntityManager em = emf.createEntityManager()) {
            Object[] result = (Object[]) em.createNamedQuery("NativeQueryResultEntity.xmlFindTypedColumns")
                    .getSingleResult();
            assertEquals(2, result.length);
            assertEquals(Short.valueOf((short) 1), result[0]);
            assertEquals("Alice", result[1]);
        }
    }

    @Test
    void sqlResultSetMappingLockModeAndColumnResultTypeXml() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                Object[] result = (Object[]) em.createNativeQuery(
                                "SELECT id, name FROM NativeQueryResultEntity WHERE id = 1",
                                "NativeQueryResultEntity.xmlLockedWithTypedId")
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
