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
package org.apache.openjpa.persistence.jdbc.xml;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;

/**
 * Entity whose tables, indexes and foreign keys are declared in a mapping file.
 */
@Entity
public class ForeignKeyOwner {

    @Id
    private long id;

    private String code;

    @ManyToOne
    private ForeignKeyTarget parent;

    @ManyToMany
    private Set<ForeignKeyTarget> targets = new HashSet<>();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public ForeignKeyTarget getParent() {
        return parent;
    }

    public void setParent(ForeignKeyTarget parent) {
        this.parent = parent;
    }

    public Set<ForeignKeyTarget> getTargets() {
        return targets;
    }

    public void setTargets(Set<ForeignKeyTarget> targets) {
        this.targets = targets;
    }
}
