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
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

/**
 * Element type of the lazy {@code FgOrder.items} collection. Both basic attributes are implicitly in the
 * default fetch group, so it can show whether the entities referenced by a graphed collection keep their
 * default fetch group when the graph names no subgraph for that collection.
 * <p>
 * Joined inheritance, so that its subclass {@link FgWeightedItem} lives in its own table and is reached through
 * a subclass join rather than through a column of this table.
 */
@Entity
@Table(name = "FG_ITEMS")
@Inheritance(strategy = InheritanceType.JOINED)
public class FgItem {

    @Id
    private int id;

    private String sku;

    private int quantity;

    public FgItem() {}

    public FgItem(int id, String sku, int quantity) {
        this.id = id;
        this.sku = sku;
        this.quantity = quantity;
    }

    public int getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public int getQuantity() {
        return quantity;
    }
}
