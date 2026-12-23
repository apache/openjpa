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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Subgraph;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.Metamodel;

import org.apache.openjpa.persistence.relations.TargetedIFaceRelationParent;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for EntityGraph API (JPA 2.1 / 3.2).
 * Mirrors the TCK EntityGraph tests.
 */
class TestEntityGraph extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                EGEmployee.class,
                EGEmployee2.class,
                EGEmployee3.class,
                EGDepartment.class,
                EGTeam.class,
                TargetedIFaceRelationParent.class,
                CLEAR_TABLES);
    }

    /**
     * Test addAttributeNodes(String...) and getAttributeNodes().
     * Mirrors TCK addAttributeNodesStringArrayTest.
     */
    @Test
    void addAttributeNodesString() {
        EntityManager em = emf.createEntityManager();
        try {
            EntityGraph<EGEmployee> eg = em.createEntityGraph(EGEmployee.class);
            eg.addAttributeNodes("firstName", "lastName");

            List<AttributeNode<?>> nodes = eg.getAttributeNodes();
            List<String> names = new ArrayList<>();
            for (AttributeNode<?> n : nodes) {
                names.add(n.getAttributeName());
            }

            assertTrue(names.contains("firstName"));
            assertTrue(names.contains("lastName"));
            assertEquals(2, names.size());
        } finally {
            em.close();
        }
    }

    /**
     * Test that addAttributeNodes with invalid name throws IAE.
     * Mirrors TCK addAttributeNodesStringArrayIllegalArgumentExceptionTest.
     */
    @Test
    void addAttributeNodesStringIAE() {
        EntityManager em = emf.createEntityManager();
        try {
            EntityGraph<EGEmployee2> eg = em.createEntityGraph(EGEmployee2.class);
            try {
                eg.addAttributeNodes("doesnotexist");
                fail("Expected IllegalArgumentException");
            } catch (IllegalArgumentException e) {
                // expected
            }
        } finally {
            em.close();
        }
    }

    /**
     * Test addAttributeNodes(Attribute...) using metamodel.
     * Mirrors TCK addAttributeNodesAttributeArrayTest.
     */
    @SuppressWarnings("unchecked")
    @Test
    void addAttributeNodesAttribute() {
        EntityManager em = emf.createEntityManager();
        try {
            Metamodel mm = em.getMetamodel();
            ManagedType<EGEmployee> mt = mm.managedType(EGEmployee.class);

            Attribute<? super EGEmployee, ?> fnAttr = mt.getDeclaredAttribute("firstName");
            Attribute<? super EGEmployee, ?> lnAttr = mt.getDeclaredAttribute("lastName");

            EntityGraph<EGEmployee> eg = em.createEntityGraph(EGEmployee.class);
            eg.addAttributeNodes(fnAttr, lnAttr);

            List<AttributeNode<?>> nodes = eg.getAttributeNodes();
            List<String> names = new ArrayList<>();
            for (AttributeNode<?> n : nodes) {
                names.add(n.getAttributeName());
            }

            assertTrue(names.contains("firstName"));
            assertTrue(names.contains("lastName"));
            assertEquals(2, names.size());
        } finally {
            em.close();
        }
    }

    /**
     * Test createEntityGraph(String) for named graph and unknown name.
     * Mirrors TCK createEntityGraphStringTest.
     */
    @Test
    void createEntityGraphString() {
        EntityManager em = emf.createEntityManager();
        try {
            // known named graph should return non-null
            EntityGraph<?> eg = em.createEntityGraph("first_last_graph");
            assertNotNull(eg, "Expected non-null EntityGraph for known name");

            // unknown name should return null
            EntityGraph<?> eg2 = em.createEntityGraph("doesnotexist");
            assertNull(eg2, "Expected null for unknown graph name");
        } finally {
            em.close();
        }
    }

    /**
     * Test getEntityGraph(String).
     * Mirrors TCK getEntityGraphStringTest and entityGraphGetNameTest.
     */
    @Test
    void getEntityGraphString() {
        EntityManager em = emf.createEntityManager();
        try {
            EntityGraph<?> eg = em.getEntityGraph("first_last_graph");
            assertNotNull(eg);
            assertEquals("first_last_graph", eg.getName());
        } finally {
            em.close();
        }
    }

    /**
     * Test getEntityGraph with unknown name throws IAE.
     * Mirrors TCK getEntityGraphStringIllegalArgumentExceptionTest.
     */
    @Test
    void getEntityGraphStringIAE() {
        EntityManager em = emf.createEntityManager();
        try {
            try {
                em.getEntityGraph("doesnotexist");
                fail("Expected IllegalArgumentException");
            } catch (IllegalArgumentException e) {
                // expected
            }
        } finally {
            em.close();
        }
    }

    /**
     * Test unnamed @NamedEntityGraph defaults to entity name.
     * Mirrors TCK entityGraphGetNameNoNameExistsTest.
     */
    @Test
    void nameDefaultsToEntityName() {
        EntityManager em = emf.createEntityManager();
        try {
            List<EntityGraph<? super EGEmployee2>> egs = em.getEntityGraphs(EGEmployee2.class);
            assertEquals(1, egs.size(), "Expected 1 named entity graph");
            assertEquals("EGEmployee2", egs.get(0).getName());
        } finally {
            em.close();
        }
    }

    /**
     * Test createEntityGraph(Class) returns graph with null name.
     * Mirrors TCK getNameTest.
     */
    @Test
    void createEntityGraphClassName() {
        EntityManager em = emf.createEntityManager();
        try {
            EntityGraph<EGEmployee2> eg = em.createEntityGraph(EGEmployee2.class);
            assertNull(eg.getName(), "Name should be null for dynamically created graph");
        } finally {
            em.close();
        }
    }

    /**
     * Test getEntityGraphs(Class) returns all named graphs.
     * Mirrors TCK getEntityGraphsClassTest.
     */
    @Test
    void getEntityGraphsClass() {
        EntityManager em = emf.createEntityManager();
        try {
            List<EntityGraph<? super EGEmployee3>> egs = em.getEntityGraphs(EGEmployee3.class);

            List<String> names = new ArrayList<>();
            for (EntityGraph<?> eg : egs) {
                names.add(eg.getName());
            }

            assertTrue(names.contains("first_last_graph"));
            assertTrue(names.contains("last_salary_graph"));
            assertTrue(names.contains("lastname_department_subgraphs"));
            assertEquals(3, names.size());
        } finally {
            em.close();
        }
    }

    /**
     * Test getEntityGraphs with non-entity class throws IAE.
     * Mirrors TCK getEntityGraphsClassIllegalArgumentExceptionTest.
     */
    @Test
    void getEntityGraphsClassIAE() {
        EntityManager em = emf.createEntityManager();
        try {
            try {
                em.getEntityGraphs(TestEntityGraph.class);
                fail("Expected IllegalArgumentException for non-entity class");
            } catch (IllegalArgumentException e) {
                // expected
            }
        } finally {
            em.close();
        }
    }

    /**
     * Test addNamedEntityGraph via EMF, then retrieve, then override.
     * Mirrors TCK addNamedEntityGraphStringEntityGraphTest.
     */
    @Test
    void addNamedEntityGraph() {
        EntityManager em = emf.createEntityManager();
        try {
            String graphName = "new_named_entity_graph";

            // add named graph
            EntityGraph<EGEmployee> eg = em.createEntityGraph(EGEmployee.class);
            eg.addAttributeNodes("id");
            em.getEntityManagerFactory().addNamedEntityGraph(graphName, eg);

            // retrieve and verify
            EntityGraph<?> eg2 = em.getEntityGraph(graphName);
            assertNotNull(eg2);
            assertEquals(graphName, eg2.getName());

            List<AttributeNode<?>> nodes = eg2.getAttributeNodes();
            assertEquals(1, nodes.size());
            assertEquals("id", nodes.get(0).getAttributeName());

            // override
            EntityGraph<EGEmployee> eg3 = em.createEntityGraph(EGEmployee.class);
            eg3.addAttributeNodes("lastName");
            em.getEntityManagerFactory().addNamedEntityGraph(graphName, eg3);

            EntityGraph<?> eg4 = em.getEntityGraph(graphName);
            assertNotNull(eg4);
            assertEquals(graphName, eg4.getName());
            List<AttributeNode<?>> nodes2 = eg4.getAttributeNodes();
            assertEquals(1, nodes2.size());
            assertEquals("lastName", nodes2.get(0).getAttributeName());
        } finally {
            em.close();
        }
    }

    /**
     * Test annotation-parsed graph nodes.
     * Mirrors TCK annotationsTest.
     */
    @Test
    void annotationAttributeNodes() {
        EntityManager em = emf.createEntityManager();
        try {
            EntityGraph<?> eg = em.getEntityGraph("last_salary_graph");
            assertNotNull(eg);

            List<AttributeNode<?>> nodes = eg.getAttributeNodes();
            List<String> names = new ArrayList<>();
            for (AttributeNode<?> n : nodes) {
                names.add(n.getAttributeName());
            }

            assertTrue(names.contains("lastName"));
            assertTrue(names.contains("salary"));
            assertEquals(2, names.size());
        } finally {
            em.close();
        }
    }

    /**
     * Subgraphs added by attribute name use the element or key type of a plural attribute.
     */
    @Test
    void addSubgraphByNameUsesElementAndKeyType() {
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    EGEmployee.class,
                    em.createEntityGraph(EGDepartment.class)
                            .addSubgraph("employees")
                            .getClassType());
            assertEquals(
                    EGEmployee.class,
                    em.createEntityGraph(EGDepartment.class)
                            .addElementSubgraph("employees")
                            .getClassType());
            assertEquals(
                    EGEmployee.class,
                    em.createEntityGraph(EGTeam.class)
                            .addElementSubgraph("membersByName")
                            .getClassType());
            assertEquals(
                    EGDepartment.class,
                    em.createEntityGraph(EGTeam.class)
                            .addKeySubgraph("leadsByDepartment")
                            .getClassType());

            EntityGraph<EGDepartment> eg = em.createEntityGraph(EGDepartment.class);
            Subgraph<EGEmployee> employees = eg.addSubgraph("employees");
            employees.addAttributeNodes("firstName");
            Subgraph<EGDepartment> department = employees.addSubgraph("department");
            assertEquals(EGDepartment.class, department.getClassType());
            assertEquals(
                    EGEmployee.class, department.addElementSubgraph("employees").getClassType());
            assertEquals(EGEmployee.class, department.addSubgraph("employees").getClassType());

            Subgraph<EGEmployee> members = em.createEntityGraph(EGTeam.class).addElementSubgraph("membersByName");
            assertEquals(EGDepartment.class, members.addSubgraph("department").getClassType());
        }
    }

    /**
     * Subgraphs added by metamodel attribute use the element or key type of a plural attribute.
     */
    @Test
    void addSubgraphByAttributeUsesElementAndKeyType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityType<EGDepartment> dept = em.getMetamodel().entity(EGDepartment.class);
            EntityType<EGTeam> team = em.getMetamodel().entity(EGTeam.class);
            EntityType<EGEmployee> emp = em.getMetamodel().entity(EGEmployee.class);

            EntityGraph<EGDepartment> eg = em.createEntityGraph(EGDepartment.class);
            assertEquals(
                    EGEmployee.class, eg.addSubgraph(dept.getList("employees")).getClassType());
            assertEquals(
                    EGEmployee.class,
                    eg.addElementSubgraph(dept.getList("employees", EGEmployee.class))
                            .getClassType());
            assertEquals(
                    EGDepartment.class,
                    em.createEntityGraph(EGTeam.class)
                            .addMapKeySubgraph(team.getMap("leadsByDepartment", EGDepartment.class, EGEmployee.class))
                            .getClassType());

            Subgraph<EGEmployee> employees =
                    em.createEntityGraph(EGDepartment.class).addElementSubgraph("employees");
            Subgraph<EGDepartment> department =
                    employees.addSubgraph(emp.getSingularAttribute("department", EGDepartment.class));
            assertEquals(EGDepartment.class, department.getClassType());
            assertEquals(
                    EGEmployee.class,
                    department.addSubgraph(dept.getList("employees")).getClassType());
            assertEquals(
                    EGEmployee.class,
                    department
                            .addElementSubgraph(dept.getList("employees", EGEmployee.class))
                            .getClassType());
        }
    }

    /**
     * Subgraphs of a nested subgraph use the element or key type of a map attribute.
     */
    @Test
    @SuppressWarnings("deprecation")
    void addSubgraphOfNestedSubgraphUsesElementAndKeyType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityType<EGTeam> team = em.getMetamodel().entity(EGTeam.class);
            Subgraph<EGTeam> parent = em.createEntityGraph(EGTeam.class).addSubgraph("parent");
            assertEquals(EGTeam.class, parent.getClassType());

            assertEquals(
                    EGEmployee.class,
                    parent.addSubgraph(team.getMap("membersByName")).getClassType());
            assertEquals(
                    EGEmployee.class, parent.addElementSubgraph("membersByName").getClassType());
            assertEquals(
                    EGDepartment.class,
                    parent.addKeySubgraph("leadsByDepartment").getClassType());
            assertEquals(
                    EGDepartment.class,
                    parent.addMapKeySubgraph(team.getMap("leadsByDepartment", EGDepartment.class, EGEmployee.class))
                            .getClassType());
            assertEquals(
                    EGDepartment.class,
                    parent.addKeySubgraph(team.getMap("leadsByDepartment")).getClassType());
            assertThrows(
                    IllegalArgumentException.class,
                    () -> parent.addMapKeySubgraph(team.getMap("membersByName", String.class, EGEmployee.class)));
            assertThrows(IllegalArgumentException.class, () -> parent.addKeySubgraph(team.getMap("membersByName")));
            assertThrows(
                    IllegalArgumentException.class, () -> parent.addKeySubgraph(team.getSingularAttribute("name")));
        }
    }

    /**
     * Subgraphs of a relation with a target entity on a field of an interface type use the target
     * entity.
     */
    @Test
    void addSubgraphUsesTargetEntityOfRelation() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityType<TargetedIFaceRelationParent> type = em.getMetamodel().entity(TargetedIFaceRelationParent.class);
            EntityGraph<TargetedIFaceRelationParent> eg = em.createEntityGraph(TargetedIFaceRelationParent.class);
            Subgraph<Object> iface = eg.addSubgraph("iface");
            assertEquals(TargetedIFaceRelationParent.class, iface.getClassType());
            assertEquals(
                    TargetedIFaceRelationParent.class,
                    eg.addSubgraph(type.getSingularAttribute("iface")).getClassType());
            iface.addAttributeNodes("name");
            assertEquals(
                    TargetedIFaceRelationParent.class,
                    iface.addSubgraph("iface").getClassType());
        }
    }

    /**
     * Subgraphs whose target type is not a managed type are rejected.
     */
    @Test
    void addSubgraphRejectsTargetThatIsNotManaged() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGTeam> eg = em.createEntityGraph(EGTeam.class);
            assertThrows(IllegalArgumentException.class, () -> eg.addSubgraph("name"));
            assertThrows(IllegalArgumentException.class, () -> eg.addElementSubgraph("name"));
            assertThrows(IllegalArgumentException.class, () -> eg.addKeySubgraph("membersByName"));
            assertThrows(IllegalArgumentException.class, () -> eg.addKeySubgraph("name"));
            EntityType<EGTeam> team = em.getMetamodel().entity(EGTeam.class);
            assertThrows(
                    IllegalArgumentException.class,
                    () -> eg.addMapKeySubgraph(team.getMap("membersByName", String.class, EGEmployee.class)));
            assertTrue(eg.getAttributeNodes().isEmpty());

            Subgraph<EGEmployee> employees =
                    em.createEntityGraph(EGDepartment.class).addElementSubgraph("employees");
            assertThrows(IllegalArgumentException.class, () -> employees.addSubgraph("firstName"));
            assertThrows(IllegalArgumentException.class, () -> employees.addElementSubgraph("lastName"));
            assertThrows(IllegalArgumentException.class, () -> employees.addKeySubgraph("department"));
            assertTrue(employees.getAttributeNodes().isEmpty());
        }
    }
}
