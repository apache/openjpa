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
package org.apache.openjpa.persistence.simple;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Employee entity with a plain, insertable and updatable {@code @JoinColumn}
 * and the default cascade of {@code @ManyToOne} (i.e. no cascade), used to
 * verify how a flush reacts to a transient versus a detached reference.
 */
@Entity
@Table(name = "TRNSREF_EMP")
public class UnenhancedNCEmployee implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String lastName;
    private UnenhancedNCDepartment department;
    private UnenhancedNCAssignedDepartment assignedDepartment;

    public UnenhancedNCEmployee() {}

    public UnenhancedNCEmployee(Long id, String lastName) {
        this.id = id;
        this.lastName = lastName;
    }

    @Id
    @Column(name = "ID")
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    @Column(name = "LASTNAME")
    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    @ManyToOne
    @JoinColumn(name = "FK_DEPT")
    public UnenhancedNCDepartment getDepartment() {
        return department;
    }

    public void setDepartment(UnenhancedNCDepartment department) {
        this.department = department;
    }

    @ManyToOne
    @JoinColumn(name = "FK_ADEPT")
    public UnenhancedNCAssignedDepartment getAssignedDepartment() {
        return assignedDepartment;
    }

    public void setAssignedDepartment(UnenhancedNCAssignedDepartment assignedDepartment) {
        this.assignedDepartment = assignedDepartment;
    }
}
