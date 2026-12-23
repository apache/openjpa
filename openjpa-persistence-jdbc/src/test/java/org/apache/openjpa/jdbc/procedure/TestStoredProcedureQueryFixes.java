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
package org.apache.openjpa.jdbc.procedure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.NonUniqueResultException;
import jakarta.persistence.Parameter;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.StoredProcedureQuery;

import org.apache.openjpa.jdbc.procedure.derby.Procedures;
import org.apache.openjpa.jdbc.procedure.entity.EntityWithStoredProcedure;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.DerbyDictionary;
import org.apache.openjpa.persistence.test.DatabasePlatform;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for StoredProcedureQuery fixes:
 * - getSingleResult() must throw NoResultException/NonUniqueResultException directly
 * - getOutputParameterValue(int) must throw IllegalArgumentException for invalid positions
 * - getParameterValue(Parameter) must throw IllegalArgumentException for parameter from different query
 */
@DatabasePlatform("org.apache.derby.jdbc.EmbeddedDriver")
public class TestStoredProcedureQueryFixes extends SingleEMFTestCase {
    @Override
    protected boolean isSupported(DBDictionary dict) {
        return dict instanceof DerbyDictionary;
    }

    @BeforeEach
    public void setUp() {
        setUp(
                "openjpa.RuntimeUnenhancedClasses",
                "unsupported",
                "openjpa.DynamicEnhancementAgent",
                "false",
                EntityWithStoredProcedure.class,
                EntityWithStoredProcedure.Mapping2.class);
    }

    /**
     * Test that getOutputParameterValue(int) throws IllegalArgumentException
     * for a position that does not correspond to any registered parameter.
     * Uses positional parameters (like the TCK does).
     */
    @Test
    void getOutputParameterValueInvalidPosition() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE XTWO", true);
            exec(
                    em,
                    "CREATE PROCEDURE XTWO(IN SOME_NUMBER INTEGER,OUT x2 INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".x2'",
                    false);

            // Use createStoredProcedureQuery with positional parameters
            StoredProcedureQuery spq = em.createStoredProcedureQuery("XTWO");
            spq.registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN);
            spq.registerStoredProcedureParameter(2, Integer.class, ParameterMode.OUT);
            spq.setParameter(1, 5);
            spq.execute();

            // Position 99 does not correspond to any registered parameter
            try {
                spq.getOutputParameterValue(99);
                fail("Expected IllegalArgumentException for invalid position 99");
            } catch (IllegalArgumentException e) {
                // expected
            }

            // Position 2 should work (OUT parameter)
            Object result = spq.getOutputParameterValue(2);
            assertEquals(10, result);
        } finally {
            em.close();
        }
    }

    /**
     * Test that getParameterValue(Parameter) throws IllegalArgumentException
     * when the parameter belongs to a different query.
     * Uses positional parameters (like the TCK does).
     */
    @Test
    void getParameterValueFromDifferentQuery() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE XINOUT", true);
            exec(
                    em,
                    "CREATE PROCEDURE XINOUT(INOUT P INTEGER) " + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".inout'",
                    false);
            exec(em, "DROP PROCEDURE XTWO", true);
            exec(
                    em,
                    "CREATE PROCEDURE XTWO(IN SOME_NUMBER INTEGER,OUT x2 INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".x2'",
                    false);

            // Create first query with positional params and get its parameter
            StoredProcedureQuery spq1 = em.createStoredProcedureQuery("XINOUT");
            spq1.registerStoredProcedureParameter(1, Integer.class, ParameterMode.INOUT);
            spq1.setParameter(1, 5);
            Parameter<?> paramFromSpq1 = spq1.getParameter(1);
            assertNotNull(paramFromSpq1);

            // Create second query with positional params
            StoredProcedureQuery spq2 = em.createStoredProcedureQuery("XTWO");
            spq2.registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN);
            spq2.registerStoredProcedureParameter(2, Integer.class, ParameterMode.OUT);
            spq2.setParameter(1, 7);

            // Getting value with parameter from different query should throw IAE
            try {
                spq2.getParameterValue(paramFromSpq1);
                fail("Expected IllegalArgumentException when using parameter from a different query");
            } catch (IllegalArgumentException e) {
                // expected
            }
        } finally {
            em.close();
        }
    }

    /**
     * Test that getSingleResult() throws NoResultException directly
     * (not wrapped in PersistenceException) when no results are returned.
     */
    @Test
    void getSingleResultNoResultException() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE NORESULT", true);
            exec(
                    em,
                    "CREATE PROCEDURE NORESULT() "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA DYNAMIC RESULT SETS 1 EXTERNAL NAME "
                            + "'"
                            + TestStoredProcedureQueryFixes.class.getName() + ".emptyResultSet'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("NORESULT");
            try {
                spq.getSingleResult();
                fail("Expected NoResultException");
            } catch (NoResultException e) {
                // expected - should be NoResultException, not PersistenceException
            }
        } finally {
            em.close();
        }
    }

    /**
     * Test that getSingleResult() throws NonUniqueResultException directly
     * (not wrapped in PersistenceException) when multiple results are returned.
     */
    @Test
    void getSingleResultNonUniqueResultException() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            // Insert test data
            em.getTransaction().begin();
            for (int i = 10; i < 13; i++) {
                EntityWithStoredProcedure e = new EntityWithStoredProcedure();
                e.setId(i);
                e.setName("test" + i);
                em.persist(e);
            }
            em.getTransaction().commit();
            em.clear();

            exec(em, "DROP PROCEDURE MULTIRESULT", true);
            exec(
                    em,
                    "CREATE PROCEDURE MULTIRESULT() "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA DYNAMIC RESULT SETS 1 EXTERNAL NAME "
                            + "'"
                            + TestStoredProcedureQueryFixes.class.getName() + ".multipleResultSet'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("MULTIRESULT", EntityWithStoredProcedure.class);
            try {
                spq.getSingleResult();
                fail("Expected NonUniqueResultException");
            } catch (NonUniqueResultException e) {
                // expected - should be NonUniqueResultException, not PersistenceException
            }
        } finally {
            em.close();
        }
    }

    /**
     * Test that a named parameter explicitly bound to null is not replaced by
     * the value registered under the position of that parameter.
     */
    @Test
    void explicitNullNamedParameterWinsOverPosition() throws Exception {
        Procedures.inParamsInteger = -1;
        Procedures.inParamsString = null;

        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE TESTINS", true);
            exec(
                    em,
                    "CREATE PROCEDURE TESTINS(SOME_NUMBER INTEGER,SOME_STRING VARCHAR(255)) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".inParams'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("TESTINS");
            spq.registerStoredProcedureParameter("SOME_NUMBER", Integer.class, ParameterMode.IN);
            spq.registerStoredProcedureParameter("SOME_STRING", String.class, ParameterMode.IN);
            spq.registerStoredProcedureParameter(2, String.class, ParameterMode.IN);
            spq.setParameter("SOME_NUMBER", 42);
            spq.setParameter(2, "positional");
            spq.setParameter("SOME_STRING", null);
            assertFalse(spq.execute());

            assertEquals(42, Procedures.inParamsInteger);
            assertNull(Procedures.inParamsString);
        } finally {
            em.close();
        }
    }

    /**
     * Test that IN parameters following an OUT parameter are bound at their position.
     */
    @Test
    void inParameterAfterOutParameter() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE XSUM", true);
            exec(
                    em,
                    "CREATE PROCEDURE XSUM(IN A INTEGER,OUT S INTEGER,IN B INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + TestStoredProcedureQueryFixes.class.getName() + ".sum'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("XSUM");
            spq.registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN);
            spq.registerStoredProcedureParameter(2, Integer.class, ParameterMode.OUT);
            spq.registerStoredProcedureParameter(3, Integer.class, ParameterMode.IN);
            spq.setParameter(1, 3);
            spq.setParameter(3, 4);
            spq.execute();

            assertEquals(7, spq.getOutputParameterValue(2));
        } finally {
            em.close();
        }
    }

    /**
     * The value of a numeric OUT parameter is returned in the numeric type the parameter was registered
     * with, as databases report it in their own type (e.g. a BigDecimal for an INTEGER on Oracle).
     */
    @Test
    void outParameterHasRegisteredNumericType() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE XSUM", true);
            exec(
                    em,
                    "CREATE PROCEDURE XSUM(IN A INTEGER,OUT S INTEGER,IN B INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + TestStoredProcedureQueryFixes.class.getName() + ".sum'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("XSUM");
            spq.registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN);
            spq.registerStoredProcedureParameter(2, Long.class, ParameterMode.OUT);
            spq.registerStoredProcedureParameter(3, Integer.class, ParameterMode.IN);
            spq.setParameter(1, 3);
            spq.setParameter(3, 4);
            spq.execute();

            assertEquals(7L, spq.getOutputParameterValue(2));
        } finally {
            em.close();
        }
    }

    /**
     * A numeric OUT value that does not fit into the registered type is returned unchanged instead of being
     * truncated.
     */
    @Test
    void outParameterIsNotNarrowedWithLoss() throws Exception {
        EntityManager em = emf.createEntityManager();
        try {
            exec(em, "DROP PROCEDURE XSUM", true);
            exec(
                    em,
                    "CREATE PROCEDURE XSUM(IN A INTEGER,OUT S INTEGER,IN B INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + TestStoredProcedureQueryFixes.class.getName() + ".sum'",
                    false);

            assertEquals(40000, callSumAsShort(em, 30000, 10000));
            assertEquals((short) 40, callSumAsShort(em, 30, 10));
        } finally {
            em.close();
        }
    }

    /**
     * getCacheRetrieveMode() and getCacheStoreMode() report the mode of the entity manager unless the
     * query sets its own, also through a String hint.
     */
    @Test
    void cacheModesFollowEntityManagerAndHints() throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            exec(em, "DROP PROCEDURE XTWO", true);
            exec(
                    em,
                    "CREATE PROCEDURE XTWO(IN SOME_NUMBER INTEGER,OUT x2 INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".x2'",
                    false);

            em.setCacheRetrieveMode(CacheRetrieveMode.BYPASS);
            em.setCacheStoreMode(CacheStoreMode.REFRESH);
            StoredProcedureQuery spq = em.createStoredProcedureQuery("XTWO");
            assertEquals(CacheRetrieveMode.BYPASS, spq.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.REFRESH, spq.getCacheStoreMode());

            spq.setHint("jakarta.persistence.cache.retrieveMode", "USE");
            spq.setHint("jakarta.persistence.cache.storeMode", "BYPASS");
            assertEquals(CacheRetrieveMode.USE, spq.getCacheRetrieveMode());
            assertEquals(CacheStoreMode.BYPASS, spq.getCacheStoreMode());
        }
    }

    /**
     * A schema qualified procedure name calls the procedure in that schema, also when the name is not
     * written in the case the database stores it in.
     */
    @Test
    void schemaQualifiedProcedureName() throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            exec(em, "CREATE SCHEMA SPQ_SCHEMA", true);
            exec(em, "DROP PROCEDURE SPQ_SCHEMA.XSIMPLE", true);
            exec(
                    em,
                    "CREATE PROCEDURE SPQ_SCHEMA.XSIMPLE() " + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".simple'",
                    false);

            Procedures.simpleCalled = false;
            em.createStoredProcedureQuery("SPQ_SCHEMA.XSIMPLE").execute();
            assertTrue(Procedures.simpleCalled);

            Procedures.simpleCalled = false;
            em.createStoredProcedureQuery("spq_schema.xsimple").execute();
            assertTrue(Procedures.simpleCalled);
        }
    }

    /**
     * getOutputParameterValue() rejects a parameter registered as IN, by position and by name.
     */
    @Test
    void getOutputParameterValueOfInParameter() throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            exec(em, "DROP PROCEDURE XTWO", true);
            exec(
                    em,
                    "CREATE PROCEDURE XTWO(IN SOME_NUMBER INTEGER,OUT x2 INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".x2'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("XTWO")
                    .registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN)
                    .registerStoredProcedureParameter(2, Integer.class, ParameterMode.OUT)
                    .setParameter(1, 5);
            spq.execute();
            assertEquals(10, spq.getOutputParameterValue(2));
            assertThrows(IllegalArgumentException.class, () -> spq.getOutputParameterValue(1));

            StoredProcedureQuery named = em.createStoredProcedureQuery("XTWO")
                    .registerStoredProcedureParameter("SOME_NUMBER", Integer.class, ParameterMode.IN)
                    .registerStoredProcedureParameter("X2", Integer.class, ParameterMode.OUT)
                    .setParameter("SOME_NUMBER", 5);
            named.execute();
            assertThrows(IllegalArgumentException.class, () -> named.getOutputParameterValue("SOME_NUMBER"));
            // positional access to parameters registered by name follows the order of registration
            assertThrows(IllegalArgumentException.class, () -> named.getOutputParameterValue(1));
            assertEquals(10, named.getOutputParameterValue(2));
        }
    }

    /**
     * getResultList() returns null and getResultStream() an empty stream if the procedure returns no result set.
     */
    @Test
    void getResultListWithoutResultSet() throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            exec(em, "DROP PROCEDURE XTWO", true);
            exec(
                    em,
                    "CREATE PROCEDURE XTWO(IN SOME_NUMBER INTEGER,OUT x2 INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".x2'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("XTWO")
                    .registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN)
                    .registerStoredProcedureParameter(2, Integer.class, ParameterMode.OUT)
                    .setParameter(1, 5);
            assertNull(spq.getResultList());
            assertEquals(10, spq.getOutputParameterValue(2));

            StoredProcedureQuery stream = em.createStoredProcedureQuery("XTWO")
                    .registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN)
                    .registerStoredProcedureParameter(2, Integer.class, ParameterMode.OUT)
                    .setParameter(1, 5);
            assertEquals(0, stream.getResultStream().count());
        }
    }

    /**
     * setMaxResults() and setFirstResult() return the stored procedure query itself.
     */
    @Test
    void setMaxResultsAndFirstResultReturnSameQuery() throws Exception {
        try (EntityManager em = emf.createEntityManager()) {
            exec(em, "DROP PROCEDURE XTWO", true);
            exec(
                    em,
                    "CREATE PROCEDURE XTWO(IN SOME_NUMBER INTEGER,OUT x2 INTEGER) "
                            + "PARAMETER STYLE JAVA LANGUAGE JAVA EXTERNAL NAME "
                            + "'"
                            + Procedures.class.getName() + ".x2'",
                    false);

            StoredProcedureQuery spq = em.createStoredProcedureQuery("XTWO");
            assertSame(spq, spq.setMaxResults(5));
            assertSame(spq, spq.setFirstResult(1));
            assertEquals(5, spq.getMaxResults());
            assertEquals(1, spq.getFirstResult());
        }
    }

    private static Object callSumAsShort(EntityManager em, int a, int b) {
        StoredProcedureQuery spq = em.createStoredProcedureQuery("XSUM");
        spq.registerStoredProcedureParameter(1, Integer.class, ParameterMode.IN);
        spq.registerStoredProcedureParameter(2, Short.class, ParameterMode.OUT);
        spq.registerStoredProcedureParameter(3, Integer.class, ParameterMode.IN);
        spq.setParameter(1, a);
        spq.setParameter(3, b);
        spq.execute();
        return spq.getOutputParameterValue(2);
    }

    // Derby stored procedure: s = a + b
    public static void sum(int a, int[] s, int b) {
        s[0] = a + b;
    }

    // Derby stored procedure: returns empty result set
    public static void emptyResultSet(java.sql.ResultSet[] rs) throws Exception {
        java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:default:connection");
        rs[0] = c.createStatement().executeQuery("SELECT * FROM EntityWithStoredProcedure WHERE id = -999");
    }

    // Derby stored procedure: returns multiple rows
    public static void multipleResultSet(java.sql.ResultSet[] rs) throws Exception {
        java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:default:connection");
        rs[0] = c.createStatement().executeQuery("SELECT * FROM EntityWithStoredProcedure ORDER BY id");
    }

    private static void exec(EntityManager em, String sql, boolean ignoreException) {
        try {
            em.getTransaction().begin();
            em.createNativeQuery(sql).executeUpdate();
            em.getTransaction().commit();
        } catch (Exception e) {
            if (!ignoreException) {
                throw new RuntimeException(e);
            }
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }
}
