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

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "CR_SER_ITEM")
public class SerialItem {
    @Id
    private long id;

    private String label;

    private int price;

    @ManyToOne
    private SerialOwner owner;

    public SerialItem() {
    }

    public SerialItem(long id, String label, int price, SerialOwner owner) {
        this.id = id;
        this.label = label;
        this.price = price;
        this.owner = owner;
        owner.getItems().add(this);
    }

    public long getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public int getPrice() {
        return price;
    }

    public SerialOwner getOwner() {
        return owner;
    }
}
