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
package org.apache.openjpa.persistence.entitygraph;

import static org.apache.openjpa.persistence.entitygraph.TestNamedEntityGraphImmutability.deptSubgraph;
import static org.apache.openjpa.persistence.entitygraph.TestNamedEntityGraphImmutability.names;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Named entity graphs stay modifiable with ImmutableNamedEntityGraphs=false.
 */
class TestMutableNamedEntityGraphCompatibility extends SingleEMFTestCase {

    private static final String GRAPH = "EGNamedEmp.dept";

    @BeforeEach
    public void setUp() {
        setUp(
                EGNamedEmp.class,
                EGNamedDept.class,
                CLEAR_TABLES,
                "openjpa.Compatibility",
                "ImmutableNamedEntityGraphs=false");
    }

    @Test
    void namedGraphIsModifiable() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> named = em.getEntityGraph(GRAPH);
            named.addAttributeNode("name");
            deptSubgraph(named).addAttributeNode("name");

            EntityGraph<?> again = em.getEntityGraph(GRAPH);
            assertEquals(List.of("dept", "name"), names(again.getAttributeNodes()));
            assertEquals(List.of("id", "name"), names(deptSubgraph(again).getAttributeNodes()));
        }
    }

    @Test
    void createEntityGraphReturnsDeepCopy() {
        try (EntityManager em = emf.createEntityManager()) {
            deptSubgraph(em.createEntityGraph(GRAPH)).addAttributeNode("name");
            assertEquals(
                    List.of("id"), names(deptSubgraph(em.getEntityGraph(GRAPH)).getAttributeNodes()));
        }
    }
}
