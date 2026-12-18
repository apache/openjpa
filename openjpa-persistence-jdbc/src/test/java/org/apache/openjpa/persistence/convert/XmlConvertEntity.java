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

import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Entity whose converters are declared or overridden in a mapping file.
 */
@Entity
@Table(name = "XML_CONV")
@Convert(attributeName = "classAnno", converter = StringPrefixConverter.class)
@Convert(attributeName = "classBoth", converter = StringPrefixConverter.class)
@Convert(attributeName = "address.street", converter = StringPrefixConverter.class)
public class XmlConvertEntity {

    @Id
    private long id;

    private String name;

    @Convert(converter = StringPrefixConverter.class)
    private String overridden;

    @Convert(converter = StringPrefixConverter.class)
    private String disabled;

    private String entityLevel;

    private String classAnno;

    private String classBoth;

    @Embedded
    private ConvertAddress address;

    @ElementCollection
    @CollectionTable(name = "XML_CONV_LABELS")
    private Map<XmlConvertKey, String> labels = new HashMap<>();

    public XmlConvertEntity() {
    }

    public XmlConvertEntity(long id, String value) {
        this.id = id;
        name = value;
        overridden = value;
        disabled = value;
        entityLevel = value;
        classAnno = value;
        classBoth = value;
        address = new ConvertAddress(value, value, 1);
        labels.put(new XmlConvertKey(value), value);
    }

    public String getName() {
        return name;
    }

    public String getOverridden() {
        return overridden;
    }

    public String getDisabled() {
        return disabled;
    }

    public String getEntityLevel() {
        return entityLevel;
    }

    public String getClassAnno() {
        return classAnno;
    }

    public String getClassBoth() {
        return classBoth;
    }

    public ConvertAddress getAddress() {
        return address;
    }

    public Map<XmlConvertKey, String> getLabels() {
        return labels;
    }
}
