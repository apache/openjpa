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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.persistence.Subgraph;

import org.apache.openjpa.persistence.EntityGraphImpl;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * includeAllAttributes, subclassSubgraphs and nested subgraphs of {@code @NamedEntityGraph}.
 */
class TestNamedEntityGraphElements extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(NgEmployee.class, NgManager.class, NgDepartment.class, NgCompany.class, CLEAR_TABLES);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            NgCompany company = new NgCompany(1, "Main Street");
            NgDepartment dept = new NgDepartment(1, "Sales", company);
            em.persist(company);
            em.persist(dept);
            NgDepartment sub = new NgDepartment(2, "Sales EU", company);
            sub.setParent(dept);
            em.persist(sub);
            em.persist(new NgManager(1, "Boss", dept, "big"));
            em.getTransaction().commit();
        }
    }

    @Test
    void includeAllAttributes() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> all = em.getEntityGraph("NgEmployee.all");
            assertTrue(all.hasAttributeNode("id"));
            assertTrue(all.hasAttributeNode("name"));
            assertTrue(all.hasAttributeNode("dept"));
            assertEquals(3, all.getAttributeNodes().size());
        }
    }

    @Test
    void includeAllAttributesLoadsLazyAttributes() {
        try (EntityManager em = emf.createEntityManager()) {
            @SuppressWarnings("unchecked")
            EntityGraph<NgEmployee> all = (EntityGraph<NgEmployee>) em.getEntityGraph("NgEmployee.all");
            NgEmployee emp = em.find(all, 1L);
            PersistenceUnitUtil util = emf.getPersistenceUnitUtil();
            assertTrue(util.isLoaded(emp, "name"));
            assertTrue(util.isLoaded(emp, "dept"));
        }
    }

    @Test
    void untypedSubgraphTakesAttributeTargetType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> nested = em.getEntityGraph("NgEmployee.nested");
            Map<Class, Subgraph> subgraphs = nested.getAttributeNode("dept").getSubgraphs();
            assertEquals(1, subgraphs.size());
            Subgraph<?> d = subgraphs.get(NgDepartment.class);
            assertNotNull(d);
            assertEquals(NgDepartment.class, d.getClassType());
        }
    }

    @Test
    void nestedSubgraphIsWired() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> nested = em.getEntityGraph("NgEmployee.nested");
            Subgraph<?> d = nested.getAttributeNode("dept").getSubgraphs().get(NgDepartment.class);
            AttributeNode<?> company = d.getAttributeNode("company");
            Subgraph<?> c = company.getSubgraphs().get(NgCompany.class);
            assertNotNull(c);
            assertTrue(c.hasAttributeNode("address"));
        }
    }

    @Test
    void nestedSubgraphLoadsAttributes() {
        try (EntityManager em = emf.createEntityManager()) {
            @SuppressWarnings("unchecked")
            EntityGraph<NgEmployee> nested = (EntityGraph<NgEmployee>) em.getEntityGraph("NgEmployee.nested");
            NgEmployee emp = em.find(nested, 1L);
            PersistenceUnitUtil util = emf.getPersistenceUnitUtil();
            assertTrue(util.isLoaded(emp, "dept"));
            assertTrue(util.isLoaded(emp.getDept(), "company"));
            assertTrue(util.isLoaded(emp.getDept().getCompany(), "address"));
        }
    }

    @Test
    void subclassSubgraphLoadsSubclassAttributes() {
        try (EntityManager em = emf.createEntityManager()) {
            @SuppressWarnings("unchecked")
            EntityGraph<NgEmployee> sub = (EntityGraph<NgEmployee>) em.getEntityGraph("NgEmployee.sub");
            NgEmployee emp = em.find(sub, 1L);
            assertTrue(emp instanceof NgManager);
            assertTrue(emf.getPersistenceUnitUtil().isLoaded(emp, "bonus"));
        }
    }

    @Test
    void subclassSubgraphNotLoadedWithoutGraph() {
        try (EntityManager em = emf.createEntityManager()) {
            NgEmployee emp = em.find(NgEmployee.class, 1L);
            assertFalse(emf.getPersistenceUnitUtil().isLoaded(emp, "bonus"));
        }
    }

    @Test
    void addTreatedSubgraphIsPartOfGraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<NgEmployee> graph = em.createEntityGraph(NgEmployee.class);
            Subgraph<NgManager> manager = graph.addTreatedSubgraph(NgManager.class);
            manager.addAttributeNodes("bonus");
            assertSame(manager, graph.addTreatedSubgraph(NgManager.class));
            NgEmployee emp = em.find(graph, 1L);
            assertTrue(emf.getPersistenceUnitUtil().isLoaded(emp, "bonus"));
        }
    }

    @Test
    void copyKeepsTreatedSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            @SuppressWarnings("unchecked")
            EntityGraph<NgEmployee> copy = (EntityGraph<NgEmployee>) em.createEntityGraph("NgEmployee.sub");
            NgEmployee emp = em.find(copy, 1L);
            assertTrue(emf.getPersistenceUnitUtil().isLoaded(emp, "bonus"));
        }
    }

    @Test
    void copyDoesNotShareTreatedSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            @SuppressWarnings("unchecked")
            EntityGraph<NgEmployee> copy = (EntityGraph<NgEmployee>) em.createEntityGraph("NgEmployee.sub");
            copy.addTreatedSubgraph(NgManager.class).addAttributeNodes("name");
            EntityGraphImpl<?> named = (EntityGraphImpl<?>) em.getEntityGraph("NgEmployee.sub");
            assertFalse(named.getTreatedSubgraphs().get(NgManager.class).hasAttributeNode("name"));
        }
    }

    @Test
    void copyDoesNotShareNestedSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> copy = em.createEntityGraph("NgEmployee.nested");
            Subgraph<?> d = copy.getAttributeNode("dept").getSubgraphs().get(NgDepartment.class);
            d.addAttributeNodes("name");
            Subgraph<?> named = em.getEntityGraph("NgEmployee.nested")
                    .getAttributeNode("dept")
                    .getSubgraphs()
                    .get(NgDepartment.class);
            assertNotSame(d, named);
            assertFalse(named.hasAttributeNode("name"));
        }
    }

    @Test
    void selfReferencingSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> graph = em.getEntityGraph("NgDepartment.parents");
            Subgraph<?> p = graph.getAttributeNode("parent").getSubgraphs().get(NgDepartment.class);
            assertSame(p, p.getAttributeNode("parent").getSubgraphs().get(NgDepartment.class));

            EntityGraph<?> copy = em.createEntityGraph("NgDepartment.parents");
            Subgraph<?> cp = copy.getAttributeNode("parent").getSubgraphs().get(NgDepartment.class);
            assertNotSame(p, cp);
            assertSame(cp, cp.getAttributeNode("parent").getSubgraphs().get(NgDepartment.class));

            @SuppressWarnings("unchecked")
            NgDepartment dept = em.find((EntityGraph<NgDepartment>) copy, 2L);
            assertTrue(emf.getPersistenceUnitUtil().isLoaded(dept, "parent"));
        }
    }

    /**
     * The subclass subgraphs of a named graph reject modifications like its other subgraphs,
     * and those of a copy created with createEntityGraph can be changed.
     */
    @Test
    void treatedSubgraphOfNamedGraphIsImmutable() {
        try (EntityManager em = emf.createEntityManager()) {
            Subgraph<?> named = ((EntityGraphImpl<?>) em.getEntityGraph("NgEmployee.sub"))
                    .getTreatedSubgraphs()
                    .get(NgManager.class);
            assertNotNull(named);
            assertThrows(IllegalStateException.class, () -> named.addAttributeNode("name"));

            Subgraph<?> copy = ((EntityGraphImpl<?>) em.createEntityGraph("NgEmployee.sub"))
                    .getTreatedSubgraphs()
                    .get(NgManager.class);
            assertNotNull(copy);
            assertNotSame(named, copy);
            copy.addAttributeNode("name");
            assertTrue(copy.hasAttributeNode("name"));
            assertFalse(named.hasAttributeNode("name"));
        }
    }
}
