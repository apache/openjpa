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
package org.apache.openjpa.persistence.jpql.clauses;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * ORDER BY a scalar expression that starts with a path or an identification variable.
 */
class TestOrderByScalarExpression extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        super.setUp(DROP_TABLES, OrderByItem.class);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new OrderByItem(1, 20, 15, "b"));
            em.persist(new OrderByItem(2, 10, 0, "a"));
            em.persist(new OrderByItem(3, 30, 28, "c"));
            em.getTransaction().commit();
        }
    }

    @Test
    void orderByPathPlusLiteral() {
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary + 1", 2, 1, 3);
    }

    @Test
    void orderByPathMinusPath() {
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary - e.bonus", 3, 1, 2);
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary - e.bonus DESC", 2, 1, 3);
    }

    @Test
    void orderByPathTimesAndDivide() {
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary * -1", 3, 1, 2);
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary / 2 DESC", 3, 1, 2);
    }

    @Test
    void orderByPathWithParameter() {
        try (EntityManager em = emf.createEntityManager()) {
            List<Integer> ids = em.createQuery("SELECT e.id FROM OrderByItem e ORDER BY e.salary * :f", Integer.class)
                    .setParameter("f", -1)
                    .getResultList();
            assertEquals(List.of(3, 1, 2), ids);
        }
    }

    @Test
    void orderByConcat() {
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.name || 'x'", 2, 1, 3);
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.name || 'x' DESC", 3, 1, 2);
    }

    @Test
    void orderByExpressionAndPath() {
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary - e.bonus ASC, e.id DESC", 3, 1, 2);
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.id, e.salary + e.bonus DESC", 1, 2, 3);
    }

    @Test
    void orderByPath() {
        assertOrder("SELECT e FROM OrderByItem e ORDER BY e.salary DESC", 3, 1, 2);
        assertOrder("SELECT e FROM OrderByItem e ORDER BY ABS(e.salary)", 2, 1, 3);
    }

    private void assertOrder(String jpql, Integer... expected) {
        try (EntityManager em = emf.createEntityManager()) {
            List<Integer> ids = em.createQuery(jpql, OrderByItem.class).getResultList().stream()
                    .map(OrderByItem::getId)
                    .toList();
            assertEquals(List.of(expected), ids, jpql);
        }
    }
}
