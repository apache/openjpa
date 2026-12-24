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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.schema.CheckConstraint;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * The check and comment members of @JoinColumn, @JoinTable and
 * {@literal @}SecondaryTable are used when the schema is generated, and a
 * secondary table does not take the check constraints and the comment of
 * the primary table.
 */
class TestCheckAndCommentMapping extends AbstractPersistenceTestCase {

    @Test
    void checksAndCommentsInSchema() {
        try (OpenJPAEntityManagerFactorySPI emf =
                createEMF(CheckCommentJoinOwner.class, CheckCommentJoinTarget.class, DROP_TABLES)) {
            ClassMapping mapping = (ClassMapping) emf.getConfiguration()
                    .getMetaDataRepositoryInstance()
                    .getMetaData(CheckCommentJoinOwner.class, null, true);

            Table table = mapping.getTable();
            assertEquals("CCJ owner comment", table.getComment());
            assertArrayEquals(new String[] {"CCJ_QTY >= 0"}, constraints(table.getCheckConstraints()));

            Table secondary = mapping.getFieldMapping("extra").getColumns()[0].getTable();
            assertEquals("CCJ_OWNER_SEC", secondary.getIdentifier().getName());
            assertEquals("CCJ secondary comment", secondary.getComment());
            assertArrayEquals(new String[] {"CCJ_EXTRA <> 'bad'"}, constraints(secondary.getCheckConstraints()));

            Column joinCol = mapping.getFieldMapping("target").getColumns()[0];
            assertEquals("CCJ join column comment", joinCol.getComment());
            assertArrayEquals(new String[] {"CCJ_TARGET_ID > 0"}, constraints(joinCol.getCheckConstraints()));

            Table joinTable = mapping.getFieldMapping("targets").getTable();
            assertEquals("CCJ_JT", joinTable.getIdentifier().getName());
            assertEquals("CCJ join table comment", joinTable.getComment());
            assertArrayEquals(
                    new String[] {"CCJ_JT_OWNER <> CCJ_JT_TARGET"}, constraints(joinTable.getCheckConstraints()));
            Column joinTableCol = joinTable.getColumn("CCJ_JT_OWNER");
            assertEquals("CCJ join table column comment", joinTableCol.getComment());
            assertArrayEquals(new String[] {"CCJ_JT_OWNER > 0"}, constraints(joinTableCol.getCheckConstraints()));
            Column inverseCol = joinTable.getColumn("CCJ_JT_TARGET");
            assertNull(inverseCol.getComment());
            assertEquals(0, inverseCol.getCheckConstraints().length);

            Table collectionTable = mapping.getFieldMapping("tags").getTable();
            assertEquals("CCJ_TAGS", collectionTable.getIdentifier().getName());
            Column ownerCol = collectionTable.getColumn("CCJ_TAGS_OWNER");
            assertEquals("CCJ collection table column comment", ownerCol.getComment());
            assertArrayEquals(new String[] {"CCJ_TAGS_OWNER > 0"}, constraints(ownerCol.getCheckConstraints()));
            Column elementCol =
                    mapping.getFieldMapping("tags").getElementMapping().getColumns()[0];
            assertEquals("CCJ_TAG", elementCol.getIdentifier().getName());
            assertEquals("CCJ element column comment", elementCol.getComment());
            assertArrayEquals(new String[] {"CCJ_TAG <> 'bad'"}, constraints(elementCol.getCheckConstraints()));

            DBDictionary dict = getDbDictionary(emf);
            if (dict.supportsCheckConstraints) {
                String sql = ddl(dict, mapping, secondary);
                assertTrue(sql.contains("CCJ_SEC_CHK"), sql);
                assertFalse(sql.contains("CCJ_OWNER_CHK"), sql);
                sql = ddl(dict, mapping, joinTable);
                assertTrue(sql.contains("CCJ_JT_CHK") && sql.contains("CCJ_JT_OWNER_CHK"), sql);
                sql = ddl(dict, mapping, collectionTable);
                assertTrue(sql.contains("CCJ_TAGS_OWNER_CHK") && sql.contains("CCJ_TAG_CHK"), sql);
                sql = ddl(dict, mapping, table);
                assertTrue(sql.contains("CCJ_OWNER_CHK") && sql.contains("CCJ_TARGET_CHK"), sql);
            }
        }
    }

    @Test
    void checkConstraintsAreEnforced() {
        try (OpenJPAEntityManagerFactorySPI emf =
                createEMF(CheckCommentJoinOwner.class, CheckCommentJoinTarget.class, DROP_TABLES)) {
            assumeTrue(getDbDictionary(emf).supportsCheckConstraints);
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                em.persist(newTarget(0));
                em.persist(newTarget(1));
                em.persist(newTarget(2));
                CheckCommentJoinOwner owner = newOwner(em, 10, 1);
                owner.getTargets().add(em.find(CheckCommentJoinTarget.class, 2L));
                owner.getTags().add("good");
                em.persist(owner);
                em.getTransaction().commit();
            }
            assertViolation(emf, 11, 1, o -> o.setQty(-1));
            assertViolation(emf, 12, 1, o -> o.setExtra("bad"));
            // the join column check
            assertViolation(emf, 13, 0, o -> {});
            // the join table check, the owner and the target have the same id
            assertViolation(emf, 2, 2, o -> o.getTargets().add(o.getTarget()));
            // the check of the element column of the collection table
            assertViolation(emf, 14, 1, o -> o.getTags().add("bad"));
            try (EntityManager em = emf.createEntityManager()) {
                CheckCommentJoinOwner owner = em.find(CheckCommentJoinOwner.class, 10L);
                assertNotNull(owner);
                assertEquals("ok", owner.getExtra());
                assertEquals(1L, owner.getTarget().getId());
                assertEquals(1, owner.getTargets().size());
                assertEquals(Set.of("good"), owner.getTags());
            }
        }
    }

    private static CheckCommentJoinTarget newTarget(long id) {
        CheckCommentJoinTarget target = new CheckCommentJoinTarget();
        target.setId(id);
        return target;
    }

    private static CheckCommentJoinOwner newOwner(EntityManager em, long id, long targetId) {
        CheckCommentJoinOwner owner = new CheckCommentJoinOwner();
        owner.setId(id);
        owner.setQty(1);
        owner.setExtra("ok");
        owner.setTarget(em.find(CheckCommentJoinTarget.class, targetId));
        return owner;
    }

    private static void assertViolation(
            OpenJPAEntityManagerFactorySPI emf, long id, long targetId, Consumer<CheckCommentJoinOwner> change) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CheckCommentJoinOwner owner = newOwner(em, id, targetId);
            change.accept(owner);
            em.persist(owner);
            assertThrows(
                    PersistenceException.class,
                    () -> em.getTransaction().commit(),
                    "owner " + id + " should violate a check constraint");
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }

    private static String[] constraints(CheckConstraint[] checks) {
        return Arrays.stream(checks).map(CheckConstraint::getConstraint).toArray(String[]::new);
    }

    private static String ddl(DBDictionary dict, ClassMapping mapping, Table table) {
        return String.join(
                        "\n",
                        dict.getCreateTableSQL(
                                table, mapping.getMappingRepository().getSchemaGroup()))
                .toUpperCase(Locale.ROOT);
    }
}
