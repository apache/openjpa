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

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The auto-apply attribute of a converter element of a mapping file
 * overrides the Converter annotation, and the converter replaces an
 * annotated auto-apply converter of the same type (Jakarta Persistence 3.2,
 * section 12.2.2.14, OPENJPA-3137).
 */
class TestXmlConverter extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                "openjpa.MetaDataFactory",
                "Resources=org/apache/openjpa/persistence/convert/xml-converter-orm.xml",
                XmlAutoApplyEntity.class,
                AutoApplyStringConverter.class,
                AutoApplyColorConverter.class,
                DROP_TABLES);
    }

    @Test
    void converterElementsAreApplied() {
        ClassMapping cm = getMapping(XmlAutoApplyEntity.class);
        assertEquals(
                XmlAutoApplyStringConverter.class, cm.getFieldMapping("name").getConverter());
        assertNull(cm.getFieldMapping("color").getConverter());
    }

    @Test
    void convertedValuesAreStoredAndLoaded() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new XmlAutoApplyEntity(1, "abc", ConvertColor.GREEN));
            em.getTransaction().commit();
        }
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            Object[] row = (Object[]) em.createNativeQuery("SELECT NAME, COLOR FROM XML_AUTO_CONV")
                    .getSingleResult();
            assertEquals("XA_abc", row[0]);
            Number ordinal = assertInstanceOf(Number.class, row[1], "ordinal column holds " + row[1]);
            assertEquals(ConvertColor.GREEN.ordinal(), ordinal.intValue());

            XmlAutoApplyEntity found = em.find(XmlAutoApplyEntity.class, 1L);
            assertEquals("abc", found.getName());
            assertEquals(ConvertColor.GREEN, found.getColor());
        }
    }
}
