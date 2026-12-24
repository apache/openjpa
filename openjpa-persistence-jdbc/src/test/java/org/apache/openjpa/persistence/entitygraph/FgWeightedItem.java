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

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Subclass of {@link FgItem} adding eagerly fetched state, reaching the subclass table through a join because
 * {@link FgItem} uses joined inheritance. This mirrors the worked example the specification gives of a fetch
 * graph: a subclass whose extra attributes are eagerly fetched.
 * <p>
 * Both additions matter and they are not redundant. {@code note} is a basic attribute and is never selected on
 * its own statement, so leaving it out falls out of the ordinary fetch group check. {@code approver} is a
 * relation with a foreign key on the base table, which makes it selectable in a second part of the read even
 * when the fetch group says no -- that is the case where an eagerly declared attribute can slip past a fetch
 * graph, and the reason it is declared eager rather than left to the default.
 */
@Entity
@Table(name = "FG_WEIGHTED_ITEMS")
public class FgWeightedItem extends FgItem {

    @Basic(fetch = FetchType.EAGER)
    private String note;

    @ManyToOne(fetch = FetchType.EAGER)
    private FgCustomer approver;

    public FgWeightedItem() {}

    public FgWeightedItem(int id, String sku, int quantity, String note) {
        super(id, sku, quantity);
        this.note = note;
    }

    public FgWeightedItem(int id, String sku, int quantity, String note, FgCustomer approver) {
        this(id, sku, quantity, note);
        this.approver = approver;
    }

    public String getNote() {
        return note;
    }

    public FgCustomer getApprover() {
        return approver;
    }
}
