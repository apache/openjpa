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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.event.AbstractTransactionListener;
import org.apache.openjpa.event.TransactionEvent;
import org.apache.openjpa.persistence.JPAFacadeHelper;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A flush after a bulk delete must not update an unchanged instance whose row
 * the bulk delete removed, whether its type is enhanced or left to runtime
 * enhancement, while changes are still written (OPENJPA-3104).
 */
class TestBulkDeleteOfUnenhancedType extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        assertFalse(PersistenceCapable.class.isAssignableFrom(UnenhancedBulkDeleteFieldPerson.class));
        assertFalse(PersistenceCapable.class.isAssignableFrom(UnenhancedBulkDeletePropertyPerson.class));
        assertFalse(PersistenceCapable.class.isAssignableFrom(UnenhancedBulkDeleteStamped.class));
        assertFalse(PersistenceCapable.class.isAssignableFrom(UnenhancedBulkDeleteDocument.class));
        assertTrue(PersistenceCapable.class.isAssignableFrom(BulkDeletePerson.class));
        setUp(
                CLEAR_TABLES,
                UnenhancedBulkDeleteFieldPerson.class,
                UnenhancedBulkDeletePropertyPerson.class,
                UnenhancedBulkDeleteStamped.class,
                BulkDeletePerson.class,
                BulkDeleteCallbackItem.class,
                UnenhancedBulkDeleteDocument.class,
                UnenhancedBulkDeleteAddress.class,
                "openjpa.RuntimeUnenhancedClasses",
                "supported",
                "openjpa.DynamicEnhancementAgent",
                "false");
    }

    @AfterEach
    public void resetCallbacks() {
        BulkDeleteCallbackItem.preUpdate = null;
        BulkDeleteCallbackItem.postUpdate = null;
        UnenhancedBulkDeleteDocument.preUpdate = null;
    }

    @Test
    void unchangedFieldAccessInstanceIsNotUpdatedAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new UnenhancedBulkDeleteFieldPerson("a", 1));
            em.flush();
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteFieldPerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteFieldPerson.class));
    }

    @Test
    void unchangedFieldAccessInstanceIsNotUpdatedAfterNativeDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new UnenhancedBulkDeleteFieldPerson("a", 1));
            em.flush();
            assertEquals(1, em.createNativeQuery("DELETE FROM UBD_FIELD_PERSON").executeUpdate());
            resetSQL();
            em.getTransaction().commit();
            assertNoUpdate();
        }
        assertEquals(0, count(UnenhancedBulkDeleteFieldPerson.class));
    }

    @Test
    void unchangedPropertyAccessInstanceIsNotUpdatedAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new UnenhancedBulkDeletePropertyPerson(1, "a", 1));
            em.flush();
            bulkDeleteThenFlush(em, "UnenhancedBulkDeletePropertyPerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeletePropertyPerson.class));
    }

    @Test
    void unchangedEnhancedInstanceIsNotUpdatedAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new BulkDeletePerson("a", 1));
            em.flush();
            bulkDeleteThenFlush(em, "BulkDeletePerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(BulkDeletePerson.class));
    }

    @Test
    void unchangedFieldAccessInstanceIsNotUpdatedAfterBulkDeleteAtCommit() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new UnenhancedBulkDeleteFieldPerson("a", 1));
            em.flush();
            em.createQuery("DELETE FROM UnenhancedBulkDeleteFieldPerson p").executeUpdate();
            resetSQL();
            em.getTransaction().commit();
            assertNoUpdate();
        }
        assertEquals(0, count(UnenhancedBulkDeleteFieldPerson.class));
    }

    @Test
    void unchangedFieldAccessInstanceIsNotUpdatedAfterBulkDeleteInLaterTransaction() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setAge(2);
            em.getTransaction().commit();
            em.getTransaction().begin();
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteFieldPerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteFieldPerson.class));
    }

    @Test
    void foundFieldAccessInstanceIsNotUpdatedAfterBulkDelete() {
        long id = persistFieldPerson();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteFieldPerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteFieldPerson.class));
    }

    @Test
    void queriedFieldAccessInstanceIsNotUpdatedAfterBulkDelete() {
        persistFieldPerson();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(
                    1,
                    em.createQuery(
                                    "SELECT p FROM UnenhancedBulkDeleteFieldPerson p",
                                    UnenhancedBulkDeleteFieldPerson.class)
                            .getSingleResult()
                            .getAge());
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteFieldPerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteFieldPerson.class));
    }

    @Test
    void foundPropertyAccessInstanceIsNotUpdatedAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new UnenhancedBulkDeletePropertyPerson(1, "a", 1));
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(
                    1, em.find(UnenhancedBulkDeletePropertyPerson.class, 1L).getAge());
            bulkDeleteThenFlush(em, "UnenhancedBulkDeletePropertyPerson");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeletePropertyPerson.class));
    }

    @Test
    void changedFieldAccessInstanceIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.flush();
            id = p.getId();
            p.setAge(2);
            p.setScore(2.5);
            p.setName("b");
            p.setCreated(new Date(1000L));
            resetSQL();
            em.flush();
            assertContainsSQL("UPDATE ");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            UnenhancedBulkDeleteFieldPerson p = em.find(UnenhancedBulkDeleteFieldPerson.class, id);
            assertEquals(2, p.getAge());
            assertEquals(2.5, p.getScore());
            assertEquals("b", p.getName());
            assertEquals(1000L, p.getCreated().getTime());
        }
    }

    @Test
    void changedFoundFieldAccessInstanceIsUpdated() {
        long id = persistFieldPerson();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.find(UnenhancedBulkDeleteFieldPerson.class, id).setAge(2);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(2, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void changedPropertyAccessInstanceIsUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeletePropertyPerson p = new UnenhancedBulkDeletePropertyPerson(1, "a", 1);
            em.persist(p);
            em.flush();
            p.setAge(2);
            resetSQL();
            em.flush();
            assertContainsSQL("UPDATE ");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    2, em.find(UnenhancedBulkDeletePropertyPerson.class, 1L).getAge());
        }
    }

    @Test
    void fieldAccessInstanceChangedBackAcrossFlushesIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.flush();
            id = p.getId();
            p.setAge(2);
            em.flush();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void newFieldAccessInstanceChangedBackAfterInsertIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            p.setAge(2);
            em.flush();
            id = p.getId();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void propertyAccessInstanceChangedBackAcrossFlushesIsUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeletePropertyPerson p = new UnenhancedBulkDeletePropertyPerson(1, "a", 1);
            em.persist(p);
            em.flush();
            p.setAge(2);
            em.flush();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    1, em.find(UnenhancedBulkDeletePropertyPerson.class, 1L).getAge());
        }
    }

    @Test
    void fieldAccessInstanceChangedBackInLaterTransactionIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.getTransaction().commit();
            id = p.getId();
            em.getTransaction().begin();
            p.setAge(2);
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void foundFieldAccessInstanceChangedBackInLaterTransactionIsUpdated() {
        long id = persistFieldPerson();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = em.find(UnenhancedBulkDeleteFieldPerson.class, id);
            p.setAge(2);
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void propertyAccessInstanceChangedBackInLaterTransactionIsUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeletePropertyPerson p = new UnenhancedBulkDeletePropertyPerson(1, "a", 1);
            em.persist(p);
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setAge(2);
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    1, em.find(UnenhancedBulkDeletePropertyPerson.class, 1L).getAge());
        }
    }

    @Test
    void changesOfOwnPreUpdateAreWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteStamped s = new UnenhancedBulkDeleteStamped(1, "a");
            em.persist(s);
            em.flush();
            s.setName("b");
            em.getTransaction().commit();
            assertEquals(1, s.getEdits());
            em.getTransaction().begin();
            s.setName("c");
            em.flush();
            s.setName("d");
            em.getTransaction().commit();
            assertEquals(3, s.getEdits());
        }
        try (EntityManager em = emf.createEntityManager()) {
            UnenhancedBulkDeleteStamped s = em.find(UnenhancedBulkDeleteStamped.class, 1L);
            assertEquals(3, s.getEdits());
            assertEquals("s3", s.getStamp());
        }
    }

    @Test
    void changesOfOtherPreUpdateAreWritten() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            BulkDeleteCallbackItem item = new BulkDeleteCallbackItem(1);
            em.persist(item);
            em.flush();
            id = p.getId();
            BulkDeleteCallbackItem.preUpdate = () -> p.setAge(7);
            item.setName("d");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(7, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void changeOfOtherPreUpdateToEarlierValueIsWritten() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            BulkDeleteCallbackItem item = new BulkDeleteCallbackItem(1);
            em.persist(item);
            em.flush();
            id = p.getId();
            p.setAge(2);
            em.flush();
            BulkDeleteCallbackItem.preUpdate = () -> p.setAge(1);
            item.setName("d");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void changesOfOtherPostUpdateAreWrittenByNextFlush() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            BulkDeleteCallbackItem item = new BulkDeleteCallbackItem(1);
            em.persist(item);
            em.flush();
            id = p.getId();
            p.setAge(2);
            BulkDeleteCallbackItem.postUpdate = () -> p.setAge(1);
            item.setName("d");
            em.flush();
            BulkDeleteCallbackItem.postUpdate = null;
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void changesOfFlushListenerAreWritten() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            BulkDeleteCallbackItem item = new BulkDeleteCallbackItem(1);
            em.persist(item);
            em.flush();
            id = p.getId();
            JPAFacadeHelper.toBroker(em).addTransactionListener(new AbstractTransactionListener() {
                @Override
                public void beforeFlush(TransactionEvent event) {
                    p.setAge(5);
                }
            });
            item.setName("d");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(5, em.find(UnenhancedBulkDeleteFieldPerson.class, id).getAge());
        }
    }

    @Test
    void fieldAccessObjectsChangedBackAcrossFlushesAreUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.flush();
            id = p.getId();
            p.setName("b");
            p.setCreated(new Date(1000L));
            em.flush();
            p.setName("a");
            p.setCreated(new Date(0L));
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            UnenhancedBulkDeleteFieldPerson p = em.find(UnenhancedBulkDeleteFieldPerson.class, id);
            assertEquals("a", p.getName());
            assertEquals(0L, p.getCreated().getTime());
        }
    }

    @Test
    void newFieldAccessObjectChangedBackAfterInsertIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            p.setName("b");
            em.flush();
            id = p.getId();
            p.setName("a");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals("a", em.find(UnenhancedBulkDeleteFieldPerson.class, id).getName());
        }
    }

    @Test
    void propertyAccessObjectChangedBackAcrossFlushesIsUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeletePropertyPerson p = new UnenhancedBulkDeletePropertyPerson(1, "a", 1);
            em.persist(p);
            em.flush();
            p.setName("b");
            em.flush();
            p.setName("a");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    "a", em.find(UnenhancedBulkDeletePropertyPerson.class, 1L).getName());
        }
    }

    @Test
    void fieldAccessObjectChangedBackInLaterTransactionIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.getTransaction().commit();
            id = p.getId();
            em.getTransaction().begin();
            p.setName("b");
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setName("a");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals("a", em.find(UnenhancedBulkDeleteFieldPerson.class, id).getName());
        }
    }

    @Test
    void propertyAccessObjectChangedBackInLaterTransactionIsUpdated() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeletePropertyPerson p = new UnenhancedBulkDeletePropertyPerson(1, "a", 1);
            em.persist(p);
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setName("b");
            em.getTransaction().commit();
            em.getTransaction().begin();
            p.setName("a");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    "a", em.find(UnenhancedBulkDeletePropertyPerson.class, 1L).getName());
        }
    }

    @Test
    void objectChangesOfOtherPreUpdateAndFlushListenerAreWritten() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            BulkDeleteCallbackItem item = new BulkDeleteCallbackItem(1);
            em.persist(item);
            em.flush();
            id = p.getId();
            BulkDeleteCallbackItem.preUpdate = () -> p.setName("x");
            JPAFacadeHelper.toBroker(em).addTransactionListener(new AbstractTransactionListener() {
                @Override
                public void beforeFlush(TransactionEvent event) {
                    p.setCreated(new Date(2000L));
                }
            });
            item.setName("d");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            UnenhancedBulkDeleteFieldPerson p = em.find(UnenhancedBulkDeleteFieldPerson.class, id);
            assertEquals("x", p.getName());
            assertEquals(2000L, p.getCreated().getTime());
        }
    }

    @Test
    void enhancedInstanceChangedBackAcrossFlushesIsUpdated() {
        long id;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            BulkDeletePerson p = new BulkDeletePerson("a", 1);
            em.persist(p);
            em.flush();
            id = p.getId();
            p.setAge(2);
            em.flush();
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(1, em.find(BulkDeletePerson.class, id).getAge());
        }
    }

    @Test
    void unchangedInstanceWithArrayIsNotUpdatedAfterBulkDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(newDocument());
            em.flush();
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteDocument");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteDocument.class));
    }

    @Test
    void foundInstanceWithArrayIsNotUpdatedAfterBulkDelete() {
        persist(newDocument());
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.find(UnenhancedBulkDeleteDocument.class, 1L);
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteDocument");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteDocument.class));
    }

    @Test
    void foundInstanceWithSerializableValueIsNotUpdatedAfterBulkDelete() {
        UnenhancedBulkDeleteDocument d = newDocument();
        d.setNote(new UnenhancedBulkDeleteNote("a"));
        persist(d);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.find(UnenhancedBulkDeleteDocument.class, 1L);
            bulkDeleteThenFlush(em, "UnenhancedBulkDeleteDocument");
            em.getTransaction().commit();
        }
        assertEquals(0, count(UnenhancedBulkDeleteDocument.class));
    }

    @Test
    void inPlaceChangeOfFoundSerializableValueIsWritten() {
        UnenhancedBulkDeleteDocument d = newDocument();
        d.setNote(new UnenhancedBulkDeleteNote("a"));
        persist(d);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.find(UnenhancedBulkDeleteDocument.class, 1L).getNote().text = "b";
            em.getTransaction().commit();
        }
        assertEquals("b", findDocument().getNote().text);
    }

    @Test
    void inPlaceChangeOfSerializableValueInLaterTransactionIsWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteDocument d = newDocument();
            d.setNote(new UnenhancedBulkDeleteNote("a"));
            em.persist(d);
            em.getTransaction().commit();
            em.getTransaction().begin();
            d.getNote().text = "b";
            em.getTransaction().commit();
        }
        assertEquals("b", findDocument().getNote().text);
    }

    @Test
    void serializableValueHoldingListIsWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteDocument d = newDocument();
            em.persist(d);
            em.getTransaction().commit();
            em.getTransaction().begin();
            d.setPayload(new ArrayList<>(List.of("x")));
            em.getTransaction().commit();
        }
        assertEquals(List.of("x"), findDocument().getPayload());
    }

    @Test
    void inPlaceChangeOfEmbeddedWithoutRetainStateIsWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            OpenJPAPersistence.cast(em).setRetainState(false);
            em.getTransaction().begin();
            UnenhancedBulkDeleteDocument d = newDocument();
            em.persist(d);
            em.getTransaction().commit();
            em.getTransaction().begin();
            d.getAddress().setZip(2);
            em.getTransaction().commit();
            em.getTransaction().begin();
            d.getAddress().setCity("b");
            em.getTransaction().commit();
        }
        UnenhancedBulkDeleteAddress address = findDocument().getAddress();
        assertEquals("b", address.getCity());
        assertEquals(2, address.getZip());
    }

    @Test
    void relationSetByOwnPreUpdateIsPersisted() {
        persist(newDocument());
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteDocument d = em.find(UnenhancedBulkDeleteDocument.class, 1L);
            UnenhancedBulkDeleteDocument.preUpdate = () -> d.setNext(new UnenhancedBulkDeleteDocument(2, "n"));
            d.setName("b");
            em.getTransaction().commit();
        }
        assertRelationPersisted();
    }

    @Test
    void relationSetByFlushListenerOnChangedInstanceIsPersisted() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteDocument d = newDocument();
            em.persist(d);
            em.getTransaction().commit();
            JPAFacadeHelper.toBroker(em).addTransactionListener(new AbstractTransactionListener() {
                @Override
                public void beforeFlush(TransactionEvent event) {
                    if (d.getNext() == null) {
                        d.setNext(new UnenhancedBulkDeleteDocument(2, "n"));
                    }
                }
            });
            em.getTransaction().begin();
            d.setName("b");
            em.getTransaction().commit();
            em.getTransaction().begin();
            em.getTransaction().commit();
        }
        assertRelationPersisted();
    }

    @Test
    void valueSetAfterRefreshIsWritten() {
        long id = persistFieldPerson();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = em.find(UnenhancedBulkDeleteFieldPerson.class, id);
            try (EntityManager other = emf.createEntityManager()) {
                other.getTransaction().begin();
                other.createQuery("UPDATE UnenhancedBulkDeleteFieldPerson p SET p.name = 'z', p.age = 5")
                        .executeUpdate();
                other.getTransaction().commit();
            }
            em.refresh(p);
            p.setName("a");
            p.setAge(1);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            UnenhancedBulkDeleteFieldPerson p = em.find(UnenhancedBulkDeleteFieldPerson.class, id);
            assertEquals("a", p.getName());
            assertEquals(1, p.getAge());
        }
    }

    private long persistFieldPerson() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UnenhancedBulkDeleteFieldPerson p = new UnenhancedBulkDeleteFieldPerson("a", 1);
            em.persist(p);
            em.getTransaction().commit();
            return p.getId();
        }
    }

    private static UnenhancedBulkDeleteDocument newDocument() {
        UnenhancedBulkDeleteDocument d = new UnenhancedBulkDeleteDocument(1, "a");
        d.setData(new byte[] {1, 2});
        d.setAddress(new UnenhancedBulkDeleteAddress("a", 1));
        return d;
    }

    private void persist(Object o) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(o);
            em.getTransaction().commit();
        }
    }

    private UnenhancedBulkDeleteDocument findDocument() {
        try (EntityManager em = emf.createEntityManager()) {
            return em.find(UnenhancedBulkDeleteDocument.class, 1L);
        }
    }

    private void assertRelationPersisted() {
        try (EntityManager em = emf.createEntityManager()) {
            assertNotNull(em.find(UnenhancedBulkDeleteDocument.class, 2L));
            UnenhancedBulkDeleteDocument d = em.find(UnenhancedBulkDeleteDocument.class, 1L);
            assertEquals("b", d.getName());
            assertNotNull(d.getNext());
            assertEquals("n", d.getNext().getName());
        }
    }

    private void bulkDeleteThenFlush(EntityManager em, String entity) {
        assertEquals(
                1,
                em.createQuery("DELETE FROM " + entity + " p WHERE p.name = :n")
                        .setParameter("n", "a")
                        .executeUpdate());
        resetSQL();
        em.flush();
        assertNoUpdate();
    }

    private void assertNoUpdate() {
        List<String> updates = sql.stream().filter(s -> s.startsWith("UPDATE ")).toList();
        assertTrue(updates.isEmpty(), "Unexpected SQL " + updates);
    }
}
