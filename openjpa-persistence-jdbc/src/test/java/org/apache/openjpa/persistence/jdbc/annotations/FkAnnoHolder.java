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

import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.AssociationOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.MapKeyJoinColumns;
import jakarta.persistence.Table;

/**
 * Entity whose grouping annotations override the foreign keys of their join
 * columns, or turn them off with NO_CONSTRAINT.
 */
@Entity
@Table(name = "FKA_HOLDER")
@AssociationOverride(
        name = "ref",
        joinColumns = @JoinColumn(name = "FKA_HREF_ID", foreignKey = @ForeignKey(name = "FKA_HREF_INNER_FK")),
        foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
public class FkAnnoHolder extends FkAnnoBase {

    @Id
    private long id;

    @ManyToOne
    @JoinColumns(
            value =
                    @JoinColumn(
                            name = "FKA_PAIR_ID",
                            referencedColumnName = "ID",
                            foreignKey = @ForeignKey(name = "FKA_PAIR_INNER_FK")),
            foreignKey = @ForeignKey(name = "FKA_PAIR_FK"))
    private FkAnnoTarget pair;

    @ManyToOne
    @JoinColumns(
            value = @JoinColumn(name = "FKA_LOOSE_ID", referencedColumnName = "ID"),
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private FkAnnoTarget loose;

    @ElementCollection
    @CollectionTable(
            name = "FKA_LEVELS",
            joinColumns = @JoinColumn(name = "FKA_LEVELS_HOLDER"),
            foreignKey =
                    @ForeignKey(
                            name = "FKA_LEVELS_FK",
                            foreignKeyDefinition =
                                    "FOREIGN KEY (FKA_LEVELS_HOLDER) REFERENCES FKA_HOLDER (ID) ON DELETE CASCADE"))
    @MapKeyJoinColumns(
            value = @MapKeyJoinColumn(name = "FKA_LEVEL_KEY"),
            foreignKey = @ForeignKey(name = "FKA_MAPKEYS_FK"))
    @Column(name = "FKA_LEVEL")
    private Map<FkAnnoTarget, String> levels = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "FKA_MARKS", joinColumns = @JoinColumn(name = "FKA_MARKS_HOLDER"))
    @MapKeyJoinColumn(name = "FKA_MARK_KEY", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @Column(name = "FKA_MARK")
    private Map<FkAnnoTarget, String> marks = new HashMap<>();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public FkAnnoTarget getPair() {
        return pair;
    }

    public void setPair(FkAnnoTarget pair) {
        this.pair = pair;
    }

    public FkAnnoTarget getLoose() {
        return loose;
    }

    public void setLoose(FkAnnoTarget loose) {
        this.loose = loose;
    }

    public Map<FkAnnoTarget, String> getLevels() {
        return levels;
    }

    public void setLevels(Map<FkAnnoTarget, String> levels) {
        this.levels = levels;
    }

    public Map<FkAnnoTarget, String> getMarks() {
        return marks;
    }

    public void setMarks(Map<FkAnnoTarget, String> marks) {
        this.marks = marks;
    }
}
