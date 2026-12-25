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
package org.apache.openjpa.persistence.simple;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import jakarta.persistence.SynchronizationType;
import jakarta.persistence.TransactionRequiredException;
import jakarta.transaction.RollbackException;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionManager;

import org.apache.openjpa.jta.StandaloneManagedRuntime;
import org.apache.openjpa.kernel.Broker;
import org.apache.openjpa.kernel.BrokerFactory;
import org.apache.openjpa.kernel.ConnectionRetainModes;
import org.apache.openjpa.kernel.DelegatingBroker;
import org.apache.openjpa.kernel.DelegatingBrokerFactory;
import org.apache.openjpa.persistence.JPAFacadeHelper;
import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openjpa.util.UnsupportedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests entity managers of the type {@link SynchronizationType#UNSYNCHRONIZED},
 * which take part in a JTA transaction only after an explicit call of
 * {@link EntityManager#joinTransaction()} (OPENJPA-2670).
 */
class TestUnsynchronizedEntityManager extends SingleEMFTestCase {
    private OpenJPAEntityManagerFactorySPI jta;
    private TransactionManager tm;

    /**
     * The resource local factory of the super class creates the tables and is
     * used to look at the database.
     */
    @BeforeEach
    public void setUp() {
        setUp(VersionedItem.class, IdentityItem.class, CLEAR_TABLES);
        emf.createEntityManager().close();
        jta();
    }

    @AfterEach
    public void tearDown() throws Exception {
        try {
            closeJta();
        } finally {
            super.tearDown();
        }
    }

    private void jta(Object... props) {
        Object[] base = {
            VersionedItem.class,
            IdentityItem.class,
            "openjpa.TransactionMode",
            "managed",
            "openjpa.ManagedRuntime",
            StandaloneManagedRuntime.class.getName()
        };
        Object[] all = Arrays.copyOf(base, base.length + props.length);
        System.arraycopy(props, 0, all, base.length, props.length);
        closeJta();
        jta = createEMF(all);
        try {
            tm = jta.getConfiguration().getManagedRuntimeInstance().getTransactionManager();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void closeJta() {
        if (jta == null) {
            return;
        }
        try {
            if (tm.getStatus() != Status.STATUS_NO_TRANSACTION) {
                tm.rollback();
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            jta.close();
            jta = null;
        }
    }

    static Stream<List<String>> configurations() {
        return Stream.of(
                List.of(),
                List.of("openjpa.ConnectionRetainMode", "always"),
                List.of("openjpa.ConnectionRetainMode", "transaction"),
                List.of("openjpa.Optimistic", "false"),
                List.of("openjpa.Optimistic", "false", "openjpa.LockManager", "pessimistic"),
                List.of(
                        "openjpa.DataCache",
                        "true",
                        "openjpa.QueryCache",
                        "true",
                        "openjpa.RemoteCommitProvider",
                        "sjvm"));
    }

    @ParameterizedTest
    @MethodSource("configurations")
    void writesOnlyAfterJoin(List<String> props) throws Exception {
        jta(props.toArray());

        tm.begin();
        EntityManager em = unsynchronized();
        assertFalse(em.isJoinedToTransaction());
        VersionedItem item = new VersionedItem(1, "a");
        em.persist(item);
        assertFalse(em.isJoinedToTransaction());
        tm.commit();
        assertNull(name(1));
        assertTrue(em.contains(item));

        tm.begin();
        assertFalse(em.isJoinedToTransaction());
        em.joinTransaction();
        assertTrue(em.isJoinedToTransaction());
        tm.commit();
        assertEquals("a", name(1));
        assertTrue(em.contains(item));

        // the join ends with the transaction
        item.setName("b");
        tm.begin();
        assertFalse(em.isJoinedToTransaction());
        assertSame(item, em.find(VersionedItem.class, 1));
        em.persist(new VersionedItem(2, "c"));
        tm.commit();
        assertEquals("a", name(1));
        assertNull(name(2));

        tm.begin();
        em.joinTransaction();
        tm.commit();
        assertEquals("b", name(1));
        assertEquals("c", name(2));
        em.close();
    }

    @ParameterizedTest
    @MethodSource("configurations")
    void joinIsPerTransactionAfterRollback(List<String> props) throws Exception {
        jta(props.toArray());

        EntityManager em = unsynchronized();
        VersionedItem item = new VersionedItem(1, "a");
        tm.begin();
        em.persist(item);
        tm.rollback();
        assertTrue(em.contains(item), "not joined, so not affected by the rollback");

        tm.begin();
        em.joinTransaction();
        em.flush();
        tm.rollback();
        assertFalse(em.contains(item), "detached by the rollback of the joined transaction");
        assertNull(name(1));

        tm.begin();
        em.persist(new VersionedItem(2, "b"));
        tm.commit();
        assertNull(name(2));
        em.close();
    }

    @Test
    void createdBeforeTheTransactionAndWithProperties() throws Exception {
        EntityManager em = jta.createEntityManager(
                SynchronizationType.UNSYNCHRONIZED, Map.of("openjpa.ConnectionRetainMode", "always"));
        tm.begin();
        em.persist(new VersionedItem(1, "a"));
        assertFalse(em.isJoinedToTransaction());
        tm.commit();
        assertNull(name(1));
        em.close();
    }

    @Test
    void synchronizedTypeStillJoins() throws Exception {
        // one transaction each: two connections that insert into the same table block each other on HSQLDB
        tm.begin();
        try (EntityManager em = jta.createEntityManager(SynchronizationType.SYNCHRONIZED)) {
            em.persist(new VersionedItem(1, "a"));
            tm.commit();
        }
        assertEquals("a", name(1));

        tm.begin();
        try (EntityManager em = jta.createEntityManager()) {
            em.persist(new VersionedItem(2, "b"));
            tm.commit();
        }
        assertEquals("b", name(2));
    }

    @Test
    void syncWithManagedTransactionsDoesNotJoin() throws Exception {
        OpenJPAEntityManager em = OpenJPAPersistence.cast(unsynchronized());
        em.setSyncWithManagedTransactions(true);
        tm.begin();
        em.persist(new VersionedItem(1, "a"));
        em.find(VersionedItem.class, 2);
        em.createQuery("select i from VersionedItem i").getResultList();
        assertFalse(em.isActive());
        assertThrows(TransactionRequiredException.class, em::flush);
        tm.commit();
        assertNull(name(1));

        // control: a synchronized one joins with the same setting
        OpenJPAEntityManager sync = OpenJPAPersistence.cast(jta.createEntityManager());
        sync.setSyncWithManagedTransactions(true);
        tm.begin();
        sync.persist(new VersionedItem(2, "b"));
        assertTrue(sync.isActive());
        tm.commit();
        assertEquals("b", name(2));

        tm.begin();
        em.joinTransaction();
        assertTrue(em.isActive());
        tm.commit();
        assertEquals("a", name(1));
        em.close();
        sync.close();
    }

    @Test
    void joinRequiresATransaction() {
        EntityManager em = unsynchronized();
        assertThrows(TransactionRequiredException.class, em::joinTransaction);
        assertFalse(em.isJoinedToTransaction());
        em.close();
    }

    @Test
    void operationsThatNeedTheJoin() throws Exception {
        insert(new VersionedItem(1, "a"));
        tm.begin();
        EntityManager em = unsynchronized();
        VersionedItem item = em.find(VersionedItem.class, 1);
        assertThrows(TransactionRequiredException.class, em::flush);
        for (LockModeType mode : LockModeType.values()) {
            if (mode == LockModeType.NONE) {
                continue;
            }
            assertThrows(TransactionRequiredException.class, () -> em.lock(item, mode));
            assertThrows(TransactionRequiredException.class, () -> em.refresh(item, mode));
            assertThrows(TransactionRequiredException.class, () -> em.find(VersionedItem.class, 1, mode));
            assertThrows(
                    TransactionRequiredException.class,
                    () -> em.createQuery("select i from VersionedItem i")
                            .setLockMode(mode)
                            .getResultList());
        }
        assertThrows(
                TransactionRequiredException.class,
                () -> em.createQuery("update VersionedItem i set i.name = 'x'").executeUpdate());
        assertThrows(
                TransactionRequiredException.class,
                () -> em.createQuery("delete from VersionedItem i").executeUpdate());
        assertThrows(
                TransactionRequiredException.class,
                () -> em.createNativeQuery("DELETE FROM VersionedItem").executeUpdate());
        assertEquals(Status.STATUS_ACTIVE, tm.getStatus(), "a transaction that was not joined is not affected");

        em.joinTransaction();
        em.lock(item, LockModeType.PESSIMISTIC_WRITE);
        assertEquals(LockModeType.PESSIMISTIC_WRITE, em.getLockMode(item));
        tm.commit();

        // in its own transaction, since the update changes the version of the locked row
        tm.begin();
        em.joinTransaction();
        assertEquals(
                1, em.createQuery("update VersionedItem i set i.name = 'x'").executeUpdate());
        tm.commit();
        assertEquals("x", name(1));

        tm.begin();
        assertThrows(TransactionRequiredException.class, () -> em.lock(item, LockModeType.PESSIMISTIC_WRITE));
        assertThrows(
                TransactionRequiredException.class,
                () -> em.createQuery("delete from VersionedItem i").executeUpdate());
        tm.commit();
        em.close();
    }

    @Test
    void queriesDoNotFlushBeforeJoin() throws Exception {
        tm.begin();
        EntityManager em = unsynchronized();
        em.persist(new VersionedItem(1, "a"));
        assertEquals(
                0,
                em.createQuery("select i from VersionedItem i").getResultList().size());
        em.joinTransaction();
        assertEquals(
                1,
                em.createQuery("select i from VersionedItem i").getResultList().size());
        tm.commit();
        assertEquals("a", name(1));
        em.close();
    }

    @ParameterizedTest
    @MethodSource("configurations")
    void removeAndMergeBeforeJoin(List<String> props) throws Exception {
        jta(props.toArray());
        insert(new VersionedItem(1, "a"), new VersionedItem(2, "b"), new VersionedItem(3, "c"));

        EntityManager em = unsynchronized();
        VersionedItem detached = em.find(VersionedItem.class, 2);
        em.detach(detached);
        detached.setName("merged");
        tm.begin();
        em.remove(em.find(VersionedItem.class, 1));
        em.merge(detached);
        em.merge(new VersionedItem(4, "new"));
        em.find(VersionedItem.class, 3).setName("changed");
        assertNull(em.find(VersionedItem.class, 1));
        tm.commit();
        assertEquals("a", name(1));
        assertEquals("b", name(2));
        assertEquals("c", name(3));
        assertNull(name(4));

        // the changes that wait for a join are not visible to others, also not through a cache
        EntityManager other = jta.createEntityManager();
        assertEquals("a", other.find(VersionedItem.class, 1).getName());
        assertEquals("b", other.find(VersionedItem.class, 2).getName());
        assertEquals("c", other.find(VersionedItem.class, 3).getName());
        assertNull(other.find(VersionedItem.class, 4));
        other.close();

        tm.begin();
        em.joinTransaction();
        tm.commit();
        em.close();
        assertNull(name(1));
        assertEquals("merged", name(2));
        assertEquals("changed", name(3));
        assertEquals("new", name(4));
        other = jta.createEntityManager();
        assertNull(other.find(VersionedItem.class, 1));
        assertEquals("merged", other.find(VersionedItem.class, 2).getName());
        assertEquals("changed", other.find(VersionedItem.class, 3).getName());
        assertEquals("new", other.find(VersionedItem.class, 4).getName());
        other.close();
    }

    /**
     * A concurrent change between the operation and the join is detected.
     */
    @Test
    void optimisticConflictAtJoin() throws Exception {
        insert(new VersionedItem(1, "a"));
        EntityManager em = unsynchronized();
        em.find(VersionedItem.class, 1).setName("mine");
        EntityManager other = emf.createEntityManager();
        other.getTransaction().begin();
        other.find(VersionedItem.class, 1).setName("theirs");
        other.getTransaction().commit();
        other.close();

        tm.begin();
        em.joinTransaction();
        assertThrows(RollbackException.class, tm::commit);
        assertEquals("theirs", name(1));
        em.close();
    }

    @ParameterizedTest
    @MethodSource("configurations")
    void identityIdsAreAssignedAfterJoin(List<String> props) throws Exception {
        jta(props.toArray());

        tm.begin();
        EntityManager em = unsynchronized();
        IdentityItem first = new IdentityItem("a");
        IdentityItem second = new IdentityItem("b");
        em.persist(first);
        em.persist(second);
        assertTrue(em.contains(first));
        tm.commit();
        assertEquals(0, count(IdentityItem.class));

        tm.begin();
        em.joinTransaction();
        em.flush();
        // both are 0 before; HSQLDB also assigns 0 as the first id
        assertNotEquals(first.getId(), second.getId());
        tm.commit();
        assertEquals(2, count(IdentityItem.class));
        assertSame(first, em.find(IdentityItem.class, first.getId()));
        assertSame(second, em.find(IdentityItem.class, second.getId()));
        em.close();
    }

    /**
     * Closing an entity manager that did not join drops its changes at once,
     * closing a joined one keeps them until the end of the transaction.
     */
    @Test
    void close() throws Exception {
        tm.begin();
        EntityManager notJoined = unsynchronized();
        notJoined.persist(new VersionedItem(1, "a"));
        notJoined.close();
        assertFalse(notJoined.isOpen());
        EntityManager joined = unsynchronized();
        joined.persist(new VersionedItem(2, "b"));
        joined.joinTransaction();
        joined.close();
        tm.commit();
        assertNull(name(1));
        assertEquals("b", name(2));
    }

    /**
     * The lookup of the broker of the current transaction must neither return
     * an unsynchronized broker nor hand a synchronized one to a caller that
     * wants an unsynchronized one.
     */
    @Test
    void brokersAreNotSharedBetweenTypes() throws Exception {
        BrokerFactory factory = JPAFacadeHelper.toBrokerFactory(jta);
        tm.begin();
        EntityManager em = unsynchronized();
        em.joinTransaction();
        Broker unsync = JPAFacadeHelper.toBroker(em);

        Broker sync = broker(factory, false);
        assertNotSame(innermost(unsync), innermost(sync));
        assertTrue(sync.isActive());
        assertSame(innermost(sync), innermost(broker(factory, false)), "a synchronized broker is still reused");

        Broker other = broker(factory, true);
        assertNotSame(innermost(sync), innermost(other));
        assertNotSame(innermost(unsync), innermost(other));
        assertFalse(other.isActive());
        other.close();
        sync.close();
        tm.commit();
        em.close();
    }

    /**
     * A broker factory that knows only the older methods keeps working for
     * synchronized brokers and rejects the other ones.
     */
    @Test
    void brokerFactoryWithoutSupport() {
        List<Object> calls = new ArrayList<>();
        BrokerFactory factory = (BrokerFactory) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {BrokerFactory.class}, (proxy, method, args) -> {
                    if (method.isDefault()) {
                        return InvocationHandler.invokeDefault(proxy, method, args);
                    }
                    calls.add(method.getName() + args.length);
                    return null;
                });
        for (BrokerFactory tested : new BrokerFactory[] {factory, new DelegatingBrokerFactory(factory)}) {
            calls.clear();
            assertNull(broker(tested, false));
            assertEquals(List.of("newBroker7"), calls);
            assertThrows(UnsupportedException.class, () -> broker(tested, true));
            assertEquals(List.of("newBroker7"), calls);
        }
    }

    private Broker broker(BrokerFactory factory, boolean unsynchronized) {
        return factory.newBroker(
                jta.getConfiguration().getConnectionUserName(),
                jta.getConfiguration().getConnectionPassword(),
                true,
                ConnectionRetainModes.CONN_RETAIN_DEMAND,
                true,
                "",
                "",
                unsynchronized);
    }

    private static Object innermost(Broker broker) {
        return broker instanceof DelegatingBroker delegating ? delegating.getInnermostDelegate() : broker;
    }

    @Test
    void serializationKeepsTheType() throws Exception {
        jta("openjpa.EntityManagerFactoryPool", "true");
        insert(new VersionedItem(1, "a"));
        EntityManager em = unsynchronized();
        em.find(VersionedItem.class, 1).setName("b");

        tm.begin();
        EntityManager copy = copy(em);
        em.close();
        assertFalse(copy.isJoinedToTransaction());
        assertThrows(TransactionRequiredException.class, copy::flush);
        tm.commit();
        assertEquals("a", name(1));

        // serialized after the join, it still belongs to the transaction
        tm.begin();
        copy.joinTransaction();
        EntityManager joined = copy(copy);
        joined.persist(new VersionedItem(2, "c"));
        copy.clear();
        tm.commit();
        assertEquals("c", name(2));
        tm.begin();
        joined.persist(new VersionedItem(3, "d"));
        tm.commit();
        assertNull(name(3));
        copy.close();
        joined.close();
    }

    private static EntityManager copy(EntityManager em) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(em);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (EntityManager) in.readObject();
        }
    }

    /**
     * The type is not available for a resource local factory.
     */
    @Test
    void resourceLocalIsRejected() {
        assertThrows(IllegalStateException.class, () -> emf.createEntityManager(SynchronizationType.UNSYNCHRONIZED));
        assertThrows(
                IllegalStateException.class,
                () -> emf.createEntityManager(SynchronizationType.UNSYNCHRONIZED, Map.of()));
    }

    private EntityManager unsynchronized() {
        EntityManager em = jta.createEntityManager(SynchronizationType.UNSYNCHRONIZED);
        assertNotNull(em);
        return em;
    }

    private void insert(VersionedItem... items) {
        try (EntityManager em = emf.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            for (VersionedItem item : items) {
                em.persist(item);
            }
            tx.commit();
        }
    }

    /**
     * The name in the database, null if there is no such row.
     */
    private String name(int id) {
        try (EntityManager em = emf.createEntityManager()) {
            VersionedItem item = em.find(VersionedItem.class, id);
            return item == null ? null : item.getName();
        }
    }
}
