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
package org.apache.openjpa.persistence.jpql.pathforms;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

@Entity
public class PathFormEmployee {
    @Id
    private int id;

    private String name;

    @ManyToOne
    private PathFormDept dept;

    @OneToMany
    private List<PathFormProject> projects = new ArrayList<>();

    @ElementCollection
    private Map<String, String> phones = new HashMap<>();

    public PathFormEmployee() {
    }

    public PathFormEmployee(int id, String name, PathFormDept dept) {
        this.id = id;
        this.name = name;
        this.dept = dept;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public PathFormDept getDept() {
        return dept;
    }

    public List<PathFormProject> getProjects() {
        return projects;
    }

    public Map<String, String> getPhones() {
        return phones;
    }
}
