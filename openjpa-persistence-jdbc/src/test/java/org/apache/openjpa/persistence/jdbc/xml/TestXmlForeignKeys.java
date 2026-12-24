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
package org.apache.openjpa.persistence.jdbc.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

/**
 * The standard index and foreign-key elements of a mapping file are applied
 * like the indexes and foreign keys of the Index and ForeignKey annotations.
 */
class TestXmlForeignKeys extends AbstractPersistenceTestCase {

    private static final String RSRC = "org/apache/openjpa/persistence/jdbc/xml/";

    private boolean consNameAfter;

    @Test
    void namedForeignKeysAndIndex(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(tempDir, "foreign-keys-orm.xml");
        assertTrue(
                Pattern.compile("FKX_CODE_IDX ON (\\S+\\.)?FKX_OWNER \\(FKX_CODE\\)")
                        .matcher(script)
                        .find(),
                "index FKX_CODE_IDX is missing in the create script:\n" + script);
        assertForeignKey(script, "FKX_PARENT_FK", "FKX_PARENT_ID");
        // the foreign-key-definition is used as the definition of the constraint
        String definition = "FOREIGN KEY (FKX_PARENT_ID) REFERENCES FKX_TARGET (FKX_ID) ON DELETE CASCADE";
        String expected =
                consNameAfter ? definition + " CONSTRAINT FKX_PARENT_FK" : "CONSTRAINT FKX_PARENT_FK " + definition;
        assertTrue(script.contains(expected), expected + " is missing in the create script:\n" + script);
        assertForeignKey(script, "FKX_JT_OWNER_FK", "FKX_OWNER_ID");
        assertForeignKey(script, "FKX_JT_TARGET_FK", "FKX_TARGET_ID");
        assertForeignKey(script, "FKX_SEC_FK", "FKX_SEC_ID");
    }

    @Test
    void constraintModes(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(
                tempDir,
                "foreign-key-modes-orm.xml",
                "openjpa.jdbc.MappingDefaults",
                "ForeignKeyDeleteAction=restrict,JoinForeignKeyDeleteAction=restrict");
        assertForeignKey(script, "FKX_PARENT_ASSOC_FK", "FKX_PARENT_ID");
        assertForeignKey(script, "FKX_SEC_PK_FK", "FKX_SEC_ID");
        // the default foreign key of the inverse join column is kept
        assertTrue(
                script.contains("FOREIGN KEY (FKX_TARGET_ID)"),
                "foreign key on FKX_TARGET_ID is missing in the create script:\n" + script);
        assertFalse(
                script.contains("FOREIGN KEY (FKX_OWNER_ID)"),
                "NO_CONSTRAINT foreign key on FKX_OWNER_ID is in the create script:\n" + script);
    }

    @Test
    void relationsAndOverrides(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(
                tempDir,
                "foreign-key-relations-orm.xml",
                ForeignKeyHolder.class,
                ForeignKeyBase.class,
                ForeignKeyEmbed.class,
                ForeignKeyPairTarget.class,
                ForeignKeyChild.class,
                "openjpa.jdbc.MappingDefaults",
                "ForeignKeyDeleteAction=restrict,JoinForeignKeyDeleteAction=restrict");
        assertForeignKey(script, "FKX_BASE_FK", "FKX_BASE_ID");
        assertForeignKey(script, "FKX_SINGLE_FK", "FKX_SINGLE_ID");
        assertForeignKey(script, "FKX_MANY_FK", "FKX_HOLDER_ID");
        // the first join column foreign key that is not the provider default
        assertForeignKey(script, "FKX_PAIR_FK", "FKX_PAIR_A, FKX_PAIR_B");
        // the override of an embedded attribute is applied once the embeddable is mapped
        assertForeignKey(script, "FKX_EMB_REF_FK", "FKX_EMB_REF_ID");
        assertFalse(
                script.contains("FOREIGN KEY (FKX_LOOSE_ID)"),
                "NO_CONSTRAINT foreign key on FKX_LOOSE_ID is in the create script:\n" + script);
        // the foreign keys of a collection table, a map key join column and a
        // primary key join column; the foreign-key element of the collection
        // table, map-key-foreign-key and primary-key-foreign-key override
        // the one of their join column
        assertForeignKey(script, "FKX_TAGS_FK", "FKX_TAGS_HOLDER_ID");
        assertForeignKey(script, "FKX_RANKS_FK", "FKX_RANKS_HOLDER_ID");
        assertForeignKey(script, "FKX_RANK_KEY_FK", "FKX_RANK_KEY");
        assertForeignKey(script, "FKX_CHILD_FK", "FKX_CHILD_ID");
        for (String name : List.of("FKX_RANKS_INNER_FK", "FKX_RANK_INNER_FK", "FKX_CHILD_INNER_FK")) {
            assertFalse(script.contains(name), name + " is in the create script:\n" + script);
        }
    }

    @Test
    void mappedTablesAreUsable() {
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(
                ForeignKeyOwner.class,
                ForeignKeyTarget.class,
                "openjpa.MetaDataFactory",
                "Resources=" + RSRC + "foreign-keys-orm.xml",
                DROP_TABLES)) {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                ForeignKeyTarget parent = new ForeignKeyTarget();
                parent.setId(1);
                em.persist(parent);
                ForeignKeyTarget target = new ForeignKeyTarget();
                target.setId(2);
                em.persist(target);
                ForeignKeyOwner owner = new ForeignKeyOwner();
                owner.setId(1);
                owner.setCode("code");
                owner.setParent(parent);
                owner.getTargets().add(target);
                em.persist(owner);
                em.getTransaction().commit();
            }
            try (EntityManager em = emf.createEntityManager()) {
                ForeignKeyOwner owner = em.find(ForeignKeyOwner.class, 1L);
                assertNotNull(owner);
                assertEquals("code", owner.getCode());
                assertEquals(1L, owner.getParent().getId());
                assertEquals(1, owner.getTargets().size());
            }
        }
    }

    /**
     * Write the create script for the test entities mapped by the given
     * mapping file without touching the database and return it in upper case.
     * The properties may name further persistent types.
     */
    private String writeScript(File dir, String mappingFile, Object... props) throws Exception {
        File target = new File(dir, "create.sql");
        List<Object> all = new ArrayList<>(Arrays.asList(props));
        all.addAll(Arrays.asList(
                ForeignKeyOwner.class,
                ForeignKeyTarget.class,
                "openjpa.MetaDataFactory",
                "Resources=" + RSRC + mappingFile,
                "jakarta.persistence.schema-generation.database.action",
                "none",
                "jakarta.persistence.schema-generation.scripts.action",
                "create",
                "jakarta.persistence.schema-generation.scripts.create-target",
                target.toURI().toString()));
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(all.toArray());
                EntityManager em = emf.createEntityManager()) {
            assertTrue(em.isOpen());
            consNameAfter = DBDictionary.CONS_NAME_AFTER.equals(getDbDictionary(emf).constraintNameMode);
        }
        return new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8).toUpperCase(Locale.ROOT);
    }

    /**
     * Assert that the script creates the named foreign key on the given
     * column. Dictionaries that name constraints after their definition only
     * get the name checked.
     */
    private void assertForeignKey(String script, String name, String column) {
        String expected = consNameAfter ? "CONSTRAINT " + name : "CONSTRAINT " + name + " FOREIGN KEY (" + column + ")";
        assertTrue(script.contains(expected), expected + " is missing in the create script:\n" + script);
    }
}
