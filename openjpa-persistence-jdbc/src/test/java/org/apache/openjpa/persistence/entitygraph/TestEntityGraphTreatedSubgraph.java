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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Subgraph;

import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.kernel.OpenJPAStateManager;
import org.apache.openjpa.persistence.EntityGraphImpl;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code EntityGraph.addTreatedSubgraph(Class)} and the subclass subgraphs of a named entity graph.
 */
class TestEntityGraphTreatedSubgraph extends SingleEMFTestCase {

    private static final long CAR_ID = 1L;
    private static final long TRUCK_ID = 2L;

    @BeforeEach
    public void setUp() {
        setUp(EGVehicle.class, EGCar.class, EGTruck.class, CLEAR_TABLES);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            EGCar car = new EGCar();
            car.setId(CAR_ID);
            car.setName("car");
            car.setEngine("V8");
            em.persist(car);
            EGTruck truck = new EGTruck();
            truck.setId(TRUCK_ID);
            truck.setName("truck");
            truck.setPayload("gravel");
            em.persist(truck);
            em.getTransaction().commit();
        }
    }

    private boolean isLoaded(Object entity, String attribute) {
        return emf.getPersistenceUnitUtil().isLoaded(entity, attribute);
    }

    private static boolean isFieldLoaded(Object entity, String attribute) {
        OpenJPAStateManager sm = (OpenJPAStateManager) ((PersistenceCapable) entity).pcGetStateManager();
        return sm.getLoaded().get(sm.getMetaData().getField(attribute).getIndex());
    }

    @Test
    void findWithoutGraphLeavesSubclassAttributeUnloaded() {
        try (EntityManager em = emf.createEntityManager()) {
            EGVehicle found = em.find(EGVehicle.class, CAR_ID);
            assertTrue(found instanceof EGCar);
            assertFalse(isLoaded(found, "engine"));
        }
    }

    @Test
    void findAppliesTreatedSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGVehicle> graph = em.createEntityGraph(EGVehicle.class);
            graph.addTreatedSubgraph(EGCar.class).addAttributeNode("engine");
            EGVehicle car = em.find(graph, CAR_ID);
            assertTrue(isLoaded(car, "engine"));
        }
    }

    @Test
    void deprecatedSubclassSubgraphIsApplied() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGVehicle> graph = em.createEntityGraph(EGVehicle.class);
            @SuppressWarnings("deprecation")
            Subgraph<? extends EGVehicle> sub = graph.addSubclassSubgraph(EGTruck.class);
            sub.addAttributeNodes("payload");
            EGVehicle truck = em.find(EGVehicle.class, TRUCK_ID, Map.of("jakarta.persistence.loadgraph", graph));
            assertTrue(isLoaded(truck, "payload"));
        }
    }

    @Test
    void queryAppliesTreatedSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGVehicle> graph = em.createEntityGraph(EGVehicle.class);
            graph.addTreatedSubgraph(EGCar.class).addAttributeNode("engine");
            List<EGVehicle> result = em.createQuery("select v from EGVehicle v where v.id = :id", EGVehicle.class)
                    .setParameter("id", CAR_ID)
                    .setHint("jakarta.persistence.loadgraph", graph)
                    .getResultList();
            assertEquals(1, result.size());
            assertTrue(isLoaded(result.get(0), "engine"));
        }
    }

    @Test
    void fetchGraphLoadsOnlyTreatedSubgraphAttributes() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGVehicle> graph = em.createEntityGraph(EGVehicle.class);
            graph.addTreatedSubgraph(EGCar.class).addAttributeNode("engine");
            List<EGVehicle> result = em.createQuery("select v from EGVehicle v where v.id = :id", EGVehicle.class)
                    .setParameter("id", CAR_ID)
                    .setHint("jakarta.persistence.fetchgraph", graph)
                    .getResultList();
            assertEquals(1, result.size());
            // PersistenceUnitUtil.isLoaded also requires the default fetch group, which a fetch graph leaves out
            assertTrue(isFieldLoaded(result.get(0), "engine"));
            assertFalse(isFieldLoaded(result.get(0), "name"));
        }
    }

    @Test
    void namedSubclassSubgraphIsApplied() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> named = em.getEntityGraph("vehicleWithEngine");
            assertEquals(1, ((EntityGraphImpl<?>) named).getTreatedSubgraphs().size());
            EGVehicle car = em.find(EGVehicle.class, CAR_ID, Map.of("jakarta.persistence.loadgraph", named));
            assertTrue(isLoaded(car, "engine"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void copyOfNamedGraphDoesNotChangeNamedGraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> copy = em.createEntityGraph("vehicleWithEngine");
            Subgraph<? extends EGVehicle> sub = ((EntityGraph<EGVehicle>) copy).addTreatedSubgraph(EGCar.class);
            sub.addAttributeNode("name");
            Subgraph<?> original = ((EntityGraphImpl<?>) em.getEntityGraph("vehicleWithEngine"))
                    .getTreatedSubgraphs()
                    .get(EGCar.class);
            assertFalse(original.hasAttributeNode("name"));
        }
    }

    @Test
    void addTreatedSubgraphReturnsSameSubgraphForSameType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGVehicle> graph = em.createEntityGraph(EGVehicle.class);
            Subgraph<EGCar> first = graph.addTreatedSubgraph(EGCar.class);
            first.addAttributeNode("engine");
            Subgraph<EGCar> second = graph.addTreatedSubgraph(EGCar.class);
            assertSame(first, second);
            assertTrue(second.hasAttributeNode("engine"));
            assertEquals(EGCar.class, second.getClassType());
        }
    }

    @Test
    @SuppressWarnings({"unchecked", "deprecation"})
    void addTreatedSubgraphRejectsInvalidType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<EGVehicle> graph = em.createEntityGraph(EGVehicle.class);
            assertThrows(IllegalArgumentException.class, () -> graph.addTreatedSubgraph(EGVehicleView.class));
            Class<EGVehicle> notASubtype = (Class<EGVehicle>) (Class<?>) EGDepartment.class;
            assertThrows(IllegalArgumentException.class, () -> graph.addTreatedSubgraph(notASubtype));
            assertThrows(IllegalArgumentException.class, () -> graph.addSubclassSubgraph(EGDepartment.class));
            assertTrue(((EntityGraphImpl<?>) graph).getTreatedSubgraphs().isEmpty());
        }
    }
}
