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
package org.apache.openjpa.persistence.batch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The generated field is not the id. It is unique because MySQL needs a key for such a column.
 */
@Entity
@Table(name = "BATCH_IDENT_FIELD")
public class IdentityFieldEntity {

    @Id
    private int id;

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "GEN_VAL", unique = true)
    private int generated;

    protected IdentityFieldEntity() {}

    public IdentityFieldEntity(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public int getGenerated() {
        return generated;
    }
}
