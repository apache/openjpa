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
package org.apache.openjpa.persistence.meta.constants;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.ColumnResult;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.NamedAttributeNode;
import jakarta.persistence.NamedEntityGraph;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.SqlResultSetMapping;

@Entity
@NamedQueries({
    @NamedQuery(
            name = "MetamodelItem.byName",
            query = "SELECT i FROM MetamodelItem i WHERE i.name = :name",
            resultClass = MetamodelItem.class),
    @NamedQuery(name = "MetamodelItem.all", query = "SELECT i FROM MetamodelItem i")
})
@NamedNativeQuery(
        name = "MetamodelItem.native",
        query = "SELECT NAME FROM MetamodelItem",
        resultSetMapping = "MetamodelItem.names")
@SqlResultSetMapping(name = "MetamodelItem.names", columns = @ColumnResult(name = "NAME"))
@NamedEntityGraph(name = "MetamodelItem.withTags", attributeNodes = @NamedAttributeNode("tags"))
public class MetamodelItem extends MetamodelBase {
    private String name;

    @Embedded
    private MetamodelAddress address;

    @ElementCollection
    private List<String> tags = new ArrayList<>();

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MetamodelAddress getAddress() {
        return address;
    }

    public void setAddress(MetamodelAddress address) {
        this.address = address;
    }

    public List<String> getTags() {
        return tags;
    }
}
