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
package org.apache.openjpa.persistence.jpql.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.jpql.joins.Department;
import org.apache.openjpa.persistence.jpql.joins.Employee;
import org.apache.openjpa.persistence.jpql.treatjoinon.TCountry;
import org.apache.openjpa.persistence.jpql.treatjoinon.TCustomer;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that ID() and VERSION() accept a path to a single-valued association
 * as argument, not only an identification variable.
 */
class TestIdVersionFunctionPath extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, Department.class, Employee.class, TCustomer.class, TCountry.class);

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            Department dept = new Department(7, "Sales");
            em.persist(dept);
            em.persist(new Employee(1, "Ann", dept));
            em.getTransaction().commit();
        }
    }

    @Test
    void idOfIdentificationVariable() {
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(7, em.createQuery("SELECT ID(d) FROM Department d").getSingleResult());
        }
    }

    @Test
    void idOfAssociationPath() {
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(7, em.createQuery("SELECT ID(e.dept) FROM Employee e").getSingleResult());
        }
    }

    @Test
    void versionOfAssociationPath() {
        try (EntityManager em = emf.createEntityManager()) {
            Object expected =
                    em.createQuery("SELECT VERSION(d) FROM Department d").getSingleResult();
            assertEquals(1, expected);
            assertEquals(
                    expected,
                    em.createQuery("SELECT VERSION(e.dept) FROM Employee e").getSingleResult());
        }
    }

    @Test
    void idAndVersionOfAssociationPathInWhereClause() {
        try (EntityManager em = emf.createEntityManager()) {
            List<?> byId = em.createQuery("SELECT e.name FROM Employee e WHERE ID(e.dept) = :id")
                    .setParameter("id", 7)
                    .getResultList();
            assertEquals(List.of("Ann"), byId);

            List<?> byVersion = em.createQuery("SELECT e.name FROM Employee e WHERE VERSION(e.dept) = :v")
                    .setParameter("v", 1)
                    .getResultList();
            assertEquals(List.of("Ann"), byVersion);
        }
    }

    @Test
    void versionOfAssociationPathFollowsUpdates() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.find(Department.class, 7).setName("Marketing");
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    2, em.createQuery("SELECT VERSION(e.dept) FROM Employee e").getSingleResult());
        }
    }

    @Test
    void idOfCollectionPathIsRejected() {
        assertRejected("SELECT ID(d.employees) FROM Department d", "ID", "d.employees");
    }

    @Test
    void versionOfBasicPathIsRejected() {
        assertRejected("SELECT VERSION(e.name) FROM Employee e", "VERSION", "e.name");
    }

    @Test
    void idOfEmbeddedPathIsRejected() {
        assertRejected("SELECT ID(c.country) FROM TCustomer c", "ID", "c.country");
    }

    /**
     * Asserts that the query fails with the message for a path argument of
     * ID() or VERSION() that is not a single-valued relationship field.
     */
    private void assertRejected(String jpql, String function, String path) {
        try (EntityManager em = emf.createEntityManager()) {
            RuntimeException e = assertThrows(
                    RuntimeException.class, () -> em.createQuery(jpql).getResultList());
            String expected = "The argument \"" + path + "\" of " + function
                    + "() is not a one-to-one or many-to-one relationship field.";
            assertTrue(e.getMessage().contains(expected), e.getMessage());
        }
    }
}
