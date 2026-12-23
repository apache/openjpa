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

import java.math.BigDecimal;

import jakarta.persistence.ColumnResult;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityResult;
import jakarta.persistence.FieldResult;
import jakarta.persistence.Id;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.SqlResultSetMapping;

/**
 * Entity with JPA 3.2 inline result set mapping on @NamedNativeQuery.
 */
@NamedNativeQuery(
        name = "NativeQueryResultEntity.findAll",
        query = "SELECT id, name FROM NativeQueryResultEntity",
        entities =
                @EntityResult(
                        entityClass = NativeQueryResultEntity.class,
                        fields = {@FieldResult(name = "id", column = "id"), @FieldResult(name = "name", column = "name")
                        }))
@NamedNativeQuery(
        name = "NativeQueryResultEntity.findNames",
        query = "SELECT name FROM NativeQueryResultEntity",
        columns = @ColumnResult(name = "name"))
@NamedNativeQuery(
        name = "NativeQueryResultEntity.findLocked",
        query = "SELECT id, name FROM NativeQueryResultEntity WHERE id = 1",
        entities =
                @EntityResult(entityClass = NativeQueryResultEntity.class, lockMode = LockModeType.PESSIMISTIC_WRITE))
@NamedNativeQuery(
        name = "NativeQueryResultEntity.findUnlocked",
        query = "SELECT id, name FROM NativeQueryResultEntity WHERE id = 1",
        entities = @EntityResult(entityClass = NativeQueryResultEntity.class, lockMode = LockModeType.NONE))
@NamedNativeQuery(
        name = "NativeQueryResultEntity.findTypedColumns",
        query = "SELECT id, name FROM NativeQueryResultEntity WHERE id = 1",
        columns = {
            @ColumnResult(name = "id", type = BigDecimal.class),
            @ColumnResult(name = "name", type = String.class)
        })
@NamedNativeQuery(
        name = "NativeQueryResultEntity.findTypedIds",
        query = "SELECT id FROM NativeQueryResultEntity",
        columns = @ColumnResult(name = "id", type = Integer.class))
@SqlResultSetMapping(
        name = "NativeQueryResultEntity.lockedWithTypedId",
        entities =
                @EntityResult(entityClass = NativeQueryResultEntity.class, lockMode = LockModeType.PESSIMISTIC_WRITE),
        columns = @ColumnResult(name = "id", type = Integer.class))
@Entity
public class NativeQueryResultEntity {

    @Id
    private long id;

    private String name;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
