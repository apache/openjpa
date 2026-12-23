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
package org.apache.openjpa.persistence.conversion;

import static org.apache.openjpa.persistence.conversion.TestNonDeterministicObjectConverter.assertStored;
import static org.apache.openjpa.persistence.conversion.TestNonDeterministicObjectConverter.find;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.RestoreStateType;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * By default, a value whose converter
 * converts it differently on each call is written only when it is not equal
 * to the value converted back from its saved column value.
 */
class TestNonDeterministicObjectConverterEquals extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(SaltedObjectEntity.class, CLEAR_TABLES);
        TestNonDeterministicObjectConverter.persist(this);
    }

    @Test
    void unchangedInstanceIsNotUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals("secret", find(em).getSecret().getValue());
            em.flush();
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void unchangedInstanceAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals("secret", find(em).getSecret().getValue());
            assertEquals(
                    1,
                    em.createQuery("DELETE FROM SaltedObjectEntity e WHERE e.id = 1")
                            .executeUpdate());
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
        try (EntityManager em = emf.createEntityManager()) {
            assertNull(find(em));
        }
    }

    @Test
    void unchangedDetachedInstanceIsMergedWithoutUpdate() {
        SaltedObjectEntity d;
        try (EntityManager em = emf.createEntityManager()) {
            d = find(em);
            assertEquals("secret", d.getSecret().getValue());
        }
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.merge(d);
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void valueChangedInPlaceIsWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            find(em).getSecret().setValue("changed");
            em.getTransaction().commit();
        }
        assertStored(this, "changed", "body", "b1");
    }

    @Test
    void valueChangedInPlaceIsRestoredOnRollback() {
        try (EntityManager em = emf.createEntityManager()) {
            OpenJPAEntityManager oem = OpenJPAPersistence.cast(em);
            oem.setRestoreState(RestoreStateType.ALL);
            SaltedObjectEntity e = find(oem);
            oem.getTransaction().begin();
            e.getSecret().setValue("changed");
            oem.flush();
            oem.getTransaction().rollback();
            assertEquals("secret", e.getSecret().getValue());
        }
        assertStored(this, "secret", "body", "b1");
    }

    /**
     * A change in place to state that equals does not cover is not found.
     */
    @Test
    void stateOutsideEqualsChangedInPlaceIsNotWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            find(em).getDoc().setBody("changed");
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
        assertStored(this, "secret", "body", "b1");
    }
}
