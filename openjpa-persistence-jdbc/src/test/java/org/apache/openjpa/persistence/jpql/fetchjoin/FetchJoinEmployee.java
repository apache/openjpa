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

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class FetchJoinEmployee {
    @Id
    private int id;

    private String lastName;

    @ManyToOne
    private FetchJoinDepartment department;

    public FetchJoinEmployee() {
    }

    public FetchJoinEmployee(int id, String lastName, FetchJoinDepartment department) {
        this.id = id;
        this.lastName = lastName;
        this.department = department;
        department.getEmployeesByLastName().put(lastName, this);
        department.getEmployeeList().add(this);
        department.getEmployeeSet().add(this);
    }

    public int getId() {
        return id;
    }

    public String getLastName() {
        return lastName;
    }

    public FetchJoinDepartment getDepartment() {
        return department;
    }
}
