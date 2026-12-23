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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * Storage of Java <code>char</code> and <code>Character</code> fields in
 * a schema created by OpenJPA, in a pre-created <code>CHAR(1)</code> column
 * like the one of the Jakarta Persistence TCK, and with an explicit
 * <code>StoreCharsAsNumbers=true</code> (OPENJPA-3033).
 */
class TestCharStorage extends AbstractPersistenceTestCase {

    private static final String DICT_PROP = "openjpa.jdbc.DBDictionary";

    /**
     * A schema created by OpenJPA maps char fields according to the
     * dictionary default, which is a CHAR column on Derby.
     */
    @Test
    void charFieldsInGeneratedSchema() throws Exception {
        OpenJPAEntityManagerFactorySPI emf = createEMF(CharStorageBase.class, CharStorageEntity.class, DROP_TABLES);
        try {
            DBDictionary dict = dictionary(emf);
            assertDefault(dict);
            populate(emf, CharStorageEntity.class);
            int expectedType = dict.storeCharsAsNumbers ? Types.INTEGER : Types.CHAR;
            assertColumnType(emf, dict, "CHARSTORAGE", "CHARDATA", expectedType);
            assertColumnType(emf, dict, "CHARSTORAGE", "CHARACTERDATA", expectedType);
            assertStoredValue(emf, "CHARSTORAGE", dict.storeCharsAsNumbers);
            assertRoundTripAndQueries(emf, CharStorageEntity.class);
            assertNonAsciiRoundTrip(emf, CharStorageEntity.class);
        } finally {
            closeEMF(emf);
        }
    }

    /**
     * Char fields mapped to an existing CHAR(1) column, as created by the
     * schema of the Jakarta Persistence TCK, are written and read as
     * characters. Dictionaries that still store chars as numbers by default
     * need StoreCharsAsNumbers=false for such a column.
     */
    @Test
    void charFieldsInPrecreatedCharColumn() throws Exception {
        OpenJPAEntityManagerFactorySPI emf = createEMF(CharStorageBase.class, CharStoragePrecreatedEntity.class);
        DBDictionary dict = dictionary(emf);
        assertDefault(dict);
        if (dict.storeCharsAsNumbers) {
            closeEMF(emf);
            emf = createEMF(
                    CharStorageBase.class,
                    CharStoragePrecreatedEntity.class,
                    DICT_PROP,
                    withStoreCharsAsNumbers(System.getProperty(DICT_PROP), false));
            assertFalse(dictionary(emf).storeCharsAsNumbers);
        }
        try {
            try (Connection conn = connection(emf);
                    Statement stmt = conn.createStatement()) {
                try {
                    stmt.execute("DROP TABLE CHARSTORAGE_PRE");
                } catch (SQLException e) {
                    // table did not exist
                }
                stmt.execute("CREATE TABLE CHARSTORAGE_PRE (ID INTEGER NOT NULL, CHARDATA CHAR(1), "
                        + "CHARACTERDATA CHAR(1), PRIMARY KEY (ID))");
            }
            populate(emf, CharStoragePrecreatedEntity.class);
            assertStoredValue(emf, "CHARSTORAGE_PRE", false);
            assertRoundTripAndQueries(emf, CharStoragePrecreatedEntity.class);
        } finally {
            closeEMF(emf);
        }
    }

    /**
     * An explicit StoreCharsAsNumbers=true keeps the numeric mapping that
     * schemas created by earlier releases rely on.
     */
    @Test
    void explicitStoreCharsAsNumbers() throws Exception {
        OpenJPAEntityManagerFactorySPI emf = createEMF(
                CharStorageBase.class,
                CharStorageNumericEntity.class,
                DROP_TABLES,
                DICT_PROP,
                withStoreCharsAsNumbers(System.getProperty(DICT_PROP), true));
        try {
            DBDictionary dict = dictionary(emf);
            assertTrue(dict.storeCharsAsNumbers);
            populate(emf, CharStorageNumericEntity.class);
            assertColumnType(emf, dict, "CHARSTORAGE_NUM", "CHARDATA", Types.INTEGER);
            assertColumnType(emf, dict, "CHARSTORAGE_NUM", "CHARACTERDATA", Types.INTEGER);
            assertStoredValue(emf, "CHARSTORAGE_NUM", true);
            assertRoundTripAndQueries(emf, CharStorageNumericEntity.class);
            assertNonAsciiRoundTrip(emf, CharStorageNumericEntity.class);
        } finally {
            closeEMF(emf);
        }
    }

    /**
     * Derby, SQL Server, H2, MySQL, MariaDB and Oracle store chars as CHAR unless configured otherwise.
     */
    private static void assertDefault(DBDictionary dict) {
        if (dict instanceof DerbyDictionary
                || dict instanceof SQLServerDictionary
                || dict instanceof H2Dictionary
                || dict instanceof MySQLDictionary
                || dict instanceof MariaDBDictionary
                || dict instanceof OracleDictionary) {
            assertFalse(dict.storeCharsAsNumbers, dict.platform + " must store chars as CHAR by default");
        }
    }

    /**
     * Adds StoreCharsAsNumbers=<code>value</code> to the dictionary plugin
     * string the test profile configured, keeping its other properties.
     */
    private static String withStoreCharsAsNumbers(String dict, boolean value) {
        String prop = "StoreCharsAsNumbers=" + value;
        if (dict == null || dict.trim().isEmpty()) {
            return prop;
        }
        String trimmed = dict.trim();
        if (trimmed.endsWith(")")) {
            String head = trimmed.substring(0, trimmed.length() - 1);
            return head + (head.endsWith("(") ? "" : ",") + prop + ")";
        }
        if (trimmed.contains("=")) {
            return trimmed + "," + prop;
        }
        return trimmed + "(" + prop + ")";
    }

    private static <T extends CharStorageBase> void populate(OpenJPAEntityManagerFactorySPI emf, Class<T> type)
            throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.createQuery("DELETE FROM " + type.getSimpleName() + " e").executeUpdate();
            T first = type.getDeclaredConstructor().newInstance();
            first.setId(1);
            first.setCharData('a');
            first.setCharacterData('b');
            em.persist(first);
            T second = type.getDeclaredConstructor().newInstance();
            second.setId(2);
            second.setCharData('*');
            second.setCharacterData(null);
            em.persist(second);
            em.getTransaction().commit();
        }
    }

    private static <T extends CharStorageBase> void assertRoundTripAndQueries(
            OpenJPAEntityManagerFactorySPI emf, Class<T> type) {
        String entity = type.getSimpleName();
        try (EntityManager em = emf.createEntityManager()) {
            T first = em.find(type, 1);
            assertEquals('a', first.getCharData());
            assertEquals(Character.valueOf('b'), first.getCharacterData());
            T second = em.find(type, 2);
            assertEquals('*', second.getCharData());
            assertNull(second.getCharacterData());

            List<T> byParam = em.createQuery("SELECT e FROM " + entity + " e WHERE e.charData = :c", type)
                    .setParameter("c", 'a')
                    .getResultList();
            assertIds(byParam, 1);
            byParam = em.createQuery("SELECT e FROM " + entity + " e WHERE e.characterData = :c", type)
                    .setParameter("c", Character.valueOf('b'))
                    .getResultList();
            assertIds(byParam, 1);

            List<T> byLiteral = em.createQuery("SELECT e FROM " + entity + " e WHERE e.charData = '*'", type)
                    .getResultList();
            assertIds(byLiteral, 2);
            byLiteral = em.createQuery("SELECT e FROM " + entity + " e WHERE e.characterData = 'b'", type)
                    .getResultList();
            assertIds(byLiteral, 1);

            List<Character> selected = em.createQuery(
                            "SELECT e.charData FROM " + entity + " e WHERE e.id = 1", Character.class)
                    .getResultList();
            assertEquals(1, selected.size());
            assertEquals(Character.valueOf('a'), selected.get(0));
        }

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            T first = em.find(type, 1);
            first.setCharData('x');
            first.setCharacterData('y');
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            T first = em.find(type, 1);
            assertEquals('x', first.getCharData());
            assertEquals(Character.valueOf('y'), first.getCharacterData());
        }
    }

    /**
     * Characters outside of ASCII take more than one byte in a UTF-8 database. A generated column holds them
     * all the same, which on Oracle needs a CHAR(1 CHAR) rather than a byte sized CHAR(1) column.
     */
    private static <T extends CharStorageBase> void assertNonAsciiRoundTrip(
            OpenJPAEntityManagerFactorySPI emf, Class<T> type) throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            T entity = type.getDeclaredConstructor().newInstance();
            entity.setId(3);
            entity.setCharData('\u00e9');
            entity.setCharacterData('\u20ac');
            em.persist(entity);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            T entity = em.find(type, 3);
            assertEquals('\u00e9', entity.getCharData());
            assertEquals(Character.valueOf('\u20ac'), entity.getCharacterData());
            List<T> byParam = em.createQuery(
                            "SELECT e FROM " + type.getSimpleName() + " e WHERE e.characterData = :c", type)
                    .setParameter("c", Character.valueOf('\u20ac'))
                    .getResultList();
            assertIds(byParam, 3);
        }
    }

    private static void assertIds(List<? extends CharStorageBase> result, int id) {
        assertEquals(1, result.size());
        assertEquals(id, result.get(0).getId());
    }

    private static void assertStoredValue(OpenJPAEntityManagerFactorySPI emf, String table, boolean numeric)
            throws SQLException {
        try (Connection conn = connection(emf);
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT CHARDATA, CHARACTERDATA FROM " + table + " WHERE ID = 1")) {
            assertTrue(rs.next());
            if (numeric) {
                assertEquals('a', rs.getInt(1));
                assertEquals('b', rs.getInt(2));
            } else {
                assertEquals("a", rs.getString(1));
                assertEquals("b", rs.getString(2));
            }
        }
    }

    private static void assertColumnType(
            OpenJPAEntityManagerFactorySPI emf, DBDictionary dict, String table, String column, int expected)
            throws SQLException {
        try (Connection conn = connection(emf)) {
            DatabaseMetaData meta = conn.getMetaData();
            boolean found = false;
            for (String name : new String[] {table, table.toLowerCase()}) {
                try (ResultSet rs = meta.getColumns(null, null, name, null)) {
                    while (rs.next()) {
                        if (column.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                            int actual = rs.getInt("DATA_TYPE");
                            if (dict instanceof OracleDictionary
                                    && expected == Types.INTEGER
                                    && (actual == Types.NUMERIC || actual == Types.DECIMAL)) {
                                // Oracle has no INTEGER type, integer columns are reported as NUMBER
                                actual = Types.INTEGER;
                            }
                            assertEquals(expected, actual, table + "." + column);
                            if (expected == Types.CHAR) {
                                assertEquals(1, rs.getInt("COLUMN_SIZE"), table + "." + column + " size");
                            }
                            found = true;
                        }
                    }
                }
            }
            assertTrue(found, "column " + table + "." + column + " not found");
        }
    }

    private static DBDictionary dictionary(OpenJPAEntityManagerFactorySPI emf) {
        return ((JDBCConfiguration) emf.getConfiguration()).getDBDictionaryInstance();
    }

    private static Connection connection(OpenJPAEntityManagerFactorySPI emf) throws SQLException {
        return ((JDBCConfiguration) emf.getConfiguration()).getDataSource2(null).getConnection();
    }
}
