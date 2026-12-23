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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that the optimistic lock mode of an entity result, which is the
 * default lock mode, is not obtained on the entities a native query returns
 * unless the <code>ApplyEntityResultOptimisticLock</code> compatibility
 * option is set.
 */
class TestEntityResultOptimisticLock extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                CLEAR_TABLES,
                NativeQueryResultEntity.class,
                NativeQueryVersionedEntity.class,
                "openjpa.Compatibility",
                "ApplyEntityResultOptimisticLock=" + isOptimisticLockApplied());

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            NativeQueryVersionedEntity e1 = new NativeQueryVersionedEntity();
            e1.setId(1);
            e1.setName("Alice");
            em.persist(e1);
            NativeQueryVersionedEntity e2 = new NativeQueryVersionedEntity();
            e2.setId(2);
            e2.setName("Bob");
            em.persist(e2);
            em.getTransaction().commit();
        }
    }

    @Override
    protected String getPersistenceUnitName() {
        return "native-query-inline-result";
    }

    /**
     * Whether the optimistic lock mode of an entity result is obtained.
     */
    protected boolean isOptimisticLockApplied() {
        return false;
    }

    @Test
    void defaultLockMode() {
        assertLockMode("NativeQueryVersionedEntity.findAll");
    }

    @Test
    void optimisticLockMode() {
        assertLockMode("NativeQueryVersionedEntity.findOptimistic");
    }

    @Test
    void defaultLockModeXml() {
        assertLockMode("NativeQueryVersionedEntity.xmlFindAll");
    }

    @Test
    void optimisticLockModeXml() {
        assertLockMode("NativeQueryVersionedEntity.xmlFindOptimistic");
    }

    /**
     * Execute the given named native query in a transaction and check the
     * lock mode of the returned entities and the statements run up to the
     * commit.
     */
    private void assertLockMode(String queryName) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            resetSQL();
            List<?> results = em.createNamedQuery(queryName).getResultList();
            assertEquals(2, results.size());
            LockModeType expected = isOptimisticLockApplied() ? LockModeType.OPTIMISTIC : LockModeType.NONE;
            for (Object result : results) {
                assertEquals(expected, em.getLockMode(result));
            }
            em.getTransaction().commit();
            if (isOptimisticLockApplied()) {
                // the native query and the version checks of the entities at commit
                assertTrue(getSQLCount() > 1, toString(sql));
            } else {
                // the native query only
                assertEquals(1, getSQLCount(), toString(sql));
            }
        }
    }
}
