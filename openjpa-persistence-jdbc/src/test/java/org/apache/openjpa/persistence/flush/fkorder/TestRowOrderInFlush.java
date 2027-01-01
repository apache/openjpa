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
package org.apache.openjpa.persistence.flush.fkorder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.kernel.BatchingConstraintUpdateManager;
import org.apache.openjpa.jdbc.kernel.PreparedStatementManager;
import org.apache.openjpa.jdbc.sql.Row;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The order of the rows that are sorted by their foreign keys: referenced rows
 * first (last for deletes), then the rows of a table together, then the order
 * of the operations.
 */
class TestRowOrderInFlush extends SQLListenerTestCase {

    private static final int ROUNDS = 5;

    private static final List<String> PARENTS = List.of("p1", "p2");
    private static final List<String> CHILDREN = List.of("c3", "c1", "c5", "c2", "c4", "c6");
    private static final List<String> SIBLINGS = List.of("s3", "s1", "s5", "s2", "s4", "s6");

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                FkoParent.class,
                FkoChild.class,
                FkoSibling.class,
                FkoLink.class,
                "openjpa.jdbc.UpdateManager",
                RecordingUpdateManager.class.getName());
    }

    /**
     * Without batches there is one statement for each row.
     */
    @Test
    void sameOrderInEveryFlush() {
        getDbDictionary(emf).setBatchLimit(0);
        for (int i = 0; i < ROUNDS; i++) {
            persistMixed();
            assertEquals(concat(PARENTS, CHILDREN, SIBLINGS), takeRows());
            assertStatements("INSERT INTO ", 2, 6, 6, true);

            removeMixed();
            assertEquals(concat(CHILDREN, SIBLINGS, PARENTS), takeRows());
            assertStatements("DELETE FROM ", 2, 6, 6, false);
        }
    }

    @Test
    void oneBatchForEachTable() {
        getDbDictionary(emf).setBatchLimit(50);
        for (int i = 0; i < ROUNDS; i++) {
            persistMixed();
            assertStatements("INSERT INTO ", 1, 1, 1, true);

            removeMixed();
            assertStatements("DELETE FROM ", 1, 1, 1, false);
        }
    }

    /**
     * The rows of one table reference each other in a cycle, so a key is set
     * to null and the order is calculated a second time.
     */
    @Test
    void sameOrderWithCycle() {
        List<String> inserts = null;
        List<String> deletes = null;
        for (int i = 0; i < ROUNDS; i++) {
            try (EntityManager em = emf.createEntityManager()) {
                List<FkoLink> links = new ArrayList<>();
                for (String id : List.of("d", "a", "c", "b", "h", "f", "g", "e")) {
                    links.add(new FkoLink(id));
                }
                // d, a and c are a cycle, the others reference one of its rows
                links.get(0).setNext(links.get(1));
                links.get(1).setNext(links.get(2));
                links.get(2).setNext(links.get(0));
                links.subList(3, 8).forEach(link -> link.setNext(links.get(0)));

                em.getTransaction().begin();
                links.forEach(em::persist);
                em.getTransaction().commit();
                List<String> rows = takeRows();
                assertEquals(8, rows.size(), rows.toString());
                // the rows that reference d keep their order
                assertEquals(
                        List.of("b", "h", "f", "g", "e"),
                        rows.stream().filter("bhfge"::contains).toList());
                inserts = inserts == null ? rows : inserts;
                assertEquals(inserts, rows);

                em.getTransaction().begin();
                links.forEach(em::remove);
                em.getTransaction().commit();
                rows = takeRows();
                assertEquals(8, rows.size(), rows.toString());
                deletes = deletes == null ? rows : deletes;
                assertEquals(deletes, rows);
            }
        }
    }

    /**
     * The new p2 has the id of a deleted row, so inserts and updates are sorted
     * together with the deletes. The update of s1 and the delete of p1 are on
     * the same level, and s1 references p1 until it is updated.
     */
    @Test
    void updateBeforeDeleteOfFormerParent() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            List<FkoParent> parents = PARENTS.stream().map(FkoParent::new).toList();
            parents.forEach(em::persist);
            em.persist(new FkoChild("c1", parents.get(0)));
            em.persist(new FkoSibling("s1", parents.get(0)));
            em.getTransaction().commit();
        }
        takeRows();

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            FkoSibling sibling = em.find(FkoSibling.class, "s1");
            em.remove(em.find(FkoChild.class, "c1"));
            PARENTS.forEach(id -> em.remove(em.find(FkoParent.class, id)));
            em.persist(new FkoParent("p2"));
            FkoParent added = new FkoParent("p3");
            em.persist(added);
            sibling.setParent(added);
            em.getTransaction().commit();
        }
        List<String> rows = takeRows();
        // c1, p1, p3 and s1 once, p2 deleted and inserted
        assertEquals(6, rows.size(), rows.toString());
        assertTrue(rows.contains("s1"), rows.toString());
        assertTrue(rows.indexOf("s1") < rows.indexOf("p1"), rows.toString());
    }

    /**
     * Persists the children and the siblings alternately.
     */
    private void persistMixed() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            List<FkoParent> parents = PARENTS.stream().map(FkoParent::new).toList();
            parents.forEach(em::persist);
            for (int i = 0; i < CHILDREN.size(); i++) {
                FkoParent parent = parents.get(i % parents.size());
                em.persist(new FkoChild(CHILDREN.get(i), parent));
                em.persist(new FkoSibling(SIBLINGS.get(i), parent));
            }
            resetSQL();
            em.getTransaction().commit();
        }
    }

    /**
     * Removes the parents first, then the children and the siblings alternately.
     */
    private void removeMixed() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            List<Object> entities = new ArrayList<>();
            PARENTS.forEach(id -> entities.add(em.find(FkoParent.class, id)));
            for (int i = 0; i < CHILDREN.size(); i++) {
                entities.add(em.find(FkoChild.class, CHILDREN.get(i)));
                entities.add(em.find(FkoSibling.class, SIBLINGS.get(i)));
            }
            entities.forEach(em::remove);
            resetSQL();
            em.getTransaction().commit();
        }
    }

    /**
     * Asserts the number of statements for each table, with no other statement in between.
     */
    private void assertStatements(String verb, int parents, int children, int siblings, boolean parentsFirst) {
        List<String> tables = new ArrayList<>();
        if (parentsFirst) {
            add(tables, FkoParent.class, parents);
        }
        add(tables, FkoChild.class, children);
        add(tables, FkoSibling.class, siblings);
        if (!parentsFirst) {
            add(tables, FkoParent.class, parents);
        }
        assertEquals(tables.size(), sql.size(), sql.toString());
        for (int i = 0; i < tables.size(); i++) {
            assertTrue(sql.get(i).startsWith(verb + tables.get(i) + " "), sql.toString());
        }
    }

    private void add(List<String> tables, Class<?> entity, int count) {
        for (int i = 0; i < count; i++) {
            tables.add(getMapping(entity).getTable().getFullName());
        }
    }

    private List<String> takeRows() {
        RecordingUpdateManager manager =
                (RecordingUpdateManager) ((JDBCConfiguration) emf.getConfiguration()).getUpdateManagerInstance();
        List<String> rows = List.copyOf(manager.rows);
        manager.rows.clear();
        return rows;
    }

    private static List<String> concat(List<String> first, List<String> second, List<String> third) {
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        all.addAll(third);
        return all;
    }

    /**
     * Records the ids of the rows in the order in which they are flushed.
     */
    public static class RecordingUpdateManager extends BatchingConstraintUpdateManager {

        private final List<String> rows = new ArrayList<>();

        @Override
        protected void flush(Collection deleteUpdates, Collection nodes, PreparedStatementManager psMgr) {
            for (Object node : nodes) {
                rows.add(((Row) node).getPrimaryKey().getObjectId().toString());
            }
            super.flush(deleteUpdates, nodes, psMgr);
        }
    }
}
