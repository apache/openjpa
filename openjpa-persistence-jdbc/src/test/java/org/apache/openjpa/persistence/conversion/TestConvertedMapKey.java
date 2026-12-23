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
import java.util.function.Consumer;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * {@code @Convert(attributeName = "key")} resp. {@code "value"} converts the
 * basic key resp. value of a map (OPENJPA-3154).
 */
class TestConvertedMapKey extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                MapConvertedEntity.class,
                MapConvertedChild.class,
                MapConvertedEmb.class,
                MapConvertedCodeEntity.class,
                CLEAR_TABLES);
    }

    @Test
    void elementCollectionKeyIsConverted() {
        persist(e -> e.getKeys().put("a", "v"));
        assertEquals("K:a", rawString("MCE_KEYS", "MKEY"));
        assertEquals("v", rawString("MCE_KEYS", "MVAL"));
        assertEquals(Map.of("a", "v"), load().getKeys());
    }

    @Test
    void elementCollectionValueIsConverted() {
        persist(e -> e.getVals().put("a", "v"));
        assertEquals("a", rawString("MCE_VALS", "MKEY"));
        assertEquals("K:v", rawString("MCE_VALS", "MVAL"));
        assertEquals(Map.of("a", "v"), load().getVals());
    }

    @Test
    void keyOfOtherTypeIsConverted() {
        persistCode();
        try (EntityManager em = emf.createEntityManager()) {
            List<?> raw = em.createNativeQuery("SELECT MKEY FROM MCE_CODES").getResultList();
            assertEquals(7L, ((Number) raw.get(0)).longValue());
        }
        Map<Code, String> codes;
        try (EntityManager em = emf.createEntityManager()) {
            codes = em.find(MapConvertedCodeEntity.class, 1L).getCodes();
            codes.size();
        }
        assertEquals(1, codes.size());
        Map.Entry<Code, String> entry = codes.entrySet().iterator().next();
        assertEquals(7L, entry.getKey().getValue());
        assertEquals("v", entry.getValue());
    }

    @Test
    void keyOfEmbeddableValueMapIsConverted() {
        persist(e -> e.getEmbs().put("a", new MapConvertedEmb("k")));
        assertEquals("K:a", rawString("MCE_EMBS", "MKEY"));
        assertEquals("k", rawString("MCE_EMBS", "EKEY"));
        assertEquals("k", load().getEmbs().get("a").getKey());
    }

    @Test
    void valuePrefixConvertsTheAttributeOfTheEmbeddable() {
        persist(e -> e.getEmbAttrs().put("a", new MapConvertedEmb("k")));
        assertEquals("a", rawString("MCE_EMBATTRS", "MKEY"));
        assertEquals("K:k", rawString("MCE_EMBATTRS", "EKEY"));
        assertEquals("k", load().getEmbAttrs().get("a").getKey());
    }

    @Test
    void mapKeyAttributeIsNotConverted() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedChild child = new MapConvertedChild(2, "child");
            em.persist(child);
            MapConvertedEntity e = new MapConvertedEntity(1);
            e.getByName().put("child", child);
            em.persist(e);
            em.getTransaction().commit();
        }
        assertEquals("child", load().getByName().get("child").getName());
        try (EntityManager em = emf.createEntityManager()) {
            List<String> keys = em.createQuery("SELECT KEY(c) FROM MapConvertedEntity e JOIN e.byName c", String.class)
                    .getResultList();
            assertEquals(List.of("child"), keys);
        }
    }

    @Test
    void oneToManyKeyIsConverted() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedChild child = new MapConvertedChild(2, "child");
            em.persist(child);
            MapConvertedEntity e = new MapConvertedEntity(1);
            e.getChildren().put("a", child);
            em.persist(e);
            em.getTransaction().commit();
        }
        assertEquals("K:a", rawString("MCE_CHILDREN", "MKEY"));
        Map<String, MapConvertedChild> children = load().getChildren();
        assertEquals(1, children.size());
        assertEquals("child", children.get("a").getName());
    }

    @Test
    void queryOnConvertedRelationKey() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedChild child = new MapConvertedChild(2, "child");
            em.persist(child);
            MapConvertedEntity e = new MapConvertedEntity(1);
            e.getChildren().put("a", child);
            em.persist(e);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            List<String> names = em.createQuery(
                            "SELECT c.name FROM MapConvertedEntity e JOIN e.children c" + " WHERE KEY(c) = :key",
                            String.class)
                    .setParameter("key", "a")
                    .getResultList();
            assertEquals(List.of("child"), names);
            List<String> keys = em.createQuery(
                            "SELECT KEY(c) FROM MapConvertedEntity e JOIN e.children c", String.class)
                    .getResultList();
            assertEquals(List.of("a"), keys);
        }
    }

    @Test
    void queryOnConvertedKey() {
        persist(e -> e.getKeys().put("a", "v"));
        try (EntityManager em = emf.createEntityManager()) {
            List<String> found = em.createQuery(
                            "SELECT VALUE(k) FROM MapConvertedEntity e JOIN e.keys k" + " WHERE KEY(k) = :key",
                            String.class)
                    .setParameter("key", "a")
                    .getResultList();
            assertEquals(List.of("v"), found);
            List<String> keys = em.createQuery("SELECT KEY(k) FROM MapConvertedEntity e JOIN e.keys k", String.class)
                    .getResultList();
            assertEquals(List.of("a"), keys);
        }
    }

    @Test
    void queryOnConvertedValue() {
        persist(e -> e.getVals().put("a", "v"));
        try (EntityManager em = emf.createEntityManager()) {
            List<String> found = em.createQuery(
                            "SELECT KEY(v) FROM MapConvertedEntity e JOIN e.vals v" + " WHERE VALUE(v) = :val",
                            String.class)
                    .setParameter("val", "v")
                    .getResultList();
            assertEquals(List.of("a"), found);
            List<String> vals = em.createQuery("SELECT VALUE(v) FROM MapConvertedEntity e JOIN e.vals v", String.class)
                    .getResultList();
            assertEquals(List.of("v"), vals);
        }
    }

    @Test
    void queryOnKeyOfOtherType() {
        persistCode();
        try (EntityManager em = emf.createEntityManager()) {
            List<Code> keys = em.createQuery("SELECT KEY(c) FROM MapConvertedCodeEntity e JOIN e.codes c", Code.class)
                    .getResultList();
            assertEquals(1, keys.size());
            assertEquals(7L, keys.get(0).getValue());
        }
    }

    private void persist(Consumer<MapConvertedEntity> init) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedEntity e = new MapConvertedEntity(1);
            init.accept(e);
            em.persist(e);
            em.getTransaction().commit();
        }
    }

    private void persistCode() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapConvertedCodeEntity e = new MapConvertedCodeEntity(1);
            e.getCodes().put(new Code(7), "v");
            em.persist(e);
            em.getTransaction().commit();
        }
    }

    private MapConvertedEntity load() {
        try (EntityManager em = emf.createEntityManager()) {
            MapConvertedEntity e = em.find(MapConvertedEntity.class, 1L);
            e.getKeys().size();
            e.getVals().size();
            e.getEmbs().size();
            e.getEmbAttrs().size();
            e.getByName().size();
            e.getChildren().size();
            return e;
        }
    }

    private String rawString(String table, String column) {
        try (EntityManager em = emf.createEntityManager()) {
            List<?> raw =
                    em.createNativeQuery("SELECT " + column + " FROM " + table).getResultList();
            assertEquals(1, raw.size());
            return (String) raw.get(0);
        }
    }
}
