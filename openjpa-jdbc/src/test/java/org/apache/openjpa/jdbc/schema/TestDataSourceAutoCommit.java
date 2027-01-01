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
package org.apache.openjpa.jdbc.schema;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.sql.AbstractMySQLDictionary;
import org.apache.openjpa.jdbc.sql.MariaDBDictionary;
import org.apache.openjpa.jdbc.sql.MySQLDictionary;
import org.apache.openjpa.lib.conf.Configurations;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The autocommit calls that reach the connections of a data source for MySQL
 * and MariaDB, outside of a transaction and around one.
 */
class TestDataSourceAutoCommit {

    private static final String KEEP = "KeepAutoCommitForReads=true";

    private final List<String> calls = new ArrayList<>();

    static Stream<Supplier<AbstractMySQLDictionary>> dictionaries() {
        return Stream.of(MySQLDictionary::new, MariaDBDictionary::new);
    }

    @ParameterizedTest
    @MethodSource("dictionaries")
    void autoCommitIsSwitchedOffByDefault(Supplier<AbstractMySQLDictionary> dictionary) throws Exception {
        DataSource ds = install(dictionary.get(), null, null, true);
        try (Connection conn = ds.getConnection()) {
            assertEquals(List.of("setAutoCommit(false)"), calls);
        }
    }

    @ParameterizedTest
    @MethodSource("dictionaries")
    void autoCommitIsKeptAndRestoredAfterTransaction(Supplier<AbstractMySQLDictionary> dictionary) throws Exception {
        DataSource ds = install(dictionary.get(), KEEP, null, true);
        try (Connection conn = ds.getConnection()) {
            assertEquals(List.of(), calls);

            conn.setAutoCommit(false);
            conn.commit();
            assertEquals(List.of("setAutoCommit(false)", "commit", "setAutoCommit(true)"), calls);

            calls.clear();
            conn.setAutoCommit(false);
            conn.rollback();
            assertEquals(List.of("setAutoCommit(false)", "rollback", "setAutoCommit(true)"), calls);
        }
    }

    @ParameterizedTest
    @MethodSource("dictionaries")
    void connectionWithoutAutoCommitIsNotSwitched(Supplier<AbstractMySQLDictionary> dictionary) throws Exception {
        for (String props : new String[] {null, KEEP}) {
            DataSource ds = install(dictionary.get(), props, null, false);
            try (Connection conn = ds.getConnection()) {
                conn.commit();
                conn.rollback();
                assertEquals(List.of("commit", "rollback"), calls, props);
            }
        }
    }

    /**
     * An autocommit mode in the connection factory properties wins over the
     * option of the dictionary.
     */
    @ParameterizedTest
    @MethodSource("dictionaries")
    void connectionFactoryPropertyWins(Supplier<AbstractMySQLDictionary> dictionary) throws Exception {
        DataSource ds = install(dictionary.get(), KEEP, "AutoCommit=false", true);
        try (Connection conn = ds.getConnection()) {
            assertEquals(List.of("setAutoCommit(false)"), calls);
        }
    }

    /**
     * The data source as the configuration sets it up, with the calls made
     * during the setup removed.
     */
    private DataSource install(
            AbstractMySQLDictionary dict, String dictProps, String factoryProps, boolean pooledAutoCommit)
            throws Exception {
        JDBCConfigurationImpl conf = new JDBCConfigurationImpl();
        if (factoryProps != null) {
            conf.setConnectionFactoryProperties(factoryProps);
        }
        Configurations.configureInstance(dict, conf, dictProps, "DBDictionary");
        DataSource pool = proxy(
                DataSource.class, (name, arg) -> name.equals("getConnection") ? connection(pooledAutoCommit) : null);
        DataSource ds = DataSourceFactory.installDBDictionary(
                dict, DataSourceFactory.decorateDataSource(pool, conf, false), conf, false);
        calls.clear();
        return ds;
    }

    private Connection connection(boolean pooledAutoCommit) {
        AtomicBoolean autoCommit = new AtomicBoolean(pooledAutoCommit);
        DatabaseMetaData metaData = proxy(DatabaseMetaData.class, (name, arg) -> switch (name) {
            case "getDatabaseProductVersion" -> "12.3.0";
            case "getDatabaseMajorVersion" -> 12;
            case "getDriverMajorVersion" -> 8;
            case "getJDBCMajorVersion" -> 4;
            default -> null;
        });
        return proxy(Connection.class, (name, arg) -> switch (name) {
            case "getMetaData" -> metaData;
            case "getAutoCommit" -> autoCommit.get();
            case "setAutoCommit" -> {
                autoCommit.set((Boolean) arg);
                calls.add("setAutoCommit(" + arg + ")");
                yield null;
            }
            case "commit", "rollback" -> {
                calls.add(name);
                yield null;
            }
            default -> null;
        });
    }

    private interface Handler {
        /**
         * The result of a call, null for the default value of its type.
         */
        Object call(String method, Object firstArg);
    }

    private static <T> T proxy(Class<T> type, Handler handler) {
        return type.cast(Proxy.newProxyInstance(
                TestDataSourceAutoCommit.class.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        case "toString":
                            return type.getSimpleName();
                        default:
                            break;
                    }
                    Object result = handler.call(method.getName(), args == null ? null : args[0]);
                    if (result != null) {
                        return result;
                    }
                    Class<?> returnType = method.getReturnType();
                    if (returnType == boolean.class) {
                        return false;
                    }
                    return returnType == int.class ? 0 : null;
                }));
    }
}
