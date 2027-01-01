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
package org.apache.openjpa.persistence.jdbc.kernel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;

import org.apache.openjpa.jdbc.sql.AbstractMySQLDictionary;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.lib.jdbc.ConnectionDecorator;
import org.apache.openjpa.lib.jdbc.DelegatingConnection;
import org.apache.openjpa.persistence.simple.NamedEntity;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The KeepAutoCommitForReads option of the MySQL and MariaDB dictionaries
 * with a pool whose connections are in autocommit mode.
 */
class TestKeepAutoCommitForReads extends SingleEMFTestCase {

    private static final String QUERY = "SELECT e FROM named e";

    private static final List<String> calls = Collections.synchronizedList(new ArrayList<>());

    private long id;

    @Override
    protected boolean isSupported(DBDictionary dict) {
        return dict instanceof AbstractMySQLDictionary;
    }

    @BeforeEach
    @Override
    public void setUp() {
        setUp(NamedEntity.class, CLEAR_TABLES);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            NamedEntity entity = new NamedEntity();
            entity.setName("first");
            em.persist(entity);
            em.getTransaction().commit();
            id = entity.getId();
        }
    }

    @Test
    void readsSwitchAutoCommitOffByDefault() {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=false");
                EntityManager em = factory.createEntityManager()) {
            assertEquals("first", em.find(NamedEntity.class, id).getName());
            assertEquals(List.of("setAutoCommit(false)"), calls);
        }
    }

    @Test
    void readsKeepAutoCommit() {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=true");
                EntityManager em = factory.createEntityManager()) {
            assertEquals("first", em.find(NamedEntity.class, id).getName());
            assertEquals(
                    1, em.createQuery(QUERY, NamedEntity.class).getResultList().size());

            em.getTransaction().begin();
            em.clear();
            assertEquals("first", em.find(NamedEntity.class, id).getName());
            assertEquals(
                    1, em.createQuery(QUERY, NamedEntity.class).getResultList().size());
            em.getTransaction().commit();
            assertEquals(List.of(), calls);
        }
    }

    @Test
    void flushSwitchesAutoCommitOffUntilCommit() {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=true");
                EntityManager em = factory.createEntityManager()) {
            em.getTransaction().begin();
            em.find(NamedEntity.class, id).setName("second");
            em.flush();
            List<String> callsOfFlush = List.copyOf(calls);
            em.getTransaction().commit();
            assertEquals(List.of("setAutoCommit(false)"), callsOfFlush);
            assertEquals(List.of("setAutoCommit(false)", "commit", "setAutoCommit(true)"), calls);
        }
        assertEquals("second", readName());
    }

    @Test
    void rollbackUndoesFlush() {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=true");
                EntityManager em = factory.createEntityManager()) {
            em.getTransaction().begin();
            em.find(NamedEntity.class, id).setName("second");
            em.flush();
            em.getTransaction().rollback();
            assertEquals(List.of("setAutoCommit(false)", "rollback", "setAutoCommit(true)"), calls);
        }
        assertEquals("first", readName());
    }

    /**
     * The lock would be lost at once if its statement was committed on its own.
     */
    @Test
    void pessimisticLockStartsTransaction() {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=true");
                EntityManager em = factory.createEntityManager()) {
            em.getTransaction().begin();
            em.find(NamedEntity.class, id, LockModeType.PESSIMISTIC_WRITE);
            List<String> callsOfLock = List.copyOf(calls);
            em.getTransaction().rollback();
            assertEquals(List.of("setAutoCommit(false)"), callsOfLock);
        }
    }

    /**
     * A connection that is retained between transactions returns to
     * autocommit mode after each of them.
     */
    @Test
    void retainedConnectionReturnsToAutoCommit() throws SQLException {
        try (EntityManagerFactory factory =
                        newFactory("KeepAutoCommitForReads=true", "openjpa.ConnectionRetainMode", "always");
                EntityManager em = factory.createEntityManager()) {
            for (String name : List.of("second", "third")) {
                em.getTransaction().begin();
                em.find(NamedEntity.class, id).setName(name);
                em.flush();
                boolean autoCommitOfFlush = isAutoCommit(em);
                em.getTransaction().commit();
                assertFalse(autoCommitOfFlush);
                assertTrue(isAutoCommit(em));
            }
        }
        assertEquals("third", readName());
    }

    /**
     * The connection is in autocommit mode without a transaction, so the
     * statement of the application is stored without a commit.
     */
    @Test
    void applicationStatementIsCommittedImmediately() throws SQLException {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=true");
                EntityManager em = factory.createEntityManager();
                Connection conn = em.unwrap(Connection.class)) {
            updateName(conn);
            assertTrue(conn.getAutoCommit());
            assertEquals("second", readName());
        }
    }

    @Test
    void applicationRollsBackStatementByDefault() throws SQLException {
        try (EntityManagerFactory factory = newFactory("KeepAutoCommitForReads=false");
                EntityManager em = factory.createEntityManager();
                Connection conn = em.unwrap(Connection.class)) {
            updateName(conn);
            assertFalse(conn.getAutoCommit());
            conn.rollback();
        }
        assertEquals("first", readName());
    }

    private static void updateName(Connection conn) throws SQLException {
        try (Statement stmnt = conn.createStatement()) {
            assertEquals(1, stmnt.executeUpdate("UPDATE named SET name = 'second'"));
        }
    }

    private static boolean isAutoCommit(EntityManager em) throws SQLException {
        try (Connection conn = em.unwrap(Connection.class)) {
            return conn.getAutoCommit();
        }
    }

    private String readName() {
        try (EntityManager em = emf.createEntityManager()) {
            return em.find(NamedEntity.class, id).getName();
        }
    }

    /**
     * A factory with the given option of the dictionary whose connections
     * record the calls, which are empty after the setup of the factory.
     */
    private EntityManagerFactory newFactory(String dictionary, Object... props) {
        List<Object> all = new ArrayList<>(List.of(
                NamedEntity.class,
                "openjpa.jdbc.DBDictionary",
                dictionary,
                "openjpa.jdbc.ConnectionDecorators",
                RecordingDecorator.class.getName()));
        all.addAll(List.of(props));
        EntityManagerFactory factory = createEMF(all.toArray());
        // connects to the database and creates the schema
        factory.createEntityManager().close();
        calls.clear();
        return factory;
    }

    /**
     * Records the calls that reach the connection of the pool.
     */
    public static class RecordingDecorator implements ConnectionDecorator {

        @Override
        public Connection decorate(Connection conn) {
            return new DelegatingConnection(conn) {
                @Override
                public void setAutoCommit(boolean autoCommit) throws SQLException {
                    calls.add("setAutoCommit(" + autoCommit + ")");
                    super.setAutoCommit(autoCommit);
                }

                @Override
                public void commit() throws SQLException {
                    calls.add("commit");
                    super.commit();
                }

                @Override
                public void rollback() throws SQLException {
                    calls.add("rollback");
                    super.rollback();
                }
            };
        }
    }
}
