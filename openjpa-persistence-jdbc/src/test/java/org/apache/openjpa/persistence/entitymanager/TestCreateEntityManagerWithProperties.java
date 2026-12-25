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
package org.apache.openjpa.persistence.entitymanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.ResultSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PessimisticLockScope;
import jakarta.persistence.SynchronizationType;
import jakarta.transaction.TransactionManager;

import org.apache.openjpa.jdbc.kernel.EagerFetchModes;
import org.apache.openjpa.jta.JTAManagedRuntime;
import org.apache.openjpa.kernel.ConnectionRetainModes;
import org.apache.openjpa.kernel.DataCacheRetrieveMode;
import org.apache.openjpa.kernel.DataCacheStoreMode;
import org.apache.openjpa.persistence.AutoClearType;
import org.apache.openjpa.persistence.AutoDetachType;
import org.apache.openjpa.persistence.ConnectionRetainMode;
import org.apache.openjpa.persistence.DetachStateType;
import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.OpenJPAEntityManagerSPI;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.RestoreStateType;
import org.apache.openjpa.persistence.jdbc.FetchDirection;
import org.apache.openjpa.persistence.jdbc.FetchMode;
import org.apache.openjpa.persistence.jdbc.IsolationLevel;
import org.apache.openjpa.persistence.jdbc.JDBCFetchPlan;
import org.apache.openjpa.persistence.jdbc.JoinSyntax;
import org.apache.openjpa.persistence.jdbc.LRSSizeAlgorithm;
import org.apache.openjpa.persistence.jdbc.ResultSetType;
import org.apache.openjpa.persistence.simple.AllFieldTypes;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The Jakarta Persistence TCK creates an entity manager with the map that
 * {@link jakarta.persistence.EntityManager#getProperties()} of another one returned.
 */
public class TestCreateEntityManagerWithProperties extends AbstractPersistenceTestCase {

    private OpenJPAEntityManagerFactorySPI emf;

    @BeforeEach
    void setUp() {
        emf = createEMF(AllFieldTypes.class);
    }

    @AfterEach
    void closeFactory() {
        closeEMF(emf);
    }

    @Test
    void defaultValues() {
        assertRoundTrip(emf);
    }

    @Test
    void eachEntryAlone() {
        Map<String, Object> props;
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            props = new TreeMap<>(em.getProperties());
        }
        Map<String, String> failures = new TreeMap<>();
        props.forEach((key, value) -> {
            try {
                emf.createEntityManager(Map.of(key, value)).close();
            } catch (RuntimeException e) {
                failures.put(key + " = " + value, e.toString());
            }
        });
        assertEquals(Map.of(), failures);
    }

    @Test
    void nonDefaultValues() {
        Map<String, Object> props;
        try (OpenJPAEntityManagerSPI em =
                emf.createEntityManager(Map.of("openjpa.ConnectionRetainMode", ConnectionRetainMode.TRANSACTION))) {
            setNonDefaultValues(em);
            props = new HashMap<>(em.getProperties());
        }
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager(props)) {
            assertEquals(ConnectionRetainMode.TRANSACTION, em.getConnectionRetainMode());
            assertNonDefaultValues(em);
            assertSameProperties(props, em);
        }
    }

    /**
     * An entity manager can use a default value again that the factory configures differently.
     */
    @Test
    void valuesThatDifferFromTheConfiguration() {
        try (OpenJPAEntityManagerFactorySPI configured = createEMF(
                AllFieldTypes.class,
                "openjpa.jdbc.EagerFetchMode",
                "join",
                "openjpa.jdbc.SubclassFetchMode",
                "none",
                "openjpa.jdbc.FetchDirection",
                "reverse",
                "openjpa.jdbc.ResultSetType",
                "scroll-insensitive",
                "openjpa.FetchBatchSize",
                "17",
                "openjpa.MaxFetchDepth",
                "4")) {
            assertRoundTrip(configured);
            Map<String, Object> props;
            try (OpenJPAEntityManagerSPI em = configured.createEntityManager()) {
                JDBCFetchPlan plan = (JDBCFetchPlan) em.getFetchPlan();
                assertEquals(FetchMode.JOIN, plan.getEagerFetchMode());
                plan.setEagerFetchMode(FetchMode.PARALLEL);
                plan.setFetchDirection(FetchDirection.FORWARD);
                plan.setFetchBatchSize(-1);
                // the entity manager keeps its map of properties until one of its own setters is called
                em.setMultithreaded(true);
                props = new HashMap<>(em.getProperties());
            }
            try (OpenJPAEntityManagerSPI em = configured.createEntityManager(props)) {
                JDBCFetchPlan plan = (JDBCFetchPlan) em.getFetchPlan();
                assertEquals(FetchMode.PARALLEL, plan.getEagerFetchMode());
                assertEquals(FetchMode.NONE, plan.getSubclassFetchMode());
                assertEquals(FetchDirection.FORWARD, plan.getFetchDirection());
                assertEquals(ResultSetType.SCROLL_INSENSITIVE, plan.getResultSetType());
                assertEquals(-1, plan.getFetchBatchSize());
                assertEquals(4, plan.getMaxFetchDepth());
            }
        }
    }

    /**
     * The map has the configured value under the configuration key and the value in effect under another key. A
     * configuration key the caller changes must win over both.
     */
    @Test
    void changedEntryOfTheMap() {
        Map<String, Object> props;
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            props = new HashMap<>(em.getProperties());
        }
        props.put("openjpa.FetchBatchSize", 50);
        props.put("openjpa.jdbc.EagerFetchMode", EagerFetchModes.EAGER_JOIN);
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager(props)) {
            JDBCFetchPlan plan = (JDBCFetchPlan) em.getFetchPlan();
            assertEquals(50, plan.getFetchBatchSize());
            assertEquals(FetchMode.JOIN, plan.getEagerFetchMode());
        }
    }

    @Test
    void kernelValues() {
        Map<String, Object> props = Map.of(
                "openjpa.jdbc.EagerFetchMode", EagerFetchModes.EAGER_JOIN,
                "openjpa.jdbc.SubclassFetchMode", EagerFetchModes.EAGER_PARALLEL,
                "openjpa.jdbc.FetchDirection", ResultSet.FETCH_REVERSE,
                "openjpa.jdbc.ResultSetType", ResultSet.TYPE_SCROLL_SENSITIVE,
                "CacheRetrieveMode", DataCacheRetrieveMode.BYPASS,
                "CacheStoreMode", DataCacheStoreMode.REFRESH);
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager(props)) {
            JDBCFetchPlan plan = (JDBCFetchPlan) em.getFetchPlan();
            assertEquals(FetchMode.JOIN, plan.getEagerFetchMode());
            assertEquals(FetchMode.PARALLEL, plan.getSubclassFetchMode());
            assertEquals(FetchDirection.REVERSE, plan.getFetchDirection());
            assertEquals(ResultSetType.SCROLL_SENSITIVE, plan.getResultSetType());
            assertEquals(CacheRetrieveMode.BYPASS, em.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.REFRESH, em.getCacheStoreMode());
        }
    }

    @Test
    void unknownKernelConstant() {
        IllegalArgumentException e = assertThrows(
                IllegalArgumentException.class,
                () -> emf.createEntityManager(Map.of("openjpa.jdbc.EagerFetchMode", 42)));
        assertTrue(e.getMessage().contains("openjpa.jdbc.EagerFetchMode"), e.getMessage());
        assertTrue(e.getMessage().contains("PARALLEL"), e.getMessage());
    }

    @Test
    void transactionMode() throws Exception {
        for (Object value : List.of(false, "false", "local")) {
            try (OpenJPAEntityManagerSPI em = emf.createEntityManager(Map.of("openjpa.TransactionMode", value))) {
                assertFalse(em.isManaged());
            }
        }
        try (OpenJPAEntityManagerFactorySPI jta =
                createEMF(AllFieldTypes.class, "openjpa.ManagedRuntime", JTAManagedRuntime.class.getName())) {
            TransactionManager tm =
                    jta.getConfiguration().getManagedRuntimeInstance().getTransactionManager();
            tm.begin();
            try {
                for (Object value : List.of(true, "true", "managed")) {
                    try (OpenJPAEntityManagerSPI em =
                            jta.createEntityManager(Map.of("openjpa.TransactionMode", value))) {
                        assertTrue(em.isManaged());
                    }
                }
            } finally {
                tm.rollback();
            }
        }
    }

    @Test
    void connectionRetainMode() {
        for (Object value : List.of(ConnectionRetainMode.ALWAYS, ConnectionRetainModes.CONN_RETAIN_ALWAYS, "always")) {
            try (OpenJPAEntityManagerSPI em = emf.createEntityManager(Map.of("openjpa.ConnectionRetainMode", value))) {
                assertEquals(ConnectionRetainMode.ALWAYS, em.getConnectionRetainMode());
            }
        }
    }

    /**
     * The lock modes are those of the current transaction, the new entity manager has none.
     */
    @Test
    void lockModesOfATransaction() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            em.setOptimistic(false);
            em.getTransaction().begin();
            em.getFetchPlan().setReadLockMode(LockModeType.PESSIMISTIC_READ);
            em.getFetchPlan().setWriteLockMode(LockModeType.PESSIMISTIC_WRITE);
            Map<String, Object> props = new HashMap<>(em.getProperties());
            assertEquals(LockModeType.PESSIMISTIC_WRITE, props.get("WriteLockMode"));
            try (OpenJPAEntityManagerSPI created = emf.createEntityManager(props)) {
                assertFalse(created.getOptimistic());
                assertEquals(LockModeType.NONE, created.getFetchPlan().getReadLockMode());
                assertEquals(LockModeType.NONE, created.getFetchPlan().getWriteLockMode());
            }
            em.getTransaction().rollback();
        }
    }

    /**
     * Some properties cannot be set in an active transaction, not even to the value in effect.
     */
    @Test
    void activeManagedTransaction() throws Exception {
        try (OpenJPAEntityManagerFactorySPI jta = createEMF(
                AllFieldTypes.class,
                "openjpa.TransactionMode",
                "managed",
                "openjpa.ManagedRuntime",
                JTAManagedRuntime.class.getName())) {
            TransactionManager tm =
                    jta.getConfiguration().getManagedRuntimeInstance().getTransactionManager();
            Map<String, Object> props;
            try (OpenJPAEntityManagerSPI em = jta.createEntityManager()) {
                props = new HashMap<>(em.getProperties());
            }
            tm.begin();
            try (OpenJPAEntityManager em =
                    OpenJPAPersistence.cast(jta.createEntityManager(SynchronizationType.SYNCHRONIZED, props))) {
                assertTrue(em.isManaged());
                assertTrue(em.isActive());
                em.getFetchPlan().setReadLockMode(LockModeType.PESSIMISTIC_READ);
                em.getFetchPlan().setWriteLockMode(LockModeType.PESSIMISTIC_WRITE);
                try (OpenJPAEntityManagerSPI created = jta.createEntityManager(em.getProperties())) {
                    assertEquals(
                            LockModeType.PESSIMISTIC_READ,
                            created.getFetchPlan().getReadLockMode());
                    assertEquals(
                            LockModeType.PESSIMISTIC_WRITE,
                            created.getFetchPlan().getWriteLockMode());
                }
            } finally {
                tm.rollback();
            }
        }
    }

    private static void assertRoundTrip(OpenJPAEntityManagerFactorySPI factory) {
        try (OpenJPAEntityManagerSPI em = factory.createEntityManager()) {
            Map<String, Object> props = new HashMap<>(em.getProperties());
            try (OpenJPAEntityManagerSPI created = factory.createEntityManager(props)) {
                assertSameProperties(props, created);
                assertEquals(
                        0L,
                        created.createQuery("SELECT COUNT(e) FROM AllFieldTypes e WHERE e.intField = -4711", Long.class)
                                .getSingleResult());
            }
        }
    }

    private static void assertSameProperties(Map<String, Object> expected, OpenJPAEntityManagerSPI em) {
        Map<String, Object> remaining = new TreeMap<>(expected);
        Map<String, Object> actual = new TreeMap<>(em.getProperties());
        // each entity manager has its own instance
        remaining.remove("openjpa.ManagedRuntime");
        actual.remove("openjpa.ManagedRuntime");
        assertEquals(remaining, actual);
    }

    private static void setNonDefaultValues(OpenJPAEntityManagerSPI em) {
        em.setAutoClear(AutoClearType.ALL);
        em.setAutoDetach(AutoDetachType.COMMIT);
        em.setDetachState(DetachStateType.ALL);
        em.setRestoreState(RestoreStateType.ALL);
        em.setRetainState(false);
        em.setOptimistic(false);
        em.setIgnoreChanges(true);
        em.setMultithreaded(true);
        em.setNontransactionalRead(false);
        em.setCacheRetrieveMode(CacheRetrieveMode.BYPASS);
        em.setCacheStoreMode(CacheStoreMode.REFRESH);
        JDBCFetchPlan plan = (JDBCFetchPlan) em.getFetchPlan();
        plan.setHint("openjpa.FetchPlan.EagerFetchMode", "none");
        plan.setEagerFetchMode(FetchMode.JOIN);
        plan.setSubclassFetchMode(FetchMode.NONE);
        plan.setFetchDirection(FetchDirection.REVERSE);
        plan.setResultSetType(ResultSetType.SCROLL_INSENSITIVE);
        plan.setJoinSyntax(JoinSyntax.TRADITIONAL);
        plan.setIsolation(IsolationLevel.SERIALIZABLE);
        plan.setLRSSizeAlgorithm(LRSSizeAlgorithm.LAST);
        plan.setFetchBatchSize(7);
        plan.setMaxFetchDepth(3);
        plan.setLockTimeout(6);
        plan.setQueryTimeout(5);
        plan.setLockScope(PessimisticLockScope.EXTENDED);
        plan.setQueryResultCacheEnabled(false);
    }

    private static void assertNonDefaultValues(OpenJPAEntityManagerSPI em) {
        assertEquals(AutoClearType.ALL, em.getAutoClear());
        assertEquals(DetachStateType.ALL, em.getDetachState());
        assertEquals(RestoreStateType.ALL, em.getRestoreState());
        assertFalse(em.getOptimistic());
        assertTrue(em.getMultithreaded());
        assertEquals(CacheRetrieveMode.BYPASS, em.getCacheRetrieveMode());
        assertEquals(CacheStoreMode.REFRESH, em.getCacheStoreMode());
        JDBCFetchPlan plan = (JDBCFetchPlan) em.getFetchPlan();
        assertEquals("none", plan.getHint("openjpa.FetchPlan.EagerFetchMode"));
        assertEquals(FetchMode.JOIN, plan.getEagerFetchMode());
        assertEquals(FetchMode.NONE, plan.getSubclassFetchMode());
        assertEquals(FetchDirection.REVERSE, plan.getFetchDirection());
        assertEquals(ResultSetType.SCROLL_INSENSITIVE, plan.getResultSetType());
        assertEquals(JoinSyntax.TRADITIONAL, plan.getJoinSyntax());
        assertEquals(IsolationLevel.SERIALIZABLE, plan.getIsolation());
        assertEquals(LRSSizeAlgorithm.LAST, plan.getLRSSizeAlgorithm());
        assertEquals(7, plan.getFetchBatchSize());
        assertEquals(3, plan.getMaxFetchDepth());
        assertEquals(6, plan.getLockTimeout());
        assertEquals(5, plan.getQueryTimeout());
        assertEquals(PessimisticLockScope.EXTENDED, plan.getLockScope());
        assertFalse(plan.getQueryResultCacheEnabled());
    }
}
