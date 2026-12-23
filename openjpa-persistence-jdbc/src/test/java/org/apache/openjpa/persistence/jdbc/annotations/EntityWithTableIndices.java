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
package org.apache.openjpa.persistence.jdbc.annotations;

import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import jakarta.persistence.TableGenerator;

/**
 * Declares indexes on a secondary table, a collection table, a join table and
 * a table generator table.
 */
@Entity
@Table(name = "IDX_OWNER")
@SecondaryTable(name = "IDX_OWNER_SEC", indexes = @Index(name = "IDX_SEC_EXTRA", columnList = "EXTRA"))
public class EntityWithTableIndices {
    @Id
    @GeneratedValue(strategy = GenerationType.TABLE, generator = "IdxOwnerGen")
    @TableGenerator(
            name = "IdxOwnerGen",
            table = "IDX_OWNER_GEN",
            pkColumnName = "GEN_NAME",
            valueColumnName = "GEN_VAL",
            indexes = {
                @Index(name = "IDX_GEN_VAL", columnList = "GEN_VAL"),
                @Index(columnList = "GEN_VAL DESC, GEN_NAME")
            })
    private long id;

    @Column(name = "LABEL")
    private String label;

    @Column(name = "EXTRA", table = "IDX_OWNER_SEC")
    private String extra;

    @ElementCollection
    @CollectionTable(
            name = "IDX_OWNER_TAGS",
            joinColumns = @JoinColumn(name = "OWNER_ID"),
            indexes = {@Index(name = "IDX_TAGS_TAG", columnList = "TAG"), @Index(columnList = "TAG DESC, OWNER_ID")})
    @Column(name = "TAG")
    private Set<String> tags;

    @ManyToMany
    @JoinTable(
            name = "IDX_OWNER_REL",
            joinColumns = @JoinColumn(name = "OWNER_ID"),
            inverseJoinColumns = @JoinColumn(name = "REL_ID"),
            indexes = @Index(name = "IDX_REL_PAIR", columnList = "REL_ID, OWNER_ID", unique = true))
    private Set<EntityWithIndices> related;

    public long getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getExtra() {
        return extra;
    }

    public void setExtra(String extra) {
        this.extra = extra;
    }

    public Set<String> getTags() {
        return tags;
    }

    public void setTags(Set<String> tags) {
        this.tags = tags;
    }

    public Set<EntityWithIndices> getRelated() {
        return related;
    }

    public void setRelated(Set<EntityWithIndices> related) {
        this.related = related;
    }
}
