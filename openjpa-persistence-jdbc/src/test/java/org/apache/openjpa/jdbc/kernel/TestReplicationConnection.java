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
package org.apache.openjpa.jdbc.kernel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A replication connection, whose driver sends the statements of a read-only
 * connection to a replica, is kept read-only only outside of a transaction
 * (OPENJPA-2943). The sequence, the schema tool, bulk and native updates and
 * pessimistic locks, which do not all go through a flush, write on writable
 * connections. Derby stands in for the replica: it rejects the writes of a
 * read-only connection.
 */
class TestReplicationConnection extends SingleEMFTestCase {

    @BeforeEach
    @Override
    public void setUp() throws Exception {
        if (!isDerby()) {
            return;
        }
        // the schema is created through connections of the dictionary
        super.setUp(
                DROP_TABLES,
                ReplicatedEntity.class,
                "openjpa.jdbc.DBDictionary",
                ReplicationDerbyDictionary.class.getName(),
                "openjpa.jdbc.ConnectionDecorators",
                ReadOnlyStateDecorator.class.getName());
    }

    private static boolean isDerby() {
        String url = System.getProperty("openjpa.ConnectionURL", "jdbc:derby:");
        return url.startsWith("jdbc:derby:");
    }

    @AfterEach
    @Override
    public void tearDown() throws Exception {
        if (emf != null) {
            super.tearDown();
        }
    }

    @Test
    void readOnlyOutsideOfTransaction() throws Exception {
        if (emf == null) {
            return;
        }
        try (OpenJPAEntityManager em = OpenJPAPersistence.cast(emf.createEntityManager());
                Connection conn = (Connection) em.getConnection()) {
            assertTrue(conn.isReadOnly());
            try (Statement stmnt = conn.createStatement()) {
                stmnt.executeUpdate("UPDATE OJ2943_REPLICATED SET name = 'x'");
                fail("a read-only connection must not write");
            } catch (SQLException expected) {
                // as a replica rejects the write
            }
        }
    }

    @Test
    void writesInTransaction() {
        if (emf == null) {
            return;
        }
        try (EntityManager em = emf.createEntityManager()) {
            try {
                assertWrites(em);
            } finally {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
            }
        }
    }

    /**
     * A connection retained from outside of a transaction is read-only until
     * the transaction begins.
     */
    @Test
    void writesInTransactionOnRetainedConnection() throws Exception {
        if (emf == null) {
            return;
        }
        try (OpenJPAEntityManager em =
                OpenJPAPersistence.cast(emf.createEntityManager(Map.of("openjpa.ConnectionRetainMode", "always")))) {
            try {
                try (Connection conn = (Connection) em.getConnection()) {
                    assertTrue(conn.isReadOnly());
                }
                assertWrites(em);

                em.getTransaction().begin();
                try (Connection conn = (Connection) em.getConnection()) {
                    assertFalse(conn.isReadOnly());
                }
                em.getTransaction().rollback();
            } finally {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
            }
        }
    }

    /**
     * A connection that is set read-only after the datastore transaction
     * began is made writable by the flush.
     */
    @Test
    void flushMakesConnectionWritable() throws Exception {
        if (emf == null) {
            return;
        }
        try (OpenJPAEntityManager em = OpenJPAPersistence.cast(emf.createEntityManager())) {
            em.getTransaction().begin();
            ReplicatedEntity e = new ReplicatedEntity("a");
            em.persist(e);
            em.beginStore();
            setReadOnly(em, true);
            em.flush();
            try (Connection conn = (Connection) em.getConnection()) {
                assertFalse(conn.isReadOnly());
            }
            em.getTransaction().commit();

            em.clear();
            assertEquals("a", em.find(ReplicatedEntity.class, e.getId()).getName());
        }
    }

    /**
     * The error of a connection that cannot be made writable is reported,
     * instead of sending the writes to a replica.
     */
    @Test
    void flushFailsIfConnectionStaysReadOnly() throws Exception {
        if (emf == null) {
            return;
        }
        ReadOnlyStateDecorator decorator = (ReadOnlyStateDecorator)
                ((JDBCConfiguration) emf.getConfiguration()).getConnectionDecoratorInstances()[0];
        SQLException failure = new SQLException("source is down");
        try (OpenJPAEntityManager em = OpenJPAPersistence.cast(emf.createEntityManager())) {
            em.getTransaction().begin();
            em.persist(new ReplicatedEntity("a"));
            em.beginStore();
            setReadOnly(em, true);
            decorator.failWritable(failure);
            try {
                PersistenceException e = assertThrows(PersistenceException.class, em::flush);
                assertSame(failure, rootCause(e));
                assertTrue(em.getTransaction().getRollbackOnly());
            } finally {
                decorator.failWritable(null);
                setReadOnly(em, false);
                em.getTransaction().rollback();
            }
        }
    }

    private static void setReadOnly(OpenJPAEntityManager em, boolean readOnly) throws SQLException {
        try (Connection conn = (Connection) em.getConnection()) {
            conn.setReadOnly(readOnly);
        }
    }

    private static Throwable rootCause(Throwable t) {
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }

    /**
     * Writes that go through a flush, and the ones that do not: the sequence,
     * bulk and native updates, and a pessimistic lock.
     */
    private void assertWrites(EntityManager em) {
        em.getTransaction().begin();
        ReplicatedEntity e = new ReplicatedEntity("a");
        em.persist(e);
        em.getTransaction().commit();
        long id = e.getId();

        em.getTransaction().begin();
        assertEquals(
                1,
                em.createQuery("UPDATE ReplicatedEntity e SET e.name = 'b' WHERE e.id = :id")
                        .setParameter("id", id)
                        .executeUpdate());
        em.getTransaction().commit();

        em.getTransaction().begin();
        assertEquals(
                1,
                em.createNativeQuery("UPDATE OJ2943_REPLICATED SET name = 'c' WHERE id = ?")
                        .setParameter(1, id)
                        .executeUpdate());
        em.getTransaction().commit();

        em.clear();
        em.getTransaction().begin();
        ReplicatedEntity found = em.find(ReplicatedEntity.class, id, LockModeType.PESSIMISTIC_WRITE);
        assertEquals("c", found.getName());
        found.setName("d");
        em.getTransaction().commit();

        em.clear();
        assertEquals("d", em.find(ReplicatedEntity.class, id).getName());
    }
}
