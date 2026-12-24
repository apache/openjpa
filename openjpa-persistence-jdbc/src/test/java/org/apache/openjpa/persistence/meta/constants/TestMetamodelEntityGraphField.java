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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManagerFactory;

import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * The EntityGraph field of the metamodel holds the graph the factory hands out, also if the
 * named entity graphs are used before the metamodel.
 */
class TestMetamodelEntityGraphField extends AbstractPersistenceTestCase {

    @Test
    void entityGraphFieldIsPopulatedWhenGraphsAreUsedFirst() {
        try (EntityManagerFactory emf =
                createEMF(MetamodelBase.class, MetamodelItem.class, MetamodelAddress.class, MetamodelDual.class)) {
            EntityGraph<?> graph = emf.getNamedEntityGraphs(MetamodelItem.class).get("MetamodelItem.withTags");
            assertNotNull(graph);
            assertSame(graph, MetamodelItem_._MetamodelItem_withTags);
            assertSame(graph, emf.getNamedEntityGraphs(MetamodelItem.class).get("MetamodelItem.withTags"));
        }
    }
}
