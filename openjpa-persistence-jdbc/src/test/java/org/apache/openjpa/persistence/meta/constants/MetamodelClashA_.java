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

@StaticMetamodel(MetamodelClashA.class)
public class MetamodelClashA_ {
    public static final String GRAPH_METAMODEL_CLASH_A = "MetamodelClashA";
    public static final String ID = "id";
    public static final String QUERY_METAMODEL_CLASH_FIND = "MetamodelClash.find";
    public static final String TITLE = "title";
    public static volatile EntityGraph<MetamodelClashA> _MetamodelClashA;
    public static volatile TypedQueryReference<Object> _MetamodelClash_find_;
    public static volatile EntityType<MetamodelClashA> class_;
    public static volatile SingularAttribute<MetamodelClashA, Long> id;
    public static volatile SingularAttribute<MetamodelClashA, String> title;
}
