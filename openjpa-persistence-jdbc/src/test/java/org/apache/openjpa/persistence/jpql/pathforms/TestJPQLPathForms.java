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
package org.apache.openjpa.persistence.jpql.pathforms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Path forms that the JPQL grammar of Jakarta Persistence 3.2 (4.12) allows
 * in IN and IS NULL expressions, fetch joins, subquery FROM clauses and
 * string comparisons.
 */
class TestJPQLPathForms extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, PathFormEmployee.class, PathFormDept.class,
            PathFormSpecialDept.class, PathFormProject.class,
            PathFormLargeProject.class);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            PathFormDept plain = new PathFormDept(1, "plain");
            PathFormSpecialDept special = new PathFormSpecialDept(2, "special", "x");
            PathFormEmployee abc = new PathFormEmployee(1, "abc", plain);
            abc.getProjects().add(new PathFormLargeProject(1, "big", 100));
            abc.getPhones().put("home", "123");
            PathFormEmployee xyz = new PathFormEmployee(2, "xyz", special);
            xyz.getPhones().put("work", "456");
            special.setHead(abc);
            em.persist(plain);
            em.persist(special);
            em.persist(abc);
            em.persist(xyz);
            for (PathFormProject p : abc.getProjects()) {
                em.persist(p);
            }
            em.getTransaction().commit();
        }
    }

    @Test
    void testMapKeyInExpression() {
        assertEquals(List.of(1), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.phones m
            WHERE KEY(m) IN ('home', 'other') ORDER BY e.id"""));
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.phones m
            WHERE KEY(m) NOT IN ('home') ORDER BY e.id"""));
    }

    @Test
    void testMapKeyNullComparison() {
        assertEquals(List.of(), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.phones m
            WHERE KEY(m) IS NULL ORDER BY e.id"""));
        assertEquals(List.of(1, 2), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.phones m
            WHERE KEY(m) IS NOT NULL ORDER BY e.id"""));
    }

    @Test
    void testTreatPathNullComparison() {
        // TREAT restricts d to PathFormSpecialDept, whose special is set
        assertEquals(List.of(), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.dept d
            WHERE TREAT(d AS PathFormSpecialDept).special IS NULL"""));
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.dept d
            WHERE TREAT(d AS PathFormSpecialDept).special IS NOT NULL"""));
    }

    @Test
    void testTreatOfPathExpression() {
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e
            WHERE TREAT(e.dept AS PathFormSpecialDept).special = 'x'"""));
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e
            WHERE TREAT(e.dept AS PathFormSpecialDept).head.name = 'abc'"""));
        // the plain department of employee 1 has no special field
        assertEquals(List.of(), employeeIds("""
            SELECT e FROM PathFormEmployee e
            WHERE TREAT(e.dept AS PathFormSpecialDept).special IS NULL"""));
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e
            WHERE TREAT(e.dept AS PathFormSpecialDept).special IN ('x', 'y')"""));
        // a path of the implicit identification variable this
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r = em.createQuery("""
                SELECT name FROM PathFormEmployee
                WHERE TREAT(dept AS PathFormSpecialDept).special = 'x'""",
                String.class).getResultList();
            assertEquals(List.of("xyz"), r);
        }
        try (EntityManager em = emf.createEntityManager()) {
            List<String> r = em.createQuery("""
                SELECT TREAT(e.dept AS PathFormSpecialDept).special
                FROM PathFormEmployee e WHERE e.id = 2""", String.class)
                .getResultList();
            assertEquals(List.of("x"), r);
        }
    }

    @Test
    void testFetchJoinTreat() {
        try (EntityManager em = emf.createEntityManager()) {
            List<PathFormEmployee> r = em.createQuery("""
                SELECT e FROM PathFormEmployee e
                JOIN FETCH TREAT(e.projects AS PathFormLargeProject)""",
                PathFormEmployee.class).getResultList();
            assertEquals(1, r.size());
            assertEquals(1, r.get(0).getId());
            em.clear();
            assertEquals(1, r.get(0).getProjects().size());
        }
        try (EntityManager em = emf.createEntityManager()) {
            List<PathFormEmployee> r = em.createQuery("""
                SELECT e FROM PathFormEmployee e
                LEFT JOIN FETCH TREAT(e.projects AS PathFormLargeProject)
                ORDER BY e.id""", PathFormEmployee.class).getResultList();
            assertEquals(2, r.size());
        }
    }

    @Test
    void testTreatedDerivedPathInSubqueryFrom() {
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.dept d WHERE EXISTS
            (SELECT h FROM TREAT(d AS PathFormSpecialDept).head h)"""));
        assertEquals(List.of(2), employeeIds("""
            SELECT e FROM PathFormEmployee e JOIN e.dept d WHERE EXISTS
            (SELECT h FROM TREAT(d AS PathFormSpecialDept).head h
            WHERE h.name = 'abc')"""));
    }

    @Test
    void testStringAggregateComparison() {
        try (EntityManager em = emf.createEntityManager()) {
            List<Integer> r = em.createQuery("""
                SELECT e.id FROM PathFormEmployee e GROUP BY e.id
                HAVING MAX(e.name) = 'abc'""", Integer.class).getResultList();
            assertEquals(List.of(1), r);
            r = em.createQuery("""
                SELECT e.id FROM PathFormEmployee e GROUP BY e.id
                HAVING MIN(e.name) > 'abc'""", Integer.class).getResultList();
            assertEquals(List.of(2), r);
        }
    }

    private List<Integer> employeeIds(String jpql) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery(jpql, PathFormEmployee.class)
                .getResultList().stream().map(PathFormEmployee::getId)
                .sorted().toList();
        }
    }
}
