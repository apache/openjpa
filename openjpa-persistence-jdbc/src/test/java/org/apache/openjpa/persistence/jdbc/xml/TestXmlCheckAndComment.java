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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.schema.CheckConstraint;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.jdbc.annotations.CheckCommentJoinOwner;
import org.apache.openjpa.persistence.jdbc.annotations.CheckCommentJoinTarget;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * The comment and check-constraint elements of table, secondary-table,
 * join-table, column and join-column in a mapping file are used when the
 * schema is generated.
 */
class TestXmlCheckAndComment extends AbstractPersistenceTestCase {

    private static final String RSRC = "org/apache/openjpa/persistence/jdbc/xml/check-comment-orm.xml";

    @Test
    void checksAndCommentsInSchema() {
        try (OpenJPAEntityManagerFactorySPI emf = createEMF()) {
            ClassMapping mapping = (ClassMapping) emf.getConfiguration()
                    .getMetaDataRepositoryInstance()
                    .getMetaData(CheckCommentJoinOwner.class, null, true);

            Table table = mapping.getTable();
            assertEquals("CCX_OWNER", table.getIdentifier().getName());
            assertEquals("CCX owner comment", table.getComment());
            assertArrayEquals(new String[] {"CCX_QTY >= 0"}, constraints(table.getCheckConstraints()));

            Column col = mapping.getFieldMapping("qty").getColumns()[0];
            assertEquals("CCX column comment", col.getComment());
            assertArrayEquals(new String[] {"CCX_QTY < 1000"}, constraints(col.getCheckConstraints()));

            Table secondary = mapping.getFieldMapping("extra").getColumns()[0].getTable();
            assertEquals("CCX_OWNER_SEC", secondary.getIdentifier().getName());
            assertEquals("CCX secondary comment", secondary.getComment());
            assertArrayEquals(new String[] {"CCX_EXTRA <> 'bad'"}, constraints(secondary.getCheckConstraints()));

            Column joinCol = mapping.getFieldMapping("target").getColumns()[0];
            assertEquals("CCX join column comment", joinCol.getComment());
            assertArrayEquals(new String[] {"CCX_TARGET_ID > 0"}, constraints(joinCol.getCheckConstraints()));

            Table joinTable = mapping.getFieldMapping("targets").getTable();
            assertEquals("CCX_JT", joinTable.getIdentifier().getName());
            assertEquals("CCX join table comment", joinTable.getComment());
            assertArrayEquals(
                    new String[] {"CCX_JT_OWNER <> CCX_JT_TARGET"}, constraints(joinTable.getCheckConstraints()));
            Column joinTableCol = joinTable.getColumn("CCX_JT_OWNER");
            assertEquals("CCX join table column comment", joinTableCol.getComment());
            assertArrayEquals(new String[] {"CCX_JT_OWNER > 0"}, constraints(joinTableCol.getCheckConstraints()));
            assertEquals(
                    "CCX inverse column comment",
                    joinTable.getColumn("CCX_JT_TARGET").getComment());

            Table collectionTable = mapping.getFieldMapping("tags").getTable();
            assertEquals("CCX_TAGS", collectionTable.getIdentifier().getName());
            Column ownerCol = collectionTable.getColumn("CCX_TAGS_OWNER");
            assertEquals("CCX collection table column comment", ownerCol.getComment());
            assertArrayEquals(new String[] {"CCX_TAGS_OWNER > 0"}, constraints(ownerCol.getCheckConstraints()));
            Column elementCol =
                    mapping.getFieldMapping("tags").getElementMapping().getColumns()[0];
            assertEquals("CCX_TAG", elementCol.getIdentifier().getName());
            assertEquals("CCX element column comment", elementCol.getComment());
            assertArrayEquals(new String[] {"CCX_TAG <> 'bad'"}, constraints(elementCol.getCheckConstraints()));

            DBDictionary dict = getDbDictionary(emf);
            if (dict.supportsCheckConstraints) {
                String sql = ddl(dict, mapping, secondary);
                assertTrue(sql.contains("CCX_SEC_CHK"), sql);
                assertFalse(sql.contains("CCX_OWNER_CHK"), sql);
                sql = ddl(dict, mapping, joinTable);
                assertTrue(sql.contains("CCX_JT_CHK") && sql.contains("CCX_JT_OWNER_CHK"), sql);
                sql = ddl(dict, mapping, collectionTable);
                assertTrue(sql.contains("CCX_TAGS_OWNER_CHK") && sql.contains("CCX_TAG_CHK"), sql);
                sql = ddl(dict, mapping, table);
                assertTrue(
                        sql.contains("CCX_OWNER_CHK") && sql.contains("CCX_QTY_CHK") && sql.contains("CCX_TARGET_CHK"),
                        sql);
            }
        }
    }

    @Test
    void mappedTablesAreUsable() {
        try (OpenJPAEntityManagerFactorySPI emf = createEMF()) {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                CheckCommentJoinTarget target = new CheckCommentJoinTarget();
                target.setId(1);
                em.persist(target);
                CheckCommentJoinTarget other = new CheckCommentJoinTarget();
                other.setId(2);
                em.persist(other);
                CheckCommentJoinOwner owner = new CheckCommentJoinOwner();
                owner.setId(10);
                owner.setQty(5);
                owner.setExtra("ok");
                owner.setTarget(target);
                owner.getTargets().add(other);
                owner.getTags().add("good");
                em.persist(owner);
                em.getTransaction().commit();
            }
            try (EntityManager em = emf.createEntityManager()) {
                CheckCommentJoinOwner owner = em.find(CheckCommentJoinOwner.class, 10L);
                assertNotNull(owner);
                assertEquals(5, owner.getQty());
                assertEquals("ok", owner.getExtra());
                assertEquals(1L, owner.getTarget().getId());
                assertEquals(1, owner.getTargets().size());
                assertEquals(Set.of("good"), owner.getTags());
            }
        }
    }

    private OpenJPAEntityManagerFactorySPI createEMF() {
        return createEMF(
                CheckCommentJoinOwner.class,
                CheckCommentJoinTarget.class,
                "openjpa.MetaDataFactory",
                "Resources=" + RSRC,
                DROP_TABLES);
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
