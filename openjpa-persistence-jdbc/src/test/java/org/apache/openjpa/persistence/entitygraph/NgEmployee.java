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
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.NamedAttributeNode;
import jakarta.persistence.NamedEntityGraph;
import jakarta.persistence.NamedSubgraph;

@Entity
@NamedEntityGraph(name = "NgEmployee.all", includeAllAttributes = true)
@NamedEntityGraph(
        name = "NgEmployee.nested",
        attributeNodes = @NamedAttributeNode(value = "dept", subgraph = "d"),
        subgraphs = {
            @NamedSubgraph(name = "d", attributeNodes = @NamedAttributeNode(value = "company", subgraph = "c")),
            @NamedSubgraph(name = "c", type = NgCompany.class, attributeNodes = @NamedAttributeNode("address"))
        })
@NamedEntityGraph(
        name = "NgEmployee.sub",
        subclassSubgraphs =
                @NamedSubgraph(name = "m", type = NgManager.class, attributeNodes = @NamedAttributeNode("bonus")))
public class NgEmployee {
    @Id
    private long id;

    @Basic(fetch = FetchType.LAZY)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    private NgDepartment dept;

    public NgEmployee() {}

    public NgEmployee(long id, String name, NgDepartment dept) {
        this.id = id;
        this.name = name;
        this.dept = dept;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public NgDepartment getDept() {
        return dept;
    }
}
