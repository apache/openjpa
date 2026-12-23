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
package org.apache.openjpa.kernel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import jakarta.transaction.Status;

import org.apache.openjpa.conf.Compatibility;
import org.apache.openjpa.conf.DetachOptions;
import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.datacache.ConcurrentQueryCache;
import org.apache.openjpa.datacache.DataCacheManager;
import org.apache.openjpa.datacache.DataCacheManagerImpl;
import org.apache.openjpa.datacache.QueryCache;
import org.apache.openjpa.datacache.TypesChangedEvent;
import org.apache.openjpa.event.LifecycleEventManager;
import org.apache.openjpa.lib.log.AbstractLog;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.meta.MetaDataFactory;
import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.meta.NoneMetaDataFactory;
import org.apache.openjpa.util.ProxyManagerImpl;
import org.junit.jupiter.api.Test;

/**
 * Verifies OPENJPA-3108: query cache eviction occurs after {@code _store.commit()} completes
 * so concurrent queries cannot repopulate the query cache with stale pre-commit data.
 */
class TestBrokerImplQueryCacheEviction {

    private static final class RecordingStoreManager extends DelegatingStoreManager {
        private final List<String> events;
        private final RuntimeException commitFailure;

        RecordingStoreManager(List<String> events, RuntimeException commitFailure) {
            super(null);
            this.events = events;
            this.commitFailure = commitFailure;
        }

        @Override
        public void setContext(StoreContext ctx) {
            // no-op
        }

        @Override
        public FetchConfiguration newFetchConfiguration() {
            return new FetchConfigurationImpl();
        }

        @Override
        public void retainConnection() {
            // no-op
        }

        @Override
        public void releaseConnection() {
            events.add("store.releaseConnection");
        }

        @Override
        public void begin() {
            events.add("store.begin");
        }

        @Override
        public void beginOptimistic() {
            events.add("store.beginOptimistic");
        }

        @Override
        public void commit() {
            events.add("store.commit");
            if (commitFailure != null) {
                throw commitFailure;
            }
        }

        @Override
        public void rollback() {
            events.add("store.rollback");
        }

        @Override
        public void rollbackOptimistic() {
            events.add("store.rollbackOptimistic");
        }

        @Override
        public Collection<Exception> flush(Collection<OpenJPAStateManager> states) {
            return Collections.emptyList();
        }
    }

    private static final class StubBrokerFactory extends AbstractBrokerFactory {
        private static final long serialVersionUID = 1L;
        private final StoreManager storeManager;

        StubBrokerFactory(OpenJPAConfiguration conf, StoreManager storeManager) {
            super(conf);
            this.storeManager = storeManager;
        }

        @Override
        protected StoreManager newStoreManager() {
            return storeManager;
        }
    }

    private static OpenJPAConfiguration createStubConfig(DataCacheManager cacheManager, Log log) {
        Compatibility compatibility = new Compatibility();
        LifecycleEventManager lifecycleEventManager = new LifecycleEventManager();
        InMemorySavepointManager savepointManager = new InMemorySavepointManager();
        ProxyManagerImpl proxyManager = new ProxyManagerImpl();
        MetaDataRepository repo = new MetaDataRepository() {
            private static final long serialVersionUID = 1L;

            @Override
            public MetaDataFactory getMetaDataFactory() {
                return NoneMetaDataFactory.getInstance();
            }
        };

        return (OpenJPAConfiguration) Proxy.newProxyInstance(
                OpenJPAConfiguration.class.getClassLoader(),
                new Class<?>[] {OpenJPAConfiguration.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getDataCacheManagerInstance":
                            return cacheManager;
                        case "getValue":
                            if (args != null && args.length == 1 && "BrokerImpl".equals(args[0])) {
                                return new org.apache.openjpa.conf.BrokerValue();
                            }
                            return null;
                        case "getMetaDataRepositoryInstance":
                            return repo;
                        case "getCompatibilityInstance":
                            return compatibility;
                        case "getLog":
                            return log;
                        case "getLifecycleEventManagerInstance":
                            return lifecycleEventManager;
                        case "newLockManagerInstance":
                            return new NoneLockManager();
                        case "newInverseManagerInstance":
                            return new InverseManager();
                        case "getSavepointManagerInstance":
                            return savepointManager;
                        case "getProxyManagerInstance":
                            return proxyManager;
                        case "getAutoClearConstant":
                            return AutoClear.CLEAR_DATASTORE;
                        case "getAutoDetachConstant":
                            return 0;
                        case "getDetachStateInstance":
                            return new DetachOptions.Loaded();
                        case "getRestoreStateConstant":
                            return RestoreState.RESTORE_IMMUTABLE;
                        case "getConnectionRetainModeConstant":
                            return ConnectionRetainModes.CONN_RETAIN_DEMAND;
                        case "getPostLoadOnMerge":
                        case "getMultithreaded":
                        case "getOptimistic":
                        case "getNontransactionalRead":
                        case "getNontransactionalWrite":
                        case "getRetainState":
                        case "getIgnoreChanges":
                        case "getSyncWithManagedTransactions":
                        case "getDynamicDataStructs":
                        case "getEvictFromDataCache":
                            return false;
                        case "getFetchBatchSize":
                        case "getMaxFetchDepth":
                        case "getLockTimeout":
                        case "getQueryTimeout":
                            return -1;
                        case "getConnectionFactoryProperties":
                            return "";
                        case "getFetchGroupsList":
                            return new String[] {org.apache.openjpa.meta.FetchGroup.NAME_DEFAULT};
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        case "toString":
                            return "StubOpenJPAConfiguration";
                        default:
                            Class<?> rt = method.getReturnType();
                            if (rt == boolean.class) {
                                return false;
                            }
                            if (rt == int.class) {
                                return 0;
                            }
                            if (rt == long.class) {
                                return 0L;
                            }
                            return null;
                    }
                });
    }

    private static BrokerImpl createBroker(
            List<String> events,
            List<Throwable> loggedWarnings,
            RuntimeException commitFailure,
            RuntimeException cacheFailure,
            RuntimeException clearFailure) {
        QueryCache recordingQueryCache = new ConcurrentQueryCache() {
            private static final long serialVersionUID = 1L;

            @Override
            public void onTypesChanged(TypesChangedEvent ev) {
                events.add("queryCache.onTypesChanged");
                if (cacheFailure != null) {
                    throw cacheFailure;
                }
            }

            @Override
            public void clear() {
                events.add("queryCache.clear");
                if (clearFailure != null) {
                    throw clearFailure;
                }
            }
        };

        DataCacheManager cacheManager = new DataCacheManagerImpl() {
            @Override
            public QueryCache getSystemQueryCache() {
                return recordingQueryCache;
            }
        };

        Log warningLog = new AbstractLog() {
            @Override
            protected boolean isEnabled(short level) {
                return level == Log.WARN;
            }

            @Override
            protected void log(short level, String message, Throwable t) {
                if (level == Log.WARN) {
                    events.add("log.warn");
                    if (loggedWarnings != null) {
                        loggedWarnings.add(t);
                    }
                }
            }
        };

        OpenJPAConfiguration conf = createStubConfig(cacheManager, warningLog);
        RecordingStoreManager store = new RecordingStoreManager(events, commitFailure);
        StubBrokerFactory factory = new StubBrokerFactory(conf, store);
        BrokerImpl broker = new BrokerImpl() {
            private static final long serialVersionUID = 1L;

            @Override
            public Collection<Class<?>> getUpdatedTypes() {
                return Collections.singletonList(String.class);
            }
        };
        broker.initialize(factory, store, false, ConnectionRetainModes.CONN_RETAIN_DEMAND, false);
        return broker;
    }

    @Test
    void testQueryCacheEvictedAfterStoreCommit() {
        List<String> events = new ArrayList<>();
        BrokerImpl broker = createBroker(events, null, null, null, null);

        broker.begin();
        broker.beginStore();
        broker.endTransaction(Status.STATUS_COMMITTED);

        int commitIdx = events.indexOf("store.commit");
        int evictIdx = events.indexOf("queryCache.onTypesChanged");
        assertTrue(commitIdx >= 0, "Expected store.commit to be invoked: " + events);
        assertTrue(evictIdx >= 0, "Expected queryCache.onTypesChanged to be invoked: " + events);
        assertTrue(
                commitIdx < evictIdx, "QueryCache eviction must happen AFTER store.commit(), actual order: " + events);
        assertEquals(
                Arrays.asList("store.begin", "store.commit", "queryCache.onTypesChanged", "store.releaseConnection"),
                events);
    }

    @Test
    void testQueryCacheNotEvictedWhenStoreCommitFails() {
        List<String> events = new ArrayList<>();
        RuntimeException commitFailure = new RuntimeException("commit failed");
        BrokerImpl broker = createBroker(events, null, commitFailure, null, null);

        broker.begin();
        broker.beginStore();
        RuntimeException thrown =
                assertThrows(RuntimeException.class, () -> broker.endTransaction(Status.STATUS_COMMITTED));

        assertSame(commitFailure, thrown);
        assertFalse(
                events.contains("queryCache.onTypesChanged"),
                "QueryCache must not be evicted when store.commit() fails: " + events);
        assertTrue(events.contains("store.rollback"), "Failed store.commit() must trigger store.rollback(): " + events);
    }

    @Test
    void testQueryCacheFailureAfterCommitLogsAndClearsQueryCache() {
        List<String> events = new ArrayList<>();
        List<Throwable> loggedWarnings = new ArrayList<>();
        RuntimeException cacheFailure = new RuntimeException("cache eviction failed");
        BrokerImpl broker = createBroker(events, loggedWarnings, null, cacheFailure, null);

        broker.begin();
        broker.beginStore();
        broker.endTransaction(Status.STATUS_COMMITTED);

        assertEquals(
                Arrays.asList(
                        "store.begin",
                        "store.commit",
                        "queryCache.onTypesChanged",
                        "log.warn",
                        "queryCache.clear",
                        "store.releaseConnection"),
                events);
        assertEquals(1, loggedWarnings.size());
        assertSame(cacheFailure, loggedWarnings.get(0));
    }

    @Test
    void testQueryCacheClearFailureAfterEvictionFailureStillSucceedsAndReleasesConnection() {
        List<String> events = new ArrayList<>();
        List<Throwable> loggedWarnings = new ArrayList<>();
        RuntimeException cacheFailure = new RuntimeException("cache eviction failed");
        RuntimeException clearFailure = new RuntimeException("cache clear failed");
        BrokerImpl broker = createBroker(events, loggedWarnings, null, cacheFailure, clearFailure);

        broker.begin();
        broker.beginStore();
        broker.endTransaction(Status.STATUS_COMMITTED);

        assertEquals(
                Arrays.asList(
                        "store.begin",
                        "store.commit",
                        "queryCache.onTypesChanged",
                        "log.warn",
                        "queryCache.clear",
                        "log.warn",
                        "store.releaseConnection"),
                events);
        assertEquals(2, loggedWarnings.size());
        assertSame(cacheFailure, loggedWarnings.get(0));
        assertSame(clearFailure, loggedWarnings.get(1));
    }

    @Test
    void testQueryCacheNotEvictedOnRollback() {
        List<String> events = new ArrayList<>();
        BrokerImpl broker = createBroker(events, null, null, null, null);

        broker.begin();
        broker.beginStore();
        broker.endTransaction(Status.STATUS_ROLLEDBACK);

        assertEquals(Arrays.asList("store.begin", "store.rollback", "store.releaseConnection"), events);
    }
}
