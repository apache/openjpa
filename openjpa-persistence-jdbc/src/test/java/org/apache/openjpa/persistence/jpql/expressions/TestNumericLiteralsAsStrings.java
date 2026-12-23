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

import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Floating point literals compared with BigDecimal fields stored as strings.
 */
class TestNumericLiteralsAsStrings extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        super.setUp(DROP_TABLES, DecimalString.class, "openjpa.jdbc.DBDictionary", "storeLargeNumbersAsStrings=true");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new DecimalString(1, new BigDecimal("25.50")));
            em.persist(new DecimalString(2, new BigDecimal("1E+10")));
            em.getTransaction().commit();
        }
    }

    @Test
    void decimalLiteralsMatchBigDecimalFields() {
        assertEquals(List.of(1L), ids("SELECT n.id FROM DecimalString n WHERE n.amount = 25.50"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM DecimalString n WHERE 25.50D = n.amount"));
        assertEquals(List.of(2L), ids("SELECT n.id FROM DecimalString n WHERE n.amount = 1E10"));
        assertEquals(List.of(1L), ids("SELECT n.id FROM DecimalString n WHERE n.amount = 25.50BD"));
    }

    @Test
    void decimalLiteralInBulkUpdate() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            assertEquals(
                    1,
                    em.createQuery("UPDATE DecimalString n SET n.amount = 12.30 WHERE n.id = 1")
                            .executeUpdate());
            em.getTransaction().commit();
        }
        assertEquals(List.of(1L), ids("SELECT n.id FROM DecimalString n WHERE n.amount = 12.30BD"));
    }

    private List<?> ids(String jpql) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery(jpql).getResultList();
        }
    }
}
