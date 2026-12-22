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
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;

@Entity
public class PathFormSpecialDept extends PathFormDept {
    private String special;

    @ManyToOne
    private PathFormEmployee head;

    @ManyToMany
    private List<PathFormEmployee> members = new ArrayList<>();

    public PathFormSpecialDept() {
    }

    public PathFormSpecialDept(int id, String name, String special) {
        super(id, name);
        this.special = special;
    }

    public String getSpecial() {
        return special;
    }

    public PathFormEmployee getHead() {
        return head;
    }

    public void setHead(PathFormEmployee head) {
        this.head = head;
    }

    public List<PathFormEmployee> getMembers() {
        return members;
    }
}
