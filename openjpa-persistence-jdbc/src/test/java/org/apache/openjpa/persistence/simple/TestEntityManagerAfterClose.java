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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.apache.openjpa.kernel.Broker;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that methods called on a closed EntityManager and its associated
 * Query/TypedQuery objects throw IllegalStateException per JPA spec.
 */
class TestEntityManagerAfterClose extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(AllFieldTypes.class);
    }

    @Test
    void getEntityManagerFactoryAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.getEntityManagerFactory());
    }

    @Test
    void getCriteriaBuilderAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.getCriteriaBuilder());
    }

    @Test
    void getMetamodelAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.getMetamodel());
    }

    @Test
    void isJoinedToTransactionAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.isJoinedToTransaction());
    }

    @Test
    void setPropertyAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.setProperty("foo", "bar"));
    }

    @Test
    void getPropertiesAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.getProperties());
    }

    @Test
    void getPropertiesAfterCloseWhenPropertiesWereRead() {
        // the first call caches the properties, a later call must still check the state
        EntityManager em = emf.createEntityManager();
        assertFalse(em.getProperties().isEmpty());
        em.close();
        assertThrows(IllegalStateException.class, () -> em.getProperties());
    }

    @Test
    void unwrapAfterClose() {
        EntityManager em = emf.createEntityManager();
        em.close();
        assertThrows(IllegalStateException.class, () -> em.unwrap(EntityManager.class));
        assertThrows(IllegalStateException.class, () -> em.unwrap(Broker.class));
    }

    @Test
    void queryGetFlushModeAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.getFlushMode());
    }

    @Test
    void queryGetHintsAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.getHints());
    }

    @Test
    void queryGetLockModeAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.getLockMode());
    }

    @Test
    void queryGetParametersAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.getParameters());
    }

    @Test
    void querySetFlushModeAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.setFlushMode(jakarta.persistence.FlushModeType.AUTO));
    }

    @Test
    void querySetHintAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.setHint("foo", "bar"));
    }

    @Test
    void querySetLockModeAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.setLockMode(jakarta.persistence.LockModeType.NONE));
    }

    @Test
    void queryIsBoundAfterClose() {
        EntityManager em = emf.createEntityManager();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a WHERE a.intField = :p");
        jakarta.persistence.Parameter<?> param = query.getParameter("p");
        em.close();
        assertThrows(IllegalStateException.class, () -> query.isBound(param));
    }

    /**
     * Test that getRollbackOnly() does not throw after close with active tx.
     * Mimics TCK queryMethodsAfterClose5Test pattern: begin tx, close EM,
     * call query method (throws ISE), then check getRollbackOnly() in catch.
     */
    @Test
    void getRollbackOnlyAfterCloseWithActiveTx() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        Query query = em.createQuery("SELECT a FROM AllFieldTypes a");
        em.close();
        try {
            query.getLockMode();
            fail("Expected IllegalStateException");
        } catch (IllegalStateException e) {
            // close() no longer rolls back; tx is still active (deferred close)
            // The ISE from getLockMode() on a close-invoked EM marks rollback
            boolean rollbackOnly = em.getTransaction().getRollbackOnly();
            assertFalse(rollbackOnly, "Transaction should not be marked rollback-only");
        }
        // Transaction should still be active since close() defers until tx completes
        assertTrue(
                em.getTransaction().isActive(), "Transaction should still be active after close with deferred close");
        // Clean up: rollback the still-active transaction
        em.getTransaction().rollback();
    }
}
