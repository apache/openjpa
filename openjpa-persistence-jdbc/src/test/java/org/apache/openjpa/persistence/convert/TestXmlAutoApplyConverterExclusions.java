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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.temporal.Temporal;
import java.util.Date;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An auto-apply converter must not be applied to attributes declared
 * <code>enumerated</code> or <code>temporal</code> in a mapping file
 * (Jakarta Persistence 3.2, section 10.6, OPENJPA-3152).
 */
class TestXmlAutoApplyConverterExclusions extends SingleEMFTestCase {

    private static final Date CREATED = new Date(1_000_000_000_000L);

    @BeforeEach
    public void setUp() {
        setUp(
                "openjpa.MetaDataFactory",
                "Resources=org/apache/openjpa/persistence/convert/auto-apply-exclusions-orm.xml",
                ConvertXmlExcludedEntity.class,
                AutoApplyColorConverter.class,
                AutoApplyDateConverter.class,
                DROP_TABLES);
    }

    @Test
    void converterIsNotAppliedToExcludedAttributes() {
        ClassMapping cm = getMapping(ConvertXmlExcludedEntity.class);
        assertNull(cm.getFieldMapping("color").getConverter());
        assertNull(cm.getFieldMapping("ordinalColor").getConverter());
        assertNull(cm.getFieldMapping("created").getConverter());
        assertNull(cm.getFieldMapping("enumKeys").getKeyConverter());
        assertNull(cm.getFieldMapping("temporalKeys").getKeyConverter());

        // attributes without enumerated or temporal still get the converters
        assertEquals(
                AutoApplyColorConverter.class,
                cm.getFieldMapping("convertedColor").getConverter());
        assertEquals(
                AutoApplyDateConverter.class,
                cm.getFieldMapping("convertedCreated").getConverter());
    }

    @Test
    void excludedAttributesAreStoredWithoutConversion() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ConvertXmlExcludedEntity e = new ConvertXmlExcludedEntity(1, ConvertColor.GREEN, CREATED);
            e.getEnumKeys().put(ConvertColor.GREEN, "v");
            e.getTemporalKeys().put(CREATED, "v");
            em.persist(e);
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            Object[] row = (Object[]) em.createNativeQuery(
                            "SELECT COLOR, ORDINALCOLOR, CONVERTEDCOLOR, CONVERTEDCREATED FROM CONV_XML_EXCLUDED")
                    .getSingleResult();
            assertEquals("GREEN", row[0]);
            assertInstanceOf(Number.class, row[1], "ordinal column holds " + row[1]);
            assertEquals(ConvertColor.GREEN.ordinal(), ((Number) row[1]).intValue());
            assertEquals("C_GREEN", row[2]);
            assertInstanceOf(Number.class, row[3], "converted date column holds " + row[3]);
            assertEquals(CREATED.getTime(), ((Number) row[3]).longValue());
            assertEquals(
                    "GREEN",
                    em.createNativeQuery("SELECT ATTR_KEY FROM CONV_XML_ENUM_KEYS")
                            .getSingleResult());
            Object temporalKey = em.createNativeQuery("SELECT ATTR_KEY FROM CONV_XML_TEMPORAL_KEYS")
                    .getSingleResult();
            // the driver returns a java.sql.Timestamp or, like MySQL Connector/J, a LocalDateTime
            assertTrue(
                    temporalKey instanceof Date || temporalKey instanceof Temporal,
                    "temporal key column holds " + temporalKey);

            ConvertXmlExcludedEntity found = em.find(ConvertXmlExcludedEntity.class, 1L);
            assertEquals(ConvertColor.GREEN, found.getColor());
            assertEquals(ConvertColor.GREEN, found.getOrdinalColor());
            assertEquals(ConvertColor.GREEN, found.getConvertedColor());
            assertEquals(CREATED.getTime(), found.getCreated().getTime());
            assertEquals(CREATED.getTime(), found.getConvertedCreated().getTime());
            assertEquals(Map.of(ConvertColor.GREEN, "v"), found.getEnumKeys());
            assertEquals(
                    CREATED.getTime(),
                    found.getTemporalKeys().keySet().iterator().next().getTime());
        }
    }
}
