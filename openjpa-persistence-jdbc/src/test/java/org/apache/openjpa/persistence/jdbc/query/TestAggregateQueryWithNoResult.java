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
package org.apache.openjpa.persistence.jdbc.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.jdbc.query.domain.Chess;
import org.apache.openjpa.persistence.jdbc.query.domain.Game;
import org.apache.openjpa.persistence.jdbc.query.domain.IndoorGame;
import org.apache.openjpa.persistence.jdbc.query.domain.Scrabble;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests Aggregate Query that has no record.
 *
 * SUM() and COUNT() always return Long, AVG() always returns Double.
 * MAX(), MIN() preserves the type of aggregated field.
 *
 * @author Pinaki Poddar
 *
 */
class TestAggregateQueryWithNoResult extends SingleEMFTestCase {
    EntityManager em;

    @BeforeEach
    public void setUp() {
        super.setUp(
                CLEAR_TABLES,
                "openjpa.Compatibility",
                "ReturnNullOnAggregateResult=false", // OPENJPA-1794
                Game.class,
                IndoorGame.class,
                Scrabble.class,
                Chess.class);
        em = emf.createEntityManager();
        assertTrue(em.createQuery("select p from Scrabble p").getResultList().isEmpty());
    }

    @Test
    void sumWithNoResult() {
        String jpql = "SELECT SUM(g.nTile) FROM Scrabble g";

        Long result = (Long) em.createQuery(jpql).getSingleResult();

        assertNotNull(result);
        assertEquals(result, Long.valueOf(0));
    }

    @Test
    void avgWithNoResult() {
        String jpql = "SELECT AVG(g.nTile) FROM Scrabble g";

        Double result = (Double) em.createQuery(jpql).getSingleResult();

        assertNotNull(result);
        assertEquals(result, Double.valueOf(0));
    }

    @Test
    void countWithNoResult() {
        String jpql = "SELECT COUNT(g.nTile) FROM Scrabble g";

        Long result = (Long) em.createQuery(jpql).getSingleResult();

        assertNotNull(result);
        assertEquals(result, Long.valueOf(0));
    }

    @Test
    void maxWithNoResult() {
        String jpql = "SELECT MAX(g.nTile) FROM Scrabble g";

        Integer result = (Integer) em.createQuery(jpql).getSingleResult();

        assertNotNull(result);
        assertEquals(result, Integer.valueOf(0));
    }

    @Test
    void minWithNoResult() {
        String jpql = "SELECT MIN(g.nTile) FROM Scrabble g";

        Integer result = (Integer) em.createQuery(jpql).getSingleResult();

        assertNotNull(result);
        assertEquals(result, Integer.valueOf(0));
    }
}
