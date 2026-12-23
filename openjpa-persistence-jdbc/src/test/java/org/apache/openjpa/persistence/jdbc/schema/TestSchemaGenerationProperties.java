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
package org.apache.openjpa.persistence.jdbc.schema;

import static org.apache.openjpa.jdbc.identifier.DBIdentifier.newTable;
import static org.apache.openjpa.jdbc.identifier.QualifiedDBIdentifier.getPath;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.meta.MappingTool;
import org.apache.openjpa.jdbc.schema.SchemaGroup;
import org.apache.openjpa.jdbc.schema.SchemaTool;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.OracleDictionary;
import org.apache.openjpa.jdbc.sql.PostgresDictionary;
import org.apache.openjpa.jdbc.sql.SQLServerDictionary;
import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactory;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.jdbc.common.apps.InvertA;
import org.apache.openjpa.persistence.jdbc.kernel.BaseJDBCTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * @author Roberto Cortez
 */
class TestSchemaGenerationProperties extends BaseJDBCTest {
    private static final String[] TABLES_NAME = {
        "AUTOINCPC1",
        "AUTOINCPC3",
        "CONJOINPC4",
        "CONJOINPC5",
        "CUSTMAPPC",
        "DFGTEST",
        "EAGERPC",
        "EAGERPCSUB",
        "HELPERPC",
        "HELPERPC2",
        "HELPERPC3",
        "INVERTA",
        "INVERTB",
        "EAGEROUTERJOINPC"
    };

    @Override
    protected String getPersistenceUnitName() {
        return "TestConv";
    }

    @Override
    protected void addProperties(Map map) {}

    @BeforeEach
    void setUp() throws Exception {

        OpenJPAEntityManagerFactory pmf = getEmf(new HashMap());
        pmf.createEntityManager();
        JDBCConfiguration conf = (JDBCConfiguration) ((OpenJPAEntityManagerFactorySPI) pmf).getConfiguration();

        MappingTool tool = new MappingTool(conf, "drop", false);
        SchemaTool schemaTool = new SchemaTool(conf, "drop");
        schemaTool.setSchemaGroup(tool.getSchemaGroup());
        schemaTool.run();
    }

    /**
     * The drop scripts these tests run are tracked JVM-wide by SchemaTool, keyed by the
     * persistence unit name, and the next plain buildSchema factory of the unit then skips
     * creating those tables once. Forget them, so that a later test using TestConv gets its
     * tables back. Runs before AbstractTestCase.tearDown() closes the factories.
     */
    @AfterEach
    void forgetScriptDroppedTables() {
        SchemaTool.clearDroppedTables((JDBCConfiguration) getConfiguration());
    }

    // TODO - Add validation when source uses script but no script is provided?.

    @Test
    void schemaGenMetadataDrop() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should not exist in the DB.");
        }
    }

    @Test
    void schemaGenMetadataCreate() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "create");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }
    }

    @Test
    void schemaGenMetadataDropAndCreate() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop-and-create");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }
    }

    @Test
    void schemaGenScriptDrop() throws Exception {
        schemaGenMetadataCreate();

        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop");
        properties.put("jakarta.persistence.schema-generation.drop-source", "script");
        properties.put(
                "jakarta.persistence.schema-generation.drop-script-source",
                "org/apache/openjpa/persistence/jdbc/schema/drop.sql");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should not exist in the DB.");
        }
    }

    @Test
    void schemaGenScriptCreate() throws Exception {

        schemaGenMetadataDrop();

        JDBCConfiguration conf = (JDBCConfiguration) getPM().getConfiguration();
        DBDictionary dict = conf.getDBDictionaryInstance();

        String createSql = "org/apache/openjpa/persistence/jdbc/schema/create.sql";
        if (dict instanceof PostgresDictionary) {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create-postgresql.sql";
        } else if (dict instanceof OracleDictionary) {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create-oracle.sql";
        } else if (dict instanceof SQLServerDictionary) {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create-mssql.sql";
        }

        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "create");
        properties.put("jakarta.persistence.schema-generation.create-source", "script");
        properties.put("jakarta.persistence.schema-generation.create-script-source", createSql);

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }
    }

    @Test
    void schemaGenScriptDropAndCreate() throws Exception {
        schemaGenMetadataCreate();

        JDBCConfiguration conf = (JDBCConfiguration) getPM().getConfiguration();
        DBDictionary dict = conf.getDBDictionaryInstance();

        String createSql;
        if (dict instanceof PostgresDictionary) {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create-postgresql.sql";
        } else if (dict instanceof SQLServerDictionary) {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create-mssql.sql";
        } else if (dict instanceof OracleDictionary) {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create-oracle.sql";
        } else {
            createSql = "org/apache/openjpa/persistence/jdbc/schema/create.sql";
        }

        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop-and-create");
        properties.put("jakarta.persistence.schema-generation.drop-source", "script");
        properties.put(
                "jakarta.persistence.schema-generation.drop-script-source",
                "org/apache/openjpa/persistence/jdbc/schema/drop.sql");
        properties.put("jakarta.persistence.schema-generation.create-source", "script");
        properties.put("jakarta.persistence.schema-generation.create-script-source", createSql);

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }
    }

    @Test
    void schemaGenMetadataThenScriptDropAndCreate() throws Exception {
        try {
            OpenJPAEntityManagerFactory pmf = getEmf();
            pmf.createEntityManager();
            JDBCConfiguration conf = (JDBCConfiguration) ((OpenJPAEntityManagerFactorySPI) pmf).getConfiguration();

            SchemaTool schemaTool = new SchemaTool(conf, SchemaTool.ACTION_EXECUTE_SCRIPT);
            schemaTool.setScriptToExecute("org/apache/openjpa/persistence/jdbc/schema/create-after-metadata.sql");
            schemaTool.run();
        } catch (SQLException e) {
        }

        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop-and-create");
        properties.put("jakarta.persistence.schema-generation.drop-source", "metadata-then-script");
        properties.put(
                "jakarta.persistence.schema-generation.drop-script-source",
                "org/apache/openjpa/persistence/jdbc/schema/drop-after-metadata.sql");
        properties.put("jakarta.persistence.schema-generation.create-source", "metadata-then-script");
        properties.put(
                "jakarta.persistence.schema-generation.create-script-source",
                "org/apache/openjpa/persistence/jdbc/schema/create-after-metadata.sql");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }

        assertNotNull(
                dbSchemaGroup.findTable(getPath(newTable("CREATE_AFTER_METADATA"))),
                "Table " + "CREATE_AFTER_METADATA" + " should have been created in the DB, but does not exists.");
    }

    @Test
    void schemaGenNoCreateSourceSpecifiedAndCreateScriptSourceSpecified() throws Exception {
        try {
            OpenJPAEntityManagerFactory pmf = getEmf();
            pmf.createEntityManager();
            JDBCConfiguration conf = (JDBCConfiguration) ((OpenJPAEntityManagerFactorySPI) pmf).getConfiguration();

            SchemaTool schemaTool = new SchemaTool(conf, SchemaTool.ACTION_EXECUTE_SCRIPT);
            schemaTool.setScriptToExecute("org/apache/openjpa/persistence/jdbc/schema/drop-after-metadata.sql");
            schemaTool.run();
        } catch (SQLException e) {
        }

        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "create");
        properties.put(
                "jakarta.persistence.schema-generation.create-script-source",
                "org/apache/openjpa/persistence/jdbc/schema/create-after-metadata.sql");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        assertNotNull(
                dbSchemaGroup.findTable(getPath(newTable("CREATE_AFTER_METADATA"))),
                "Table " + "CREATE_AFTER_METADATA" + " should have been created in the DB, but does not exists.");
    }

    @Test
    void schemaGenNoCreateSourceAndCreateScriptSourceSpecified() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "create");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }
    }

    @Test
    void schemaGenNoDropSourceSpecifiedAndDropScriptSourceSpecified() throws Exception {
        schemaGenMetadataCreate();

        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop");
        properties.put(
                "jakarta.persistence.schema-generation.drop-script-source",
                "org/apache/openjpa/persistence/jdbc/schema/drop.sql");

        SchemaGroup dbSchemaGroup = getSchemaGroup(properties);

        for (String tableName : TABLES_NAME) {
            assertNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should not exist in the DB.");
        }
    }

    @Test
    void schemaGenScriptLoad() throws Exception {
        schemaGenMetadataDropAndCreate();

        Map<String, String> properties = new HashMap<>();
        properties.put(
                "jakarta.persistence.sql-load-script-source", "org/apache/openjpa/persistence/jdbc/schema/load.sql");

        OpenJPAEntityManagerFactory pmf = getEmf(properties);
        OpenJPAEntityManager entityManager = pmf.createEntityManager();
        JDBCConfiguration conf = (JDBCConfiguration) ((OpenJPAEntityManagerFactorySPI) pmf).getConfiguration();

        SchemaTool schemaTool = new SchemaTool(conf);
        SchemaGroup dbSchemaGroup = schemaTool.getDBSchemaGroup();

        for (String tableName : TABLES_NAME) {
            assertNotNull(
                    dbSchemaGroup.findTable(getPath(newTable(tableName))),
                    "Table " + tableName + " should have been created in the DB, but does not exists.");
        }

        InvertA invertA = entityManager.find(InvertA.class, 1);
        assertEquals(1, invertA.getId());
        assertEquals("script load test", invertA.getTest());
    }

    @Test
    void schemaGenOutputScriptCreate() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "create");
        properties.put("jakarta.persistence.schema-generation.scripts.create-target", "target/create-db-output.sql");

        getEmf(properties).createEntityManager();

        File createFile = new File("target/create-db-output.sql");
        assertTrue(createFile.exists());
        assertTrue(createFile.length() > 0);
    }

    @Test
    void schemaGenOutputScriptDrop() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop");
        properties.put("jakarta.persistence.schema-generation.scripts.drop-target", "target/drop-db-output.sql");

        getEmf(properties).createEntityManager();

        File dropFile = new File("target/drop-db-output.sql");
        assertTrue(dropFile.exists());
        assertTrue(dropFile.length() > 0);
    }

    @Test
    void schemaGenOutputScriptDropAndCreate() throws Exception {
        Map<String, String> properties = new HashMap<>();
        properties.put("jakarta.persistence.schema-generation.database.action", "drop-and-create");
        properties.put("jakarta.persistence.schema-generation.scripts.create-target", "target/create-db-output.sql");
        properties.put("jakarta.persistence.schema-generation.scripts.drop-target", "target/drop-db-output.sql");

        getEmf(properties).createEntityManager();

        File createFile = new File("target/create-db-output.sql");
        assertTrue(createFile.exists());
        assertTrue(createFile.length() > 0);

        File dropFile = new File("target/drop-db-output.sql");
        assertTrue(dropFile.exists());
        assertTrue(dropFile.length() > 0);
    }

    private SchemaGroup getSchemaGroup(Map<String, String> properties) {
        OpenJPAEntityManagerFactory pmf = getEmf(properties);
        pmf.createEntityManager();
        JDBCConfiguration conf = (JDBCConfiguration) ((OpenJPAEntityManagerFactorySPI) pmf).getConfiguration();

        SchemaTool schemaTool = new SchemaTool(conf);
        return schemaTool.getDBSchemaGroup();
    }
}
