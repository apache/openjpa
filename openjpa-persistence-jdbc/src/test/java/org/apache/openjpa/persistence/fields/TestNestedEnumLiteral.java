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
package org.apache.openjpa.persistence.fields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.test.SingleEMTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Fully qualified literals of nested enums in JPQL.
 */
class TestNestedEnumLiteral extends SingleEMTestCase {

    private static final String TYPE = "org.apache.openjpa.persistence.fields.NestedEnumHolder.NumberType";

    @BeforeEach
    public void setUp() {
        setUp(NestedEnumHolder.class, CLEAR_TABLES);
        em.getTransaction().begin();
        em.persist(
                new NestedEnumHolder(1, true, NestedEnumHolder.NumberType.ONE, NestedEnumHolder.NumberType.Parity.ODD));
        em.persist(new NestedEnumHolder(
                2, false, NestedEnumHolder.NumberType.PRIME, NestedEnumHolder.NumberType.Parity.EVEN));
        em.persist(new NestedEnumHolder(
                3, true, NestedEnumHolder.NumberType.PRIME, NestedEnumHolder.NumberType.Parity.ODD));
        em.persist(new NestedEnumHolder(
                4, false, NestedEnumHolder.NumberType.COMPOSITE, NestedEnumHolder.NumberType.Parity.EVEN));
        em.getTransaction().commit();
        em.clear();
    }

    @Test
    void nestedEnumLiteral() {
        assertIds("SELECT e FROM NestedEnumHolder e WHERE e.numType = " + TYPE + ".PRIME ORDER BY e.id", 2L, 3L);
    }

    @Test
    void nestedEnumLiteralAndBooleanLiteral() {
        assertIds("SELECT e FROM NestedEnumHolder e WHERE e.odd = false AND e.numType = " + TYPE + ".PRIME", 2L);
    }

    @Test
    void doublyNestedEnumLiteral() {
        assertIds("SELECT e FROM NestedEnumHolder e WHERE e.parity = " + TYPE + ".Parity.ODD ORDER BY e.id", 1L, 3L);
    }

    @Test
    void nestedEnumLiteralInUpdate() {
        em.getTransaction().begin();
        assertEquals(
                1,
                em.createQuery("UPDATE NestedEnumHolder e SET e.numType = " + TYPE + ".COMPOSITE WHERE e.numType = "
                                + TYPE + ".ONE")
                        .executeUpdate());
        em.getTransaction().commit();
        em.clear();
        assertIds("SELECT e FROM NestedEnumHolder e WHERE e.numType = " + TYPE + ".COMPOSITE ORDER BY e.id", 1L, 4L);
    }

    @Test
    void nestedEnumLiteralsInList() {
        assertIds(
                "SELECT e FROM NestedEnumHolder e WHERE e.numType IN (" + TYPE + ".ONE, " + TYPE
                        + ".COMPOSITE) ORDER BY e.id",
                1L,
                4L);
    }

    @Test
    void nestedEnumLiteralsNotInList() {
        assertIds(
                "SELECT e FROM NestedEnumHolder e WHERE e.numType NOT IN (" + TYPE + ".ONE, " + TYPE
                        + ".COMPOSITE) ORDER BY e.id",
                2L,
                3L);
    }

    @Test
    void singleNestedEnumLiteralInList() {
        assertIds("SELECT e FROM NestedEnumHolder e WHERE e.numType IN (" + TYPE + ".PRIME) ORDER BY e.id", 2L, 3L);
    }

    @Test
    void doublyNestedEnumLiteralInList() {
        assertIds(
                "SELECT e FROM NestedEnumHolder e WHERE e.parity IN (" + TYPE + ".Parity.EVEN) ORDER BY e.id", 2L, 4L);
    }

    @Test
    void nestedEnumLiteralsAndParameterInList() {
        List<NestedEnumHolder> result = em.createQuery(
                        "SELECT e FROM NestedEnumHolder e WHERE e.numType IN (" + TYPE + ".ONE, :type) ORDER BY e.id",
                        NestedEnumHolder.class)
                .setParameter("type", NestedEnumHolder.NumberType.COMPOSITE)
                .getResultList();
        assertEquals(
                List.of(1L, 4L), result.stream().map(NestedEnumHolder::getId).toList());
    }

    @Test
    void nestedEnumLiteralsAndParameterNotInList() {
        List<NestedEnumHolder> result = em.createQuery(
                        "SELECT e FROM NestedEnumHolder e WHERE e.numType NOT IN (" + "?1, " + TYPE
                                + ".ONE) ORDER BY e.id",
                        NestedEnumHolder.class)
                .setParameter(1, NestedEnumHolder.NumberType.COMPOSITE)
                .getResultList();
        assertEquals(
                List.of(2L, 3L), result.stream().map(NestedEnumHolder::getId).toList());
    }

    @Test
    void nestedEnumLiteralWithAliasNamedLikePackage() {
        assertIds(
                "SELECT org FROM NestedEnumHolder org WHERE org.numType = " + TYPE + ".PRIME ORDER BY org.id", 2L, 3L);
    }

    @Test
    void nestedEnumLiteralInListWithAliasNamedLikePackage() {
        assertIds(
                "SELECT org FROM NestedEnumHolder org WHERE org.parity IN (" + TYPE + ".Parity.EVEN) ORDER BY org.id",
                2L,
                4L);
    }

    @Test
    void unknownEnumConstantInList() {
        ArgumentException e = assertThrows(
                ArgumentException.class,
                () -> em.createQuery("SELECT e FROM NestedEnumHolder e WHERE e.numType IN (" + TYPE + ".SQUARE)")
                        .getResultList());
        assertTrue(e.getMessage().contains("No field named \"SQUARE\" in \"NumberType\""), e.getMessage());
    }

    @Test
    void pathInList() {
        ArgumentException e = assertThrows(
                ArgumentException.class,
                () -> em.createQuery("SELECT e FROM NestedEnumHolder e WHERE e.numType IN (e.numType)")
                        .getResultList());
        assertTrue(e.getMessage().contains("IN item \"e.numType\""), e.getMessage());
    }

    private void assertIds(String jpql, Long... expected) {
        List<NestedEnumHolder> result =
                em.createQuery(jpql, NestedEnumHolder.class).getResultList();
        assertEquals(
                List.of(expected), result.stream().map(NestedEnumHolder::getId).toList());
    }
}
