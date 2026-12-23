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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.AssociationOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.Table;

/**
 * Entity that declares the ForeignKey annotation in each place where it
 * is allowed besides a join table and a secondary table.
 */
@Entity
@Table(name = "FKA_OWNER")
@AssociationOverride(
        name = "ref",
        joinColumns = @JoinColumn(name = "FKA_REF_ID"),
        foreignKey = @ForeignKey(name = "FKA_ASSOC_FK"))
public class FkAnnoOwner extends FkAnnoBase {

    @Id
    private long id;

    @ElementCollection
    @CollectionTable(
            name = "FKA_TAGS",
            joinColumns = @JoinColumn(name = "FKA_TAGS_OWNER"),
            foreignKey = @ForeignKey(name = "FKA_COLL_FK"))
    @Column(name = "FKA_TAG")
    private List<String> tags = new ArrayList<>();

    @ElementCollection
    @CollectionTable(
            name = "FKA_RANKS",
            joinColumns = @JoinColumn(name = "FKA_RANKS_OWNER"),
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @MapKeyJoinColumn(name = "FKA_RANK_KEY", foreignKey = @ForeignKey(name = "FKA_MAPKEY_FK"))
    @Column(name = "FKA_RANK")
    private Map<FkAnnoTarget, String> ranks = new HashMap<>();

    @ManyToOne
    @JoinColumns(
            value = @JoinColumn(name = "FKA_OTHER_ID", referencedColumnName = "ID"),
            foreignKey = @ForeignKey(name = "FKA_JOINCOLS_FK"))
    private FkAnnoTarget other;

    @ManyToOne
    @JoinColumn(
            name = "FKA_DEF_ID",
            foreignKey =
                    @ForeignKey(
                            name = "FKA_DEF_FK",
                            foreignKeyDefinition =
                                    "FOREIGN KEY (FKA_DEF_ID) REFERENCES FKA_TARGET (ID) ON DELETE CASCADE"))
    private FkAnnoTarget defined;

    @Embedded
    @AssociationOverride(
            name = "target",
            joinColumns = @JoinColumn(name = "FKA_EMB_ID"),
            foreignKey = @ForeignKey(name = "FKA_EMB_FK"))
    private FkAnnoEmbed embed = new FkAnnoEmbed();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public List<String> getTags() {
        return tags;
    }

    public Map<FkAnnoTarget, String> getRanks() {
        return ranks;
    }

    public FkAnnoTarget getOther() {
        return other;
    }

    public void setOther(FkAnnoTarget other) {
        this.other = other;
    }

    public FkAnnoTarget getDefined() {
        return defined;
    }

    public void setDefined(FkAnnoTarget defined) {
        this.defined = defined;
    }

    public FkAnnoEmbed getEmbed() {
        return embed;
    }

    public void setEmbed(FkAnnoEmbed embed) {
        this.embed = embed;
    }
}
