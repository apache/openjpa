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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;

import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.kernel.OpenJPAStateManager;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.persistence.FetchPlanImpl;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.OpenJPAQuery;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openjpa.util.ImplHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code EntityManager.find(EntityGraph, Object, FindOption...)} (JPA 3.2).
 * The graph is interpreted as a <em>load graph</em>: attributes named by the graph are fetched eagerly,
 * attributes outside the graph keep their declared fetch behaviour.
 */
class TestEntityGraphFind extends SingleEMFTestCase {

    private static final int DEPT_ID = 1;
    private static final int EMP_ID = 10;

    @BeforeEach
    public void setUp() {
        setUp(EGEmployee.class, EGEmployee2.class, EGEmployee3.class, EGDepartment.class, CLEAR_TABLES);
        createData();
    }

    private void createData() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            EGDepartment dept = new EGDepartment(DEPT_ID, "Engineering");
            em.persist(dept);
            for (int i = 0; i < 2; i++) {
                EGEmployee emp = new EGEmployee();
                emp.setId(EMP_ID + i);
                emp.setFirstName("First" + i);
                emp.setLastName("Last" + i);
                emp.setSalary(1000 + i);
                emp.setDepartment(dept);
                dept.getEmployees().add(emp);
                em.persist(emp);
            }
            em.getTransaction().commit();
        }
    }

    /**
     * Direct, non-brittle load state check: looks at the state manager's loaded bit for the given attribute
     * rather than counting SQL statements.
     */
    private boolean isLoaded(Object entity, String attribute) {
        PersistenceCapable pc = ImplHelper.toPersistenceCapable(entity, emf.getConfiguration());
        assertNotNull(pc, "not a persistence capable instance");
        OpenJPAStateManager sm = (OpenJPAStateManager) pc.pcGetStateManager();
        assertNotNull(sm, "entity is not managed");
        FieldMetaData fmd = sm.getMetaData().getField(attribute);
        assertNotNull(fmd, "no such persistent attribute: " + attribute);
        return sm.getLoaded().get(fmd.getIndex());
    }

    /**
     * Baseline: without a graph the lazy collection is not loaded. Without this control the positive
     * assertion below would be vacuous.
     */
    @Test
    void findWithoutGraphLeavesLazyAttributeUnloaded() {
        try (EntityManager em = emf.createEntityManager()) {
            EGDepartment dept = em.find(EGDepartment.class, DEPT_ID);
            assertNotNull(dept);
            assertFalse(isLoaded(dept, "employees"), "employees must be lazy without a graph");
        }
    }

    /**
     * The load bearing test: the very same lookup with a graph naming the lazy collection loads it eagerly.
     */
    @Test
    void findWithEntityGraphLoadsGraphAttribute() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            EGDepartment dept = em.find(graph, DEPT_ID);
            assertNotNull(dept);
            assertEquals(DEPT_ID, dept.getId());
            assertTrue(isLoaded(dept, "employees"), "employees must be loaded by the load graph");
            assertEquals(2, dept.getEmployees().size());
        }
    }

    @Test
    void findWithHintsEntityGraphDynamic() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            EGDepartment dept = em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.fetchgraph", graph));
            assertNotNull(dept);
            assertEquals(DEPT_ID, dept.getId());
            assertTrue(isLoaded(dept, "employees"), "employees must be loaded by the load graph");
            assertEquals(2, dept.getEmployees().size());
        }
    }

    @Test
    void queryWithHintsEntityGraphDynamic() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            List<EGDepartment> depts = em.createQuery(
                            "SELECT d FROM EGDepartment d WHERE d.id = :id", EGDepartment.class)
                    .setParameter("id", DEPT_ID)
                    .setHint("jakarta.persistence.fetchgraph", graph)
                    .getResultList();
            assertEquals(1, depts.size(), "List size");
            EGDepartment dept = depts.get(0);
            assertNotNull(dept);
            assertEquals(DEPT_ID, dept.getId());
            assertTrue(isLoaded(dept, "employees"), "employees must be loaded by the load graph");
            assertEquals(2, dept.getEmployees().size());
        }
    }

    /**
     * The named graph form of the hint: the value is the name of a {@code @NamedEntityGraph} rather than an
     * instance. The graph names the lazy collection, so a graph that was not resolved would not load it.
     */
    @Test
    void hintAcceptsNamedGraphName() {
        try (EntityManager em = emf.createEntityManager()) {
            assertNotNull(em.getEntityGraph("deptWithEmployees"), "named graph must be registered");
            EGDepartment dept =
                    em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.loadgraph", "deptWithEmployees"));
            assertNotNull(dept);
            assertTrue(isLoaded(dept, "employees"), "the named graph must load employees");
        }
    }

    /**
     * A graph hint must be scoped to the single operation it is given on: the fetch plan of the entity manager
     * is the fallback for every later find(), so a graph left behind on it would silently load the collection
     * for unrelated lookups.
     */
    @Test
    void findGraphHintDoesNotLeakIntoEntityManager() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            EGDepartment dept = em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.loadgraph", graph));
            assertTrue(isLoaded(dept, "employees"), "the graph must be applied");

            em.clear();
            EGDepartment again = em.find(EGDepartment.class, DEPT_ID);
            assertFalse(isLoaded(again, "employees"), "the entity manager fetch plan must be unchanged");
        }
    }

    @Test
    void queryGraphHintDoesNotLeakIntoEntityManager() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            List<EGDepartment> depts = em.createQuery("SELECT d FROM EGDepartment d", EGDepartment.class)
                    .setHint("jakarta.persistence.loadgraph", graph)
                    .getResultList();
            assertEquals(1, depts.size());
            assertTrue(isLoaded(depts.get(0), "employees"), "the graph must be applied");

            em.clear();
            EGDepartment again = em.find(EGDepartment.class, DEPT_ID);
            assertFalse(isLoaded(again, "employees"), "the entity manager fetch plan must be unchanged");
        }
    }

    /**
     * A graph hint is a supported hint, so it is advertised by {@code getSupportedHints()} and recorded by
     * {@code getHints()}, but the graph object itself must not be forwarded to the kernel as an opaque hint
     * value: it is translated into fetch plan fields instead.
     */
    @Test
    void queryGraphHintIsRecordedButNotForwardedToKernel() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            OpenJPAQuery<?> query =
                    OpenJPAPersistence.cast(em.createQuery("SELECT d FROM EGDepartment d", EGDepartment.class)
                            .setHint("jakarta.persistence.fetchgraph", graph));
            assertTrue(
                    query.getSupportedHints().contains("jakarta.persistence.fetchgraph"),
                    "the hint must be advertised as supported");
            assertTrue(query.getHints().containsKey("jakarta.persistence.fetchgraph"), "the hint must be recorded");
            assertNull(
                    ((FetchPlanImpl) query.getFetchPlan()).getDelegate().getHint("jakarta.persistence.fetchgraph"),
                    "the graph instance must not reach the kernel fetch configuration");
            assertTrue(isLoaded(query.getSingleResult(), "employees"), "the graph must be applied");
        }
    }

    @Test
    void findWithUnknownGraphNameThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.find(
                            EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.loadgraph", "doesnotexist")));
        }
    }

    @Test
    void queryWithUnknownGraphNameThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.createQuery("SELECT d FROM EGDepartment d", EGDepartment.class)
                            .setHint("jakarta.persistence.loadgraph", "doesnotexist"));
        }
    }

    /**
     * The hint is validated where it is set, not silently dropped: a graph rooted at an unrelated entity type
     * can never apply to this lookup, and neither a foreign implementation nor a non-graph value can be
     * interpreted.
     */
    @Test
    void findWithInapplicableGraphHintThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGEmployee> foreignRoot = em.createEntityGraph(EGEmployee.class);
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.loadgraph", foreignRoot)),
                    "graph of an unrelated type");
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.loadgraph", 42)),
                    "value is neither a graph nor a name");
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void findWithForeignGraphHintImplementationThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> foreign = (EntityGraph<EGDepartment>) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] {EntityGraph.class}, (p, m, a) -> null);
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.loadgraph", foreign)),
                    "foreign EntityGraph implementation");
        }
    }

    @Test
    void queryWithNonGraphHintValueThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.createQuery("SELECT d FROM EGDepartment d", EGDepartment.class)
                            .setHint("jakarta.persistence.fetchgraph", 42));
        }
    }

    /**
     * A properties map that names no graph must survive untouched. The provider reads the graph keys out of the
     * map, so a caller passing an immutable map (as {@link Map#of} returns) would fail if that read happened on
     * the caller's map rather than on a copy.
     */
    @Test
    void findWithImmutablePropertyMapWithoutGraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EGDepartment dept = em.find(
                    EGDepartment.class,
                    DEPT_ID,
                    Map.of("jakarta.persistence.cache.retrieveMode", CacheRetrieveMode.BYPASS));
            assertNotNull(dept);
            assertFalse(isLoaded(dept, "employees"), "no graph named, so no eager fetch");
        }
    }

    /**
     * Both hint keys are honoured, and a later lookup on the same entity manager is unaffected by them.
     */
    @Test
    void findWithFetchGraphHintKey() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            EGDepartment dept = em.find(EGDepartment.class, DEPT_ID, Map.of("jakarta.persistence.fetchgraph", graph));
            assertNotNull(dept);
            assertTrue(isLoaded(dept, "employees"), "the fetchgraph key must be honoured");

            em.clear();
            EGDepartment again = em.find(EGDepartment.class, DEPT_ID);
            assertFalse(isLoaded(again, "employees"), "a later find must not inherit the graph");
        }
    }

    /**
     * Load graph, not fetch graph: attributes outside the graph keep their declared (eager) behaviour.
     */
    @Test
    void findWithEntityGraphKeepsNonGraphAttributesDefault() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGEmployee> graph = em.createEntityGraph(EGEmployee.class);
            graph.addAttributeNodes("firstName");
            EGEmployee emp = em.find(graph, EMP_ID);
            assertNotNull(emp);
            assertEquals("First0", emp.getFirstName());
            assertTrue(isLoaded(emp, "lastName"), "lastName is outside the graph but eager by default");
            assertNotNull(emp.getDepartment());
        }
    }

    /**
     * Subgraphs are applied recursively: the department reached from the employee has its lazy collection
     * loaded. The control below proves the plain find() does not.
     */
    @Test
    void findWithSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EGEmployee emp = em.find(EGEmployee.class, EMP_ID);
            assertNotNull(emp);
            assertFalse(isLoaded(emp.getDepartment(), "employees"));
        }

        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGEmployee> graph = em.createEntityGraph(EGEmployee.class);
            graph.addSubgraph("department").addAttributeNodes("employees");
            EGEmployee emp = em.find(graph, EMP_ID);
            assertNotNull(emp);
            assertNotNull(emp.getDepartment());
            assertTrue(isLoaded(emp.getDepartment(), "employees"), "the subgraph must load department.employees");
            assertEquals(2, emp.getDepartment().getEmployees().size());
        }
    }

    /**
     * A graph that references itself must not send the graph traversal into an endless recursion.
     */
    @Test
    void findWithCyclicGraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            jakarta.persistence.Subgraph<EGEmployee> emps = graph.addSubgraph("employees", EGEmployee.class);
            emps.addSubgraph("department", EGDepartment.class).addAttributeNodes("employees");
            EGDepartment dept = em.find(graph, DEPT_ID);
            assertNotNull(dept);
            assertTrue(isLoaded(dept, "employees"));
        }
    }

    /**
     * FindOptions are honoured on the graph based overload as well, sharing the option parsing with
     * {@code find(Class, Object, FindOption...)}.
     */
    @Test
    void findWithGraphAndFindOptions() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            EGDepartment dept = em.find(graph, DEPT_ID, CacheStoreMode.BYPASS, CacheRetrieveMode.BYPASS);
            assertNotNull(dept);
            assertTrue(isLoaded(dept, "employees"));
        }
    }

    @Test
    void findWithGraphReturnsNullWhenMissing() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            graph.addAttributeNodes("employees");
            assertNull(em.find(graph, 9999));
        }
    }

    @Test
    void findWithNullGraphThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(IllegalArgumentException.class, () -> em.find((EntityGraph<EGDepartment>) null, DEPT_ID));
        }
    }

    @Test
    void findWithNullPrimaryKeyThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> graph = em.createEntityGraph(EGDepartment.class);
            assertThrows(IllegalArgumentException.class, () -> em.find(graph, null));
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void findWithForeignEntityGraphThrowsIAE() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGDepartment> foreign = (EntityGraph<EGDepartment>) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] {EntityGraph.class}, (p, m, a) -> null);
            IllegalArgumentException expected =
                    assertThrows(IllegalArgumentException.class, () -> em.find(foreign, DEPT_ID));
            assertTrue(String.valueOf(expected.getMessage()).contains("Unknown EntityGraph implementation"));
        }
    }
}
