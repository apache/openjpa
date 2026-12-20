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

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;

/**
 * Subclass of {@link XgEmployee} for the subclass-subgraph of an orm.xml named entity graph.
 */
@Entity
public class XgManager extends XgEmployee {
    @Basic(fetch = FetchType.LAZY)
    private String bonus;

    public XgManager() {
    }

    public XgManager(long id, String name, XgDepartment dept, String bonus) {
        super(id, name, dept);
        this.bonus = bonus;
    }

    public String getBonus() {
        return bonus;
    }
}
