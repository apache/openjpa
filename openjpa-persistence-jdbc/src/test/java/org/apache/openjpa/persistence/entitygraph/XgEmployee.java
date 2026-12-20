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

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.NamedAttributeNode;
import jakarta.persistence.NamedEntityGraph;

/**
 * Entity with named entity graphs declared both by annotation and in orm.xml.
 */
@Entity
@NamedEntityGraph(name = "XgEmployee.annotated", attributeNodes = @NamedAttributeNode("name"))
@NamedEntityGraph(name = "XgEmployee.override", attributeNodes = @NamedAttributeNode("name"))
public class XgEmployee {
    @Id
    private long id;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    private XgDepartment dept;

    public XgEmployee() {
    }

    public XgEmployee(long id, String name, XgDepartment dept) {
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

    public XgDepartment getDept() {
        return dept;
    }
}
