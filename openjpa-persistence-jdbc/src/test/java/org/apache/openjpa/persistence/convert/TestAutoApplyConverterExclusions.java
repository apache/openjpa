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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Date;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An auto-apply converter must not be applied to id attributes, including
 * the attributes of an embedded id, nor to attributes annotated
 * <code>@Enumerated</code> or <code>@Temporal</code> (Jakarta Persistence
 * 3.2, section 10.6, OPENJPA-3152).
 */
class TestAutoApplyConverterExclusions extends SingleEMFTestCase {

    private static final Date CREATED = new Date(1_000_000_000_000L);

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                ConvertExcludedEntity.class,
                ConvertExcludedKey.class,
                ConvertPlainEmbedEntity.class,
                ConvertAddress.class,
                ConvertSelfAddress.class,
                AutoApplyStringConverter.class,
                AutoApplyColorConverter.class,
                AutoApplyDateConverter.class);
    }

    @Test
    void converterIsNotAppliedToExcludedAttributes() {
        ClassMapping cm = getMapping(ConvertExcludedEntity.class);
        assertNull(cm.getFieldMapping("color").getConverter());
        assertNull(cm.getFieldMapping("created").getConverter());
        FieldMapping code = cm.getFieldMapping("key").getEmbeddedMapping().getFieldMapping("code");
        assertNull(code.getConverter());
        assertNull(
                getMapping(ConvertPlainEmbedEntity.class).getFieldMapping("id").getConverter());

        // attributes without these annotations still get the converters
        assertEquals(
                AutoApplyColorConverter.class,
                cm.getFieldMapping("convertedColor").getConverter());
        assertEquals(
                AutoApplyDateConverter.class,
                cm.getFieldMapping("convertedCreated").getConverter());
        assertEquals(AutoApplyStringConverter.class, cm.getFieldMapping("name").getConverter());
    }

    @Test
    void excludedAttributesAreStoredWithoutConversion() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new ConvertExcludedEntity("k1", ConvertColor.RED, CREATED, "abc"));
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            Object[] row = (Object[]) em.createNativeQuery(
                            "SELECT CODE, COLOR, CONVERTEDCOLOR, CONVERTEDCREATED, NAME FROM CONV_EXCLUDED")
                    .getSingleResult();
            assertEquals("k1", row[0]);
            assertEquals("RED", row[1]);
            assertEquals("C_RED", row[2]);
            assertInstanceOf(Number.class, row[3], "converted date column holds " + row[3]);
            assertEquals(CREATED.getTime(), ((Number) row[3]).longValue());
            assertEquals("AA_abc", row[4]);

            ConvertExcludedEntity found = em.find(ConvertExcludedEntity.class, new ConvertExcludedKey("k1"));
            assertEquals("k1", found.getKey().getCode());
            assertEquals(ConvertColor.RED, found.getColor());
            assertEquals(ConvertColor.RED, found.getConvertedColor());
            assertEquals(CREATED.getTime(), found.getCreated().getTime());
            assertEquals(CREATED.getTime(), found.getConvertedCreated().getTime());
            assertEquals("abc", found.getName());
        }
    }
}
