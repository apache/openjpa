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

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Without <code>CompareConvertedValuesByEquals</code>, a value whose converter
 * converts it differently on each call is written at every flush, so that a
 * change made in place to state its equals does not cover is written.
 */
class TestNonDeterministicObjectConverter extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(SaltedObjectEntity.class, CLEAR_TABLES,
            "openjpa.Compatibility", "CompareConvertedValuesByEquals=false");
        persist(this);
    }

    static void persist(SQLListenerTestCase test) {
        try (EntityManager em = test.getEmf().createEntityManager()) {
            em.getTransaction().begin();
            SaltedObjectEntity e = new SaltedObjectEntity();
            e.setId(1L);
            e.setSecret(new Secret("secret"));
            e.setDoc(new KeyedDoc("k", "body"));
            e.setDocs(new ArrayList<>(List.of(new KeyedDoc("k1", "b1"), new KeyedDoc("k2", "b2"))));
            em.persist(e);
            em.getTransaction().commit();
        }
        test.resetSQL();
    }

    static SaltedObjectEntity find(EntityManager em) {
        return em.find(SaltedObjectEntity.class, 1L);
    }

    static void assertStored(SQLListenerTestCase test, String secret, String body, String body1) {
        try (EntityManager em = test.getEmf().createEntityManager()) {
            SaltedObjectEntity e = find(em);
            assertEquals(secret, e.getSecret().getValue());
            assertEquals(body, e.getDoc().getBody());
            assertEquals(body1, e.getDocs().get(0).getBody());
        }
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
    void stateOutsideEqualsChangedInPlaceIsWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            find(em).getDoc().setBody("changed");
            em.getTransaction().commit();
        }
        assertStored(this, "secret", "changed", "b1");
    }

    @Test
    void elementStateOutsideEqualsChangedInPlaceIsWritten() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            find(em).getDocs().get(0).setBody("changed");
            em.getTransaction().commit();
        }
        assertStored(this, "secret", "body", "changed");
    }
}
