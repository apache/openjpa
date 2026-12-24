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

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;

/**
 * Entity that gives check constraints and comments to its table, secondary
 * table, join column, join table, the join column of the join table and the
 * join column and the value column of a collection table.
 */
@Entity
@Table(
        name = "CCJ_OWNER",
        comment = "CCJ owner comment",
        check = @CheckConstraint(name = "CCJ_OWNER_CHK", constraint = "CCJ_QTY >= 0"))
@SecondaryTable(
        name = "CCJ_OWNER_SEC",
        comment = "CCJ secondary comment",
        pkJoinColumns = @PrimaryKeyJoinColumn(name = "CCJ_SEC_ID"),
        check = @CheckConstraint(name = "CCJ_SEC_CHK", constraint = "CCJ_EXTRA <> 'bad'"))
public class CheckCommentJoinOwner {

    @Id
    @Column(name = "CCJ_ID")
    private long id;

    @Column(name = "CCJ_QTY")
    private int qty;

    @Column(name = "CCJ_EXTRA", table = "CCJ_OWNER_SEC")
    private String extra;

    @ManyToOne
    @JoinColumn(
            name = "CCJ_TARGET_ID",
            comment = "CCJ join column comment",
            check = @CheckConstraint(name = "CCJ_TARGET_CHK", constraint = "CCJ_TARGET_ID > 0"))
    private CheckCommentJoinTarget target;

    @ManyToMany
    @JoinTable(
            name = "CCJ_JT",
            comment = "CCJ join table comment",
            check = @CheckConstraint(name = "CCJ_JT_CHK", constraint = "CCJ_JT_OWNER <> CCJ_JT_TARGET"),
            joinColumns =
                    @JoinColumn(
                            name = "CCJ_JT_OWNER",
                            comment = "CCJ join table column comment",
                            check = @CheckConstraint(name = "CCJ_JT_OWNER_CHK", constraint = "CCJ_JT_OWNER > 0")),
            inverseJoinColumns = @JoinColumn(name = "CCJ_JT_TARGET"))
    private Set<CheckCommentJoinTarget> targets = new HashSet<>();

    @ElementCollection
    @CollectionTable(
            name = "CCJ_TAGS",
            joinColumns =
                    @JoinColumn(
                            name = "CCJ_TAGS_OWNER",
                            comment = "CCJ collection table column comment",
                            check = @CheckConstraint(name = "CCJ_TAGS_OWNER_CHK", constraint = "CCJ_TAGS_OWNER > 0")))
    @Column(
            name = "CCJ_TAG",
            comment = "CCJ element column comment",
            check = @CheckConstraint(name = "CCJ_TAG_CHK", constraint = "CCJ_TAG <> 'bad'"))
    private Set<String> tags = new HashSet<>();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public int getQty() {
        return qty;
    }

    public void setQty(int qty) {
        this.qty = qty;
    }

    public String getExtra() {
        return extra;
    }

    public void setExtra(String extra) {
        this.extra = extra;
    }

    public CheckCommentJoinTarget getTarget() {
        return target;
    }

    public void setTarget(CheckCommentJoinTarget target) {
        this.target = target;
    }

    public Set<CheckCommentJoinTarget> getTargets() {
        return targets;
    }

    public void setTargets(Set<CheckCommentJoinTarget> targets) {
        this.targets = targets;
    }

    public Set<String> getTags() {
        return tags;
    }

    public void setTags(Set<String> tags) {
        this.tags = tags;
    }
}
