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

import java.util.Map;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The convert and map-key-convert elements of a mapping file are applied
 * and override the Convert annotations of the same attribute (Jakarta
 * Persistence 3.2, section 12.2.3.16, OPENJPA-3137).
 */
class TestXmlConvert extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                "openjpa.MetaDataFactory",
                "Resources=org/apache/openjpa/persistence/convert/xml-convert-orm.xml",
                XmlConvertEntity.class,
                XmlConvertKey.class,
                ConvertAddress.class,
                DROP_TABLES);
    }

    @Test
    void convertElementsAreApplied() {
        ClassMapping cm = getMapping(XmlConvertEntity.class);
        assertEquals(StringPrefixConverter.class, cm.getFieldMapping("name").getConverter());
        assertEquals(XmlSuffixConverter.class, cm.getFieldMapping("overridden").getConverter());
        FieldMapping disabled = cm.getFieldMapping("disabled");
        assertNull(disabled.getConverter());
        assertEquals(XmlSuffixConverter.class, cm.getFieldMapping("entityLevel").getConverter());
        assertEquals(XmlSuffixConverter.class, cm.getFieldMapping("classAnno").getConverter());
        assertEquals(XmlSuffixConverter.class, cm.getFieldMapping("classBoth").getConverter());
        assertEquals(
                XmlSuffixConverter.class,
                cm.getFieldMapping("address")
                        .getEmbeddedMapping()
                        .getFieldMapping("street")
                        .getConverter());
        assertNull(cm.getFieldMapping("address")
                .getEmbeddedMapping()
                .getFieldMapping("city")
                .getConverter());
        assertEquals(
                XmlSuffixConverter.class,
                cm.getFieldMapping("labels")
                        .getKeyMapping()
                        .getEmbeddedMapping()
                        .getFieldMapping("code")
                        .getConverter());
    }

    @Test
    void convertedValuesAreStoredAndLoaded() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new XmlConvertEntity(1, "abc"));
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            Object[] row = (Object[]) em.createNativeQuery(
                            "SELECT NAME, OVERRIDDEN, DISABLED, ENTITYLEVEL, STREET, CITY, CLASSANNO, CLASSBOTH"
                                    + " FROM XML_CONV")
                    .getSingleResult();
            assertEquals("DB_abc", row[0]);
            assertEquals("abc_X", row[1]);
            assertEquals("abc", row[2]);
            assertEquals("abc_X", row[3]);
            assertEquals("abc_X", row[4]);
            assertEquals("abc", row[5]);
            assertEquals("abc_X", row[6]);
            assertEquals("abc_X", row[7]);
            assertEquals(
                    "abc_X",
                    em.createNativeQuery("SELECT CODE FROM XML_CONV_LABELS").getSingleResult());

            XmlConvertEntity found = em.find(XmlConvertEntity.class, 1L);
            assertEquals("abc", found.getName());
            assertEquals("abc", found.getOverridden());
            assertEquals("abc", found.getDisabled());
            assertEquals("abc", found.getEntityLevel());
            assertEquals("abc", found.getClassAnno());
            assertEquals("abc", found.getClassBoth());
            assertEquals("abc", found.getAddress().getStreet());
            assertEquals(Map.of(new XmlConvertKey("abc"), "abc"), found.getLabels());
        }
    }
}
