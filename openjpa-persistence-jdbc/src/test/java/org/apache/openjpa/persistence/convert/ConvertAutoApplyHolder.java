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
import jakarta.persistence.EnumType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinTable;
import jakarta.persistence.MapKey;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Entity with a primitive attribute, element collections and maps to which
 * the auto-apply {@link AutoApplyIntegerConverter} and
 * {@link AutoApplyStringConverter} apply (OPENJPA-3153).
 */
@Entity
@Table(name = "CONV_AA_HOLDER")
public class ConvertAutoApplyHolder {

    @Id
    private long id;

    private int primitiveCount;

    private Integer boxedCount;

    @ElementCollection
    @CollectionTable(name = "CONV_AA_TAGS")
    @Column(name = "TAG")
    private List<String> tags = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_COUNTS")
    @Column(name = "CNT")
    private List<Integer> counts = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_ATTRS")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    private Map<String, String> attrs = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_PLAIN_VALUES")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    @Convert(disableConversion = true)
    private Map<String, String> plainValues = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_PLAIN_KEYS")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    @Convert(attributeName = "key", disableConversion = true)
    private Map<String, String> plainKeys = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_EXPLICIT_VALUES")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    @Convert(converter = StringPrefixConverter.class)
    private Map<String, String> explicitValues = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_EXPLICIT_KEYS")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    @Convert(attributeName = "key", converter = StringPrefixConverter.class)
    private Map<String, String> explicitKeys = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_COLOR_KEYS")
    @MapKeyColumn(name = "ATTR_KEY")
    @Column(name = "ATTR_VALUE")
    private Map<ConvertColor, String> colorKeys = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "CONV_AA_ENUM_KEYS")
    @MapKeyColumn(name = "ATTR_KEY")
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "ATTR_VALUE")
    private Map<ConvertColor, String> enumKeys = new HashMap<>();

    @OneToMany
    @JoinTable(name = "CONV_AA_CHILDREN")
    @MapKeyColumn(name = "CHILD_KEY")
    private Map<String, ConvertAutoApplyChild> children = new HashMap<>();

    @OneToMany
    @JoinTable(name = "CONV_AA_NAMED_CHILDREN")
    @MapKey(name = "name")
    private Map<String, ConvertAutoApplyChild> namedChildren = new HashMap<>();

    public ConvertAutoApplyHolder() {
    }

    public ConvertAutoApplyHolder(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }

    public int getPrimitiveCount() {
        return primitiveCount;
    }

    public void setPrimitiveCount(int primitiveCount) {
        this.primitiveCount = primitiveCount;
    }

    public Integer getBoxedCount() {
        return boxedCount;
    }

    public void setBoxedCount(Integer boxedCount) {
        this.boxedCount = boxedCount;
    }

    public List<String> getTags() {
        return tags;
    }

    public List<Integer> getCounts() {
        return counts;
    }

    public Map<String, String> getAttrs() {
        return attrs;
    }

    public Map<String, String> getPlainValues() {
        return plainValues;
    }

    public Map<String, String> getPlainKeys() {
        return plainKeys;
    }

    public Map<String, String> getExplicitValues() {
        return explicitValues;
    }

    public Map<String, String> getExplicitKeys() {
        return explicitKeys;
    }

    public Map<ConvertColor, String> getColorKeys() {
        return colorKeys;
    }

    public Map<ConvertColor, String> getEnumKeys() {
        return enumKeys;
    }

    public Map<String, ConvertAutoApplyChild> getChildren() {
        return children;
    }

    public Map<String, ConvertAutoApplyChild> getNamedChildren() {
        return namedChildren;
    }
}
