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
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.OracleDictionary;
import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.common.apps.Address;
import org.apache.openjpa.persistence.common.apps.CompUser;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the invocation of database functions with FUNCTION(name, args...)
 * in JPQL.
 */
class TestFunctionInvocation extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, CompUser.class, Address.class);

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new CompUser("Bob", "pc1", null, 21));
            em.persist(new CompUser("Alice", "pc2", null, 36));
            em.getTransaction().commit();
        }
    }

    @Test
    void functionInSelectClause() {
        try (EntityManager em = emf.createEntityManager()) {
            resetSQL();
            List<?> result = em.createQuery("SELECT FUNCTION('UPPER', u.name) FROM CompUser u WHERE u.name = 'Bob'")
                    .getResultList();

            assertEquals(List.of("BOB"), result);
            assertContainsSQL("UPPER(t0.name)");
        }
    }

    @Test
    void functionInWhereClause() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> result = em.createQuery(
                            "SELECT u.name FROM CompUser u WHERE FUNCTION('UPPER', u.name) = 'ALICE'", String.class)
                    .getResultList();

            assertEquals(List.of("Alice"), result);
        }
    }

    @Test
    void functionInArithmeticComparisonWithParameter() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> result = em.createQuery(
                            "SELECT u.name FROM CompUser u WHERE FUNCTION('ABS', u.age - 40) < :diff", String.class)
                    .setParameter("diff", 10)
                    .getResultList();

            assertEquals(List.of("Alice"), result);
        }
    }

    @Test
    void functionWithSeveralArguments() {
        try (EntityManager em = emf.createEntityManager()) {
            resetSQL();
            List<?> result = em.createQuery("SELECT FUNCTION('COALESCE', u.computerName, u.name) FROM CompUser u "
                            + "WHERE u.name = 'Bob'")
                    .getResultList();

            assertEquals(List.of("pc1"), result);
            assertContainsSQL("COALESCE(t0.compName, t0.name)");
        }
    }

    @Test
    void functionInOrderBy() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> result = em.createQuery(
                            "SELECT u.name FROM CompUser u ORDER BY FUNCTION('ABS', u.age - 30)", String.class)
                    .getResultList();

            assertEquals(List.of("Alice", "Bob"), result);
        }
    }

    @Test
    void functionWithoutArguments() {
        DBDictionary dict = ((JDBCConfiguration) emf.getConfiguration()).getDBDictionaryInstance();
        assumeFalse(dict instanceof OracleDictionary, "Oracle has no PI() function");
        boolean requiresCast = dict.requiresCastForMathFunctions;
        try (EntityManager em = emf.createEntityManager()) {
            // the SQL of a function call depends on this setting: check the database's own variant and the one
            // without casts, with a different query text each time so that the cached SQL is not reused
            boolean[] variants = requiresCast ? new boolean[] {true, false} : new boolean[] {false};
            for (boolean cast : variants) {
                dict.requiresCastForMathFunctions = cast;
                resetSQL();
                List<String> result = em.createQuery(
                                "SELECT u.name FROM CompUser u WHERE u.age < FUNCTION('PI') * " + (cast ? 10 : 11),
                                String.class)
                        .getResultList();

                assertEquals(List.of("Bob"), result);
                assertContainsSQL("PI()");
            }
        } finally {
            dict.requiresCastForMathFunctions = requiresCast;
        }
    }

    @Test
    void functionInInExpression() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> result = em.createQuery(
                            "SELECT u.name FROM CompUser u WHERE FUNCTION('UPPER', u.name) IN ('BOB', 'CAROL')",
                            String.class)
                    .getResultList();

            assertEquals(List.of("Bob"), result);
        }
    }

    @Test
    void functionInNullComparison() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> result = em.createQuery(
                            "SELECT u.name FROM CompUser u WHERE FUNCTION('COALESCE', u.computerName, u.name) IS NOT NULL "
                                    + "ORDER BY u.name",
                            String.class)
                    .getResultList();

            assertEquals(List.of("Alice", "Bob"), result);
        }
    }

    @Test
    void criteriaFunctionWithUnknownResultType() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object> q = cb.createQuery(Object.class);
            Root<CompUser> u = q.from(CompUser.class);
            q.select(cb.function("UPPER", Object.class, u.get("name")));
            q.where(cb.equal(u.get("name"), "Bob"));

            assertEquals(List.of("BOB"), em.createQuery(q).getResultList());
        }
    }

    @Test
    void functionNameMustBeAnIdentifier() {
        try (EntityManager em = emf.createEntityManager()) {
            ArgumentException e = assertThrows(
                    ArgumentException.class,
                    () -> em.createQuery("SELECT FUNCTION('UPPER(u.name) --', u.name) FROM CompUser u")
                            .getResultList());
            assertTrue(e.getMessage().contains("is not a valid function name"), e.getMessage());
        }
    }
}
