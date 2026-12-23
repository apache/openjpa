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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Query;
import jakarta.persistence.TransactionRequiredException;
import jakarta.persistence.TypedQuery;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A lock mode other than NONE can be set on a query outside a transaction. The query fails with
 * {@link TransactionRequiredException} only when it is executed without a transaction (JPA 3.2, section 3.11.3).
 */
class TestQueryLockModeOutsideTransaction extends SingleEMFTestCase {

    private static final String JPQL = "select o from NamedQueryEntity o";

    @Override
    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, NamedQueryEntity.class);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new NamedQueryEntity("foo"));
            em.getTransaction().commit();
        }
    }

    @Test
    void setLockModeOutsideTransactionFailsOnExecution() {
        try (EntityManager em = emf.createEntityManager()) {
            TypedQuery<NamedQueryEntity> q =
                    em.createQuery(JPQL, NamedQueryEntity.class).setLockMode(LockModeType.PESSIMISTIC_WRITE);
            assertEquals(LockModeType.PESSIMISTIC_WRITE, q.getLockMode());

            assertThrows(TransactionRequiredException.class, q::getResultList);
            assertThrows(TransactionRequiredException.class, q::getSingleResult);
        }
    }

    @Test
    void optimisticLockModeOutsideTransactionFailsOnExecution() {
        try (EntityManager em = emf.createEntityManager()) {
            Query q = em.createQuery(JPQL).setLockMode(LockModeType.OPTIMISTIC);
            assertThrows(TransactionRequiredException.class, q::getResultList);
        }
    }

    @Test
    void lockModeNoneOutsideTransactionExecutes() {
        try (EntityManager em = emf.createEntityManager()) {
            Query q = em.createQuery(JPQL).setLockMode(LockModeType.PESSIMISTIC_WRITE);
            q.setLockMode(LockModeType.NONE);
            assertEquals(1, q.getResultList().size());
        }
    }

    @Test
    void namedQueryWithLockModeOutsideTransactionFailsOnExecution() {
        try (EntityManager em = emf.createEntityManager()) {
            Query q = em.createNamedQuery("NamedQueryEntity.lockedQuery");
            assertEquals(LockModeType.PESSIMISTIC_WRITE, q.getLockMode());

            assertThrows(TransactionRequiredException.class, q::getResultList);
        }
    }

    @Test
    void readLockHintOutsideTransactionFailsOnExecution() {
        try (EntityManager em = emf.createEntityManager()) {
            Query q = em.createQuery(JPQL).setHint("openjpa.FetchPlan.ReadLockMode", "READ");
            assertEquals(LockModeType.READ, q.getLockMode());

            assertThrows(TransactionRequiredException.class, q::getResultList);
        }
    }

    @Test
    void fetchPlanReadLockModeOutsideTransactionFails() {
        try (OpenJPAEntityManager em = emf.createEntityManager()) {
            assertThrows(
                    TransactionRequiredException.class, () -> em.getFetchPlan().setReadLockMode(LockModeType.READ));
        }
    }

    /**
     * A query created in a pessimistic transaction takes on the configured read lock level. That level is not a
     * lock mode specified for the query, so the query can still be executed after the transaction has ended.
     */
    @Test
    void queryFromPessimisticTransactionExecutesAfterCommit() {
        try (EntityManagerFactory pessimisticEmf = createEMF(NamedQueryEntity.class, "openjpa.Optimistic", "false");
                EntityManager em = pessimisticEmf.createEntityManager()) {
            em.getTransaction().begin();
            Query q = em.createQuery(JPQL);
            assertEquals(1, q.getResultList().size());
            em.getTransaction().commit();

            assertEquals(1, q.getResultList().size());
        }
    }

    @Test
    void lockModeSetOutsideTransactionAppliesInTransaction() {
        assumeTrue(getDBDictionary().supportsSelectForUpdate, "database does not support SELECT ... FOR UPDATE");
        try (EntityManager em = emf.createEntityManager()) {
            TypedQuery<NamedQueryEntity> q =
                    em.createQuery(JPQL, NamedQueryEntity.class).setLockMode(LockModeType.PESSIMISTIC_WRITE);
            Query named = em.createNamedQuery("NamedQueryEntity.lockedQuery");

            em.getTransaction().begin();
            try {
                List<NamedQueryEntity> result = q.getResultList();
                assertEquals(1, result.size());
                assertEquals(LockModeType.PESSIMISTIC_WRITE, em.getLockMode(result.get(0)));
                assertEquals(1, named.getResultList().size());
            } finally {
                em.getTransaction().rollback();
            }
        }
    }
}
