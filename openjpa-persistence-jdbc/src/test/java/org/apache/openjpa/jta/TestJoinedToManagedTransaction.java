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
package org.apache.openjpa.jta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import jakarta.persistence.SynchronizationType;
import jakarta.persistence.TransactionRequiredException;
import jakarta.transaction.Status;
import jakarta.transaction.SystemException;
import jakarta.transaction.Transaction;
import jakarta.transaction.TransactionManager;

import org.apache.openjpa.ee.AbstractManagedRuntime;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.simple.AllFieldTypes;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests EntityManager.isJoinedToTransaction() with JTA transactions. An entity manager that is created within an
 * active transaction is joined automatically, one that is created before only by joinTransaction().
 */
class TestJoinedToManagedTransaction extends AbstractPersistenceTestCase {

    private OpenJPAEntityManagerFactorySPI emf;
    private TransactionManager tm;

    @BeforeEach
    void setUp() throws Exception {
        emf = createEMF(
                AllFieldTypes.class,
                CLEAR_TABLES,
                "openjpa.TransactionMode",
                "managed",
                "openjpa.ManagedRuntime",
                SuspendableManagedRuntime.class.getName());
        tm = emf.getConfiguration().getManagedRuntimeInstance().getTransactionManager();
        // create the tables outside of the tested transactions
        emf.createEntityManager().close();
    }

    @AfterEach
    void closeFactory() throws Exception {
        if (tm.getTransaction() != null) {
            tm.rollback();
        }
        emf.close();
    }

    @Test
    void createdInTransaction() throws Exception {
        tm.begin();
        EntityManager em = emf.createEntityManager();
        assertTrue(em.isJoinedToTransaction());
        em.persist(new AllFieldTypes());
        tm.commit();
        assertFalse(em.isJoinedToTransaction());
        em.close();
        assertEquals(1, count());
    }

    @Test
    void createdSynchronizedInTransaction() throws Exception {
        tm.begin();
        EntityManager em = emf.createEntityManager(SynchronizationType.SYNCHRONIZED);
        assertTrue(em.isJoinedToTransaction());
        em.joinTransaction();
        assertTrue(em.isJoinedToTransaction());
        tm.rollback();
        assertFalse(em.isJoinedToTransaction());
        em.close();
    }

    @Test
    void createdBeforeTransaction() throws Exception {
        EntityManager em = emf.createEntityManager();
        assertFalse(em.isJoinedToTransaction());
        assertThrows(TransactionRequiredException.class, em::joinTransaction);
        assertFalse(em.isJoinedToTransaction());

        tm.begin();
        assertFalse(em.isJoinedToTransaction());
        em.joinTransaction();
        assertTrue(em.isJoinedToTransaction());
        tm.commit();
        assertFalse(em.isJoinedToTransaction());
        em.close();
    }

    @Test
    void nextTransactionIsNotJoined() throws Exception {
        tm.begin();
        EntityManager em = emf.createEntityManager();
        assertTrue(em.isJoinedToTransaction());
        tm.commit();

        tm.begin();
        assertFalse(em.isJoinedToTransaction());
        em.joinTransaction();
        assertTrue(em.isJoinedToTransaction());
        tm.rollback();
        assertFalse(em.isJoinedToTransaction());

        tm.begin();
        assertFalse(em.isJoinedToTransaction());
        tm.rollback();
        em.close();
    }

    @Test
    void joinedAgainAfterResume() throws Exception {
        tm.begin();
        EntityManager outer = emf.createEntityManager();
        Transaction suspended = tm.suspend();

        tm.begin();
        EntityManager inner = emf.createEntityManager();
        assertTrue(inner.isJoinedToTransaction());
        tm.commit();
        assertFalse(inner.isJoinedToTransaction());
        inner.close();

        tm.resume(suspended);
        assertTrue(outer.isJoinedToTransaction());
        tm.commit();
        assertFalse(outer.isJoinedToTransaction());
        outer.close();
    }

    @Test
    void joinTransactionAfterClose() throws Exception {
        EntityManager em = emf.createEntityManager();
        em.close();
        tm.begin();
        assertThrows(IllegalStateException.class, em::joinTransaction);
        assertThrows(IllegalStateException.class, em::isJoinedToTransaction);
    }

    private long count() {
        EntityManager em = emf.createEntityManager();
        try {
            return em.createQuery("SELECT COUNT(a) FROM AllFieldTypes a", Long.class)
                    .getSingleResult();
        } finally {
            em.close();
        }
    }

    /**
     * Unlike {@link JTAManagedRuntime} this runtime does not start a transaction when it is asked for the current one,
     * so entity managers can be created without a transaction.
     */
    public static class SuspendableManagedRuntime extends AbstractManagedRuntime {
        private final TransactionManager txm = new SuspendableTransactionManager();

        @Override
        public TransactionManager getTransactionManager() {
            return txm;
        }

        @Override
        public Throwable getRollbackCause() {
            return null;
        }

        @Override
        public void setRollbackOnly(Throwable cause) throws Exception {
            txm.setRollbackOnly();
        }
    }

    private static class SuspendableTransactionManager implements TransactionManager {
        private final ThreadLocal<SimpleTransaction> current = new ThreadLocal<>();

        @Override
        public void begin() throws SystemException {
            if (current.get() != null) {
                throw new IllegalStateException("Nested transaction");
            }
            SimpleTransaction txn = new SimpleTransaction();
            txn.setStatus(Status.STATUS_ACTIVE);
            current.set(txn);
        }

        @Override
        public void commit() throws SystemException {
            SimpleTransaction txn = required();
            try {
                txn.commit();
            } catch (Exception e) {
                throw (SystemException) new SystemException(e.toString()).initCause(e);
            } finally {
                current.remove();
            }
            if (txn.getStatus() != Status.STATUS_COMMITTED) {
                throw new SystemException("Not committed: " + txn);
            }
        }

        @Override
        public void rollback() throws SystemException {
            try {
                required().rollback();
            } finally {
                current.remove();
            }
        }

        @Override
        public int getStatus() throws SystemException {
            return current.get() == null
                    ? Status.STATUS_NO_TRANSACTION
                    : current.get().getStatus();
        }

        @Override
        public Transaction getTransaction() {
            return current.get();
        }

        @Override
        public void setRollbackOnly() throws SystemException {
            required().setRollbackOnly();
        }

        @Override
        public void setTransactionTimeout(int seconds) {
            // not needed
        }

        @Override
        public Transaction suspend() {
            Transaction txn = current.get();
            current.remove();
            return txn;
        }

        @Override
        public void resume(Transaction txn) {
            current.set((SimpleTransaction) txn);
        }

        private SimpleTransaction required() {
            if (current.get() == null) {
                throw new IllegalStateException("No transaction");
            }
            return current.get();
        }
    }
}
