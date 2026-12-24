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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Arrays;
import java.util.Locale;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.jdbc.sql.AbstractMySQLDictionary;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the JPA 3.2 check and comment members of @Table and @Column.
 */
class TestDdlCheckAndComment extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(DROP_TABLES, CheckCommentEntity.class);
    }

    private ClassMapping getMapping() {
        return (ClassMapping) emf.getConfiguration()
                .getMetaDataRepositoryInstance()
                .getMetaData(CheckCommentEntity.class, null, true);
    }

    @Test
    void checkAndCommentInMetadata() {
        ClassMapping mapping = getMapping();
        Table table = mapping.getTable();
        assertEquals("CC table comment", table.getComment());
        assertEquals(2, table.getCheckConstraints().length);
        assertEquals("CC_AMOUNT >= 0", table.getCheckConstraints()[0].getConstraint());
        assertEquals("CC_AMOUNT <> 13", table.getCheckConstraints()[1].getConstraint());

        Column col = mapping.getFieldMapping("amount").getColumns()[0];
        assertEquals("CC column comment", col.getComment());
        assertEquals(2, col.getCheckConstraints().length);
        assertEquals("CC_AMOUNT < 1000", col.getCheckConstraints()[0].getConstraint());
        assertEquals("CC_AMOUNT <> 500", col.getCheckConstraints()[1].getConstraint());
    }

    @Test
    void checkAndCommentInDdl() {
        ClassMapping mapping = getMapping();
        DBDictionary dict = getDBDictionary();
        String[] ddl = dict.getCreateTableSQL(
                mapping.getTable(), mapping.getMappingRepository().getSchemaGroup());
        String sql = String.join("\n", ddl).toUpperCase(Locale.ROOT);

        if (dict.supportsCheckConstraints) {
            assertTrue(
                    sql.contains("CC_ITEM_MIN_CHK") && sql.contains("CHECK (CC_AMOUNT >= 0)"),
                    "DDL should contain the first table check constraint: " + Arrays.toString(ddl));
            assertTrue(
                    sql.contains("CC_ITEM_NOT13_CHK") && sql.contains("CHECK (CC_AMOUNT <> 13)"),
                    "DDL should contain the second table check constraint: " + Arrays.toString(ddl));
            assertTrue(
                    sql.contains("CC_AMOUNT_MAX_CHK") && sql.contains("CHECK (CC_AMOUNT < 1000)"),
                    "DDL should contain the first column check constraint: " + Arrays.toString(ddl));
            assertTrue(
                    sql.contains("CC_AMOUNT_NOT500_CHK") && sql.contains("CHECK (CC_AMOUNT <> 500)"),
                    "DDL should contain the second column check constraint: " + Arrays.toString(ddl));
        }
        if (dict instanceof AbstractMySQLDictionary) {
            assertTrue(
                    sql.contains("COMMENT = 'CC TABLE COMMENT'"),
                    "DDL should contain the table comment: " + Arrays.toString(ddl));
            assertTrue(
                    sql.contains("COMMENT 'CC COLUMN COMMENT'"),
                    "DDL should contain the column comment: " + Arrays.toString(ddl));
        } else if (dict.supportsCommentOn) {
            assertTrue(
                    sql.contains("COMMENT ON TABLE") && sql.contains("'CC TABLE COMMENT'"),
                    "DDL should contain the table comment: " + Arrays.toString(ddl));
            assertTrue(
                    sql.contains("COMMENT ON COLUMN") && sql.contains("'CC COLUMN COMMENT'"),
                    "DDL should contain the column comment: " + Arrays.toString(ddl));
        } else {
            assertTrue(
                    Arrays.stream(ddl).noneMatch(s -> s.toUpperCase(Locale.ROOT).startsWith("COMMENT ON")),
                    "DDL should not contain COMMENT ON statements: " + Arrays.toString(ddl));
        }
    }

    @Test
    void checkConstraintsAreEnforced() {
        assumeTrue(getDBDictionary().supportsCheckConstraints);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CheckCommentEntity e = new CheckCommentEntity();
            e.setId(1);
            e.setAmount(10);
            em.persist(e);
            em.getTransaction().commit();
        }
        assertViolation(2, -1);
        assertViolation(3, 13);
        assertViolation(4, 1000);
        assertViolation(5, 500);
        try (EntityManager em = emf.createEntityManager()) {
            CheckCommentEntity loaded = em.find(CheckCommentEntity.class, 1L);
            assertNotNull(loaded);
            assertEquals(10, loaded.getAmount());
        }
    }

    private void assertViolation(long id, int amount) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CheckCommentEntity e = new CheckCommentEntity();
            e.setId(id);
            e.setAmount(amount);
            em.persist(e);
            assertThrows(
                    PersistenceException.class,
                    () -> em.getTransaction().commit(),
                    "Amount " + amount + " should violate a check constraint");
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }
}
