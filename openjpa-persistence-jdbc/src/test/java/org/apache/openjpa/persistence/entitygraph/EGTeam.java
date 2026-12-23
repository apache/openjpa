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
package org.apache.openjpa.persistence.entitygraph;

import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKey;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Entity with map valued relations, one keyed by a basic type and one keyed by an entity, and a
 * relation to itself.
 */
@Entity
@Table(name = "EG_TEAM")
public class EGTeam {

    @Id
    private int id;

    private String name;

    @ManyToOne
    private EGTeam parent;

    @OneToMany
    @JoinTable(name = "EG_TEAM_MEMBERS")
    @MapKey(name = "lastName")
    private Map<String, EGEmployee> membersByName = new HashMap<>();

    @OneToMany
    @JoinTable(name = "EG_TEAM_LEADS")
    @MapKeyJoinColumn(name = "DEPT_ID")
    private Map<EGDepartment, EGEmployee> leadsByDepartment = new HashMap<>();

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public EGTeam getParent() {
        return parent;
    }

    public void setParent(EGTeam parent) {
        this.parent = parent;
    }

    public Map<String, EGEmployee> getMembersByName() {
        return membersByName;
    }

    public Map<EGDepartment, EGEmployee> getLeadsByDepartment() {
        return leadsByDepartment;
    }
}
