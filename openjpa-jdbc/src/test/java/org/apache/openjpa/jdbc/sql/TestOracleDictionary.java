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

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.kernel.exps.FilterValue;
import org.apache.openjpa.kernel.exps.DateTimeExtractField;
import org.apache.openjpa.kernel.exps.DateTimeExtractPart;
import org.apache.openjpa.lib.conf.Configurations;
import org.junit.jupiter.api.Test;

class TestOracleDictionary {

    /**
     * Oracle has no EXTRACT(QUARTER) and no EXTRACT(WEEK); the ISO week is the IW format of TO_CHAR.
     */
    @Test
    void extractQuarterAndIsoWeek() {
        DBDictionary dict = new OracleDictionary();
        assertEquals(
                "TO_NUMBER(TO_CHAR({1}, 'Q'))", dict.getExtractDateTimeFieldFunction(DateTimeExtractField.QUARTER));
        assertEquals("TO_NUMBER(TO_CHAR({1}, 'IW'))", dict.getExtractDateTimeFieldFunction(DateTimeExtractField.WEEK));
    }

    /**
     * EXTRACT(HOUR/MINUTE/SECOND) is only allowed on TIMESTAMP values, but times are held in DATE columns.
     */
    @Test
    void extractTimeFieldsFromTimestamp() {
        DBDictionary dict = new OracleDictionary();
        assertEquals(
                "EXTRACT(HOUR FROM CAST({1} AS TIMESTAMP))",
                dict.getExtractDateTimeFieldFunction(DateTimeExtractField.HOUR));
        assertEquals(
                "EXTRACT(MINUTE FROM CAST({1} AS TIMESTAMP))",
                dict.getExtractDateTimeFieldFunction(DateTimeExtractField.MINUTE));
        assertEquals(
                "EXTRACT(SECOND FROM CAST({1} AS TIMESTAMP))",
                dict.getExtractDateTimeFieldFunction(DateTimeExtractField.SECOND));
        assertEquals("EXTRACT(DAY FROM {1})", dict.getExtractDateTimeFieldFunction(DateTimeExtractField.DAY));
        assertEquals("EXTRACT(YEAR FROM {1})", dict.getExtractDateTimeFieldFunction(DateTimeExtractField.YEAR));
    }

    /**
     * Oracle has no CURRENT_TIME; a time is held as the time of day on 1970-01-01, as the driver binds it.
     */
    @Test
    void currentTime() {
        assertEquals(
                "(DATE '1970-01-01' + (CURRENT_DATE - TRUNC(CURRENT_DATE)))",
                new OracleDictionary().currentTimeFunction);
    }

    /**
     * The CURRENT_DATE of Oracle is a DATE with the time of day.
     */
    @Test
    void currentDate() {
        assertEquals("TRUNC(CURRENT_DATE)", new OracleDictionary().currentDateFunction);
    }

    /**
     * An Oracle DATE has a time of day and there is no TIME type, so EXTRACT(DATE) truncates the value
     * and EXTRACT(TIME) moves its time of day to 1970-01-01.
     */
    @Test
    void extractDateAndTimePart() {
        DBDictionary dict = new OracleDictionary();
        assertEquals("TRUNC({1})", dict.getExtractDateTimePartFunction(DateTimeExtractPart.DATE));
        assertEquals(
                "(DATE '1970-01-01' + (CAST({1} AS DATE) - TRUNC({1})))",
                dict.getExtractDateTimePartFunction(DateTimeExtractPart.TIME));

        DBDictionary standard = new DBDictionary();
        assertEquals("CAST({1} AS DATE)", standard.getExtractDateTimePartFunction(DateTimeExtractPart.DATE));
        assertEquals("CAST({1} AS TIME)", standard.getExtractDateTimePartFunction(DateTimeExtractPart.TIME));
    }

    /**
     * SUBSTR(str, -length) is NULL when length exceeds the length of the string, so RIGHT computes the
     * start position from the length of the string. A length of 0 starts behind the last character, which
     * gives NULL, the empty string of Oracle.
     */
    @Test
    void right() {
        DBDictionary dict = new OracleDictionary();
        SQLBuffer buf = new SQLBuffer(dict);
        dict.right(buf, value(null, "t0.NAME"), value(3, "?"));
        assertEquals("SUBSTR(t0.NAME, GREATEST(LENGTH(t0.NAME) - (3) + 1, 1))", buf.getSQL());

        buf = new SQLBuffer(dict);
        dict.right(buf, value(null, "t0.NAME"), value(0, "?"));
        assertEquals("SUBSTR(t0.NAME, GREATEST(LENGTH(t0.NAME) - (0) + 1, 1))", buf.getSQL());

        buf = new SQLBuffer(dict);
        dict.right(buf, value(null, "t0.NAME"), value(null, "t0.LEN"));
        assertEquals("SUBSTR(t0.NAME, GREATEST(LENGTH(t0.NAME) - (t0.LEN) + 1, 1))", buf.getSQL());
    }

    /**
     * Oracle uses its (+) join syntax by default, but since Oracle 9 a
     * select with the ON condition of an outer join uses SQL-92 joins, so
     * that the condition goes to the ON clause. A configured join syntax
     * other than the native one is kept.
     */
    @Test
    void joinConditionSyntax() throws Exception {
        OracleDictionary dict = newConfiguredDictionary(null);
        dict.connectedConfiguration(connection(23));
        assertEquals(JoinSyntaxes.SYNTAX_DATABASE, dict.joinSyntax);
        assertEquals(JoinSyntaxes.SYNTAX_SQL92, dict.getJoinConditionSyntax(JoinSyntaxes.SYNTAX_DATABASE));
        assertEquals(JoinSyntaxes.SYNTAX_SQL92, dict.getJoinConditionSyntax(JoinSyntaxes.SYNTAX_SQL92));
        assertEquals(JoinSyntaxes.SYNTAX_TRADITIONAL, dict.getJoinConditionSyntax(JoinSyntaxes.SYNTAX_TRADITIONAL));

        dict = newConfiguredDictionary("JoinSyntax=traditional");
        dict.connectedConfiguration(connection(23));
        assertEquals(JoinSyntaxes.SYNTAX_TRADITIONAL, dict.getJoinConditionSyntax(dict.joinSyntax));
    }

    /**
     * Oracle 8 has no SQL-92 joins, so an ON condition of an outer join
     * stays in the WHERE clause there.
     */
    @Test
    void noSQL92JoinsBeforeOracle9() throws Exception {
        OracleDictionary dict = newConfiguredDictionary(null);
        dict.connectedConfiguration(connection(8));
        assertEquals(JoinSyntaxes.SYNTAX_DATABASE, dict.joinSyntax);
        assertEquals(JoinSyntaxes.SYNTAX_DATABASE, dict.getJoinConditionSyntax(JoinSyntaxes.SYNTAX_DATABASE));
    }

    private static OracleDictionary newConfiguredDictionary(String props) {
        OracleDictionary dict = new OracleDictionary();
        Configurations.configureInstance(dict, new JDBCConfigurationImpl(), props, "DBDictionary");
        return dict;
    }

    /**
     * A {@link Connection} whose {@link DatabaseMetaData} reports an Oracle
     * database of the given release, accessed through the Oracle driver.
     */
    private static Connection connection(int release) {
        DatabaseMetaData meta = (DatabaseMetaData) Proxy.newProxyInstance(
                TestOracleDictionary.class.getClassLoader(),
                new Class<?>[] {DatabaseMetaData.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getDatabaseProductName":
                            return "Oracle";
                        case "getDatabaseProductVersion":
                            return "Oracle Database Release " + release + ".1.0.0.0";
                        case "getDatabaseMajorVersion":
                            return release;
                        case "getDriverName":
                            return "Oracle JDBC driver";
                        case "getDriverMajorVersion":
                            return 23;
                        case "getURL":
                            return "jdbc:oracle:thin:@localhost:1521/FREEPDB1";
                        case "getIdentifierQuoteString":
                            return "\"";
                        default:
                            return defaultValue(method.getReturnType());
                    }
                });
        return (Connection) Proxy.newProxyInstance(
                TestOracleDictionary.class.getClassLoader(),
                new Class<?>[] {Connection.class},
                (proxy, method, args) ->
                        "getMetaData".equals(method.getName()) ? meta : defaultValue(method.getReturnType()));
    }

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
        return null;
    }

    /**
     * A query value with the given constant value, appending the given SQL.
     */
    private static FilterValue value(Object constant, String sql) {
        return (FilterValue) Proxy.newProxyInstance(
                FilterValue.class.getClassLoader(), new Class<?>[] {FilterValue.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getValue":
                            return constant;
                        case "appendTo":
                            if (args[0] instanceof SQLBuffer buf) {
                                buf.append(sql);
                            }
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
}
