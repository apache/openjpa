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
package org.apache.openjpa.persistence.generationtype;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Primary key values generated with the SEQUENCE, TABLE or UUID strategy are
 * available in the PrePersist callback (JPA 3.2, section 3.6.3). Values
 * generated with the IDENTITY strategy are assigned at flush.
 */
class TestGeneratedIdInPrePersist extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                CLEAR_TABLES,
                PrePersistTableIdEntity.class,
                PrePersistSequenceIdEntity.class,
                PrePersistUuidIdEntity.class,
                PrePersistIdentityIdEntity.class);
    }

    @Test
    void tableIdAvailableInPrePersist() {
        PrePersistTableIdEntity pc = new PrePersistTableIdEntity();
        pc.setName("table");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(pc);
            assertTrue(pc.isPrePersistCalled());
            assertNotEquals(0L, pc.getIdInPrePersist());
            assertEquals(pc.getIdInPrePersist(), pc.getId());
            em.getTransaction().commit();
            assertTrue(em.contains(pc));
            assertEquals(pc.getIdInPrePersist(), pc.getId());
        }
        // detached on close
        assertEquals(pc.getIdInPrePersist(), pc.getId());
        try (EntityManager em = emf.createEntityManager()) {
            PrePersistTableIdEntity found = em.find(PrePersistTableIdEntity.class, pc.getIdInPrePersist());
            assertNotNull(found);
            assertEquals("table", found.getName());
        }
    }

    @Test
    void sequenceIdAvailableInPrePersist() {
        PrePersistSequenceIdEntity pc = new PrePersistSequenceIdEntity();
        pc.setName("sequence");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(pc);
            assertNotNull(pc.getIdInPrePersist());
            assertEquals(pc.getIdInPrePersist(), pc.getId());
            assertSame(pc, em.find(PrePersistSequenceIdEntity.class, pc.getIdInPrePersist()));
            em.getTransaction().commit();
            assertTrue(em.contains(pc));
            assertEquals(pc.getIdInPrePersist(), pc.getId());
        }
        // detached on close
        assertEquals(pc.getIdInPrePersist(), pc.getId());
        try (EntityManager em = emf.createEntityManager()) {
            PrePersistSequenceIdEntity found = em.find(PrePersistSequenceIdEntity.class, pc.getIdInPrePersist());
            assertNotNull(found);
            assertEquals("sequence", found.getName());
        }
    }

    @Test
    void uuidIdAvailableInPrePersist() {
        PrePersistUuidIdEntity pc = new PrePersistUuidIdEntity();
        pc.setName("uuid");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(pc);
            assertNotNull(pc.getIdInPrePersist());
            assertEquals(pc.getIdInPrePersist(), pc.getId());
            em.flush();
            em.getTransaction().commit();
            assertTrue(em.contains(pc));
            assertEquals(pc.getIdInPrePersist(), pc.getId());
        }
        // detached on close
        assertEquals(pc.getIdInPrePersist(), pc.getId());
        try (EntityManager em = emf.createEntityManager()) {
            PrePersistUuidIdEntity found = em.find(PrePersistUuidIdEntity.class, pc.getIdInPrePersist());
            assertNotNull(found);
            assertEquals("uuid", found.getName());
        }
    }

    @Test
    void generatedIdsOfSeveralInstancesAreDistinct() {
        PrePersistTableIdEntity pc1 = new PrePersistTableIdEntity();
        PrePersistTableIdEntity pc2 = new PrePersistTableIdEntity();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(pc1);
            em.persist(pc2);
            assertNotEquals(pc1.getIdInPrePersist(), pc2.getIdInPrePersist());
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertNotNull(em.find(PrePersistTableIdEntity.class, pc1.getIdInPrePersist()));
            assertNotNull(em.find(PrePersistTableIdEntity.class, pc2.getIdInPrePersist()));
        }
    }

    @Test
    void cascadedIdAvailableInPrePersist() {
        PrePersistTableIdEntity parent = new PrePersistTableIdEntity();
        PrePersistTableIdEntity child = new PrePersistTableIdEntity();
        child.setParent(parent);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(child);
            assertTrue(parent.isPrePersistCalled());
            assertNotEquals(0L, parent.getIdInPrePersist());
            assertNotEquals(0L, child.getIdInPrePersist());
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            PrePersistTableIdEntity found = em.find(PrePersistTableIdEntity.class, child.getIdInPrePersist());
            assertEquals(parent.getIdInPrePersist(), found.getParent().getId());
        }
    }

    @Test
    void removeAndRollbackAfterPersist() {
        PrePersistTableIdEntity removed = new PrePersistTableIdEntity();
        PrePersistTableIdEntity kept = new PrePersistTableIdEntity();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(removed);
            em.remove(removed);
            em.persist(kept);
            em.getTransaction().commit();

            em.getTransaction().begin();
            PrePersistTableIdEntity pc = new PrePersistTableIdEntity();
            em.persist(pc);
            assertNotEquals(0L, pc.getIdInPrePersist());
            em.getTransaction().rollback();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertNull(em.find(PrePersistTableIdEntity.class, removed.getIdInPrePersist()));
            assertNotNull(em.find(PrePersistTableIdEntity.class, kept.getIdInPrePersist()));
            assertEquals(
                    1L,
                    em.createQuery("select count(e) from PrePersistTableIdEntity e")
                            .getSingleResult());
        }
    }

    @Test
    void persistAgainAfterRollback() {
        PrePersistTableIdEntity table = new PrePersistTableIdEntity();
        PrePersistUuidIdEntity uuid = new PrePersistUuidIdEntity();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(table);
            em.persist(uuid);
            assertNotEquals(0L, table.getIdInPrePersist());
            assertNotNull(uuid.getIdInPrePersist());
            em.getTransaction().rollback();
        }
        // the generated values were not flushed and are cleared again
        assertEquals(0L, table.getId());
        assertNull(uuid.getId());

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(table);
            PrePersistUuidIdEntity merged = em.merge(uuid);
            em.getTransaction().commit();
            assertNotEquals(0L, table.getId());
            assertNotNull(merged.getId());
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertNotNull(em.find(PrePersistTableIdEntity.class, table.getId()));
            assertEquals(
                    1L,
                    em.createQuery("select count(e) from PrePersistUuidIdEntity e")
                            .getSingleResult());
        }
    }

    @Test
    void persistAgainAfterFailedPrePersist() {
        PrePersistSequenceIdEntity pc = new PrePersistSequenceIdEntity();
        pc.setName(PrePersistSequenceIdEntity.FAIL);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertThrows(IllegalStateException.class, () -> em.persist(pc));
            assertNotNull(pc.getIdInPrePersist());
            // the instance was not persisted, so the generated value is cleared again
            assertNull(pc.getId());
            em.getTransaction().rollback();

            em.getTransaction().begin();
            pc.setName("ok");
            em.persist(pc);
            em.getTransaction().commit();
            assertNotNull(pc.getId());
            assertEquals(pc.getIdInPrePersist(), pc.getId());
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertNotNull(em.find(PrePersistSequenceIdEntity.class, pc.getId()));
        }
    }

    @Test
    void generatedIdKeptAfterRollbackOfFlush() {
        PrePersistTableIdEntity pc = new PrePersistTableIdEntity();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(pc);
            em.flush();
            em.getTransaction().rollback();
        }
        // as before, values written by a flush are not reset
        assertEquals(pc.getIdInPrePersist(), pc.getId());
    }

    @Test
    void generatedIdWithDataCache() {
        try (OpenJPAEntityManagerFactorySPI cacheEmf = createEMF(
                PrePersistTableIdEntity.class,
                PrePersistUuidIdEntity.class,
                "openjpa.DataCache",
                "true",
                "openjpa.RemoteCommitProvider",
                "sjvm")) {
            PrePersistTableIdEntity table = new PrePersistTableIdEntity();
            PrePersistUuidIdEntity uuid = new PrePersistUuidIdEntity();
            try (EntityManager em = cacheEmf.createEntityManager()) {
                em.getTransaction().begin();
                em.persist(table);
                em.persist(uuid);
                assertNotEquals(0L, table.getIdInPrePersist());
                assertNotNull(uuid.getIdInPrePersist());
                em.getTransaction().commit();
            }
            assertTrue(cacheEmf.getCache().contains(PrePersistTableIdEntity.class, table.getIdInPrePersist()));
            assertTrue(cacheEmf.getCache().contains(PrePersistUuidIdEntity.class, uuid.getIdInPrePersist()));
            try (EntityManager em = cacheEmf.createEntityManager()) {
                assertNotNull(em.find(PrePersistTableIdEntity.class, table.getIdInPrePersist()));
                assertNotNull(em.find(PrePersistUuidIdEntity.class, uuid.getIdInPrePersist()));
            }
        }
    }

    @Test
    void identityIdAssignedAtFlush() {
        PrePersistIdentityIdEntity first = new PrePersistIdentityIdEntity();
        PrePersistIdentityIdEntity second = new PrePersistIdentityIdEntity();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(first);
            em.persist(second);
            assertTrue(first.isPrePersistCalled());
            assertEquals(0L, first.getIdInPrePersist());
            assertEquals(0L, second.getIdInPrePersist());
            em.getTransaction().commit();
        }
        // some databases (HSQLDB) start IDENTITY columns at 0
        assertNotEquals(first.getId(), second.getId());
        try (EntityManager em = emf.createEntityManager()) {
            assertNotNull(em.find(PrePersistIdentityIdEntity.class, first.getId()));
            assertNotNull(em.find(PrePersistIdentityIdEntity.class, second.getId()));
        }
    }
}
