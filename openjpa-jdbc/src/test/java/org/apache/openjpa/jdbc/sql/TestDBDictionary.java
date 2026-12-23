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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Proxy;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.schema.Column;
import org.junit.jupiter.api.Test;

class TestDBDictionary {
    @Test
    void snakeCase() {
        final DBDictionary dictionary = new DBDictionary();
        assertEquals("foo", dictionary.toSnakeCase("foo"));
        assertEquals("foo_bar", dictionary.toSnakeCase("fooBar"));
        assertEquals("fooba_r", dictionary.toSnakeCase("FoobaR"));
        assertEquals("o_f_o_ob", dictionary.toSnakeCase("oFOOb"));
        assertEquals("\"foo_bar\"", dictionary.toSnakeCase("\"fooBar\""));
    }

    /**
     * A column whose precision (fractional digits of a second) is known holds
     * multiples of the corresponding power of ten; otherwise timestamps are
     * rounded to the dictionary's datePrecision (OPENJPA-3034).
     */
    @Test
    void timestampPrecision() {
        final DBDictionary dictionary = new DBDictionary();
        assertEquals(dictionary.datePrecision, dictionary.getTimestampPrecision(null));
        Column col = new Column();
        assertEquals(dictionary.datePrecision, dictionary.getTimestampPrecision(col));
        int expected = 1_000_000_000;
        for (int digits = 0; digits <= 9; digits++) {
            col.setPrecision(digits);
            assertEquals(expected, dictionary.getTimestampPrecision(col), "digits " + digits);
            expected /= 10;
        }
        // not a number of fractional digits, e.g. the precision of a procedure parameter
        col.setPrecision(23);
        assertEquals(dictionary.datePrecision, dictionary.getTimestampPrecision(col));
    }

    /**
     * The name is tried as given, then folded to upper case if the database folds unquoted
     * names to upper case, then in lower case (the former fallback) and finally in upper case.
     */
    @Test
    void storedProcedureNameCandidates() {
        DBDictionary dict = new DBDictionary();
        dict.schemaCase = DBDictionary.SCHEMA_CASE_UPPER;
        assertEquals(Arrays.asList("GetEmp", "GETEMP", "getemp"), dict.getStoredProcedureNameCandidates("GetEmp"));
        assertEquals(Arrays.asList("GETEMP", "getemp"), dict.getStoredProcedureNameCandidates("GETEMP"));

        dict.schemaCase = DBDictionary.SCHEMA_CASE_LOWER;
        assertEquals(Arrays.asList("GetEmp", "getemp", "GETEMP"), dict.getStoredProcedureNameCandidates("GetEmp"));
        assertEquals(Arrays.asList("getemp", "GETEMP"), dict.getStoredProcedureNameCandidates("getemp"));

        dict.schemaCase = DBDictionary.SCHEMA_CASE_PRESERVE;
        assertEquals(Arrays.asList("GetEmp", "getemp", "GETEMP"), dict.getStoredProcedureNameCandidates("GetEmp"));
    }

    /**
     * Every candidate name is looked up, all metadata result sets are closed and an unknown
     * procedure is not cached, so a later lookup queries the database again.
     */
    @Test
    void unknownStoredProcedureClosesResultSets() throws Exception {
        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(new JDBCConfigurationImpl());
        dict.schemaCase = DBDictionary.SCHEMA_CASE_UPPER;
        List<String> lookups = new ArrayList<>();
        AtomicInteger opened = new AtomicInteger();
        AtomicInteger closed = new AtomicInteger();
        DatabaseMetaData meta = (DatabaseMetaData) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {DatabaseMetaData.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getProcedureColumns":
                        case "getProcedures":
                            lookups.add(method.getName() + ":" + args[2]);
                            opened.incrementAndGet();
                            return emptyResultSet(closed);
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });

        assertNull(dict.getStoredProcedure(meta, null, null, "GetEmp"));
        assertEquals(
                Arrays.asList(
                        "getProcedureColumns:GetEmp",
                        "getProcedures:GetEmp",
                        "getProcedureColumns:GETEMP",
                        "getProcedures:GETEMP",
                        "getProcedureColumns:getemp",
                        "getProcedures:getemp"),
                lookups);
        assertEquals(6, opened.get());
        assertEquals(6, closed.get());

        assertNull(dict.getStoredProcedure(meta, null, null, "GetEmp"));
        assertEquals(12, lookups.size());
        assertEquals(12, closed.get());
    }

    /**
     * A qualified procedure name is looked up in the schema of the qualifier, then in the catalog
     * of that name, and the procedure is called with the qualifier.
     */
    @Test
    void qualifiedStoredProcedureName() throws Exception {
        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(new JDBCConfigurationImpl());
        dict.schemaCase = DBDictionary.SCHEMA_CASE_UPPER;
        List<String> lookups = new ArrayList<>();
        AtomicInteger closed = new AtomicInteger();
        DatabaseMetaData meta = (DatabaseMetaData) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {DatabaseMetaData.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getProcedureColumns":
                        case "getProcedures":
                            lookups.add(method.getName() + ":" + args[0] + ":" + args[1] + ":" + args[2]);
                            return args[0] != null && "getProcedures".equals(method.getName())
                                    ? singleRowResultSet(closed)
                                    : emptyResultSet(closed);
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });

        StoredProcedure sp = dict.getStoredProcedure(meta, null, null, "mydb.GETEMP");
        assertEquals(
                Arrays.asList(
                        "getProcedureColumns:null:MYDB:GETEMP",
                        "getProcedures:null:MYDB:GETEMP",
                        "getProcedureColumns:null:MYDB:getemp",
                        "getProcedures:null:MYDB:getemp",
                        "getProcedureColumns:MYDB:null:GETEMP",
                        "getProcedures:MYDB:null:GETEMP"),
                lookups);
        assertEquals("mydb", sp.getQualifier());
        assertEquals("CALL mydb.GETEMP ()", dict.getStoredProcedureCallSQL(sp));
        assertEquals(lookups.size(), closed.get());
    }

    /**
     * A name with three parts is looked up as CATALOG.SCHEMA.PROC, then as SCHEMA.PACKAGE.PROC,
     * where the metadata reports the package as the catalog.
     */
    @Test
    void packageQualifiedStoredProcedureName() throws Exception {
        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(new JDBCConfigurationImpl());
        dict.schemaCase = DBDictionary.SCHEMA_CASE_UPPER;
        List<String> lookups = new ArrayList<>();
        AtomicInteger closed = new AtomicInteger();
        DatabaseMetaData meta = (DatabaseMetaData) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {DatabaseMetaData.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getProcedureColumns":
                        case "getProcedures":
                            lookups.add(method.getName() + ":" + args[0] + ":" + args[1] + ":" + args[2]);
                            return "PKG".equals(args[0]) && "getProcedures".equals(method.getName())
                                    ? singleRowResultSet(closed)
                                    : emptyResultSet(closed);
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });

        StoredProcedure sp = dict.getStoredProcedure(meta, null, null, "OWNER.PKG.GETEMP");
        assertEquals(
                Arrays.asList(
                        "getProcedureColumns:OWNER:PKG:GETEMP",
                        "getProcedures:OWNER:PKG:GETEMP",
                        "getProcedureColumns:OWNER:PKG:getemp",
                        "getProcedures:OWNER:PKG:getemp",
                        "getProcedureColumns:PKG:OWNER:GETEMP",
                        "getProcedures:PKG:OWNER:GETEMP"),
                lookups);
        assertEquals("OWNER.PKG", sp.getQualifier());
        assertEquals("CALL OWNER.PKG.GETEMP ()", dict.getStoredProcedureCallSQL(sp));
        assertEquals(lookups.size(), closed.get());
    }

    private ResultSet singleRowResultSet(AtomicInteger closed) {
        AtomicInteger rows = new AtomicInteger();
        return (ResultSet) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {ResultSet.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "next":
                            return rows.incrementAndGet() == 1;
                        case "close":
                            closed.incrementAndGet();
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    private ResultSet emptyResultSet(AtomicInteger closed) {
        return (ResultSet) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {ResultSet.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "next":
                            return false;
                        case "close":
                            closed.incrementAndGet();
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
}
