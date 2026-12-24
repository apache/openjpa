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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Subgraph;
import jakarta.persistence.metamodel.Attribute;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Named entity graphs are immutable, createEntityGraph(String) returns a mutable deep copy.
 */
class TestNamedEntityGraphImmutability extends SingleEMFTestCase {

    private static final String GRAPH = "EGNamedEmp.dept";

    @BeforeEach
    public void setUp() {
        setUp(EGNamedEmp.class, EGNamedDept.class, CLEAR_TABLES);
    }

    @Test
    void namedGraphRejectsModification() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> named = em.getEntityGraph(GRAPH);
            assertThrows(IllegalStateException.class, () -> named.addAttributeNode("name"));
            assertThrows(IllegalStateException.class, () -> named.addAttributeNodes("name"));
            assertThrows(IllegalStateException.class, () -> named.addSubgraph("dept"));
            assertThrows(IllegalStateException.class, () -> named.addSubgraph("dept", EGNamedDept.class));
            assertThrows(IllegalStateException.class, () -> typed(named).addTreatedSubgraph(EGNamedEmp.class));
            assertThrows(IllegalStateException.class, () -> named.removeAttributeNode("dept"));
            assertThrows(
                    IllegalStateException.class,
                    () -> named.removeAttributeNodes(Attribute.PersistentAttributeType.MANY_TO_ONE));
            assertEquals(List.of("dept"), names(named.getAttributeNodes()));
        }
    }

    @Test
    void subgraphOfNamedGraphRejectsModification() {
        try (EntityManager em = emf.createEntityManager()) {
            Subgraph<?> sub = deptSubgraph(em.getEntityGraph(GRAPH));
            assertThrows(IllegalStateException.class, () -> sub.addAttributeNode("name"));
            assertThrows(IllegalStateException.class, () -> sub.removeAttributeNode("id"));
            assertEquals(List.of("id"), names(sub.getAttributeNodes()));
        }
    }

    @Test
    void namedGraphOfFactoryRejectsModification() {
        EntityGraph<? extends EGNamedEmp> named =
                emf.getNamedEntityGraphs(EGNamedEmp.class).get(GRAPH);
        assertThrows(IllegalStateException.class, () -> named.addAttributeNode("name"));
    }

    @Test
    void createEntityGraphReturnsMutableDeepCopy() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> copy = em.createEntityGraph(GRAPH);
            copy.addAttributeNode("name");
            Subgraph<?> copySub = deptSubgraph(copy);
            copySub.addAttributeNode("name");

            EntityGraph<?> named = em.getEntityGraph(GRAPH);
            Subgraph<?> namedSub = deptSubgraph(named);
            assertNotSame(namedSub, copySub);
            assertEquals(List.of("dept"), names(named.getAttributeNodes()));
            assertEquals(List.of("id"), names(namedSub.getAttributeNodes()));
            assertEquals(
                    List.of("id"),
                    names(deptSubgraph(em.createEntityGraph(GRAPH)).getAttributeNodes()));
        }
    }

    @Test
    void addNamedEntityGraphRegistersImmutableCopy() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGNamedEmp> graph = em.createEntityGraph(EGNamedEmp.class);
            Subgraph<EGNamedDept> sub = graph.addSubgraph("dept");
            sub.addAttributeNode("id");
            emf.addNamedEntityGraph("EGNamedEmp.added", graph);

            // the given graph stays mutable and does not share its subgraphs with the named graph
            sub.addAttributeNode("name");
            EntityGraph<?> named = em.getEntityGraph("EGNamedEmp.added");
            assertEquals(List.of("id"), names(deptSubgraph(named).getAttributeNodes()));
            assertThrows(IllegalStateException.class, () -> named.addAttributeNode("name"));
            assertThrows(IllegalStateException.class, () -> deptSubgraph(named).addAttributeNode("name"));
        }
    }

    @SuppressWarnings("unchecked")
    private static EntityGraph<EGNamedEmp> typed(EntityGraph<?> graph) {
        return (EntityGraph<EGNamedEmp>) graph;
    }

    static Subgraph<?> deptSubgraph(EntityGraph<?> graph) {
        AttributeNode<?> node = graph.getAttributeNode("dept");
        return (Subgraph<?>) node.getSubgraphs().get(EGNamedDept.class);
    }

    static List<String> names(List<AttributeNode<?>> nodes) {
        return nodes.stream().map(AttributeNode::getAttributeName).toList();
    }
}
