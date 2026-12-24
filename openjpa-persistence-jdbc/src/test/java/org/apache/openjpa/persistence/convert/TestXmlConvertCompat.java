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

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * <code>openjpa.Compatibility=ApplyXmlConverters=false</code> ignores the
 * converter, convert and map-key-convert elements of a mapping file, as
 * before 4.3.0 (OPENJPA-3137).
 */
class TestXmlConvertCompat extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                "openjpa.MetaDataFactory",
                "Resources=org/apache/openjpa/persistence/convert/xml-convert-orm.xml;"
                        + "org/apache/openjpa/persistence/convert/xml-converter-orm.xml",
                "openjpa.Compatibility",
                "ApplyXmlConverters=false",
                XmlConvertEntity.class,
                XmlConvertKey.class,
                ConvertAddress.class,
                XmlAutoApplyEntity.class,
                AutoApplyStringConverter.class,
                AutoApplyColorConverter.class,
                DROP_TABLES);
    }

    @Test
    void convertElementsAreIgnored() {
        ClassMapping cm = getMapping(XmlConvertEntity.class);
        assertEquals(AutoApplyStringConverter.class, cm.getFieldMapping("name").getConverter());
        assertEquals(
                StringPrefixConverter.class, cm.getFieldMapping("overridden").getConverter());
        assertEquals(StringPrefixConverter.class, cm.getFieldMapping("disabled").getConverter());
        assertEquals(
                AutoApplyStringConverter.class,
                cm.getFieldMapping("entityLevel").getConverter());
        assertEquals(
                StringPrefixConverter.class, cm.getFieldMapping("classAnno").getConverter());
        assertEquals(
                StringPrefixConverter.class,
                cm.getFieldMapping("address")
                        .getEmbeddedMapping()
                        .getFieldMapping("street")
                        .getConverter());
    }

    @Test
    void converterElementsAreIgnored() {
        ClassMapping cm = getMapping(XmlAutoApplyEntity.class);
        assertEquals(AutoApplyStringConverter.class, cm.getFieldMapping("name").getConverter());
        assertEquals(AutoApplyColorConverter.class, cm.getFieldMapping("color").getConverter());
    }
}
