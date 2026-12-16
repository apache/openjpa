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

import jakarta.persistence.Entity;
import jakarta.persistence.EntityResult;
import jakarta.persistence.Id;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.Version;

/**
 * Versioned entity returned by native queries with an entity result whose
 * lock mode is optimistic.
 */
@NamedNativeQuery(
    name = "NativeQueryVersionedEntity.findAll",
    query = "SELECT id, name, revision FROM NativeQueryVersionedEntity",
    entities = @EntityResult(entityClass = NativeQueryVersionedEntity.class)
)
@NamedNativeQuery(
    name = "NativeQueryVersionedEntity.findOptimistic",
    query = "SELECT id, name, revision FROM NativeQueryVersionedEntity",
    entities = @EntityResult(
        entityClass = NativeQueryVersionedEntity.class,
        lockMode = LockModeType.OPTIMISTIC
    )
)
@Entity
public class NativeQueryVersionedEntity {

    @Id
    private long id;

    private String name;

    @Version
    private int revision;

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

    public int getRevision() {
        return revision;
    }
}
