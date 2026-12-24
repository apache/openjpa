/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.openjpa.jdbc.meta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.SchemaValidationException;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.OracleDictionary;
import org.apache.openjpa.jdbc.sql.SQLServerDictionary;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.OpenJPAEntityManagerSPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * Test that a {@link MappingTool#ACTION_REFRESH} uses the right
 * types for new columns and takes any mapping in DBDictionary into account.
 */
class TestJDBCSchemaManager extends AbstractPersistenceTestCase {
    /**
     * First we create a schema mapping with boolean representation as CHAR(1).
     * Then we create an entry.
     * After that we create a diff from the entity to the current DB.
     * This should result in an empty diff.
     */
    @Test
    void schemaReset() throws Exception {
        EntityManagerFactory emf = createEMF(UUIDEntity.class, DROP_TABLES);
        EntityManager em = emf.createEntityManager();

        assertNotNull(em);

        em.getTransaction().begin();
        UUIDEntity ue1 = new UUIDEntity();
        ue1.setValue("Something");
        em.persist(ue1);

        em.getTransaction().commit();
        UUID id = ue1.getId();
        closeEM(em);

        EntityManager em2 = emf.createEntityManager();
        assertNotNull(em2);

        UUIDEntity ue2 = em2.find(UUIDEntity.class, id);
        assertNotNull(ue2);
        assertNotEquals(ue1, ue2);

        closeEM(em2);

        closeEMF(emf);
    }

    @Test
    void buildSchema() throws Exception {
        EntityManagerFactory emf = createEMF(UUIDEntity.class, EntityBoolChar.class, DROP_TABLES);
        emf.createEntityManager();

        emf.getSchemaManager().create(false);
        emf.getSchemaManager().drop(false);
    }

    @Test
    void truncate() {
        EntityManagerFactory emf = createEMF(UUIDEntity.class, EntityBoolChar.class, DROP_TABLES);
        EntityManager em = emf.createEntityManager();

        em.getTransaction().begin();
        UUIDEntity ue1 = new UUIDEntity();
        ue1.setValue("Something");
        em.persist(ue1);

        em.getTransaction().commit();
        UUIDEntity ue2 = em.find(UUIDEntity.class, ue1.getId());
        assertNotNull(ue2);

        closeEM(em);

        emf.getSchemaManager().truncate();

        em = emf.createEntityManager();
        assertNull(em.find(UUIDEntity.class, ue1.getId()));
        closeEM(em);
    }

    /**
     * Truncation re-imports the rows of the configured load script, as the
     * {@link jakarta.persistence.SchemaManager#truncate()} javadoc requires.
     */
    @Test
    void truncateReloadsLoadScript() {
        try (EntityManagerFactory emf = createEMF(
                LoadScriptEntity.class,
                "jakarta.persistence.schema-generation.database.action",
                "drop-and-create",
                "jakarta.persistence.sql-load-script-source",
                "org/apache/openjpa/jdbc/meta/truncate-load.sql")) {
            try (EntityManager em = emf.createEntityManager()) {
                assertNotNull(em.find(LoadScriptEntity.class, 1L));
                em.getTransaction().begin();
                em.persist(new LoadScriptEntity(2, "two"));
                em.getTransaction().commit();
            }

            emf.getSchemaManager().truncate();

            try (EntityManager em = emf.createEntityManager()) {
                assertNull(em.find(LoadScriptEntity.class, 2L));
                LoadScriptEntity loaded = em.find(LoadScriptEntity.class, 1L);
                assertNotNull(loaded);
                assertEquals("loaded", loaded.getName());
            }
        }
    }

    @Test
    void validate() {
        OpenJPAEntityManagerFactorySPI emf = createEMF(UUIDEntity.class, EntityBoolChar.class, DROP_TABLES);
        ;
        EntityManager em = emf.createEntityManager();

        em.getTransaction().begin();
        UUIDEntity ue1 = new UUIDEntity();
        ue1.setValue("Something");
        em.persist(ue1);
        em.getTransaction().commit();

        Connection conn = (Connection) ((OpenJPAEntityManagerSPI) em.getDelegate()).getConnection();

        JDBCConfiguration conf = ((JDBCConfiguration) emf.getConfiguration());
        DBDictionary dict = conf.getDBDictionaryInstance();

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("ALTER TABLE UUIDEntity DROP COLUMN value_");
            // this test originally has BOOLEAN column but in addition of different 'ALTER TABLE' syntax
            // Oracle has no native BOOLEAN before 23c, and an INT/NUMBER replacement
            // is silently coerced to VARCHAR by MappingInfo.mergeColumn (the numeric<->varchar
            // tolerance added for @MapKeyEnumerated), so validate() wouldn't detect the drift.
            // BLOB is genuinely incompatible with the String -> VARCHAR mapping on every Oracle version.
            stmt.executeUpdate("ALTER TABLE UUIDEntity ADD "
                    + (dict instanceof OracleDictionary || dict instanceof SQLServerDictionary ? "" : "COLUMN")
                    + " value_ " + dict.blobTypeName);
            Long n = (Long)
                    em.createNativeQuery("SELECT COUNT(1) FROM UUIDEntity WHERE id_ = ? AND value_ IS NULL", Long.class)
                            .setParameter(1, ue1.getId())
                            .getSingleResult();
            assertTrue(n > 0L);

            emf.getSchemaManager().validate();
            fail("Should have thrown a SchemaValidationException");
        } catch (SQLException sex) {
            sex.printStackTrace(); // save details for debugging
            fail("Could not change database for test.");
        } catch (SchemaValidationException ex) {
            assertTrue(ex.getMessage().startsWith("Schema could not be validated"));
        } finally {
            closeEM(em);
        }
    }
}
