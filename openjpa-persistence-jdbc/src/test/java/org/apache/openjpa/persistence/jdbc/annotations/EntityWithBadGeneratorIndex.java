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
package org.apache.openjpa.persistence.jdbc.annotations;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.TableGenerator;

/**
 * Declares an index on a column that the table generator table does not have.
 */
@Entity
@Table(name = "IDX_BAD_GEN_OWNER")
public class EntityWithBadGeneratorIndex {
    @Id
    @GeneratedValue(strategy = GenerationType.TABLE, generator = "IdxBadGen")
    @TableGenerator(
            name = "IdxBadGen",
            table = "IDX_BAD_GEN",
            pkColumnName = "GEN_NAME",
            valueColumnName = "GEN_VAL",
            indexes = @Index(name = "IDX_BAD_GEN_COL", columnList = "NO_SUCH_COL"))
    private long id;

    public long getId() {
        return id;
    }
}
