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

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import jakarta.persistence.TableGenerator;
import jakarta.persistence.UniqueConstraint;

/**
 * Entity that gives options to every mapping annotation that generates DDL.
 * The options are SQL comments, so the generated DDL is valid on every
 * database.
 */
@Entity
@Table(
        name = "DOPT_OWNER",
        options = "/* DOPT_TABLE_OPT */",
        indexes = @Index(name = "DOPT_IDX", columnList = "DOPT_NAME", options = "/* DOPT_INDEX_OPT */"),
        uniqueConstraints =
                @UniqueConstraint(name = "DOPT_UQ", columnNames = "DOPT_CODE", options = "/* DOPT_UNIQUE_OPT */"))
@SecondaryTable(
        name = "DOPT_OWNER_SEC",
        options = "/* DOPT_SECTABLE_OPT */",
        pkJoinColumns = @PrimaryKeyJoinColumn(name = "DOPT_SEC_ID", options = "/* DOPT_SEC_PKJOIN_OPT */"),
        foreignKey = @ForeignKey(name = "DOPT_SEC_FK", options = "/* DOPT_SEC_FK_OPT */"),
        uniqueConstraints =
                @UniqueConstraint(
                        name = "DOPT_SEC_UQ",
                        columnNames = "DOPT_SEC_CODE",
                        options = "/* DOPT_SEC_UQ_OPT */"),
        indexes = @Index(name = "DOPT_SEC_IDX", columnList = "DOPT_EXTRA", options = "/* DOPT_SEC_IDX_OPT */"))
@SecondaryTable(name = "DOPT_OWNER_PLAIN")
public class DdlOptionsOwner {

    @Id
    @GeneratedValue(strategy = GenerationType.TABLE, generator = "DOPT_TABGEN")
    @TableGenerator(
            name = "DOPT_TABGEN",
            table = "DOPT_GEN",
            pkColumnName = "DOPT_GEN_KEY",
            valueColumnName = "DOPT_GEN_VAL",
            options = "/* DOPT_TABGEN_OPT */",
            uniqueConstraints =
                    @UniqueConstraint(
                            name = "DOPT_GEN_UQ",
                            columnNames = "DOPT_GEN_VAL",
                            options = "/* DOPT_GEN_UQ_OPT */"))
    private long id;

    @Column(name = "DOPT_NAME")
    private String name;

    @Column(name = "DOPT_CODE", nullable = false)
    private String code;

    @Column(name = "DOPT_EXTRA", table = "DOPT_OWNER_SEC")
    private String extra;

    @Column(name = "DOPT_SEC_CODE", table = "DOPT_OWNER_SEC", nullable = false)
    private String secondaryCode;

    @Column(name = "DOPT_PLAIN", table = "DOPT_OWNER_PLAIN")
    private String plain;

    @ManyToOne
    @JoinColumn(
            name = "DOPT_TARGET_ID",
            options = "/* DOPT_JOINCOL_OPT */",
            foreignKey = @ForeignKey(name = "DOPT_FK", options = "/* DOPT_FK_OPT */"))
    private DdlOptionsTarget target;

    @ManyToMany
    @JoinTable(
            name = "DOPT_JT",
            options = "/* DOPT_JOINTABLE_OPT */",
            joinColumns = @JoinColumn(name = "DOPT_JT_OWNER", nullable = false, options = "/* DOPT_JT_JOINCOL_OPT */"),
            inverseJoinColumns = @JoinColumn(name = "DOPT_JT_TARGET", nullable = false),
            foreignKey = @ForeignKey(name = "DOPT_JT_FK", options = "/* DOPT_JT_FK_OPT */"),
            uniqueConstraints =
                    @UniqueConstraint(
                            name = "DOPT_JT_UQ",
                            columnNames = {"DOPT_JT_OWNER", "DOPT_JT_TARGET"},
                            options = "/* DOPT_JT_UQ_OPT */"),
            indexes =
                    @Index(
                            name = "DOPT_JT_IDX",
                            columnList = "DOPT_JT_TARGET, DOPT_JT_OWNER",
                            options = "/* DOPT_JT_IDX_OPT */"))
    private List<DdlOptionsTarget> targets = new ArrayList<>();

    @ElementCollection
    @CollectionTable(
            name = "DOPT_CT",
            options = "/* DOPT_COLLTABLE_OPT */",
            joinColumns = @JoinColumn(name = "DOPT_CT_OWNER", nullable = false, options = "/* DOPT_CT_JOINCOL_OPT */"),
            uniqueConstraints =
                    @UniqueConstraint(
                            name = "DOPT_CT_UQ",
                            columnNames = {"DOPT_CT_OWNER", "DOPT_ORD"},
                            options = "/* DOPT_CT_UQ_OPT */"),
            indexes = @Index(name = "DOPT_CT_IDX", columnList = "DOPT_TAG", options = "/* DOPT_CT_IDX_OPT */"))
    @OrderColumn(name = "DOPT_ORD", nullable = false, options = "/* DOPT_ORDERCOL_OPT */")
    @Column(name = "DOPT_TAG")
    private List<String> tags = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "DOPT_MAP")
    @MapKeyColumn(name = "DOPT_MKEY", options = "/* DOPT_MAPKEYCOL_OPT */")
    @Column(name = "DOPT_PROP_VAL")
    private Map<String, String> props = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "DOPT_RANKS")
    @MapKeyJoinColumn(name = "DOPT_RANK_KEY", options = "/* DOPT_MAPKEYJOINCOL_OPT */")
    @Column(name = "DOPT_RANK_VAL")
    private Map<DdlOptionsTarget, String> ranks = new HashMap<>();

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getExtra() {
        return extra;
    }

    public void setExtra(String extra) {
        this.extra = extra;
    }

    public String getSecondaryCode() {
        return secondaryCode;
    }

    public void setSecondaryCode(String secondaryCode) {
        this.secondaryCode = secondaryCode;
    }

    public String getPlain() {
        return plain;
    }

    public void setPlain(String plain) {
        this.plain = plain;
    }

    public DdlOptionsTarget getTarget() {
        return target;
    }

    public void setTarget(DdlOptionsTarget target) {
        this.target = target;
    }

    public List<DdlOptionsTarget> getTargets() {
        return targets;
    }

    public List<String> getTags() {
        return tags;
    }

    public Map<String, String> getProps() {
        return props;
    }

    public Map<DdlOptionsTarget, String> getRanks() {
        return ranks;
    }
}
