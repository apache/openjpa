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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.DerbyDictionary;
import org.apache.openjpa.persistence.test.DatabasePlatform;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that the columns of a table are found on Derby if its schema is not known.
 */
@DatabasePlatform("org.apache.derby.jdbc.EmbeddedDriver")
class TestDerbyGetColumns extends SingleEMFTestCase {

    private static final String[] TABLES = {
        "GETCOLS1.GC_TABLE", "\"getcols two\".GC_TABLE", "\"getcols two\".GCXTABLE", "GETCOLS1.GC_OTHER"
    };

    private DBDictionary dict;
    private Connection conn;

    @BeforeEach
    @Override
    public void setUp() throws Exception {
        super.setUp();
        JDBCConfiguration conf = (JDBCConfiguration) emf.getConfiguration();
        dict = conf.getDBDictionaryInstance();
        assertEquals(DerbyDictionary.class, dict.getClass());
        conn = conf.getDataSource2(null).getConnection();
        // the dictionary rolls back open transactions before it reads the metadata
        conn.setAutoCommit(true);
        try (Statement stmnt = conn.createStatement()) {
            stmnt.executeUpdate("CREATE SCHEMA GETCOLS1");
            stmnt.executeUpdate("CREATE SCHEMA \"getcols two\"");
            for (String table : TABLES) {
                stmnt.executeUpdate("CREATE TABLE " + table
                        + " (ID INTEGER NOT NULL, NAME VARCHAR(20) DEFAULT 'x', \"mixed Case\" DECIMAL(8, 2))");
            }
        }
    }

    @AfterEach
    @Override
    public void tearDown() throws Exception {
        if (conn != null) {
            try (Statement stmnt = conn.createStatement()) {
                for (String table : TABLES) {
                    stmnt.executeUpdate("DROP TABLE " + table);
                }
                stmnt.executeUpdate("DROP SCHEMA GETCOLS1 RESTRICT");
                stmnt.executeUpdate("DROP SCHEMA \"getcols two\" RESTRICT");
            } finally {
                conn.close();
            }
        }
        super.tearDown();
    }

    @Test
    void sameColumnsAsWithoutSchema() throws SQLException {
        // the underscore is a wildcard, so this matches GCXTABLE too
        List<String> expected = new ArrayList<>();
        try (ResultSet rs = conn.getMetaData().getColumns(null, null, "GC_TABLE", null)) {
            while (rs.next()) {
                expected.add(rs.getString("TABLE_SCHEM") + "|" + rs.getString("TABLE_NAME") + "|"
                        + rs.getString("COLUMN_NAME") + "|" + rs.getInt("DATA_TYPE") + "|" + rs.getInt("COLUMN_SIZE"));
            }
        }
        assertEquals(9, expected.size());

        List<String> actual = new ArrayList<>();
        for (Column col : getColumns(conn.getMetaData(), DBIdentifier.NULL, "GC_TABLE")) {
            actual.add(name(col.getSchemaIdentifier()) + "|"
                    + name(col.getTableIdentifier()) + "|"
                    + name(col.getIdentifier()) + "|" + col.getType() + "|" + col.getSize());
        }
        assertEquals(expected, actual);
    }

    @Test
    void schemaIsPassedToDerby() throws SQLException {
        List<Object> schemas = new ArrayList<>();
        getColumns(recordSchemas(schemas), DBIdentifier.NULL, "GC_TABLE");
        assertEquals(Arrays.asList("GETCOLS1", "getcols two"), schemas);
    }

    @Test
    void givenSchemaIsUsed() throws SQLException {
        List<Object> schemas = new ArrayList<>();
        Column[] cols = getColumns(recordSchemas(schemas), DBIdentifier.newSchema("GETCOLS1"), "GC_TABLE");
        assertEquals(3, cols.length);
        assertEquals(Arrays.asList("GETCOLS1"), schemas);
    }

    @Test
    void missingTableHasNoColumns() throws SQLException {
        assertEquals(0, getColumns(conn.getMetaData(), DBIdentifier.NULL, "GC_MISSING").length);
    }

    @Test
    void allTablesAreReadWithoutTableName() throws SQLException {
        List<Object> schemas = new ArrayList<>();
        Column[] cols = getColumns(recordSchemas(schemas), DBIdentifier.NULL, null);
        assertTrue(cols.length >= 12);
        assertEquals(Collections.singletonList(null), schemas);
    }

    private static String name(DBIdentifier identifier) {
        return DBIdentifier.removeDelimiters(identifier).getName();
    }

    private Column[] getColumns(DatabaseMetaData meta, DBIdentifier schema, String table) throws SQLException {
        return dict.getColumns(meta, DBIdentifier.NULL, schema, DBIdentifier.newTable(table), null, conn);
    }

    /**
     * Returns the metadata of the connection, which adds the schema name of each getColumns call to the list.
     */
    private DatabaseMetaData recordSchemas(List<Object> schemas) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        return (DatabaseMetaData) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {DatabaseMetaData.class}, (proxy, method, args) -> {
                    if ("getColumns".equals(method.getName())) {
                        schemas.add(args[1]);
                    }
                    try {
                        return method.invoke(meta, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
