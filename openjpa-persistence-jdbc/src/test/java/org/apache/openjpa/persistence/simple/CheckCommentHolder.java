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

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Entity embedding {@link CheckCommentAmount} twice, with the column of each
 * embedded instance overridden.
 */
@Entity
@Table(name = "CC_HOLDER")
public class CheckCommentHolder {

    @Id
    private long id;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "CC_AMOUNT_A"))
    private CheckCommentAmount first = new CheckCommentAmount();

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "CC_AMOUNT_B"))
    private CheckCommentAmount second = new CheckCommentAmount();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public CheckCommentAmount getFirst() {
        return first;
    }

    public CheckCommentAmount getSecond() {
        return second;
    }
}
