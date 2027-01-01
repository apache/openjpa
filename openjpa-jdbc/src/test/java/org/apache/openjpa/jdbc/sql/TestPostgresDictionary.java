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
package org.apache.openjpa.jdbc.sql;

import static org.apache.openjpa.jdbc.sql.Columns.column;
import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Types;

import javax.sql.DataSource;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.lib.conf.Configurations;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link PostgresDictionary}, in particular the version dependent
 * <code>StoreCharsAsNumbers</code> default and that an explicit user setting
 * survives {@link DBDictionary#connectedConfiguration(Connection)} (OPENJPA-2971).
 */
class TestPostgresDictionary {

    @Test
    void storeCharsAsNumbersDefaultsToFalseOnModernPostgres() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary(null);
        dict.connectedConfiguration(connection(16, 0));
        assertFalse(dict.storeCharsAsNumbers);
        assertFalse(dict.getStoreCharsAsNumbers());
    }

    @Test
    void storeCharsAsNumbersDefaultsToTrueOnLegacyPostgres() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary(null);
        dict.connectedConfiguration(connection(8, 4));
        assertTrue(dict.storeCharsAsNumbers);
        assertTrue(dict.getStoreCharsAsNumbers());
    }

    @Test
    void explicitStoreCharsAsNumbersSurvivesConnectedConfiguration() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary("StoreCharsAsNumbers=true");
        assertTrue(dict.storeCharsAsNumbers);
        dict.connectedConfiguration(connection(16, 0));
        assertTrue(
                dict.storeCharsAsNumbers, "explicit StoreCharsAsNumbers=true must not be overridden on PostgreSQL 16");
    }

    @Test
    void explicitStoreCharsAsNumbersFalseSurvivesOnLegacyPostgres() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary("StoreCharsAsNumbers=false");
        assertFalse(dict.storeCharsAsNumbers);
        dict.connectedConfiguration(connection(8, 4));
        assertFalse(
                dict.storeCharsAsNumbers,
                "explicit StoreCharsAsNumbers=false must not be overridden on PostgreSQL 8.4");
    }

    @Test
    void setterMarksValueAsExplicit() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary(null);
        assertFalse(dict.isStoreCharsAsNumbersExplicit());
        dict.setStoreCharsAsNumbers(true);
        assertTrue(dict.isStoreCharsAsNumbersExplicit());
        dict.connectedConfiguration(connection(16, 0));
        assertTrue(dict.storeCharsAsNumbers);
    }

    @Test
    void dictionaryDefaultIsNativeCharStorageBeforeConnecting() {
        assertFalse(new PostgresDictionary().storeCharsAsNumbers);
        assertFalse(new PostgresDictionary().isStoreCharsAsNumbersExplicit());
    }

    @Test
    void programmaticPublicFieldAssignmentSurvivesOnModernPostgres() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary(null);
        dict.storeCharsAsNumbers = true;
        dict.connectedConfiguration(connection(16, 0));
        assertTrue(
                dict.storeCharsAsNumbers,
                "storeCharsAsNumbers=true assigned via the public field must survive on PostgreSQL 16");
    }

    @Test
    void subclassConstructorAssignmentSurvivesOnModernPostgres() throws Exception {
        PostgresDictionary dict = new PostgresDictionary() {
            {
                storeCharsAsNumbers = true;
            }
        };
        Configurations.configureInstance(dict, new JDBCConfigurationImpl(), (String) null, "DBDictionary");
        dict.connectedConfiguration(connection(16, 0));
        assertTrue(
                dict.storeCharsAsNumbers,
                "storeCharsAsNumbers=true assigned by a subclass constructor must survive on PostgreSQL 16");
    }

    @Test
    void explicitStoreCharsAsNumbersThroughDBDictionaryFactory() throws Exception {
        JDBCConfiguration conf = new JDBCConfigurationImpl();
        DataSource ds = dataSource(connection(16, 0));

        DBDictionary explicit = DBDictionaryFactory.newDBDictionary(conf, ds, "StoreCharsAsNumbers=true");
        assertInstanceOf(PostgresDictionary.class, explicit);
        assertTrue(explicit.storeCharsAsNumbers, "explicit StoreCharsAsNumbers=true must survive DBDictionaryFactory");

        DBDictionary auto = DBDictionaryFactory.newDBDictionary(conf, ds, null);
        assertInstanceOf(PostgresDictionary.class, auto);
        assertFalse(auto.storeCharsAsNumbers, "PostgreSQL 16 must default to native CHAR storage");
    }

    @Test
    void statementsAreBatchedByDefault() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary(null);
        dict.connectedConfiguration(connection(18, 0));
        assertEquals(100, dict.getBatchLimit());
    }

    @Test
    void configuredBatchLimitReplacesTheDefault() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary("batchLimit=0");
        dict.connectedConfiguration(connection(18, 0));
        assertEquals(DBDictionary.NO_BATCH, dict.getBatchLimit());
        assertEquals(
                DBDictionary.UNLIMITED, newConfiguredDictionary("batchLimit=-1").getBatchLimit());
    }

    /**
     * A column declared with <code>columnDefinition = "jsonb"</code> or
     * <code>"json"</code> must not get the column length appended, PostgreSQL
     * rejects a type modifier on these types (OPENJPA-3018).
     */
    @Test
    void jsonColumnDefinitionHasNoSize() {
        PostgresDictionary dict = newConfiguredDictionary(null);
        assertEquals("jsonb", dict.getTypeName(column(Types.VARCHAR, "jsonb", 255)));
        assertEquals("json", dict.getTypeName(column(Types.VARCHAR, "json", 255)));
        assertEquals("VARCHAR(255)", dict.getTypeName(column(Types.VARCHAR, null, 255)));
    }

    /**
     * The PostgreSQL JDBC driver reports native {@code bool}/{@code boolean}
     * columns as {@link Types#BIT}. {@link PostgresDictionary#newColumn}
     * remaps them to {@link Types#BOOLEAN} so the schema diff treats them as
     * their true native type.
     */
    @Test
    void reflectedBooleanColumnIsRemappedToBooleanType() throws Exception {
        PostgresDictionary dict = newConfiguredDictionary(null);

        assertEquals(Types.BOOLEAN, newColumn(dict, Types.BIT, "bool").getType());
        assertEquals(Types.BOOLEAN, newColumn(dict, Types.BIT, "boolean").getType());
        assertEquals(Types.BOOLEAN, newColumn(dict, Types.BIT, "BOOL").getType());
        assertEquals(Types.BOOLEAN, newColumn(dict, Types.BIT, "BOOLEAN").getType());

        // A BIT column that is not a native boolean is left unchanged.
        assertEquals(Types.BIT, newColumn(dict, Types.BIT, "bit").getType());
        assertEquals(Types.INTEGER, newColumn(dict, Types.INTEGER, "int4").getType());
    }

    @Test
    void booleanAndBitTypesAreCompatible() {
        assertTrue(column(Types.BIT, null, 0).isCompatible(Types.BOOLEAN, null, 0, 0));
        assertTrue(column(Types.BOOLEAN, null, 0).isCompatible(Types.BIT, null, 0, 0));
        assertTrue(column(Types.BOOLEAN, null, 0).isCompatible(Types.BOOLEAN, null, 0, 0));
        assertTrue(column(Types.BIT, null, 0).isCompatible(Types.BIT, null, 0, 0));
    }

    /**
     * A reflected {@code bool} column (normalized to BOOLEAN, type name
     * verbatim lowercase "bool") must be considered compatible with a mapped
     * Java {@code boolean} column (BIT, type name "BOOL"), even though the
     * JDBC type codes and the letter case of the type names differ.
     */
    @Test
    void reflectedBoolColumnIsCompatibleWithMappedBitColumn() {
        PostgresDictionary dict = new PostgresDictionary();

        Column reflected = new Column();
        reflected.setType(Types.BOOLEAN);
        reflected.setTypeIdentifier(DBIdentifier.newColumnDefinition("bool"));
        reflected.setSize(1);

        Column mapped = new Column();
        mapped.setType(Types.BIT);
        mapped.setSize(0);

        assertTrue(mapped.equalsColumn(dict, reflected));
        assertTrue(reflected.equalsColumn(dict, mapped));
    }

    /**
     * Creates a dictionary configured the same way user supplied
     * <code>openjpa.jdbc.DBDictionary=postgres(...)</code> plugin properties are applied.
     */
    private static PostgresDictionary newConfiguredDictionary(String props) {
        PostgresDictionary dict = new PostgresDictionary();
        Configurations.configureInstance(dict, new JDBCConfigurationImpl(), props, "DBDictionary");
        return dict;
    }

    private static DataSource dataSource(final Connection conn) {
        return (DataSource) Proxy.newProxyInstance(
                TestPostgresDictionary.class.getClassLoader(), new Class<?>[] {DataSource.class}, new DefaultHandler() {
                    @Override
                    protected Object handle(Method method, Object[] args) {
                        if ("getConnection".equals(method.getName())) {
                            return conn;
                        }
                        return null;
                    }
                });
    }

    /**
     * A {@link Connection} whose {@link DatabaseMetaData} reports the given
     * PostgreSQL version and sensible defaults for everything else.
     */
    private static Connection connection(final int major, final int minor) {
        final DatabaseMetaData metaData = (DatabaseMetaData) Proxy.newProxyInstance(
                TestPostgresDictionary.class.getClassLoader(),
                new Class<?>[] {DatabaseMetaData.class},
                new DefaultHandler() {
                    @Override
                    protected Object handle(Method method, Object[] args) {
                        switch (method.getName()) {
                            case "getDatabaseProductName":
                                return "PostgreSQL";
                            case "getDatabaseProductVersion":
                                return major + "." + minor;
                            case "getDatabaseMajorVersion":
                                return major;
                            case "getDatabaseMinorVersion":
                                return minor;
                            case "getJDBCMajorVersion":
                                return 4;
                            case "getJDBCMinorVersion":
                                return 2;
                            case "getDriverName":
                                return "PostgreSQL JDBC Driver";
                            case "getDriverVersion":
                                return "42.7";
                            case "getIdentifierQuoteString":
                                return "\"";
                            case "getURL":
                                return "jdbc:postgresql://localhost/test";
                            default:
                                return null;
                        }
                    }
                });
        return (Connection) Proxy.newProxyInstance(
                TestPostgresDictionary.class.getClassLoader(), new Class<?>[] {Connection.class}, new DefaultHandler() {
                    @Override
                    protected Object handle(Method method, Object[] args) {
                        if ("getMetaData".equals(method.getName())) {
                            return metaData;
                        }
                        return null;
                    }
                });
    }

    /**
     * A {@link ResultSet} whose {@code DATA_TYPE} and {@code TYPE_NAME} columns
     * report the given values, mimicking one row of {@link
     * java.sql.DatabaseMetaData#getColumns}.
     */
    private static ResultSet columnMetaData(final int dataType, final String typeName) {
        return (ResultSet) Proxy.newProxyInstance(
                TestPostgresDictionary.class.getClassLoader(), new Class<?>[] {ResultSet.class}, new DefaultHandler() {
                    @Override
                    protected Object handle(Method method, Object[] args) {
                        switch (method.getName()) {
                            case "getString":
                                String column = (String) args[0];
                                if ("TABLE_SCHEM".equals(column)) {
                                    return "public";
                                }
                                if ("TABLE_NAME".equals(column)) {
                                    return "t";
                                }
                                if ("COLUMN_NAME".equals(column)) {
                                    return "c";
                                }
                                if ("TYPE_NAME".equals(column)) {
                                    return typeName;
                                }
                                return "";
                            case "getInt":
                                if ("DATA_TYPE".equals(args[0])) {
                                    return dataType;
                                }
                                if ("COLUMN_SIZE".equals(args[0])) {
                                    return 1;
                                }
                                return 0;
                            case "next":
                                return true;
                            default:
                                return null;
                        }
                    }
                });
    }

    /**
     * Runs {@link PostgresDictionary#newColumn(ResultSet)} on a synthetic result
     * set and returns the resulting column.
     */
    private static Column newColumn(PostgresDictionary dict, int dataType, String typeName) throws Exception {
        return dict.newColumn(columnMetaData(dataType, typeName));
    }

    /**
     * Invocation handler returning type appropriate defaults (false / 0 / "" / null)
     * for every method unless {@link #handle(Method, Object[])} provides a value.
     */
    private abstract static class DefaultHandler implements InvocationHandler {

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "toString":
                    return "proxy";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                default:
                    break;
            }
            Object value = handle(method, args);
            return value != null ? value : defaultValue(method.getReturnType());
        }

        protected abstract Object handle(Method method, Object[] args);

        private static Object defaultValue(Class<?> type) {
            if (type == boolean.class) {
                return Boolean.FALSE;
            }
            if (type == int.class) {
                return 0;
            }
            if (type == long.class) {
                return 0L;
            }
            if (type == short.class) {
                return (short) 0;
            }
            if (type == byte.class) {
                return (byte) 0;
            }
            if (type == float.class) {
                return 0f;
            }
            if (type == double.class) {
                return 0d;
            }
            if (type == char.class) {
                return (char) 0;
            }
            if (type == String.class) {
                return "";
            }
            return null;
        }
    }
}
