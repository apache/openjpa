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

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * <code>openjpa.Compatibility=AutoApplyToPrimitivesAndCollections=false</code>
 * applies auto-apply converters neither to primitive attributes nor to the
 * contents of collections and maps, as before 4.3.0 (OPENJPA-3153).
 */
class TestAutoApplyConverterContainersCompat extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                ConvertAutoApplyHolder.class,
                ConvertAutoApplyChild.class,
                AutoApplyStringConverter.class,
                AutoApplyIntegerConverter.class,
                AutoApplyColorConverter.class,
                StringPrefixConverter.class,
                "openjpa.Compatibility",
                "AutoApplyToPrimitivesAndCollections=false");
    }

    @Test
    void converterIsAppliedToBoxedAttributesOnly() {
        ClassMapping cm = getMapping(ConvertAutoApplyHolder.class);
        assertNull(cm.getFieldMapping("primitiveCount").getConverter());
        assertEquals(
                AutoApplyIntegerConverter.class,
                cm.getFieldMapping("boxedCount").getConverter());
        for (String name : List.of("tags", "counts", "attrs", "colorKeys", "children")) {
            assertNull(cm.getFieldMapping(name).getConverter(), name);
            assertNull(cm.getFieldMapping(name).getKeyConverter(), name);
        }

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ConvertAutoApplyHolder holder = new ConvertAutoApplyHolder(1);
            holder.setPrimitiveCount(5);
            holder.getTags().add("t");
            holder.getAttrs().put("k", "v");
            holder.getExplicitValues().put("k", "v");
            holder.getExplicitKeys().put("k", "v");
            em.persist(holder);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    5,
                    ((Number) em.createNativeQuery("SELECT PRIMITIVECOUNT FROM CONV_AA_HOLDER")
                                    .getSingleResult())
                            .intValue());
            assertEquals(
                    "t", em.createNativeQuery("SELECT TAG FROM CONV_AA_TAGS").getSingleResult());
            assertEquals(List.of("k", "v"), List.of((Object[])
                    em.createNativeQuery("SELECT ATTR_KEY, ATTR_VALUE FROM CONV_AA_ATTRS")
                            .getSingleResult()));
            // nor is a @Convert converter of the values of a map element collection
            assertEquals(List.of("k", "v"), List.of((Object[])
                    em.createNativeQuery("SELECT ATTR_KEY, ATTR_VALUE FROM CONV_AA_EXPLICIT_VALUES")
                            .getSingleResult()));
            // @Convert(attributeName = "key") depends on ConvertBasicMapKeyAndValue
            assertEquals(List.of("DB_k", "v"), List.of((Object[])
                    em.createNativeQuery("SELECT ATTR_KEY, ATTR_VALUE FROM CONV_AA_EXPLICIT_KEYS")
                            .getSingleResult()));
        }
    }
}
