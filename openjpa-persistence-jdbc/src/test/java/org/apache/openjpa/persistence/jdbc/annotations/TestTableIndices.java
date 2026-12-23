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
package org.apache.openjpa.persistence.jdbc.annotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

/**
 * The indexes of a secondary table, a collection table, a join table and a
 * table generator are created by schema generation, whether they are declared
 * with annotations or in a mapping file, and the indexed tables are usable.
 */
class TestTableIndices extends AbstractPersistenceTestCase {

    @Test
    void indicesFromAnnotations(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = createScript(tempDir);
        assertIndex(script, "IDX_SEC_EXTRA", "IDX_OWNER_SEC", "EXTRA");
        assertIndex(script, "IDX_TAGS_TAG", "IDX_OWNER_TAGS", "TAG");
        assertIndex(script, "UNIQUE INDEX IDX_REL_PAIR", "IDX_OWNER_REL", "REL_ID, OWNER_ID");
        assertIndex(script, "IDX_GEN_VAL", "IDX_OWNER_GEN", "GEN_VAL");
    }

    @Test
    void unnamedDescendingIndices(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = createScript(tempDir);
        assertIndex(script, null, "IDX_OWNER_TAGS", "TAG DESC, OWNER_ID");
        assertIndex(script, null, "IDX_OWNER_GEN", "GEN_VAL DESC, GEN_NAME");
    }

    @Test
    void sharedGeneratorTableKeepsIndices(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        // the generator that declares no index is mapped first, then last
        String script = writeScript(
                new File(tempDir, "first"),
                EntityWithUnindexedTableGenerator.class,
                EntityWithTableIndices.class,
                EntityWithIndices.class);
        assertIndex(script, "IDX_GEN_VAL", "IDX_OWNER_GEN", "GEN_VAL");
        assertIndex(script, null, "IDX_OWNER_GEN", "GEN_VAL DESC, GEN_NAME");
        script = writeScript(
                new File(tempDir, "last"),
                EntityWithTableIndices.class,
                EntityWithIndices.class,
                EntityWithUnindexedTableGenerator.class);
        assertIndex(script, "IDX_GEN_VAL", "IDX_OWNER_GEN", "GEN_VAL");
        assertIndex(script, null, "IDX_OWNER_GEN", "GEN_VAL DESC, GEN_NAME");
    }

    @Test
    void indexOnMissingColumnFails(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) {
        assertMissingColumn(new File(tempDir, "gen"), EntityWithBadGeneratorIndex.class);
        assertMissingColumn(new File(tempDir, "coll"), EntityWithBadCollectionIndex.class);
    }

    @Test
    void indicesFromMappingFile(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = createScript(
                tempDir,
                "openjpa.MetaDataFactory",
                "Resources=org/apache/openjpa/persistence/jdbc/annotations/table-indexes-orm.xml");
        assertIndex(script, "IDX_X_OWNER_LABEL", "IDX_X_OWNER", "X_LABEL");
        assertIndex(script, "IDX_X_SEC_EXTRA", "IDX_X_OWNER_SEC", "X_EXTRA");
        assertIndex(script, "IDX_X_TAGS_TAG", "IDX_X_OWNER_TAGS", "X_TAG");
        assertIndex(script, "UNIQUE INDEX IDX_X_REL_PAIR", "IDX_X_OWNER_REL", "X_REL_ID, X_OWNER_ID");
        assertIndex(script, "IDX_X_GEN_VAL", "IDX_X_OWNER_GEN", "X_GEN_VAL");
    }

    @Test
    void indexedTablesAreUsable() {
        try (OpenJPAEntityManagerFactorySPI emf =
                createEMF(EntityWithTableIndices.class, EntityWithIndices.class, CLEAR_TABLES)) {
            long id;
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                EntityWithIndices rel = new EntityWithIndices();
                rel.setPk(1L);
                em.persist(rel);
                EntityWithTableIndices owner = new EntityWithTableIndices();
                owner.setExtra("extra");
                owner.setTags(new HashSet<>(Arrays.asList("a", "b")));
                owner.setRelated(new HashSet<>(Collections.singleton(rel)));
                em.persist(owner);
                em.getTransaction().commit();
                id = owner.getId();
            }
            try (EntityManager em = emf.createEntityManager()) {
                EntityWithTableIndices owner = em.find(EntityWithTableIndices.class, id);
                assertEquals("extra", owner.getExtra());
                assertEquals(2, owner.getTags().size());
                assertEquals(1, owner.getRelated().size());
            }
        }
    }

    /**
     * Write the create script for the test entities without touching the
     * database and return it in upper case.
     */
    private String createScript(File dir, Object... props) throws Exception {
        List<Object> all = new ArrayList<>(Arrays.asList(props));
        all.add(EntityWithTableIndices.class);
        all.add(EntityWithIndices.class);
        return writeScript(dir, all.toArray());
    }

    /**
     * Write the create script for the given entities and properties without
     * touching the database and return it in upper case.
     */
    private String writeScript(File dir, Object... props) throws Exception {
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File target = new File(dir, "create.sql");
        List<Object> all = new ArrayList<>(Arrays.asList(props));
        all.add("jakarta.persistence.schema-generation.database.action");
        all.add("none");
        all.add("jakarta.persistence.schema-generation.scripts.action");
        all.add("create");
        all.add("jakarta.persistence.schema-generation.scripts.create-target");
        all.add(target.toURI().toString());
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(all.toArray());
                EntityManager em = emf.createEntityManager()) {
            assertTrue(em.isOpen());
        }
        return new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8).toUpperCase(Locale.ROOT);
    }

    private void assertMissingColumn(File dir, Class<?> type) {
        Throwable t = assertThrows(RuntimeException.class, () -> writeScript(dir, type));
        StringBuilder messages = new StringBuilder();
        for (; t != null; t = t.getCause()) {
            messages.append(t.getMessage()).append('\n');
        }
        assertTrue(messages.toString().contains("NO_SUCH_COL"), messages.toString());
    }

    /**
     * Assert that the script creates the given index, or an index of any
     * name if the index is null, on the given columns of the given table.
     */
    private static void assertIndex(String script, String index, String table, String columns) {
        String name = (index == null) ? "INDEX \\S+" : Pattern.quote(index);
        Pattern p = Pattern.compile(
                name + " ON (\\S+\\.)?" + Pattern.quote(table) + " \\(" + Pattern.quote(columns) + "\\)");
        assertTrue(
                p.matcher(script).find(),
                index + " on " + table + " (" + columns + ") is missing in the create script:\n" + script);
    }
}
