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
package org.apache.openjpa.persistence.jpql.entityjoin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Joins to an entity in JPQL, as in {@code JOIN Entity e ON ...}.
 */
class TestEntityJoin extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        List<Object> props = new ArrayList<>(List.of(
                EJEmployee.class,
                EJDepartment.class,
                EJSpecialDepartment.class,
                EJLocation.class,
                EJAddress.class,
                EJVehicle.class,
                EJCar.class,
                DROP_TABLES));
        props.addAll(List.of(getProperties()));
        setUp(props.toArray());

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            EJLocation berlin = new EJLocation(1, "Berlin");
            em.persist(berlin);
            em.persist(new EJDepartment(1, 10, "Sales", berlin));
            em.persist(new EJSpecialDepartment(2, 20, "Research", null));
            em.persist(new EJEmployee(1, "Smith", 10));
            em.persist(new EJEmployee(2, "Jones", 20));
            em.persist(new EJEmployee(3, "Brown", 90));
            em.persist(new EJEmployee(4, "Miller", 10));
            em.persist(new EJCar(1, 1, "Beetle"));
            em.persist(new EJVehicle(2, 2));
            em.getTransaction().commit();
        }
    }

    /**
     * Return the additional properties of the persistence unit.
     */
    protected Object[] getProperties() {
        return new Object[0];
    }

    @Test
    void innerJoin() {
        List<String> expected = List.of("Jones Research", "Miller Sales", "Smith Sales");
        assertEquals(
                expected,
                rows("SELECT e.name, d.name FROM EJEmployee e"
                        + " JOIN EJDepartment d ON d.code = e.deptCode ORDER BY e.name"));
        assertEquals(
                expected,
                rows("SELECT e.name, d.name FROM EJEmployee e"
                        + " INNER JOIN EJDepartment AS d ON e.deptCode = d.code"
                        + " ORDER BY e.name"));
    }

    @Test
    void innerJoinWithWhere() {
        assertEquals(
                List.of("Miller", "Smith"),
                rows("SELECT e.name"
                        + " FROM EJEmployee e JOIN EJDepartment d ON d.code = e.deptCode"
                        + " WHERE d.name = 'Sales' ORDER BY e.name"));
    }

    @Test
    void innerJoinWithoutOn() {
        assertEquals(List.of("8"), rows("SELECT COUNT(e) FROM EJEmployee e" + " JOIN EJDepartment d"));
    }

    @Test
    void leftJoin() {
        assertEquals(
                List.of("Brown null", "Jones Research", "Miller Sales", "Smith Sales"),
                rows("SELECT e.name, d.name FROM EJEmployee e"
                        + " LEFT JOIN EJDepartment d ON d.code = e.deptCode"
                        + " ORDER BY e.name"));
    }

    @Test
    void leftJoinRestrictsJoinedRowsOnly() {
        assertEquals(
                List.of("Brown null", "Jones null", "Miller Sales", "Smith Sales"),
                rows("SELECT e.name, d.name FROM EJEmployee e"
                        + " LEFT OUTER JOIN EJDepartment d"
                        + " ON d.code = e.deptCode AND d.name = 'Sales'"
                        + " ORDER BY e.name"));
    }

    @Test
    void leftJoinWithWhereOnJoinedEntity() {
        assertEquals(
                List.of("Brown"),
                rows("SELECT e.name FROM EJEmployee e"
                        + " LEFT JOIN EJDepartment d ON d.code = e.deptCode"
                        + " WHERE d.id IS NULL"));
    }

    @Test
    void selectJoinedEntity() {
        try (EntityManager em = emf.createEntityManager()) {
            List<EJDepartment> r = em.createQuery(
                            "SELECT d FROM EJEmployee e"
                                    + " JOIN EJDepartment d ON d.code = e.deptCode"
                                    + " WHERE e.name = 'Jones'",
                            EJDepartment.class)
                    .getResultList();
            assertEquals(1, r.size());
            assertEquals("Research", r.get(0).getName());
        }
    }

    @Test
    void joinPathOfJoinedEntity() {
        assertEquals(
                List.of("Miller Berlin", "Smith Berlin"),
                rows("SELECT e.name, l.name FROM EJEmployee e"
                        + " JOIN EJDepartment d ON d.code = e.deptCode"
                        + " JOIN d.location l ORDER BY e.name"));
        assertEquals(
                List.of("Brown null", "Jones null", "Miller Berlin", "Smith Berlin"),
                rows("SELECT e.name, l.name FROM EJEmployee e"
                        + " LEFT JOIN EJDepartment d ON d.code = e.deptCode"
                        + " LEFT JOIN d.location l ORDER BY e.name"));
    }

    @Test
    void pathOfJoinedEntity() {
        assertEquals(
                List.of("Miller Berlin", "Smith Berlin"),
                rows("SELECT e.name, d.location.name FROM EJEmployee e"
                        + " JOIN EJDepartment d ON d.code = e.deptCode"
                        + " WHERE d.location.name = 'Berlin' ORDER BY e.name"));
    }

    @Test
    void joinToSubclass() {
        assertEquals(
                List.of("Jones"),
                rows("SELECT e.name FROM EJEmployee e" + " JOIN EJSpecialDepartment s ON s.code = e.deptCode"));
        assertEquals(
                List.of("Brown null", "Jones Research", "Miller null", "Smith null"),
                rows("SELECT e.name, s.name FROM EJEmployee e"
                        + " LEFT JOIN EJSpecialDepartment s ON s.code = e.deptCode"
                        + " ORDER BY e.name"));
    }

    @Test
    void joinToJoinedSubclass() {
        assertEquals(
                List.of("Smith Beetle"),
                rows("SELECT e.name, c.model" + " FROM EJEmployee e JOIN EJCar c ON c.ownerId = e.id"));
        assertEquals(
                List.of("Brown null", "Jones null", "Miller null", "Smith Beetle"),
                rows("SELECT e.name, c.model FROM EJEmployee e"
                        + " LEFT JOIN EJCar c ON c.ownerId = e.id ORDER BY e.name"));
        assertEquals(
                List.of("Brown null", "Jones 2", "Miller null", "Smith 1"),
                rows("SELECT e.name, v.id FROM EJEmployee e"
                        + " LEFT JOIN EJVehicle v ON v.ownerId = e.id ORDER BY e.name"));
    }

    @Test
    void selfJoin() {
        assertEquals(
                List.of("Miller Smith", "Smith Miller"),
                rows("SELECT e.name, o.name FROM EJEmployee e"
                        + " JOIN EJEmployee o ON o.deptCode = e.deptCode AND o.id <> e.id"
                        + " ORDER BY e.name"));
    }

    @Test
    void twoEntityJoins() {
        assertEquals(
                List.of("Brown null null", "Jones Research null", "Miller Sales Berlin", "Smith Sales Berlin"),
                rows("SELECT e.name, d.name, l.name FROM EJEmployee e"
                        + " LEFT JOIN EJDepartment d ON d.code = e.deptCode"
                        + " LEFT JOIN EJLocation l ON l.id = d.location.id"
                        + " ORDER BY e.name"));
    }

    @Test
    void mixedWithPathJoin() {
        assertEquals(
                List.of("Berlin Miller", "Berlin Smith"),
                rows("SELECT l.name, e.name FROM EJDepartment d"
                        + " JOIN d.location l JOIN EJEmployee e ON e.deptCode = d.code"
                        + " ORDER BY e.name"));
    }

    @Test
    void entityJoinInSubquery() {
        assertEquals(
                List.of("Jones", "Miller", "Smith"),
                rows("SELECT e.name FROM EJEmployee e WHERE EXISTS"
                        + " (SELECT d.id FROM EJEmployee e2"
                        + " JOIN EJDepartment d ON d.code = e2.deptCode"
                        + " WHERE e2.id = e.id) ORDER BY e.name"));
    }

    @Test
    void entityJoinInSubqueryCount() {
        assertEquals(
                List.of("Jones", "Miller", "Smith"),
                rows("SELECT e.name FROM EJEmployee e WHERE"
                        + " (SELECT COUNT(d) FROM EJEmployee e2"
                        + " JOIN EJDepartment d ON d.code = e2.deptCode"
                        + " WHERE e2.id = e.id) = 1 ORDER BY e.name"));
    }

    @Test
    void leftEntityJoinInSubquery() {
        assertEquals(
                List.of("Brown"),
                rows("SELECT e.name FROM EJEmployee e"
                        + " WHERE EXISTS (SELECT e2.id FROM EJEmployee e2"
                        + " LEFT JOIN EJDepartment d ON d.code = e2.deptCode"
                        + " WHERE e2.id = e.id AND d.id IS NULL)"));
        assertEquals(
                List.of("Brown"),
                rows("SELECT e.name FROM EJEmployee e"
                        + " WHERE e.id IN (SELECT e2.id FROM EJEmployee e2"
                        + " LEFT JOIN EJDepartment d ON d.code = e2.deptCode"
                        + " WHERE d.id IS NULL)"));
        assertEquals(
                List.of("Brown", "Jones", "Miller", "Smith"),
                rows("SELECT e.name FROM EJEmployee e WHERE"
                        + " (SELECT COUNT(e2) FROM EJEmployee e2"
                        + " LEFT JOIN EJDepartment d ON d.code = e2.deptCode"
                        + " WHERE e2.id = e.id) = 1 ORDER BY e.name"));
    }

    @Test
    void unknownEntity() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> em.createQuery("SELECT e FROM EJEmployee e JOIN NoSuchEntity n ON n.id = e.id")
                            .getResultList());
        }
    }

    /**
     * Run the given query and return its rows as strings of the values
     * separated by spaces.
     */
    protected List<String> rows(String jpql) {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> result = new ArrayList<>();
            for (Object row : em.createQuery(jpql).getResultList()) {
                result.add(toString(row));
            }
            return result;
        }
    }

    protected static String toString(Object row) {
        if (row instanceof Object[] values) {
            StringBuilder buf = new StringBuilder();
            for (Object value : values) {
                if (!buf.isEmpty()) {
                    buf.append(' ');
                }
                buf.append(value);
            }
            return buf.toString();
        }
        return String.valueOf(row);
    }
}
