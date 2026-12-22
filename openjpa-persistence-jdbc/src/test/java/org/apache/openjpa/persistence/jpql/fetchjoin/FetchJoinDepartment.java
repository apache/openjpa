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
package org.apache.openjpa.persistence.jpql.fetchjoin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.MapKey;
import jakarta.persistence.OneToMany;

/**
 * Owner of a map-, a list- and a set-valued one-to-many over the same
 * inverse relationship.
 */
@Entity
public class FetchJoinDepartment {
    @Id
    private int id;

    @OneToMany(mappedBy = "department")
    @MapKey(name = "lastName")
    private Map<String, FetchJoinEmployee> employeesByLastName = new HashMap<>();

    @OneToMany(mappedBy = "department")
    private List<FetchJoinEmployee> employeeList = new ArrayList<>();

    @OneToMany(mappedBy = "department")
    private Set<FetchJoinEmployee> employeeSet = new HashSet<>();

    public FetchJoinDepartment() {
    }

    public FetchJoinDepartment(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public Map<String, FetchJoinEmployee> getEmployeesByLastName() {
        return employeesByLastName;
    }

    public List<FetchJoinEmployee> getEmployeeList() {
        return employeeList;
    }

    public Set<FetchJoinEmployee> getEmployeeSet() {
        return employeeSet;
    }
}
