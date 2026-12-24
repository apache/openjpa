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

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

/**
 * The ForeignKey annotation is applied in every place where it is allowed,
 * and its foreignKeyDefinition is used as the definition of the constraint.
 */
class TestForeignKeyAnnotations extends AbstractPersistenceTestCase {

    private static final Object[] TYPES = {
        FkAnnoTarget.class,
        FkAnnoBase.class,
        FkAnnoEmbed.class,
        FkAnnoOwner.class,
        FkAnnoHolder.class,
        FkAnnoParent.class,
        FkAnnoChild.class,
        FkAnnoLeaf.class,
        FkAnnoLooseChild.class
    };

    private static final String RESTRICT_DEFAULTS =
            "ForeignKeyDeleteAction=restrict,JoinForeignKeyDeleteAction=restrict";

    private boolean consNameAfter;

    @Test
    void namedForeignKeys(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(tempDir);
        assertForeignKeys(
                script,
                "FKA_ASSOC_FK",
                "FKA_REF_ID",
                "FKA_COLL_FK",
                "FKA_TAGS_OWNER",
                "FKA_MAPKEY_FK",
                "FKA_RANK_KEY",
                "FKA_MAPKEYS_FK",
                "FKA_LEVEL_KEY",
                "FKA_JOINCOLS_FK",
                "FKA_OTHER_ID",
                "FKA_EMB_FK",
                "FKA_EMB_ID",
                "FKA_PKJOIN_FK",
                "FKA_CHILD_ID",
                "FKA_PKJOINS_FK",
                "FKA_LEAF_ID");
    }

    @Test
    void groupingForeignKeyOverridesJoinColumn(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(tempDir);
        assertForeignKeys(script, "FKA_PAIR_FK", "FKA_PAIR_ID");
        for (String name : List.of("FKA_PAIR_INNER_FK", "FKA_LEAF_INNER_FK", "FKA_HREF_INNER_FK")) {
            assertFalse(script.contains(name), name + " is in the create script:\n" + script);
        }
    }

    @Test
    void foreignKeyDefinition(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(tempDir);
        assertDefinition(script, "FKA_DEF_FK", "FOREIGN KEY (FKA_DEF_ID) REFERENCES FKA_TARGET (ID) ON DELETE CASCADE");
        assertDefinition(
                script,
                "FKA_LEVELS_FK",
                "FOREIGN KEY (FKA_LEVELS_HOLDER) REFERENCES FKA_HOLDER (ID) ON DELETE CASCADE");
    }

    @Test
    void noConstraint(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        String script = writeScript(tempDir, "openjpa.jdbc.MappingDefaults", RESTRICT_DEFAULTS);
        // the mapping defaults generate the foreign keys that are not turned off
        assertForeignKeys(script, "FKA_COLL_FK", "FKA_TAGS_OWNER", "FKA_MAPKEY_FK", "FKA_RANK_KEY");
        assertTrue(
                script.contains("FOREIGN KEY (FKA_MARKS_HOLDER)"),
                "foreign key on FKA_MARKS_HOLDER is missing in the create script:\n" + script);
        List<String> unexpected = new ArrayList<>();
        for (String column :
                List.of("FKA_RANKS_OWNER", "FKA_HREF_ID", "FKA_LOOSE_ID", "FKA_MARK_KEY", "FKA_LOOSE_CHILD_ID")) {
            if (script.contains("FOREIGN KEY (" + column + ")")) {
                unexpected.add(column);
            }
        }
        assertTrue(
                unexpected.isEmpty(),
                "NO_CONSTRAINT foreign keys on " + unexpected + " are in the create script:\n" + script);
    }

    @Test
    void mappedTablesAreUsable() {
        List<Object> props = new ArrayList<>(Arrays.asList(TYPES));
        props.add(DROP_TABLES);
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(props.toArray())) {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                FkAnnoTarget target = new FkAnnoTarget();
                target.setId(1);
                em.persist(target);
                FkAnnoOwner owner = new FkAnnoOwner();
                owner.setId(1);
                owner.setRef(target);
                owner.setOther(target);
                owner.setDefined(target);
                owner.getEmbed().setTarget(target);
                owner.getTags().add("tag");
                owner.getRanks().put(target, "first");
                em.persist(owner);
                FkAnnoHolder holder = new FkAnnoHolder();
                holder.setId(1);
                holder.setRef(target);
                holder.setPair(target);
                holder.setLoose(target);
                holder.getLevels().put(target, "high");
                holder.getMarks().put(target, "good");
                em.persist(holder);
                FkAnnoChild child = new FkAnnoChild();
                child.setId(2);
                child.setLabel("child");
                em.persist(child);
                FkAnnoLeaf leaf = new FkAnnoLeaf();
                leaf.setId(3);
                leaf.setWeight(5);
                em.persist(leaf);
                FkAnnoLooseChild looseChild = new FkAnnoLooseChild();
                looseChild.setId(4);
                looseChild.setNote("note");
                em.persist(looseChild);
                em.getTransaction().commit();
            }
            try (EntityManager em = emf.createEntityManager()) {
                FkAnnoOwner owner = em.find(FkAnnoOwner.class, 1L);
                assertNotNull(owner);
                assertEquals(1L, owner.getRef().getId());
                assertEquals(1L, owner.getOther().getId());
                assertEquals(1L, owner.getDefined().getId());
                assertEquals(1L, owner.getEmbed().getTarget().getId());
                assertEquals(List.of("tag"), owner.getTags());
                assertEquals("first", owner.getRanks().values().iterator().next());
                FkAnnoHolder holder = em.find(FkAnnoHolder.class, 1L);
                assertEquals(1L, holder.getRef().getId());
                assertEquals(1L, holder.getPair().getId());
                assertEquals(1L, holder.getLoose().getId());
                assertEquals("high", holder.getLevels().values().iterator().next());
                assertEquals("good", holder.getMarks().values().iterator().next());
                assertEquals("child", em.find(FkAnnoChild.class, 2L).getLabel());
                assertEquals(5, em.find(FkAnnoLeaf.class, 3L).getWeight());
                assertEquals("note", em.find(FkAnnoLooseChild.class, 4L).getNote());
            }
        }
    }

    /**
     * Write the create script for the test entities without touching the
     * database and return it in upper case.
     */
    private String writeScript(File dir, Object... props) throws Exception {
        File target = new File(dir, "create.sql");
        List<Object> all = new ArrayList<>(Arrays.asList(TYPES));
        all.addAll(Arrays.asList(props));
        all.addAll(Arrays.asList(
                "jakarta.persistence.schema-generation.database.action", "none",
                "jakarta.persistence.schema-generation.scripts.action", "create",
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
     * Assert that the script creates each named foreign key on its column,
     * given as pairs of name and column, and report all missing ones at once.
     * Dictionaries that name constraints after their definition only get the
     * name checked.
     */
    private void assertForeignKeys(String script, String... namesAndColumns) {
        List<String> missing = new ArrayList<>();
        for (int i = 0; i < namesAndColumns.length; i += 2) {
            String expected = consNameAfter
                    ? "CONSTRAINT " + namesAndColumns[i]
                    : "CONSTRAINT " + namesAndColumns[i] + " FOREIGN KEY (" + namesAndColumns[i + 1] + ")";
            if (!script.contains(expected)) {
                missing.add(expected);
            }
        }
        assertTrue(missing.isEmpty(), missing + " missing in the create script:\n" + script);
    }

    /**
     * Assert that the script creates the named foreign key with the given
     * definition.
     */
    private void assertDefinition(String script, String name, String definition) {
        String expected = consNameAfter ? definition + " CONSTRAINT " + name : "CONSTRAINT " + name + " " + definition;
        assertTrue(script.contains(expected), expected + " is missing in the create script:\n" + script);
    }
}
