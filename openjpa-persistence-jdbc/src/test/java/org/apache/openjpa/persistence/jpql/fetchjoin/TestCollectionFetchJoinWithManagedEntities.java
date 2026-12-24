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
package org.apache.openjpa.persistence.jpql.fetchjoin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A fetch join over a collection returns each root once, whether or not the
 * root and its collection are already in the persistence context. A plain
 * join keeps one result per joined row, also next to a fetch join.
 */
class TestCollectionFetchJoinWithManagedEntities extends SingleEMFTestCase {

    private static final String FETCH = """
        SELECT d FROM FetchJoinDepartment d LEFT JOIN FETCH d.%s
        WHERE d.id = :id""";

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, FetchJoinDepartment.class, FetchJoinEmployee.class);
    }

    @Test
    void testMapFetchJoinWithManagedEntities() {
        assertFetchJoinWithManagedEntities("employeesByLastName");
    }

    @Test
    void testListFetchJoinWithManagedEntities() {
        assertFetchJoinWithManagedEntities("employeeList");
    }

    @Test
    void testSetFetchJoinWithManagedEntities() {
        assertFetchJoinWithManagedEntities("employeeSet");
    }

    @Test
    void testMapFetchJoinWithNewEntityManager() {
        assertFetchJoinWithNewEntityManager("employeesByLastName");
    }

    @Test
    void testListFetchJoinWithNewEntityManager() {
        assertFetchJoinWithNewEntityManager("employeeList");
    }

    @Test
    void testSetFetchJoinWithNewEntityManager() {
        assertFetchJoinWithNewEntityManager("employeeSet");
    }

    @Test
    void testInnerFetchJoinOverSeveralRootsWithManagedEntities() {
        try (EntityManager em = emf.createEntityManager()) {
            FetchJoinDepartment first = persist(em, 1);
            FetchJoinDepartment second = persist(em, 2);
            List<FetchJoinDepartment> result =
                    em.createQuery("""
                SELECT d FROM FetchJoinDepartment d JOIN FETCH d.employeesByLastName
                ORDER BY d.id""", FetchJoinDepartment.class).getResultList();
            assertEquals(List.of(first, second), result);
        }
    }

    @Test
    void testCriteriaFetchJoinWithManagedEntities() {
        try (EntityManager em = emf.createEntityManager()) {
            FetchJoinDepartment department = persist(em, 1);
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<FetchJoinDepartment> q = cb.createQuery(FetchJoinDepartment.class);
            Root<FetchJoinDepartment> d = q.from(FetchJoinDepartment.class);
            d.fetch("employeesByLastName", JoinType.LEFT);
            q.where(cb.equal(d.get("id"), 1));
            assertEquals(List.of(department), em.createQuery(q).getResultList());
        }
    }

    @Test
    void testFetchJoinWithManagedRootAndUnloadedCollection() {
        try (EntityManager em = emf.createEntityManager()) {
            persist(em, 1);
        }
        try (EntityManager em = emf.createEntityManager()) {
            FetchJoinDepartment department = em.find(FetchJoinDepartment.class, 1);
            List<FetchJoinDepartment> result = em.createQuery(
                            FETCH.formatted("employeeList"), FetchJoinDepartment.class)
                    .setParameter("id", 1)
                    .getResultList();
            assertEquals(1, result.size());
            assertSame(department, result.get(0));
            assertEquals(3, department.getEmployeeList().size());
        }
    }

    @Test
    void testJoinWithoutFetchKeepsOneResultPerRow() {
        try (EntityManager em = emf.createEntityManager()) {
            FetchJoinDepartment department = persist(em, 1);
            List<FetchJoinDepartment> result = em.createQuery("""
                SELECT d FROM FetchJoinDepartment d JOIN d.employeeList e
                WHERE d.id = :id""", FetchJoinDepartment.class)
                    .setParameter("id", 1)
                    .getResultList();
            assertEquals(List.of(department, department, department), result);
        }
    }

    @Test
    void testJoinNextToFetchJoinKeepsOneResultPerJoinedRow() {
        try (EntityManager em = emf.createEntityManager()) {
            FetchJoinDepartment department = persist(em, 1);
            List<FetchJoinDepartment> result = em.createQuery("""
                SELECT d FROM FetchJoinDepartment d JOIN d.employeeList e
                JOIN FETCH d.employeeSet WHERE d.id = :id""", FetchJoinDepartment.class)
                    .setParameter("id", 1)
                    .getResultList();
            // the plain join returns the department once per employee; the
            // fetch join must not remove these results
            assertTrue(result.size() >= 3, "results: " + result.size());
            result.forEach(r -> assertSame(department, r));
        }
    }

    private void assertFetchJoinWithManagedEntities(String attribute) {
        try (EntityManager em = emf.createEntityManager()) {
            FetchJoinDepartment department = persist(em, 1);
            List<FetchJoinDepartment> result = em.createQuery(FETCH.formatted(attribute), FetchJoinDepartment.class)
                    .setParameter("id", 1)
                    .getResultList();
            assertEquals(List.of(department), result);
            assertCollectionsLoaded(department);
        }
    }

    private void assertFetchJoinWithNewEntityManager(String attribute) {
        try (EntityManager em = emf.createEntityManager()) {
            persist(em, 1);
        }
        try (EntityManager em = emf.createEntityManager()) {
            List<FetchJoinDepartment> result = em.createQuery(FETCH.formatted(attribute), FetchJoinDepartment.class)
                    .setParameter("id", 1)
                    .getResultList();
            assertEquals(1, result.size());
            assertCollectionsLoaded(result.get(0));
        }
    }

    private static void assertCollectionsLoaded(FetchJoinDepartment department) {
        assertEquals(3, department.getEmployeesByLastName().size());
        assertEquals(3, department.getEmployeeList().size());
        assertEquals(3, department.getEmployeeSet().size());
    }

    private static FetchJoinDepartment persist(EntityManager em, int id) {
        em.getTransaction().begin();
        FetchJoinDepartment department = new FetchJoinDepartment(id);
        em.persist(department);
        em.persist(new FetchJoinEmployee(id * 10 + 1, "Frechette", department));
        em.persist(new FetchJoinEmployee(id * 10 + 2, "McGowan", department));
        em.persist(new FetchJoinEmployee(id * 10 + 3, "DMilla", department));
        em.getTransaction().commit();
        return department;
    }
}
