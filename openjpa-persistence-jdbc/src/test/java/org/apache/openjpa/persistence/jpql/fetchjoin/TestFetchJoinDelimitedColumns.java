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
package org.apache.openjpa.persistence.jpql.fetchjoin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.PostgresDictionary;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Fetch joins read the columns of each joined table, also if their names are
 * delimited and the same table is joined several times.
 */
class TestFetchJoinDelimitedColumns extends SQLListenerTestCase {

    private static final int NODES = 4;

    @Override
    protected boolean isSupported(DBDictionary dict) {
        // PostgresDictionary does not keep the delimiters of a reserved word,
        // the flag is null until the first connection
        return !(dict instanceof PostgresDictionary) && !Boolean.FALSE.equals(dict.supportsDelimitedIdentifiers);
    }

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, FetchJoinNode.class, FetchJoinTag.class);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            FetchJoinNode parent = null;
            for (int i = 1; i <= NODES; i++) {
                FetchJoinTag first = new FetchJoinTag(10 + i, "first" + i, 1000 + i);
                FetchJoinTag second = new FetchJoinTag(20 + i, "second" + i, 2000 + i);
                em.persist(first);
                em.persist(second);
                FetchJoinNode node = new FetchJoinNode(i, parent, first, second);
                em.persist(node);
                parent = node;
            }
            em.getTransaction().commit();
        }
        resetSQL();
    }

    @Test
    void testTwoJoinsToTheSameTable() {
        try (EntityManager em = emf.createEntityManager()) {
            List<FetchJoinNode> nodes = em.createQuery("""
                SELECT n FROM FetchJoinNode n JOIN FETCH n.firstTag JOIN FETCH n.secondTag
                ORDER BY n.id""", FetchJoinNode.class).getResultList();
            assertEquals(NODES, nodes.size());
            for (int i = 1; i <= NODES; i++) {
                FetchJoinNode node = nodes.get(i - 1);
                assertNode(i, node);
                assertTag(10 + i, "first" + i, 1000 + i, node.getFirstTag());
                assertTag(20 + i, "second" + i, 2000 + i, node.getSecondTag());
            }
            assertEquals(1, sql.size(), () -> "The joins load all data: " + sql);
        }
    }

    @Test
    void testSelfJoin() {
        try (EntityManager em = emf.createEntityManager()) {
            // only the nodes with an even id are roots, so that the parents
            // are read from the joined table
            List<FetchJoinNode> nodes = em.createQuery("""
                SELECT n FROM FetchJoinNode n JOIN FETCH n.parent
                WHERE n.id IN (2, 4) ORDER BY n.id""", FetchJoinNode.class).getResultList();
            assertEquals(2, nodes.size());
            for (int i = 0; i < 2; i++) {
                int id = 2 * i + 2;
                assertNode(id, nodes.get(i));
                assertNode(id - 1, nodes.get(i).getParent());
            }
            assertEquals(1, sql.size(), () -> "The join loads all data: " + sql);
        }
    }

    @Test
    void testOuterSelfJoin() {
        try (EntityManager em = emf.createEntityManager()) {
            List<FetchJoinNode> nodes = em.createQuery("""
                SELECT n FROM FetchJoinNode n LEFT JOIN FETCH n.parent
                ORDER BY n.id""", FetchJoinNode.class).getResultList();
            assertEquals(NODES, nodes.size());
            assertNull(nodes.get(0).getParent());
            for (int i = 2; i <= NODES; i++) {
                assertNode(i, nodes.get(i - 1));
                assertNode(i - 1, nodes.get(i - 1).getParent());
            }
            assertEquals(1, sql.size(), () -> "The join loads all data: " + sql);
        }
    }

    private static void assertNode(int id, FetchJoinNode node) {
        assertEquals(id, node.getId());
        assertEquals("node" + id, node.getName());
        assertEquals(100 + id, node.getPosition());
    }

    private static void assertTag(int id, String name, int position, FetchJoinTag tag) {
        assertEquals(id, tag.getId());
        assertEquals(name, tag.getName());
        assertEquals(position, tag.getPosition());
    }
}
