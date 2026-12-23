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
package org.apache.openjpa.persistence.querycache;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.datacache.ConcurrentQueryCache;
import org.apache.openjpa.datacache.TypesChangedEvent;
import org.apache.openjpa.persistence.querycache.common.apps.Entity1;
import org.apache.openjpa.persistence.querycache.common.apps.Entity2;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Real-path JDBC test for OPENJPA-3108 verifying that query cache eviction runs
 * after the store transaction commits and does not evict on rollback.
 */
public class TestQueryCachePostCommitEviction extends SQLListenerTestCase {

    public static class ObservingQueryCache extends ConcurrentQueryCache {
        private static final long serialVersionUID = 1L;
        static volatile Runnable onTypesChangedHook;

        @Override
        public void onTypesChanged(TypesChangedEvent ev) {
            Runnable hook = onTypesChangedHook;
            if (hook != null) {
                hook.run();
            }
            super.onTypesChanged(ev);
        }
    }

    @BeforeEach
    public void setUp() {
        ObservingQueryCache.onTypesChangedHook = null;
        super.setUp(
                DROP_TABLES,
                "openjpa.DataCache",
                "true",
                "openjpa.QueryCache",
                ObservingQueryCache.class.getName(),
                "openjpa.RemoteCommitProvider",
                "sjvm",
                Entity1.class,
                Entity2.class);

        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.persist(new Entity1(1, "initial", 10));
            em.getTransaction().commit();
        } finally {
            em.close();
        }
    }

    @Test
    void testQueryCacheEvictsAfterCommitIsVisibleToOtherTransactions() {
        EntityManager reader = emf.createEntityManager();
        EntityManager writer = emf.createEntityManager();
        try {
            // Prime the query cache with the initial value.
            Entity1 cached = reader.createQuery("SELECT o FROM Entity1 o WHERE o.pk = :pk", Entity1.class)
                    .setParameter("pk", 1L)
                    .getSingleResult();
            assertEquals("initial", cached.getStringField());

            resetSQL();
            reader.createQuery("SELECT o FROM Entity1 o WHERE o.pk = :pk", Entity1.class)
                    .setParameter("pk", 1L)
                    .getSingleResult();
            assertEquals(0, getSQLCount(), "Expected primed query to hit query cache");

            AtomicReference<String> valueSeenDuringEviction = new AtomicReference<>();
            ObservingQueryCache.onTypesChangedHook = () -> {
                EntityManager observer = emf.createEntityManager();
                try {
                    String dbVal = observer.createQuery(
                                    "SELECT o.stringField FROM Entity1 o WHERE o.pk = :pk", String.class)
                            .setParameter("pk", 1L)
                            .getSingleResult();
                    valueSeenDuringEviction.set(dbVal);
                } finally {
                    observer.close();
                }
            };

            writer.getTransaction().begin();
            Entity1 managed = writer.find(Entity1.class, 1L);
            managed.setStringField("updated");
            writer.getTransaction().commit();

            assertEquals(
                    "updated",
                    valueSeenDuringEviction.get(),
                    "Committed change must already be visible in DB when QueryCache.onTypesChanged fires");

            resetSQL();
            EntityManager afterCommit = emf.createEntityManager();
            try {
                Entity1 fresh = afterCommit
                        .createQuery("SELECT o FROM Entity1 o WHERE o.pk = :pk", Entity1.class)
                        .setParameter("pk", 1L)
                        .getSingleResult();
                assertEquals("updated", fresh.getStringField());
                assertTrue(getSQLCount() > 0, "Expected query cache entry to be evicted after commit");
            } finally {
                afterCommit.close();
            }
        } finally {
            ObservingQueryCache.onTypesChangedHook = null;
            reader.close();
            writer.close();
        }
    }

    @Test
    void testQueryCacheNotEvictedOnRollback() {
        EntityManager reader = emf.createEntityManager();
        EntityManager writer = emf.createEntityManager();
        try {
            Entity1 cached = reader.createQuery("SELECT o FROM Entity1 o WHERE o.pk = :pk", Entity1.class)
                    .setParameter("pk", 1L)
                    .getSingleResult();
            assertEquals("initial", cached.getStringField());

            writer.getTransaction().begin();
            Entity1 managed = writer.find(Entity1.class, 1L);
            managed.setStringField("rolled-back");
            writer.flush();
            writer.getTransaction().rollback();

            resetSQL();
            Entity1 stillCached = reader.createQuery("SELECT o FROM Entity1 o WHERE o.pk = :pk", Entity1.class)
                    .setParameter("pk", 1L)
                    .getSingleResult();
            assertEquals("initial", stillCached.getStringField());
            assertEquals(0, getSQLCount(), "Rollback must not evict query cache entries");
        } finally {
            reader.close();
            writer.close();
        }
    }
}
