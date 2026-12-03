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

import jakarta.persistence.EntityGraph;
import jakarta.persistence.TypedQueryReference;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;
import jakarta.persistence.metamodel.StaticMetamodel;

/**
 * Metamodel in the shape of the Hibernate 7 processor output.
 */
@StaticMetamodel(MetamodelBook.class)
public abstract class MetamodelBook_ {
    public static final String ID = "id";
    public static final String TITLE = "title";
    public static final String QUERY_METAMODEL_BOOK_ALL = "MetamodelBook.all";
    public static final String GRAPH_METAMODEL_BOOK_GRAPH = "MetamodelBook.graph";

    public static volatile EntityType<MetamodelBook> class_;
    public static volatile SingularAttribute<MetamodelBook, Long> id;
    public static volatile SingularAttribute<MetamodelBook, String> title;
    public static volatile TypedQueryReference<MetamodelBook> _MetamodelBook_all_;
    public static volatile EntityGraph<MetamodelBook> _MetamodelBook_graph;
}
