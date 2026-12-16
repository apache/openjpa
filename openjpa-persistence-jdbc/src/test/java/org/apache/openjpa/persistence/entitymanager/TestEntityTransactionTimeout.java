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
package org.apache.openjpa.persistence.entitymanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.persistence.EntityTransaction;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.simple.AllFieldTypes;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that EntityTransaction.setTimeout keeps the transaction timeout in
 * seconds and does not change the query timeout of the entity manager.
 */
class TestEntityTransactionTimeout extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(AllFieldTypes.class, CLEAR_TABLES);
    }

    @Test
    void timeoutIsNullByDefault() {
        try (OpenJPAEntityManager em = emf.createEntityManager()) {
            assertNull(em.getTransaction().getTimeout());
        }
    }

    @Test
    void timeoutDoesNotChangeQueryTimeout() {
        try (OpenJPAEntityManager em = emf.createEntityManager()) {
            int queryTimeout = em.getFetchPlan().getQueryTimeout();
            EntityTransaction tx = em.getTransaction();

            tx.setTimeout(5);
            assertEquals(Integer.valueOf(5), tx.getTimeout());
            assertEquals(queryTimeout, em.getFetchPlan().getQueryTimeout());

            tx.begin();
            em.persist(new AllFieldTypes());
            em.createQuery("SELECT a FROM AllFieldTypes a").getResultList();
            tx.commit();
            assertEquals(Integer.valueOf(5), tx.getTimeout());
            assertEquals(queryTimeout, em.getFetchPlan().getQueryTimeout());
        }
    }

    @Test
    void nullClearsTimeout() {
        try (OpenJPAEntityManager em = emf.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.setTimeout(5);
            tx.setTimeout(null);
            assertNull(tx.getTimeout());
        }
    }

    @Test
    void queryTimeoutIsNotTransactionTimeout() {
        try (OpenJPAEntityManager em = emf.createEntityManager()) {
            em.getFetchPlan().setQueryTimeout(9000);
            assertNull(em.getTransaction().getTimeout());
        }
    }
}
