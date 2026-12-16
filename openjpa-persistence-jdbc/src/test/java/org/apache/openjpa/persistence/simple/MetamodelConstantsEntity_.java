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

import jakarta.persistence.EntityGraph;
import jakarta.persistence.TypedQueryReference;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;
import jakarta.persistence.metamodel.StaticMetamodel;

/**
 * Hand-written canonical metamodel matching expected JPA 3.2 output
 * from AnnotationProcessor6, including EntityType and query constants.
 */
@StaticMetamodel(MetamodelConstantsEntity.class)
public class MetamodelConstantsEntity_ {
    public static volatile SingularAttribute<MetamodelConstantsEntity, Long> id;
    public static volatile SingularAttribute<MetamodelConstantsEntity, String> name;

    // JPA 3.2: EntityType constant
    public static volatile EntityType<MetamodelConstantsEntity> class_;

    // JPA 3.2: Named query constants
    public static final String QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_ALL =
        "MetamodelConstantsEntity.findAll";
    public static final String QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_BY_NAME =
        "MetamodelConstantsEntity.findByName";
    public static final String QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_NATIVE =
        "MetamodelConstantsEntity.findNative";

    // JPA 3.2: Result set mapping constants
    public static final String MAPPING_METAMODEL_CONSTANTS_ENTITY_RESULT_MAPPING =
        "MetamodelConstantsEntity.resultMapping";

    // JPA 3.2: Named entity graph constants
    public static final String GRAPH_METAMODEL_CONSTANTS_ENTITY_WITH_NAME =
        "MetamodelConstantsEntity.withName";

    // JPA 3.2: Named query references
    public static volatile TypedQueryReference<Object> _MetamodelConstantsEntity_findAll_;
    public static volatile TypedQueryReference<Object> _MetamodelConstantsEntity_findByName_;
    public static volatile TypedQueryReference<MetamodelConstantsEntity> _MetamodelConstantsEntity_findNative_;

    // JPA 3.2: Named entity graphs
    public static volatile EntityGraph<MetamodelConstantsEntity> _MetamodelConstantsEntity_withName;
}
