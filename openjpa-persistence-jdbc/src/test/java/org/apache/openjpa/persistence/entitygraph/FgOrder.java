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

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.NamedAttributeNode;
import jakarta.persistence.NamedEntityGraph;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Root type for the fetch graph tests. It reaches {@link FgCustomer} along two distinct paths so that the two
 * ways an entity graph treats a relation can be observed side by side within one graph, on two different
 * instances of the same type: a relation the graph gives a subgraph for, and a relation it names without one.
 */
@Entity
@Table(name = "FG_ORDERS")
@NamedEntityGraph(name = "fgOrderReferenceOnly", attributeNodes = @NamedAttributeNode("reference"))
public class FgOrder {

    @Id
    private int id;

    private String reference;

    private String comment;

    @ManyToOne
    @JoinColumn(name = "PRIMARY_CUSTOMER")
    private FgCustomer primary;

    @ManyToOne
    @JoinColumn(name = "SECONDARY_CUSTOMER")
    private FgCustomer secondary;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    private List<FgItem> items = new ArrayList<>();

    public FgOrder() {}

    public FgOrder(int id, String reference, String comment) {
        this.id = id;
        this.reference = reference;
        this.comment = comment;
    }

    public int getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public String getComment() {
        return comment;
    }

    public FgCustomer getPrimary() {
        return primary;
    }

    public void setPrimary(FgCustomer primary) {
        this.primary = primary;
    }

    public FgCustomer getSecondary() {
        return secondary;
    }

    public void setSecondary(FgCustomer secondary) {
        this.secondary = secondary;
    }

    public List<FgItem> getItems() {
        return items;
    }
}
