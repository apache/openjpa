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
package org.apache.openjpa.persistence.criteria;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "CR_SER_OWNER")
public class SerialOwner {
    @Id
    private long id;

    private String name;

    private int rank;

    @Embedded
    private SerialAddress address;

    @OneToMany(mappedBy = "owner")
    private List<SerialItem> items = new ArrayList<>();

    public SerialOwner() {
    }

    public SerialOwner(long id, String name, int rank, String city) {
        this.id = id;
        this.name = name;
        this.rank = rank;
        this.address = new SerialAddress(city);
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getRank() {
        return rank;
    }

    public SerialAddress getAddress() {
        return address;
    }

    public List<SerialItem> getItems() {
        return items;
    }
}
