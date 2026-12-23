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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.RestoreStateType;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An attribute whose converter converts the same value differently on each
 * call is written only when it changed.
 */
class TestNonDeterministicConverter extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(SaltedConvertedEntity.class, InPlaceConvertedEntity.class, CLEAR_TABLES);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(create(1L));
            em.getTransaction().commit();
        }
        resetSQL();
    }

    private static SaltedConvertedEntity create(long id) {
        SaltedConvertedEntity e = new SaltedConvertedEntity();
        e.setId(id);
        e.setNote("note");
        e.getTags().add("a");
        e.getTags().add("b");
        return e;
    }

    private static SaltedConvertedEntity find(EntityManager em) {
        return em.find(SaltedConvertedEntity.class, 1L);
    }

    private void assertStored(String note, List<String> tags) {
        try (EntityManager em = emf.createEntityManager()) {
            SaltedConvertedEntity e = find(em);
            assertEquals(note, e.getNote());
            assertEquals(tags, e.getTags());
        }
    }

    @Test
    void unchangedNewInstanceIsNotUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(create(2L));
            em.flush();
            resetSQL();
            em.flush();
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void unchangedFoundInstanceIsNotUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(List.of("a", "b"), find(em).getTags());
            em.flush();
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void unchangedQueriedInstanceIsNotUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            SaltedConvertedEntity e = em.createQuery(
                            "SELECT e FROM SaltedConvertedEntity e", SaltedConvertedEntity.class)
                    .getSingleResult();
            assertEquals(List.of("a", "b"), e.getTags());
            em.createQuery("SELECT COUNT(e) FROM SaltedConvertedEntity e").getSingleResult();
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void unchangedInstanceIsNotUpdatedInLaterTransactions() {
        try (EntityManager em = emf.createEntityManager()) {
            SaltedConvertedEntity e = find(em);
            assertEquals("note", e.getNote());
            for (int i = 0; i < 2; i++) {
                em.getTransaction().begin();
                em.flush();
                em.getTransaction().commit();
            }
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void unchangedInstanceAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals("note", find(em).getNote());
            assertEquals(
                    1,
                    em.createQuery("DELETE FROM SaltedConvertedEntity e WHERE e.id = 1")
                            .executeUpdate());
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
        try (EntityManager em = emf.createEntityManager()) {
            assertNull(find(em));
        }
    }

    @Test
    void unchangedInstanceAfterNativeDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals("note", find(em).getNote());
            assertEquals(
                    1,
                    em.createNativeQuery("DELETE FROM SaltedConvertedEntity WHERE id = 1")
                            .executeUpdate());
            em.flush();
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void unchangedDetachedInstanceIsMergedWithoutUpdate() {
        SaltedConvertedEntity d;
        try (EntityManager em = emf.createEntityManager()) {
            d = find(em);
            assertEquals(List.of("a", "b"), d.getTags());
        }
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.merge(d);
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }

    @Test
    void newValuesAreWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            SaltedConvertedEntity e = find(em);
            e.setNote("note2");
            e.setTags(new ArrayList<>(List.of("c")));
            em.getTransaction().commit();
        }
        assertStored("note2", List.of("c"));
    }

    @Test
    void valuesChangedInPlaceAreWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            SaltedConvertedEntity e = find(em);
            e.getTags().set(0, "x");
            em.getTransaction().commit();
        }
        assertStored("note", List.of("x", "b"));
    }

    @Test
    void valuesChangedBackAfterFlushAreWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            SaltedConvertedEntity e = find(em);
            e.setNote("other");
            e.getTags().set(0, "x");
            em.flush();
            e.setNote("note");
            e.getTags().set(0, "a");
            em.getTransaction().commit();
        }
        assertStored("note", List.of("a", "b"));
    }

    @Test
    void valueChangedInPlaceOnDetachedInstanceIsMerged() {
        SaltedConvertedEntity d;
        try (EntityManager em = emf.createEntityManager()) {
            d = find(em);
            assertEquals(List.of("a", "b"), d.getTags());
        }
        d.getTags().set(0, "x");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.merge(d);
            em.getTransaction().commit();
        }
        assertStored("note", List.of("x", "b"));
    }

    @Test
    void valueChangedInPlaceIsRestoredOnRollback() {
        try (EntityManager em = emf.createEntityManager()) {
            OpenJPAEntityManager oem = OpenJPAPersistence.cast(em);
            oem.setRestoreState(RestoreStateType.ALL);
            SaltedConvertedEntity e = find(oem);
            oem.getTransaction().begin();
            e.getTags().set(0, "x");
            oem.flush();
            oem.getTransaction().rollback();
            assertEquals(List.of("a", "b"), e.getTags());
        }
        assertStored("note", List.of("a", "b"));
    }

    /**
     * A deterministic converter of a mutable value is not written either.
     */
    @Test
    void unchangedDeterministicInstanceAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            InPlaceConvertedEntity e = new InPlaceConvertedEntity();
            e.setId(2L);
            e.getItems().add(new Item("one"));
            e.setItem(new Item("single"));
            em.persist(e);
            em.getTransaction().commit();
        }
        resetSQL();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(
                    "single",
                    em.find(InPlaceConvertedEntity.class, 2L).getItem().getName());
            assertEquals(
                    1,
                    em.createQuery("DELETE FROM InPlaceConvertedEntity e WHERE e.id = 2")
                            .executeUpdate());
            em.getTransaction().commit();
        }
        assertNotSQL("UPDATE .*");
    }
}
