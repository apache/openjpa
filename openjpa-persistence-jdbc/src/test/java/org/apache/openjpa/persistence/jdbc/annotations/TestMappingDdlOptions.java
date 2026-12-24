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

import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

/**
 * The options of every mapping annotation that has them are appended to the
 * generated DDL of the object the annotation defines.
 */
class TestMappingDdlOptions extends AbstractPersistenceTestCase {

    private static final Object[] TYPES = {
        DdlOptionsTarget.class,
        DdlOptionsOwner.class,
        DdlOptionsSeqItem.class,
        DdlOptionsParent.class,
        DdlOptionsChild.class
    };

    private boolean nativeSequences;

    @Test
    void optionsInCreateScript(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        List<String> statements = writeScript(tempDir);
        List<String> missing = new ArrayList<>();
        expect(missing, statements, "CREATE TABLE DOPT_OWNER (", "DOPT_TABLE_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_OWNER (", "DOPT_JOINCOL_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_UQ ", "DOPT_UNIQUE_OPT");
        expect(missing, statements, "INDEX DOPT_IDX ", "DOPT_INDEX_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_FK ", "DOPT_FK_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_OWNER_SEC ", "DOPT_SECTABLE_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_OWNER_SEC ", "DOPT_SEC_PKJOIN_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_SEC_UQ ", "DOPT_SEC_UQ_OPT");
        expect(missing, statements, "INDEX DOPT_SEC_IDX ", "DOPT_SEC_IDX_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_SEC_FK ", "DOPT_SEC_FK_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_GEN ", "DOPT_TABGEN_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_GEN_UQ ", "DOPT_GEN_UQ_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_JT ", "DOPT_JOINTABLE_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_JT ", "DOPT_JT_JOINCOL_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_JT_UQ ", "DOPT_JT_UQ_OPT");
        expect(missing, statements, "INDEX DOPT_JT_IDX ", "DOPT_JT_IDX_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_JT_FK ", "DOPT_JT_FK_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_CT ", "DOPT_COLLTABLE_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_CT ", "DOPT_ORDERCOL_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_CT ", "DOPT_CT_JOINCOL_OPT");
        expect(missing, statements, "CONSTRAINT DOPT_CT_UQ ", "DOPT_CT_UQ_OPT");
        expect(missing, statements, "INDEX DOPT_CT_IDX ", "DOPT_CT_IDX_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_MAP", "DOPT_MAPKEYCOL_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_RANKS", "DOPT_MAPKEYJOINCOL_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_PARENT", "DOPT_DISCRIM_OPT");
        expect(missing, statements, "CREATE TABLE DOPT_CHILD", "DOPT_PKJOINCOL_OPT");
        if (nativeSequences) {
            expect(missing, statements, "SEQUENCE DOPT_SEQ ", "DOPT_SEQGEN_OPT");
        }
        assertTrue(missing.isEmpty(), missing + " missing in the create script:\n" + String.join(";\n", statements));
    }

    @Test
    void sequenceOptionsAreLast(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        List<String> statements = writeScript(tempDir);
        if (!nativeSequences) {
            return;
        }
        String sequence = statement(statements, "SEQUENCE DOPT_SEQ ");
        assertTrue(sequence.endsWith("/* DOPT_SEQGEN_OPT */"), sequence);
    }

    @Test
    void secondaryTableHasOwnOptions(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir) throws Exception {
        List<String> statements = writeScript(tempDir);
        assertFalse(statement(statements, "CREATE TABLE DOPT_OWNER_SEC ").contains("DOPT_TABLE_OPT"));
        assertFalse(statement(statements, "CREATE TABLE DOPT_OWNER_PLAIN ").contains("DOPT_TABLE_OPT"));
    }

    @Test
    void secondaryTableGetsTableOptionsInCompatibilityMode(@TempDir(cleanup = CleanupMode.ALWAYS) File tempDir)
            throws Exception {
        List<String> statements = writeScript(tempDir, "openjpa.Compatibility", "SecondaryTablesUseTableOptions=true");
        String secondary = statement(statements, "CREATE TABLE DOPT_OWNER_SEC ");
        assertTrue(secondary.contains("DOPT_SECTABLE_OPT"), secondary);
        assertFalse(secondary.contains("DOPT_TABLE_OPT"), secondary);
        String plain = statement(statements, "CREATE TABLE DOPT_OWNER_PLAIN ");
        assertTrue(plain.contains("DOPT_TABLE_OPT"), plain);
    }

    @Test
    void mappedTablesAreUsable() {
        List<Object> props = new ArrayList<>(Arrays.asList(TYPES));
        props.add(DROP_TABLES);
        long ownerId;
        long itemId;
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(props.toArray())) {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                DdlOptionsTarget target = new DdlOptionsTarget();
                target.setId(1);
                em.persist(target);
                DdlOptionsOwner owner = new DdlOptionsOwner();
                owner.setName("owner");
                owner.setCode("C1");
                owner.setExtra("extra");
                owner.setSecondaryCode("S1");
                owner.setPlain("plain");
                owner.setTarget(target);
                owner.getTargets().add(target);
                owner.getTags().add("tag");
                owner.getProps().put("color", "red");
                owner.getRanks().put(target, "first");
                em.persist(owner);
                DdlOptionsSeqItem item = new DdlOptionsSeqItem();
                item.setLabel("item");
                em.persist(item);
                DdlOptionsChild child = new DdlOptionsChild();
                child.setId(2);
                child.setLabel("child");
                child.setWeight(5);
                em.persist(child);
                em.getTransaction().commit();
                ownerId = owner.getId();
                itemId = item.getId();
            }
            try (EntityManager em = emf.createEntityManager()) {
                DdlOptionsOwner owner = em.find(DdlOptionsOwner.class, ownerId);
                assertNotNull(owner);
                assertEquals("C1", owner.getCode());
                assertEquals("extra", owner.getExtra());
                assertEquals("S1", owner.getSecondaryCode());
                assertEquals("plain", owner.getPlain());
                assertEquals(1L, owner.getTarget().getId());
                assertEquals(1, owner.getTargets().size());
                assertEquals(List.of("tag"), owner.getTags());
                assertEquals("red", owner.getProps().get("color"));
                assertEquals("first", owner.getRanks().values().iterator().next());
                assertEquals("item", em.find(DdlOptionsSeqItem.class, itemId).getLabel());
                DdlOptionsChild child = em.find(DdlOptionsChild.class, 2L);
                assertEquals("child", child.getLabel());
                assertEquals(5, child.getWeight());
            }
        }
    }

    /**
     * Write the create script for the test entities without touching the
     * database and return its statements in upper case.
     */
    private List<String> writeScript(File dir, Object... props) throws Exception {
        File target = new File(dir, "create.sql");
        List<Object> all = new ArrayList<>(Arrays.asList(TYPES));
        all.addAll(Arrays.asList(
                "jakarta.persistence.schema-generation.database.action", "none",
                "jakarta.persistence.schema-generation.scripts.action", "create",
                "jakarta.persistence.schema-generation.scripts.create-target",
                        target.toURI().toString()));
        all.addAll(Arrays.asList(props));
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(all.toArray());
                EntityManager em = emf.createEntityManager()) {
            assertTrue(em.isOpen());
            nativeSequences = getDbDictionary(emf).nextSequenceQuery != null;
        }
        String script =
                new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8).toUpperCase(Locale.ROOT);
        return Arrays.stream(script.split(";")).map(String::trim).toList();
    }

    /**
     * Return the first statement that contains the given text.
     */
    private static String statement(List<String> statements, String text) {
        String found = statements.stream()
                .filter(statement -> statement.contains(text))
                .findFirst()
                .orElse(null);
        assertNotNull(found, text + " not in the create script:\n" + String.join(";\n", statements));
        return found;
    }

    /**
     * Add the marker to the list unless a statement that contains the anchor
     * also contains the marker.
     */
    private static void expect(List<String> missing, List<String> statements, String anchor, String marker) {
        boolean found =
                statements.stream().anyMatch(statement -> statement.contains(anchor) && statement.contains(marker));
        if (!found) {
            missing.add(marker + " (" + anchor + ")");
        }
    }
}
