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
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * <code>ConvertBasicMapKeyAndValue=false</code> restores the handling of
 * {@code @Convert(attributeName = "key")} resp. {@code "value"} on a map
 * before 4.3.0 (OPENJPA-3154).
 */
class TestConvertedMapKeyCompat extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                MapConvertedEntity.class,
                MapConvertedChild.class,
                MapConvertedEmb.class,
                DROP_TABLES,
                "openjpa.Compatibility",
                "ConvertBasicMapKeyAndValue=false");
    }

    @Test
    void basicKeyAndValueAreNotConverted() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedEntity e = new MapConvertedEntity(1);
            e.getKeys().put("a", "v");
            e.getVals().put("b", "w");
            em.persist(e);
            em.getTransaction().commit();
        }
        assertEquals(List.of("a"), raw("SELECT MKEY FROM MCE_KEYS"));
        assertEquals(List.of("w"), raw("SELECT MVAL FROM MCE_VALS"));
        try (EntityManager em = emf.createEntityManager()) {
            MapConvertedEntity e = em.find(MapConvertedEntity.class, 1L);
            assertEquals(Map.of("a", "v"), e.getKeys());
            assertEquals(Map.of("b", "w"), e.getVals());
        }
    }

    @Test
    void keyConvertsTheAttributeOfTheEmbeddable() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedEntity e = new MapConvertedEntity(1);
            e.getEmbs().put("a", new MapConvertedEmb("k"));
            em.persist(e);
            em.getTransaction().commit();
        }
        assertEquals(List.of("a"), raw("SELECT MKEY FROM MCE_EMBS"));
        assertEquals(List.of("K:k"), raw("SELECT EKEY FROM MCE_EMBS"));
        try (EntityManager em = emf.createEntityManager()) {
            MapConvertedEntity e = em.find(MapConvertedEntity.class, 1L);
            assertEquals("k", e.getEmbs().get("a").getKey());
        }
    }

    private List<?> raw(String sql) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createNativeQuery(sql).getResultList();
        }
    }
}
