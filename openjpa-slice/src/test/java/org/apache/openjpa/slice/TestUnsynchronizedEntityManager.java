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
package org.apache.openjpa.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import jakarta.persistence.SynchronizationType;
import jakarta.persistence.TransactionRequiredException;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionManager;

import org.apache.openjpa.jta.StandaloneManagedRuntime;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that a distributed entity manager of the type
 * {@link SynchronizationType#UNSYNCHRONIZED} takes part in a JTA transaction
 * only after it joined (OPENJPA-2670).
 */
class TestUnsynchronizedEntityManager extends SliceTestCase {

    @Override
    protected String getPersistenceUnitName() {
        return "slice";
    }

    @BeforeEach
    public void setUp() throws Exception {
        super.setUp(PObject.class, CLEAR_TABLES);
    }

    @Test
    void writesOnlyAfterJoin() throws Exception {
        assertEquals(0, count(PObject.class));
        OpenJPAEntityManagerFactorySPI jta = createEMF(
                PObject.class,
                "openjpa.TransactionMode",
                "managed",
                "openjpa.ManagedRuntime",
                StandaloneManagedRuntime.class.getName());
        TransactionManager tm =
                jta.getConfiguration().getManagedRuntimeInstance().getTransactionManager();
        try {
            tm.begin();
            EntityManager em = jta.createEntityManager(SynchronizationType.UNSYNCHRONIZED);
            PObject[] objects = new PObject[4];
            for (int i = 0; i < objects.length; i++) {
                objects[i] = new PObject();
                objects[i].setValue(i);
                em.persist(objects[i]);
            }
            assertFalse(em.isJoinedToTransaction());
            assertThrows(TransactionRequiredException.class, em::flush);
            tm.commit();
            assertEquals(0, count(PObject.class));

            tm.begin();
            em.joinTransaction();
            assertTrue(em.isJoinedToTransaction());
            tm.commit();
            assertEquals(objects.length, count(PObject.class));

            tm.begin();
            em.remove(objects[0]);
            tm.commit();
            assertEquals(objects.length, count(PObject.class));
            em.close();
        } finally {
            if (tm.getStatus() != Status.STATUS_NO_TRANSACTION) {
                tm.rollback();
            }
            jta.close();
        }
    }
}
