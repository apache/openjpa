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
package org.apache.openjpa.persistence.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An auto-apply converter applies to primitive attributes of its wrapper
 * type, to the elements of element collections and to the keys and values
 * of maps (Jakarta Persistence 3.2, sections 3.9 and 10.6, OPENJPA-3153).
 */
class TestAutoApplyConverterContainers extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                ConvertAutoApplyHolder.class,
                ConvertAutoApplyChild.class,
                AutoApplyStringConverter.class,
                AutoApplyIntegerConverter.class,
                AutoApplyColorConverter.class,
                StringPrefixConverter.class);
    }

    @Test
    void converterIsAppliedToPrimitivesAndContainers() {
        ClassMapping cm = getMapping(ConvertAutoApplyHolder.class);
        assertEquals(
                AutoApplyIntegerConverter.class,
                cm.getFieldMapping("primitiveCount").getConverter());
        assertEquals(
                AutoApplyIntegerConverter.class,
                cm.getFieldMapping("boxedCount").getConverter());
        assertEquals(AutoApplyStringConverter.class, cm.getFieldMapping("tags").getConverter());
        assertEquals(
                AutoApplyIntegerConverter.class, cm.getFieldMapping("counts").getConverter());
        assertEquals(AutoApplyStringConverter.class, cm.getFieldMapping("attrs").getConverter());
        assertEquals(AutoApplyStringConverter.class, cm.getFieldMapping("attrs").getKeyConverter());
        assertNull(cm.getFieldMapping("plainValues").getConverter());
        assertEquals(
                AutoApplyStringConverter.class,
                cm.getFieldMapping("plainValues").getKeyConverter());
        assertEquals(
                AutoApplyStringConverter.class, cm.getFieldMapping("plainKeys").getConverter());
        assertNull(cm.getFieldMapping("plainKeys").getKeyConverter());
        assertEquals(
                AutoApplyColorConverter.class, cm.getFieldMapping("colorKeys").getKeyConverter());
        assertNull(cm.getFieldMapping("enumKeys").getKeyConverter());
        assertEquals(
                AutoApplyStringConverter.class, cm.getFieldMapping("enumKeys").getConverter());
        assertNull(cm.getFieldMapping("children").getConverter());
        assertEquals(
                AutoApplyStringConverter.class, cm.getFieldMapping("children").getKeyConverter());
        // the key is the converted attribute of the target
        assertNull(cm.getFieldMapping("namedChildren").getKeyConverter());
    }

    @Test
    void explicitConvertersAreAppliedToKeysAndValues() {
        ClassMapping cm = getMapping(ConvertAutoApplyHolder.class);
        assertEquals(
                StringPrefixConverter.class,
                cm.getFieldMapping("explicitValues").getConverter());
        assertEquals(
                AutoApplyStringConverter.class,
                cm.getFieldMapping("explicitValues").getKeyConverter());
        assertEquals(
                AutoApplyStringConverter.class,
                cm.getFieldMapping("explicitKeys").getConverter());
        assertEquals(
                StringPrefixConverter.class, cm.getFieldMapping("explicitKeys").getKeyConverter());

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ConvertAutoApplyHolder holder = new ConvertAutoApplyHolder(1);
            holder.getExplicitValues().put("k", "v");
            holder.getExplicitKeys().put("k", "v");
            em.persist(holder);
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(List.of("AA_k", "DB_v"), pair(em, "CONV_AA_EXPLICIT_VALUES"));
            assertEquals(List.of("DB_k", "AA_v"), pair(em, "CONV_AA_EXPLICIT_KEYS"));

            ConvertAutoApplyHolder found = em.find(ConvertAutoApplyHolder.class, 1L);
            assertEquals(Map.of("k", "v"), found.getExplicitValues());
            assertEquals(Map.of("k", "v"), found.getExplicitKeys());
        }
    }

    @Test
    void relationMapKeyedByConvertedAttribute() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ConvertAutoApplyChild child = new ConvertAutoApplyChild(7);
            child.setName("n");
            em.persist(child);
            ConvertAutoApplyHolder holder = new ConvertAutoApplyHolder(1);
            holder.getNamedChildren().put("n", child);
            em.persist(holder);
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            assertEquals("AA_n", single(em, "SELECT NAME FROM CONV_AA_CHILD"));
            ConvertAutoApplyHolder found = em.find(ConvertAutoApplyHolder.class, 1L);
            assertEquals(7L, found.getNamedChildren().get("n").getId());
        }
    }

    @Test
    void valuesAreStoredAndLoadedThroughConverters() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ConvertAutoApplyChild child = new ConvertAutoApplyChild(7);
            em.persist(child);
            ConvertAutoApplyHolder holder = new ConvertAutoApplyHolder(1);
            holder.setPrimitiveCount(5);
            holder.setBoxedCount(6);
            holder.getTags().add("t");
            holder.getCounts().add(3);
            holder.getAttrs().put("k", "v");
            holder.getPlainValues().put("k", "v");
            holder.getPlainKeys().put("k", "v");
            holder.getColorKeys().put(ConvertColor.RED, "v");
            holder.getEnumKeys().put(ConvertColor.RED, "v");
            holder.getChildren().put("c", child);
            em.persist(holder);
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            Object[] row = (Object[]) em.createNativeQuery("SELECT PRIMITIVECOUNT, BOXEDCOUNT FROM CONV_AA_HOLDER")
                    .getSingleResult();
            assertEquals(1005, ((Number) row[0]).intValue());
            assertEquals(1006, ((Number) row[1]).intValue());
            assertEquals("AA_t", single(em, "SELECT TAG FROM CONV_AA_TAGS"));
            assertEquals(1003, ((Number) single(em, "SELECT CNT FROM CONV_AA_COUNTS")).intValue());
            assertEquals(List.of("AA_k", "AA_v"), pair(em, "CONV_AA_ATTRS"));
            assertEquals(List.of("AA_k", "v"), pair(em, "CONV_AA_PLAIN_VALUES"));
            assertEquals(List.of("k", "AA_v"), pair(em, "CONV_AA_PLAIN_KEYS"));
            assertEquals(List.of("C_RED", "AA_v"), pair(em, "CONV_AA_COLOR_KEYS"));
            assertEquals(List.of("RED", "AA_v"), pair(em, "CONV_AA_ENUM_KEYS"));
            assertEquals("AA_c", single(em, "SELECT CHILD_KEY FROM CONV_AA_CHILDREN"));

            ConvertAutoApplyHolder found = em.find(ConvertAutoApplyHolder.class, 1L);
            assertEquals(5, found.getPrimitiveCount());
            assertEquals(6, found.getBoxedCount());
            assertEquals(List.of("t"), found.getTags());
            assertEquals(List.of(3), found.getCounts());
            assertEquals(Map.of("k", "v"), found.getAttrs());
            assertEquals(Map.of("k", "v"), found.getPlainValues());
            assertEquals(Map.of("k", "v"), found.getPlainKeys());
            assertEquals(Map.of(ConvertColor.RED, "v"), found.getColorKeys());
            assertEquals(Map.of(ConvertColor.RED, "v"), found.getEnumKeys());
            assertEquals(7L, found.getChildren().get("c").getId());
        }
    }

    @Test
    void queryParametersAreConverted() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ConvertAutoApplyHolder holder = new ConvertAutoApplyHolder(1);
            holder.setPrimitiveCount(5);
            holder.getTags().add("t");
            holder.getAttrs().put("k", "v");
            em.persist(holder);
            em.getTransaction().commit();
        }

        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    1,
                    em.createQuery(
                                    "SELECT h FROM ConvertAutoApplyHolder h" + " WHERE h.primitiveCount = :c",
                                    ConvertAutoApplyHolder.class)
                            .setParameter("c", 5)
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery(
                                    "SELECT h FROM ConvertAutoApplyHolder h" + " JOIN h.tags t WHERE t = :t",
                                    ConvertAutoApplyHolder.class)
                            .setParameter("t", "t")
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery(
                                    "SELECT h FROM ConvertAutoApplyHolder h"
                                            + " JOIN h.attrs a WHERE KEY(a) = :k AND VALUE(a) = :v",
                                    ConvertAutoApplyHolder.class)
                            .setParameter("k", "k")
                            .setParameter("v", "v")
                            .getResultList()
                            .size());
        }
    }

    private static Object single(EntityManager em, String sql) {
        return em.createNativeQuery(sql).getSingleResult();
    }

    private static List<Object> pair(EntityManager em, String table) {
        Object[] row = (Object[]) single(em, "SELECT ATTR_KEY, ATTR_VALUE FROM " + table);
        return List.of(row);
    }
}
