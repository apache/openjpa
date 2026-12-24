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
package org.apache.openjpa.jdbc.meta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.identifier.QualifiedDBIdentifier;
import org.apache.openjpa.jdbc.schema.SchemaTool;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.OpenJPAEntityManagerSPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * Tests the <code>validate</code> value of
 * <code>jakarta.persistence.schema-generation.database.action</code>.
 */
class TestSchemaGenerationValidate extends AbstractPersistenceTestCase {
    private static final String DATABASE_ACTION = "jakarta.persistence.schema-generation.database.action";

    /**
     * A schema that matches the mapping is accepted and the unit can be used.
     * A configured SynchronizeMappings action is not run, so the table
     * contents are kept although the unit is created with CLEAR_TABLES.
     */
    @Test
    void validateMatchingSchema() {
        UUID id;
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(UUIDEntity.class, DROP_TABLES);
                EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            UUIDEntity entity = new UUIDEntity();
            entity.setValue("validated");
            em.persist(entity);
            em.getTransaction().commit();
            id = entity.getId();
        }

        try (OpenJPAEntityManagerFactorySPI emf =
                        createEMF(UUIDEntity.class, CLEAR_TABLES, DATABASE_ACTION, "validate");
                EntityManager em = emf.createEntityManager()) {
            UUIDEntity found = em.find(UUIDEntity.class, id);
            assertNotNull(found);
            assertEquals("validated", found.getValue());
        }
    }

    /**
     * A schema that does not match the mapping is reported by every
     * createEntityManager and is not changed.
     */
    @Test
    void validateMismatchingSchema() throws Exception {
        try (OpenJPAEntityManagerFactorySPI emf = createEMF(UUIDEntity.class, DROP_TABLES);
                EntityManager em = emf.createEntityManager()) {
            Connection conn = (Connection) ((OpenJPAEntityManagerSPI) em).getConnection();
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("ALTER TABLE UUIDEntity DROP COLUMN value_");
            }
        }

        try (OpenJPAEntityManagerFactorySPI emf = createEMF(UUIDEntity.class, DATABASE_ACTION, "validate")) {
            ArgumentException ex = assertThrows(
                    ArgumentException.class, () -> emf.createEntityManager().close());
            assertTrue(ex.getMessage().contains("value_"), ex.getMessage());
            ex = assertThrows(
                    ArgumentException.class, () -> emf.createEntityManager().close());
            assertTrue(ex.getMessage().contains("value_"), ex.getMessage());

            // validation must not add the missing column
            JDBCConfiguration conf = (JDBCConfiguration) emf.getConfiguration();
            Table table = new SchemaTool(conf)
                    .getDBSchemaGroup()
                    .findTable(QualifiedDBIdentifier.getPath(DBIdentifier.newTable("UUIDEntity")));
            assertNotNull(table);
            assertNull(table.getColumn(DBIdentifier.newColumn("value_")));
        }
    }
}
