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
package org.apache.openjpa.persistence.conversion;

import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinTable;
import jakarta.persistence.MapKey;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OneToMany;

/**
 * Maps with a basic key or value converted by
 * {@code @Convert(attributeName = "key")} resp. {@code "value"}.
 */
@Entity
public class MapConvertedEntity {

    @Id
    private long id;

    @ElementCollection
    @CollectionTable(name = "MCE_KEYS")
    @MapKeyColumn(name = "MKEY")
    @Column(name = "MVAL")
    @Convert(converter = PrefixConverter.class, attributeName = "key")
    private Map<String, String> keys = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "MCE_VALS")
    @MapKeyColumn(name = "MKEY")
    @Column(name = "MVAL")
    @Convert(converter = PrefixConverter.class, attributeName = "value")
    private Map<String, String> vals = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "MCE_EMBS")
    @MapKeyColumn(name = "MKEY")
    @Convert(converter = PrefixConverter.class, attributeName = "key")
    private Map<String, MapConvertedEmb> embs = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "MCE_EMBATTRS")
    @MapKeyColumn(name = "MKEY")
    @Convert(converter = PrefixConverter.class, attributeName = "value.key")
    private Map<String, MapConvertedEmb> embAttrs = new HashMap<>();

    @OneToMany
    @JoinTable(name = "MCE_CHILDREN")
    @MapKeyColumn(name = "MKEY")
    @Convert(converter = PrefixConverter.class, attributeName = "key")
    private Map<String, MapConvertedChild> children = new HashMap<>();

    // the key is an attribute of the child, the converter does not apply
    @OneToMany
    @JoinTable(name = "MCE_BYNAME")
    @MapKey(name = "name")
    @Convert(converter = PrefixConverter.class, attributeName = "key")
    private Map<String, MapConvertedChild> byName = new HashMap<>();

    public MapConvertedEntity() {
    }

    public MapConvertedEntity(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }

    public Map<String, String> getKeys() {
        return keys;
    }

    public Map<String, String> getVals() {
        return vals;
    }

    public Map<String, MapConvertedEmb> getEmbs() {
        return embs;
    }

    public Map<String, MapConvertedEmb> getEmbAttrs() {
        return embAttrs;
    }

    public Map<String, MapConvertedChild> getChildren() {
        return children;
    }

    public Map<String, MapConvertedChild> getByName() {
        return byName;
    }
}
