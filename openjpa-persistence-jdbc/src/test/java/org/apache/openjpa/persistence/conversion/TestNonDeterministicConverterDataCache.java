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

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An unchanged attribute whose converter converts the same value differently
 * on each call is cached when it is loaded.
 */
class TestNonDeterministicConverterDataCache extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                SaltedConvertedEntity.class,
                CLEAR_TABLES,
                "openjpa.DataCache",
                "true",
                "openjpa.RemoteCommitProvider",
                "sjvm");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            SaltedConvertedEntity e = new SaltedConvertedEntity();
            e.setId(1L);
            e.getTags().add("a");
            em.persist(e);
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();
    }

    @Test
    void unchangedValuesAreCachedWhenLoaded() {
        try (EntityManager em = emf.createEntityManager()) {
            SaltedConvertedEntity e = em.find(SaltedConvertedEntity.class, 1L);
            assertEquals(List.of("a"), e.getTags());
        }
        resetSQL();
        try (EntityManager em = emf.createEntityManager()) {
            SaltedConvertedEntity e = em.find(SaltedConvertedEntity.class, 1L);
            assertEquals(List.of("a"), e.getTags());
        }
        assertNotSQL("SELECT .*");
    }
}
