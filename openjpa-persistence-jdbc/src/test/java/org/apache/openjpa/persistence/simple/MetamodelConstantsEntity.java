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

import jakarta.persistence.ColumnResult;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.NamedAttributeNode;
import jakarta.persistence.NamedEntityGraph;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.SqlResultSetMapping;

@Entity
@SqlResultSetMapping(name = "MetamodelConstantsEntity.resultMapping", columns = @ColumnResult(name = "name"))
@NamedQueries({
    @NamedQuery(name = "MetamodelConstantsEntity.findAll", query = "SELECT e FROM MetamodelConstantsEntity e"),
    @NamedQuery(
            name = "MetamodelConstantsEntity.findByName",
            query = "SELECT e FROM MetamodelConstantsEntity e WHERE e.name = :name")
})
@NamedNativeQuery(
        name = "MetamodelConstantsEntity.findNative",
        query = "SELECT * FROM MetamodelConstantsEntity",
        resultClass = MetamodelConstantsEntity.class)
@NamedEntityGraph(name = "MetamodelConstantsEntity.withName", attributeNodes = @NamedAttributeNode("name"))
public class MetamodelConstantsEntity {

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
