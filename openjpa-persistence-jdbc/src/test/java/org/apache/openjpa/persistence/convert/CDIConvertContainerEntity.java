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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "CDI_CC_ENTITY")
public class CDIConvertContainerEntity {

    @Id
    private int id;

    @ElementCollection
    @CollectionTable(name = "CDI_CC_TAGS")
    @Column(name = "TAG")
    @Convert(converter = CDICachedPrefixConverter.class)
    private List<String> tags = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "CDI_CC_ATTRS")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    @Convert(converter = CDICachedPrefixConverter.class, attributeName = "key")
    @Convert(converter = CDICachedPrefixConverter.class)
    private Map<String, String> attrs = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CDI_CC_NOTES")
    @Column(name = "NOTE")
    @Convert(converter = CDIDependentPrefixConverter.class)
    private List<String> notes = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "CDI_CC_CODES")
    @Column(name = "CODE")
    @Convert(converter = FailingConverter.class)
    private List<Integer> codes = new ArrayList<>();

    public CDIConvertContainerEntity() {
    }

    public CDIConvertContainerEntity(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public List<String> getTags() {
        return tags;
    }

    public Map<String, String> getAttrs() {
        return attrs;
    }

    public List<String> getNotes() {
        return notes;
    }

    public List<Integer> getCodes() {
        return codes;
    }
}
