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

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Entity testing the JPA 3.2 check and comment members of @Table and @Column.
 */
@Entity
@Table(
        name = "CC_ITEM",
        check = {
            @CheckConstraint(name = "CC_ITEM_MIN_CHK", constraint = "CC_AMOUNT >= 0"),
            @CheckConstraint(name = "CC_ITEM_NOT13_CHK", constraint = "CC_AMOUNT <> 13")
        },
        comment = "CC table comment")
public class CheckCommentEntity {

    @Id
    private long id;

    @Column(
            name = "CC_AMOUNT",
            check = {
                @CheckConstraint(name = "CC_AMOUNT_MAX_CHK", constraint = "CC_AMOUNT < 1000"),
                @CheckConstraint(name = "CC_AMOUNT_NOT500_CHK", constraint = "CC_AMOUNT <> 500")
            },
            comment = "CC column comment")
    private int amount;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }
}
