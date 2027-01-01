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

import static org.apache.openjpa.jdbc.sql.Select.FROM_SELECT_ALIAS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Stream;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.SchemaGroup;
import org.apache.openjpa.jdbc.schema.Table;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests about SelectImpl.
 */
class TestSelectImpl {

    @Test
    void selectResultGetColumnAlias() {
        verifySelectResultGetColumnAlias(true, false, false, -1, "Col", 56, "t56.\"Col\"");
        verifySelectResultGetColumnAlias(false, false, false, -1, "Col", 18, "t18.Col");

        // tests with additional select in from
        verifySelectResultGetColumnAlias(false, true /* fromSelect */, false, -1, "Col", 18, null);
        verifySelectResultGetColumnAlias(false, true, false, 92, "Col", 18, "t92_Col");
        verifySelectResultGetColumnAlias(
                false, true, true /* requiresAliasForSubselect */, 92, "Col", 18, FROM_SELECT_ALIAS + ".t92_Col");

        verifySelectResultGetColumnAlias(true, true, false, -1, "Col", 18, null);
        verifySelectResultGetColumnAlias(true, true, false, 92, "Col", 18, "t92_Col");
        verifySelectResultGetColumnAlias(
                true, true, true /* requiresAliasForSubselect */, 92, "Col", 18, FROM_SELECT_ALIAS + ".t92_Col");
    }

    private void verifySelectResultGetColumnAlias(
            boolean delimitIdentifiers,
            boolean fromSelect,
            boolean requiresAliasForSubselect,
            int fromSelectTableIndex,
            String colName,
            int tableIndex,
            String expected) {
        DBDictionary dict = new DBDictionary();
        dict.setDelimitIdentifiers(delimitIdentifiers);
        dict.requiresAliasForSubselect = requiresAliasForSubselect;
        dict.setSupportsDelimitedIdentifiers(delimitIdentifiers);
        dict.configureNamingRules();
        DBIdentifier columnName = DBIdentifier.newColumn(colName, false);

        JDBCConfiguration conf = new JDBCConfigurationImpl();
        dict.setConfiguration(conf);
        conf.setDBDictionary(dict);
        SelectImpl selectImpl = new SelectImpl(conf) {
            @Override
            int getTableIndex(Table table, PathJoins pj, boolean create) {
                return tableIndex;
            }
        };
        Connection conn = null;
        Statement stmnt = null;
        ResultSet rs = null;
        SelectImpl.SelectResult result = new SelectImpl.SelectResult(conn, stmnt, rs, dict);
        result.setSelect(selectImpl);
        PathJoins pj = null;
        Column column = new Column(columnName, null);
        if (fromSelect) {
            SelectImpl fromSelectImpl = new SelectImpl(conf) {
                @Override
                int getTableIndex(Table table, PathJoins pj, boolean create) {
                    return fromSelectTableIndex;
                }
            };
            selectImpl.setFromSelect(fromSelectImpl);
        } else {
            assertEquals(-1, fromSelectTableIndex);
        }
        String res = result.getColumnAlias(column, pj);
        assertEquals(expected, res);
    }

    /**
     * The result finds each column under the alias of the select, also if the
     * same table is joined under two paths.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void resultFindsSelectedColumnsByPath(boolean delimitIdentifiers) throws SQLException {
        CountingDictionary dict = new CountingDictionary(delimitIdentifiers);
        List<Column> cols = columns();
        SelectImpl sel = select(dict, cols, "first", "second");
        SelectImpl.SelectResult result = result(sel, dict);

        for (int row = 0; row < 3; row++) {
            int pos = 1;
            for (String path : List.of("first", "second")) {
                for (Column col : cols) {
                    assertTrue(result.containsInternal(col, result.setSubselect(path)));
                    assertEquals(pos++, result.findObject(col, result.setSubselect(path)), path + "." + col);
                }
            }
        }
        assertFalse(result.containsInternal(cols.get(0), result.setSubselect("third")));
    }

    /**
     * A select from a subselect puts the name of a column, here without
     * delimiters, behind the alias of the table in the inner select.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void resultFindsColumnsOfFromSelect(boolean requiresAliasForSubselect) throws SQLException {
        CountingDictionary dict = new CountingDictionary(false);
        dict.requiresAliasForSubselect = requiresAliasForSubselect;
        List<Column> cols = columns().subList(0, 2);
        SelectImpl sel = new SelectImpl((JDBCConfiguration) dict.conf);
        sel.setFromSelect(new SelectImpl((JDBCConfiguration) dict.conf));
        selectAll(sel, cols, "first", "second");
        SelectImpl.SelectResult result = result(sel, dict);

        for (int row = 0; row < 3; row++) {
            int pos = 1;
            for (String path : List.of("first", "second")) {
                for (Column col : cols) {
                    assertEquals(pos++, result.findObject(col, result.setSubselect(path)), path + "." + col);
                }
            }
        }
    }

    /**
     * The same joins are used for another path after they were extended.
     */
    @Test
    void resultFollowsTheJoinPath() throws SQLException {
        CountingDictionary dict = new CountingDictionary(false);
        List<Column> cols = columns();
        SelectImpl sel = select(dict, cols, "first", "first.second");
        SelectImpl.SelectResult result = result(sel, dict);

        Joins joins = result.setSubselect("first");
        assertEquals(1, result.findObject(cols.get(0), joins));
        joins = joins.setSubselect("second");
        assertEquals(cols.size() + 1, result.findObject(cols.get(0), joins));
    }

    /**
     * The joins are new for each row, but the alias of a column is built once.
     */
    @Test
    void columnAliasIsBuiltOncePerResult() throws SQLException {
        CountingDictionary dict = new CountingDictionary(false);
        List<Column> cols = columns();
        SelectImpl sel = select(dict, cols, "first", "second");
        SelectImpl.SelectResult result = result(sel, dict);

        dict.names = 0;
        for (int row = 0; row < 10; row++) {
            for (String path : List.of("first", "second")) {
                Joins joins = result.setSubselect(path);
                assertTrue(result.containsAllInternal(cols.toArray(), joins));
                for (Column col : cols) {
                    assertTrue(result.containsInternal(col, joins));
                    result.findObject(col, joins);
                }
            }
        }
        assertEquals(2 * cols.size(), dict.names);
    }

    /**
     * Columns with plain, mixed case, delimited and reserved names.
     */
    private static List<Column> columns() {
        Table table = new SchemaGroup().addSchema().addTable(DBIdentifier.newTable("T"));
        return Stream.of("plain", "Mixed", "\"group\"", "\"Quoted\"", "\"my column\"", "\"a.b\"", "select")
                .map(name -> table.addColumn(DBIdentifier.newColumn(name)))
                .toList();
    }

    private static SelectImpl select(DBDictionary dict, List<Column> cols, String... paths) {
        SelectImpl sel = new SelectImpl((JDBCConfiguration) dict.conf);
        selectAll(sel, cols, paths);
        return sel;
    }

    private static void selectAll(SelectImpl sel, List<Column> cols, String... paths) {
        for (String path : paths) {
            for (Column col : cols) {
                assertTrue(sel.select(col, sel.setSubselect(path)));
            }
        }
    }

    private static SelectImpl.SelectResult result(SelectImpl sel, DBDictionary dict) {
        SelectImpl.SelectResult result = new SelectImpl.SelectResult(null, null, null, dict);
        result.setSelect(sel);
        return result;
    }

    /**
     * Counts the names that are converted for the database, and delimits
     * reserved words like the dictionaries of MySQL and MariaDB.
     */
    private static class CountingDictionary extends DBDictionary {

        private int names;

        CountingDictionary(boolean delimitIdentifiers) {
            setDelimitIdentifiers(delimitIdentifiers);
            setSupportsDelimitedIdentifiers(true);
            configureNamingRules();
            JDBCConfiguration configuration = new JDBCConfigurationImpl();
            setConfiguration(configuration);
            configuration.setDBDictionary(this);
        }

        @Override
        protected void configureNamingRules() {
            super.configureNamingRules();
            getNormalizingRule().setReservedWords(reservedWordSet);
            getNormalizingRule().setDelimitReservedWords(true);
        }

        @Override
        public String toDBName(DBIdentifier name) {
            names++;
            return super.toDBName(name);
        }
    }
}
