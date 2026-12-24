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
package org.apache.openjpa.persistence.jpql.expressions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.kernel.QueryImpl;
import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Numeric literals with the suffixes BI and BD, and the types of numeric
 * literals, evaluated by the database and in memory.
 */
class TestNumericLiterals extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        super.setUp(DROP_TABLES, SignedOperands.class);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new SignedOperands(1, 7, 3, (short) 2, 10L, new BigDecimal("25.5"), 1.5));
            em.persist(new SignedOperands(2, -4, 5, (short) -3, -20L, new BigDecimal("-15.5"), -0.5));
            em.getTransaction().commit();
        }
    }

    @Test
    void suffixesInWhere() {
        assertEquals(List.of(1L, 2L), ids("SELECT n.id FROM SignedOperands n WHERE n.intA < 10BI ORDER BY n.id"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.intA > 1.5BD"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA > 20BD"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA = 25.5bd"));
        assertEquals(List.of(2L), ids("SELECT n.id FROM SignedOperands n WHERE n.longA = -20bi"));
        assertEquals(List.of(2L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA = -1.55E1BD"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.intA < 10L AND n.intA > 1.5D"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA = 25.5"));
        assertEquals(List.of(2L), ids("SELECT n.id FROM SignedOperands n WHERE n.doubleA = -0.5F"));
    }

    @Test
    void literalTypes() {
        try (EntityManager em = emf.createEntityManager()) {
            assertValue(10, literal(em, "10"));
            assertValue(10L, literal(em, "10L"));
            assertValue(BigInteger.TEN, literal(em, "10BI"));
            assertValue(BigInteger.valueOf(-10), literal(em, "-10bi"));
            assertValue(1.5d, literal(em, "1.5"));
            assertValue(-1.5d, literal(em, "-1.5D"));
            assertValue(1.5f, literal(em, "1.5F"));
            assertValue(new BigDecimal("1.5"), literal(em, "1.5BD"));
            assertValue(new BigDecimal("-1.5"), literal(em, "-1.5BD"));
            assertValue(new BigDecimal("2"), literal(em, "2BD"));
            assertValue(new BigDecimal("1.5E+3"), literal(em, "1.5E3BD"));
            assertValue(1500d, literal(em, "1.5E3"));
        }
    }

    @Test
    void arithmeticTypes() {
        Object[] row = single("SELECT n.intA * 1.5, n.intA - 1.5BD, n.intA + 1BI, n.decA * 2.0, "
                + "n.decA * 2BD, n.intA * 0.5F, n.longA + 1BI FROM SignedOperands n WHERE n.id = 1");
        assertValue(10.5d, row[0]);
        assertDecimal(new BigDecimal("5.5"), row[1]);
        assertValue(BigInteger.valueOf(8), row[2]);
        assertDecimal(new BigDecimal("51"), row[3]);
        assertDecimal(new BigDecimal("51"), row[4]);
        assertValue(3.5f, row[5]);
        assertValue(BigInteger.valueOf(11), row[6]);
    }

    @Test
    void exactDecimalWithBigDecimal() {
        Object[] row = single("SELECT n.decA * 1.1, n.doubleA * 1.1 FROM SignedOperands n WHERE n.id = 1");
        assertDecimal(new BigDecimal("28.05"), row[0]);
        assertEquals(Double.class, row[1].getClass());
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA * 1.1 = 28.05"));
        assertEquals(List.of(2L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA IN (-15.5, 0.1)"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM SignedOperands n WHERE n.decA BETWEEN 25.4 AND 25.6F"));
    }

    @Test
    void inMemory() {
        try (EntityManager em = emf.createEntityManager()) {
            List<?> candidates =
                    em.createQuery("SELECT n FROM SignedOperands n").getResultList();
            Object[] row = (Object[]) query(
                            em,
                            candidates,
                            "SELECT n.intA * 1.5, n.intA - 1.5BD, "
                                    + "n.intA + 1BI, n.decA * 2.0 FROM SignedOperands n WHERE n.id = 1")
                    .getSingleResult();
            assertValue(10.5d, row[0]);
            assertDecimal(new BigDecimal("5.5"), row[1]);
            assertValue(BigInteger.valueOf(8), row[2]);
            assertDecimal(new BigDecimal("51"), row[3]);
            assertEquals(
                    List.of(1L),
                    query(em, candidates, "SELECT n.id FROM SignedOperands n WHERE n.intA < 10BI AND n.decA > 20.5BD")
                            .getResultList());
        }
    }

    @Test
    void invalidSuffixes() {
        try (EntityManager em = emf.createEntityManager()) {
            assertThrows(
                    ArgumentException.class,
                    () -> em.createQuery("SELECT n.id FROM SignedOperands n WHERE n.intA < 1.5BI")
                            .getResultList());
            assertThrows(
                    ArgumentException.class,
                    () -> em.createQuery("SELECT n.id FROM SignedOperands n WHERE n.intA < ?1BI")
                            .getResultList());
        }
    }

    @Test
    void decimalLiteralsAsBigDecimalWithCompatibilityOption() {
        try (OpenJPAEntityManagerFactorySPI other =
                        createEMF(SignedOperands.class, "openjpa.Compatibility", "DecimalLiteralsAsBigDecimal=true");
                EntityManager em = other.createEntityManager()) {
            assertValue(new BigDecimal("1.5"), literal(em, "1.5"));
            assertValue(new BigDecimal("-1.5"), literal(em, "-1.5D"));
            assertValue(new BigDecimal("1.5"), literal(em, "1.5F"));
            assertValue(new BigDecimal("1.5"), literal(em, "1.5BD"));
            assertValue(10, literal(em, "10"));
            Object[] row = (Object[])
                    em.createQuery("SELECT n.intA * 1.5, n.intA + 1BI FROM SignedOperands n " + "WHERE n.id = 1")
                            .getSingleResult();
            assertDecimal(new BigDecimal("10.5"), row[0]);
            assertValue(BigInteger.valueOf(8), row[1]);
        }
    }

    private List<?> ids(String jpql) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery(jpql).getResultList();
        }
    }

    private Object[] single(String jpql) {
        try (EntityManager em = emf.createEntityManager()) {
            return (Object[]) em.createQuery(jpql).getSingleResult();
        }
    }

    /**
     * Return the value of the given literal, evaluated in memory.
     */
    private static Object literal(EntityManager em, String literal) {
        List<?> candidates =
                em.createQuery("SELECT n FROM SignedOperands n WHERE n.id = 1").getResultList();
        return query(em, candidates, "SELECT " + literal + " FROM SignedOperands n")
                .getSingleResult();
    }

    private static org.apache.openjpa.persistence.QueryImpl<?> query(
            EntityManager em, List<?> candidates, String jpql) {
        org.apache.openjpa.persistence.QueryImpl<?> q =
                (org.apache.openjpa.persistence.QueryImpl<?>) em.createQuery(jpql);
        ((QueryImpl) q.getDelegate()).setCandidateCollection(candidates);
        return q;
    }

    private static void assertValue(Object expected, Object actual) {
        assertEquals(expected.getClass(), actual == null ? null : actual.getClass());
        assertEquals(expected, actual);
    }

    private static void assertDecimal(BigDecimal expected, Object actual) {
        assertEquals(BigDecimal.class, actual == null ? null : actual.getClass());
        assertEquals(0, expected.compareTo((BigDecimal) actual), expected + " != " + actual);
    }
}
