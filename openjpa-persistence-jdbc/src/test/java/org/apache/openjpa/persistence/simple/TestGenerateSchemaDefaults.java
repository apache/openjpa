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
package org.apache.openjpa.persistence.simple;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.spi.PersistenceUnitTransactionType;

import org.apache.commons.dbcp2.BasicDataSource;
import org.apache.openjpa.persistence.PersistenceProviderImpl;
import org.apache.openjpa.persistence.PersistenceUnitInfoImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the defaults of {@code PersistenceProvider.generateSchema}: a unit the
 * provider does not know is reported with {@code false}, and no database action
 * is taken when {@code jakarta.persistence.schema-generation.database.action}
 * is not given.
 */
class TestGenerateSchemaDefaults {

    private static final String DATABASE_ACTION = "jakarta.persistence.schema-generation.database.action";

    private BasicDataSource ds;

    @AfterEach
    void tearDown() throws SQLException {
        if (ds != null) {
            ds.close();
        }
    }

    @Test
    void unknownUnitReturnsFalse() {
        assertFalse(new PersistenceProviderImpl().generateSchema("no-such-unit", new HashMap<>()));
    }

    @Test
    void noDatabaseActionCreatesNoTable() throws SQLException {
        PersistenceUnitInfoImpl pui = unit("generateSchemaNoAction");
        new PersistenceProviderImpl().generateSchema(pui, new HashMap<>());
        assertFalse(tableExists("I_ITEM"), "table was created although no database action was given");
    }

    @Test
    void noDatabaseActionCreatesNoTableForNamedUnit() throws SQLException {
        assumeDerby();
        String url = "jdbc:derby:memory:generateSchemaNamedUnit;create=true";
        Map<String, Object> props = new HashMap<>();
        props.put("openjpa.ConnectionDriverName", BasicDataSource.class.getName());
        props.put("openjpa.ConnectionProperties",
            "DriverClassName=org.apache.derby.jdbc.EmbeddedDriver,Url=" + url);
        props.put("openjpa.MetaDataFactory", "jpa(Types=" + Item.class.getName() + ")");
        // empty-pu does not set openjpa.jdbc.SynchronizeMappings itself
        assertTrue(new PersistenceProviderImpl().generateSchema("empty-pu", props));
        try (Connection c = DriverManager.getConnection(url);
             ResultSet rs = c.getMetaData().getTables(null, null, "I_ITEM", null)) {
            assertFalse(rs.next(), "table was created although no database action was given");
        }
    }

    @Test
    void databaseActionCreateCreatesTable() throws SQLException {
        PersistenceUnitInfoImpl pui = unit("generateSchemaCreate");
        Map<String, Object> props = new HashMap<>();
        props.put(DATABASE_ACTION, "create");
        new PersistenceProviderImpl().generateSchema(pui, props);
        assertTrue(tableExists("I_ITEM"), "table was not created for database action create");
    }

    private PersistenceUnitInfoImpl unit(String db) {
        assumeDerby();
        ds = new BasicDataSource();
        ds.setDriverClassName("org.apache.derby.jdbc.EmbeddedDriver");
        ds.setUrl("jdbc:derby:memory:" + db + ";create=true");
        PersistenceUnitInfoImpl pui = new PersistenceUnitInfoImpl();
        pui.setPersistenceUnitName(db);
        pui.setExcludeUnlistedClasses(true);
        pui.setNonJtaDataSource(ds);
        pui.setTransactionType(PersistenceUnitTransactionType.RESOURCE_LOCAL);
        pui.addManagedClassName(Item.class.getName());
        return pui;
    }

    /**
     * These tests use an in-memory Derby database of their own, so they only run
     * when Derby is on the class path, like the other Derby specific tests.
     */
    private static void assumeDerby() {
        boolean derby;
        try {
            Class.forName("org.apache.derby.jdbc.EmbeddedDriver");
            derby = true;
        } catch (ClassNotFoundException e) {
            derby = false;
        }
        assumeTrue(derby, "Derby is not on the class path");
    }

    private boolean tableExists(String table) throws SQLException {
        try (Connection c = ds.getConnection();
             ResultSet rs = c.getMetaData().getTables(null, null, table, null)) {
            return rs.next();
        }
    }
}
