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
package org.apache.openjpa.persistence.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;

import org.apache.openjpa.jdbc.sql.PostgresDictionary;
import org.apache.openjpa.lib.jdbc.JDBCListener;
import org.apache.openjpa.persistence.delete.DeleteVersionedEntity;
import org.apache.openjpa.persistence.test.FilteringJDBCListener;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.apache.openjpa.util.ExceptionInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Statement batching with the default batch limit of the dictionary. An executed batch is one entry in the list of SQL
 * statements.
 */
class TestDefaultStatementBatching extends SQLListenerTestCase {

    private static final BiConsumer<EntityManager, DeleteVersionedEntity> UPDATE =
            (em, entity) -> entity.setName("changed");
    private static final BiConsumer<EntityManager, DeleteVersionedEntity> DELETE = EntityManager::remove;

    @BeforeEach
    public void setUp() {
        super.setUp(
                DeleteVersionedEntity.class,
                IdentityFieldEntity.class,
                IdentityEmbeddedIdEntity.class,
                IdentityKey.class,
                CLEAR_TABLES);
    }

    @Test
    void rowsAreSentInBatches() {
        if (getDBDictionary() instanceof PostgresDictionary) {
            assertEquals(100, getDBDictionary().getBatchLimit());
        }
        assertStatementCount(emf, 250, expectedStatements(250));
    }

    @Test
    void batchLimitZeroDisablesBatching() {
        try (EntityManagerFactory unbatched = newFactory("openjpa.jdbc.DBDictionary", "batchLimit=0")) {
            assertStatementCount(unbatched, 5, 5);
        }
    }

    @Test
    void staleUpdateInBatchFails() {
        assertStaleRowIsReported(emf, UPDATE);
    }

    @Test
    void staleDeleteInBatchFails() {
        assertStaleRowIsReported(emf, DELETE);
    }

    /**
     * With this option the PostgreSQL driver returns SUCCESS_NO_INFO for a batch of inserts.
     */
    @Test
    void staleRowsFailWithRewrittenInserts() {
        assumeTrue(getDBDictionary() instanceof PostgresDictionary);
        String url = emf.getConfiguration().getConnectionURL();
        url += (url.contains("?") ? "&" : "?") + "reWriteBatchedInserts=true";
        try (EntityManagerFactory rewriting = newFactory("openjpa.ConnectionURL", url)) {
            assertStaleRowIsReported(rewriting, UPDATE);
        }
        try (EntityManagerFactory rewriting = newFactory("openjpa.ConnectionURL", url)) {
            assertStaleRowIsReported(rewriting, DELETE);
        }
    }

    @Test
    void duplicateKeyInBatchFails() {
        assumeTrue(getDBDictionary() instanceof PostgresDictionary);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new DeleteVersionedEntity(3, "first"));
            em.getTransaction().commit();
            em.clear();

            em.getTransaction().begin();
            for (int i = 0; i < 5; i++) {
                em.persist(new DeleteVersionedEntity(i, "second"));
            }
            // without batching, the statements after the failed one add their own exceptions
            failedFlush(em, EntityExistsException.class);
        }
    }

    @Test
    void generatedValueOutsideOfTheIdIsReadBack() {
        List<IdentityFieldEntity> entities =
                IntStream.range(0, 3).mapToObj(IdentityFieldEntity::new).toList();
        assertGeneratedValues(entities, (em, entity) -> {
            IdentityFieldEntity found = em.find(IdentityFieldEntity.class, entity.getId());
            assertEquals(found.getGenerated(), entity.getGenerated());
        });
    }

    @Test
    void generatedValueInEmbeddedIdIsReadBack() {
        List<IdentityEmbeddedIdEntity> entities = IntStream.range(0, 3)
                .mapToObj(i -> new IdentityEmbeddedIdEntity("name" + i))
                .toList();
        assertGeneratedValues(entities, (em, entity) -> {
            IdentityEmbeddedIdEntity found = em.find(IdentityEmbeddedIdEntity.class, entity.getId());
            assertNotNull(found);
            assertEquals(entity.getName(), found.getName());
        });
    }

    /**
     * Sets a batch limit, so that batching is enabled on every database.
     */
    private <T> void assertGeneratedValues(List<T> entities, BiConsumer<EntityManager, T> check) {
        assumeTrue(getDBDictionary().supportsAutoAssign);
        try (EntityManagerFactory batching = newFactory("openjpa.jdbc.DBDictionary", "batchLimit=100");
                EntityManager em = batching.createEntityManager()) {
            em.getTransaction().begin();
            entities.forEach(em::persist);
            em.getTransaction().commit();
            em.clear();
            entities.forEach(entity -> check.accept(em, entity));
        }
    }

    private EntityManagerFactory newFactory(String property, String value) {
        return createEMF(
                DeleteVersionedEntity.class,
                IdentityFieldEntity.class,
                IdentityEmbeddedIdEntity.class,
                IdentityKey.class,
                CLEAR_TABLES,
                property,
                value,
                "openjpa.jdbc.JDBCListeners",
                new JDBCListener[] {new FilteringJDBCListener(sql)});
    }

    private void assertStatementCount(EntityManagerFactory factory, int rows, int expected) {
        try (EntityManager em = factory.createEntityManager()) {
            sql.clear();
            List<DeleteVersionedEntity> entities = persist(em, rows);
            assertEquals(expected, countStatements("INSERT"));

            em.getTransaction().begin();
            entities.forEach(entity -> UPDATE.accept(em, entity));
            em.getTransaction().commit();
            assertEquals(expected, countStatements("UPDATE"));

            em.getTransaction().begin();
            entities.forEach(em::remove);
            em.getTransaction().commit();
            assertEquals(expected, countStatements("DELETE"));

            em.getTransaction().begin();
            assertEquals(
                    0L,
                    em.createQuery("SELECT COUNT(e) FROM DeleteVersionedEntity e")
                            .getSingleResult());
            em.getTransaction().commit();
        }
    }

    /**
     * Changes one of several rows in another transaction and expects that exactly this row is reported.
     */
    private void assertStaleRowIsReported(
            EntityManagerFactory factory, BiConsumer<EntityManager, DeleteVersionedEntity> action) {
        int rows = 105;
        int stale = 102;
        try (EntityManager em = factory.createEntityManager();
                EntityManager other = factory.createEntityManager()) {
            persist(other, rows);
            other.clear();

            em.getTransaction().begin();
            List<DeleteVersionedEntity> entities = IntStream.range(0, rows)
                    .mapToObj(i -> em.find(DeleteVersionedEntity.class, i))
                    .toList();

            other.getTransaction().begin();
            other.find(DeleteVersionedEntity.class, stale).setName("other");
            other.getTransaction().commit();

            entities.forEach(entity -> action.accept(em, entity));
            sql.clear();
            OptimisticLockException e = failedFlush(em, OptimisticLockException.class);
            List<Object> failed = Arrays.stream(((ExceptionInfo) e).getNestedThrowables())
                    .map(nested -> ((ExceptionInfo) nested).getFailedObject())
                    .toList();
            // some drivers do not tell which row of a batch has failed
            if (!getDBDictionary().reportsSuccessNoInfoOnBatchUpdates) {
                assertEquals(1, failed.size());
            }
            assertTrue(failed.contains(entities.get(stale)));
            assertEquals(expectedStatements(rows), countStatements("UPDATE") + countStatements("DELETE"));
        }
    }

    private static <E extends PersistenceException> E failedFlush(EntityManager em, Class<E> type) {
        try {
            return assertThrows(type, em::flush);
        } finally {
            em.getTransaction().rollback();
        }
    }

    private static List<DeleteVersionedEntity> persist(EntityManager em, int rows) {
        List<DeleteVersionedEntity> entities = new ArrayList<>();
        em.getTransaction().begin();
        for (int i = 0; i < rows; i++) {
            DeleteVersionedEntity entity = new DeleteVersionedEntity(i, "name");
            entities.add(entity);
            em.persist(entity);
        }
        em.getTransaction().commit();
        return entities;
    }

    private int expectedStatements(int rows) {
        int limit = getDBDictionary().getBatchLimit();
        if (limit < 0) {
            return 1;
        }
        return limit == 0 ? rows : (rows + limit - 1) / limit;
    }

    private long countStatements(String action) {
        return sql.stream()
                .map(statement -> statement.toUpperCase(Locale.ROOT))
                .filter(statement -> statement.startsWith(action) && statement.contains("DEL_VER_ENT"))
                .count();
    }
}
