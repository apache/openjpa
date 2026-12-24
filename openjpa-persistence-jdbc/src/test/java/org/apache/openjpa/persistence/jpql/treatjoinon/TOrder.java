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
package org.apache.openjpa.persistence.jpql.treatjoinon;

import java.util.ArrayList;
import java.util.Collection;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "TORDER")
public class TOrder {
    @Id
    @GeneratedValue
    private long id;

    @OneToMany(mappedBy = "order")
    private Collection<TLineItem> lineItems = new ArrayList<>();

    @ManyToMany
    private Collection<TProduct> products = new ArrayList<>();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public Collection<TLineItem> getLineItems() {
        return lineItems;
    }

    public void setLineItems(Collection<TLineItem> lineItems) {
        this.lineItems = lineItems;
    }

    public Collection<TProduct> getProducts() {
        return products;
    }

    public void setProducts(Collection<TProduct> products) {
        this.products = products;
    }
}
