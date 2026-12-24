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
package org.apache.openjpa.persistence.jpql.implicitvariable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Paths that do not start with an identification variable start with the
 * implicit identification variable {@code this} of a query whose FROM
 * clause declares a single entity without an alias (Jakarta Persistence
 * 3.2, 4.4.3, 4.4.4 and 4.11).
 */
class TestImplicitIdentificationVariable extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, ImplicitVarEmployee.class, ImplicitVarDepartment.class, ImplicitVarAddress.class);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            ImplicitVarDepartment rd = new ImplicitVarDepartment(1, "Research");
            ImplicitVarDepartment sales = new ImplicitVarDepartment(2, "Sales");
            em.persist(rd);
            em.persist(sales);
            em.persist(new ImplicitVarDepartment(3, "Legal"));
            em.persist(new ImplicitVarEmployee(1, "Smith", 100, rd, new ImplicitVarAddress("Berlin")));
            em.persist(new ImplicitVarEmployee(2, "Jones", 200, rd, new ImplicitVarAddress("Paris")));
            em.persist(new ImplicitVarEmployee(3, "Brown", 300, sales, new ImplicitVarAddress("Berlin")));
            em.getTransaction().commit();
        }
    }

    @Test
    void testUnqualifiedFieldInSelectAndWhere() {
        try (EntityManager em = emf.createEntityManager()) {
            List<Integer> r = em.createQuery(
                            "SELECT salary FROM ImplicitVarEmployee WHERE name = 'Smith'", Integer.class)
                    .getResultList();
            assertEquals(List.of(100), r);
        }
    }

    @Test
    void testUnqualifiedPathThroughRelation() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r = em.createQuery("""
                SELECT name FROM ImplicitVarEmployee
                WHERE department.name = 'Research' ORDER BY name""", String.class).getResultList();
            assertEquals(List.of("Jones", "Smith"), r);
        }
    }

    @Test
    void testUnqualifiedPathThroughEmbeddable() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r = em.createQuery("""
                SELECT name FROM ImplicitVarEmployee
                WHERE address.city = 'Berlin' ORDER BY salary DESC""", String.class).getResultList();
            assertEquals(List.of("Brown", "Smith"), r);
        }
    }

    @Test
    void testUnqualifiedAndQualifiedPathsMixed() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r =
                    em.createQuery("""
                SELECT this.name FROM ImplicitVarEmployee
                WHERE salary > :min AND this.department.name = 'Research'""", String.class).setParameter("min", 150).getResultList();
            assertEquals(List.of("Jones"), r);
        }
    }

    @Test
    void testUnqualifiedFieldInAggregateAndGroupBy() {
        try (EntityManager em = emf.createEntityManager()) {
            List<Object[]> r = em.createQuery("""
                SELECT department.name, SUM(salary) FROM ImplicitVarEmployee
                GROUP BY department.name ORDER BY department.name""", Object[].class).getResultList();
            assertEquals(2, r.size());
            assertEquals("Research", r.get(0)[0]);
            assertEquals(300L, ((Number) r.get(0)[1]).longValue());
            assertEquals("Sales", r.get(1)[0]);
            assertEquals(300L, ((Number) r.get(1)[1]).longValue());
        }
    }

    @Test
    void testResultVariableInOrderBy() {
        try (EntityManager em = emf.createEntityManager()) {
            List<Integer> r = em.createQuery(
                            "SELECT salary AS s FROM ImplicitVarEmployee ORDER BY s DESC", Integer.class)
                    .getResultList();
            assertEquals(List.of(300, 200, 100), r);
        }
    }

    @Test
    void testUnqualifiedFieldInUpdate() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            int n = em.createQuery("""
                UPDATE ImplicitVarEmployee SET salary = salary + 10
                WHERE name = 'Smith'""").executeUpdate();
            em.getTransaction().commit();
            assertEquals(1, n);
        }
        assertSalary(1, 110);
        assertSalary(2, 200);
    }

    @Test
    void testUnqualifiedFieldsInUpdateWithoutWhere() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            int n = em.createQuery("UPDATE ImplicitVarEmployee SET salary = 10, name = 'X'")
                    .executeUpdate();
            em.getTransaction().commit();
            assertEquals(3, n);
        }
        assertSalary(1, 10);
        assertSalary(3, 10);
    }

    @Test
    void testUnqualifiedFieldInDelete() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            int n = em.createQuery("DELETE FROM ImplicitVarEmployee WHERE address.city = 'Paris'")
                    .executeUpdate();
            em.getTransaction().commit();
            assertEquals(1, n);
            assertEquals(
                    2L,
                    em.createQuery("SELECT COUNT(this) FROM ImplicitVarEmployee", Long.class)
                            .getSingleResult());
        }
    }

    @Test
    void testUnqualifiedFieldInInAndIsNull() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r = em.createQuery("""
                SELECT name FROM ImplicitVarEmployee
                WHERE salary IN (100, 300) AND department IS NOT NULL
                AND name NOT IN ('Jones') ORDER BY name""", String.class).getResultList();
            assertEquals(List.of("Brown", "Smith"), r);

            assertEquals(0L, em.createQuery("""
                SELECT COUNT(this) FROM ImplicitVarEmployee
                WHERE department IS NULL OR name IS NULL""", Long.class).getSingleResult());
        }
    }

    @Test
    void testUnqualifiedCollectionInSizeIsEmptyAndMemberOf() {
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    List.of("Research"),
                    em.createQuery("SELECT name FROM ImplicitVarDepartment WHERE SIZE(employees) = 2", String.class)
                            .getResultList());
            assertEquals(
                    List.of("Legal"),
                    em.createQuery("SELECT name FROM ImplicitVarDepartment WHERE employees IS EMPTY", String.class)
                            .getResultList());

            ImplicitVarEmployee brown = em.find(ImplicitVarEmployee.class, 3);
            assertEquals(
                    List.of("Sales"),
                    em.createQuery("""
                SELECT name FROM ImplicitVarDepartment
                WHERE :e MEMBER OF employees""", String.class).setParameter("e", brown).getResultList());
        }
    }

    @Test
    void testUnqualifiedFieldNamedLikeIdOrVersionFunction() {
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    List.of(1, 2, 3),
                    em.createQuery("SELECT id FROM ImplicitVarEmployee ORDER BY id", Integer.class)
                            .getResultList());
            assertEquals(
                    List.of("Jones"),
                    em.createQuery("""
                SELECT name FROM ImplicitVarEmployee
                WHERE id = :id AND ID(this) = :id AND version > 0""", String.class).setParameter("id", 2).getResultList());

            em.getTransaction().begin();
            int n = em.createQuery("""
                UPDATE ImplicitVarEmployee SET salary = 50
                WHERE id IN (1, 3) AND version >= 0""").executeUpdate();
            em.getTransaction().commit();
            assertEquals(2, n);
        }
        assertSalary(1, 50);
        assertSalary(2, 200);
        assertSalary(3, 50);
    }

    @Test
    void testUnqualifiedFieldInCorrelatedSubquery() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r = em.createQuery("""
                SELECT name FROM ImplicitVarEmployee
                WHERE EXISTS (SELECT d FROM ImplicitVarDepartment d
                    WHERE d = department AND d.name = 'Sales')""", String.class).getResultList();
            assertEquals(List.of("Brown"), r);
        }
    }

    @Test
    void testUnqualifiedFieldWithExplicitVariableFails() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.createQuery("SELECT e.name FROM ImplicitVarEmployee e WHERE salary = 100")
                            .getResultList());
        }
    }

    @Test
    void testUnqualifiedFieldInUpdateWithExplicitVariableFails() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.createQuery("UPDATE ImplicitVarEmployee e SET salary = 10")
                            .executeUpdate());
            em.getTransaction().rollback();
        }
    }

    private void assertSalary(int id, int salary) {
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(salary, em.find(ImplicitVarEmployee.class, id).getSalary());
        }
    }
}
