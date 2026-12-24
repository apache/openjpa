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
package org.apache.openjpa.persistence.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * With property access only the accessor methods are intercepted, so entity code that reads the
 * instance variable of a lazy property that is not loaded yet must not find it reset to null: the value
 * the constructor assigned stays until the property is loaded (OPENJPA-3176).
 */
class TestPropertyAccessUnloadedCollection extends SingleEMFTestCase {
    private static final List<String> PHONES = List.of("781-442-2010", "781-442-2011", "781-442-2012");

    @BeforeEach
    public void setUp() throws Exception {
        setUp(PropAccessLazyPhones.class, CLEAR_TABLES);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            PropAccessLazyPhones owner = new PropAccessLazyPhones();
            owner.setId("1");
            owner.setPhones(new ArrayList<>(PHONES));
            em.persist(owner);
            em.getTransaction().commit();
        }
    }

    @Test
    void instanceVariableOfUnloadedCollectionAfterFind() {
        try (EntityManager em = emf.createEntityManager()) {
            PropAccessLazyPhones found = em.find(PropAccessLazyPhones.class, "1");
            assertUnloadedThenLoaded(found);
        }
    }

    @Test
    void instanceVariableOfUnloadedCollectionAfterQuery() {
        try (EntityManager em = emf.createEntityManager()) {
            PropAccessLazyPhones found = em.createQuery(
                            "select o from PropAccessLazyPhones o where o.id = :id", PropAccessLazyPhones.class)
                    .setParameter("id", "1")
                    .getSingleResult();
            assertUnloadedThenLoaded(found);
        }
    }

    @Test
    void instanceVariableOfUnloadedCollectionAfterRefresh() {
        try (EntityManager em = emf.createEntityManager()) {
            PropAccessLazyPhones found = em.find(PropAccessLazyPhones.class, "1");
            em.refresh(found);
            assertUnloadedThenLoaded(found);

            // refresh again with the collection loaded: the fields are cleared and reloaded
            em.refresh(found);
            assertNotNull(found.phonesFromField(), "instance variable of the collection after a second refresh");
            assertEquals(PHONES.size(), found.getPhones().size());
        }
    }

    @Test
    void instanceVariableOfUnloadedCollectionAfterRefreshInTransaction() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            PropAccessLazyPhones found = em.find(PropAccessLazyPhones.class, "1");
            em.refresh(found);
            assertUnloadedThenLoaded(found);
            em.getTransaction().commit();
        }
    }

    /**
     * The instance variable of an unloaded property holds the constructor value, not the persistent
     * state: a change made through it before the property is loaded is not tracked.
     */
    @Test
    void changeThroughInstanceVariableOfUnloadedCollectionIsNotTracked() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            PropAccessLazyPhones found = em.find(PropAccessLazyPhones.class, "1");
            found.phonesFromField().add("781-442-2013");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            PropAccessLazyPhones found = em.find(PropAccessLazyPhones.class, "1");
            assertEquals(PHONES.size(), found.getPhones().size());
        }
    }

    private void assertUnloadedThenLoaded(PropAccessLazyPhones found) {
        PersistenceUnitUtil util = emf.getPersistenceUnitUtil();
        assertFalse(util.isLoaded(found, "phones"), "phones should be lazy");
        List<String> fromField = found.phonesFromField();
        assertNotNull(fromField, "instance variable of the unloaded collection");
        assertTrue(fromField.isEmpty(), "constructor-initialized value of the unloaded collection");

        assertEquals(PHONES.size(), found.getPhones().size());
        assertTrue(found.getPhones().containsAll(PHONES));
        assertTrue(util.isLoaded(found, "phones"));
        assertEquals(PHONES.size(), found.phonesFromField().size());
    }
}
