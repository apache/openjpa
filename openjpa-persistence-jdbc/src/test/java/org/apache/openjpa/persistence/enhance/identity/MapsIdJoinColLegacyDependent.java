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
package org.apache.openjpa.persistence.enhance.identity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

/**
 * Same mapping as {@link MapsIdJoinColDependent}, in its own tables, for the
 * column naming of releases before 4.3.0.
 */
@Entity
@Table(name = "MIJC_LEGACY_DEP")
public class MapsIdJoinColLegacyDependent {
    @EmbeddedId
    private MapsIdJoinColDependentId id;

    @MapsId("empPK")
    @ManyToOne
    private MapsIdJoinColLegacyEmployee emp;

    public MapsIdJoinColLegacyDependent() {
    }

    public MapsIdJoinColLegacyDependent(MapsIdJoinColDependentId id, MapsIdJoinColLegacyEmployee emp) {
        this.id = id;
        this.emp = emp;
    }

    public MapsIdJoinColDependentId getId() {
        return id;
    }

    public MapsIdJoinColLegacyEmployee getEmp() {
        return emp;
    }
}
