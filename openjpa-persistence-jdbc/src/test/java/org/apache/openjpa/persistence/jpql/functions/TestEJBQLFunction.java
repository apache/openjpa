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
package org.apache.openjpa.persistence.jpql.functions;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Time;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.DerbyDictionary;
import org.apache.openjpa.jdbc.sql.OracleDictionary;
import org.apache.openjpa.jdbc.sql.SybaseDictionary;
import org.apache.openjpa.kernel.PreparedQueryCache;
import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.OpenJPAEntityManagerSPI;
import org.apache.openjpa.persistence.QueryImpl;
import org.apache.openjpa.persistence.common.apps.Address;
import org.apache.openjpa.persistence.common.apps.CompUser;
import org.apache.openjpa.persistence.common.apps.CompVerUser;
import org.apache.openjpa.persistence.common.apps.FemaleUser;
import org.apache.openjpa.persistence.common.apps.MaleUser;
import org.apache.openjpa.persistence.common.utils.AbstractTestCase;
import org.apache.openjpa.persistence.common.utils.DatabaseHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TestEJBQLFunction extends AbstractTestCase {

    private int userid1, userid2, userid3, userid5;

    /**
     * Some databases trim the whitespace from a string upon insert. Store Shannon's name for
     * asserts later in the testcase.
     */
    private String expectedShannonName = "Shannon ";

    public TestEJBQLFunction() {
        super("jpqlclausescactusapp");
    }

    @BeforeEach
    void setUp() throws Exception {
        super.setUp(CLEAR_TABLES, CompUser.class, CompVerUser.class, MaleUser.class, FemaleUser.class, Address.class);
        OpenJPAEntityManagerSPI em = (OpenJPAEntityManagerSPI) currentEntityManager();
        startTx(em);

        Address[] add = new Address[] {
            new Address("43 Sansome", "SF", "United-Kingdom", "94104"),
            new Address("24 Mink", "ANTIOCH", "USA", "94513"),
            new Address("23 Ogbete", "CoalCamp", "NIGERIA", "00000"),
            new Address("10 Wilshire", "Worcester", "CANADA", "80080"),
            new Address("23 Bellflower", "Ogui", null, "02000"),
            new Address("22 Montgomery", "SF", null, "50054")
        };

        CompUser user1 = createUser("Seetha", "MAC", add[0], 36, true);
        CompUser user2 = createUser("Shannon ", "PC", add[1], 36, false);
        CompUser user3 = createUser("Ugo", "PC", add[2], 19, true);
        CompUser user4 = createUser("_Jacob", "LINUX", add[3], 10, true);
        CompUser user5 = createUser("Famzy", "UNIX", add[4], 29, false);
        CompUser user6 = createUser("Shade", "UNIX", add[5], 23, false);

        em.persist(user1);
        userid1 = user1.getUserid();
        em.persist(user2);
        userid2 = user2.getUserid();
        em.persist(user3);
        userid3 = user3.getUserid();
        em.persist(user4);
        user4.getUserid(); // this call is required to fix the order
        em.persist(user5);
        userid5 = user5.getUserid();
        em.persist(user6); // this call is required to fix the order
        user6.getUserid();

        em.persist(new CompVerUser("Bob", "n/a", null, null));
        em.persist(new CompVerUser("Alice", "n/a", null, null));
        em.persist(new CompVerUser("Seetha1", "WIN", null, 66));

        DBDictionary dict = ((JDBCConfiguration) em.getConfiguration()).getDBDictionaryInstance();
        if (dict instanceof SybaseDictionary) {
            expectedShannonName = "Shannon";
        }
        DatabaseHelper.createPowerFunctionIfNecessary(em, dict);
        DatabaseHelper.createRoundFunctionIfNecessary(em, dict);

        endTx(em);
        endEm(em);
    }

    @AfterEach
    public void tearDown() throws Exception {
        OpenJPAEntityManagerSPI em = (OpenJPAEntityManagerSPI) currentEntityManager();

        DBDictionary dict = ((JDBCConfiguration) em.getConfiguration()).getDBDictionaryInstance();
        DatabaseHelper.dropPowerFunction(em, dict);
        DatabaseHelper.dropRoundFunction(em, dict);

        endEm(em);
        super.tearDown();
    }

    @Test
    void concatSubStringFunc() {
        EntityManager em = currentEntityManager();
        startTx(em);

        CompUser user = em.find(CompUser.class, userid1);
        assertNotNull(user, "user is null");
        assertEquals("Seetha", user.getName(), "the name is not seetha");

        String query = "UPDATE CompUser e SET e.name = "
                + "CONCAT('Ablahum', SUBSTRING(e.name, LOCATE('e', e.name), 4)) " + "WHERE e.name='Seetha'";
        int result = em.createQuery(query).executeUpdate();

        assertEquals(1, result, "the result is not 1");

        user = em.find(CompUser.class, userid1);
        em.refresh(user);

        assertNotNull(user, "the user is null");
        assertEquals("Ablahumeeth", user.getName(), "the users name is not Ablahumeeth");

        query = "UPDATE CompUser e SET e.name = " + "CONCAT('XYZ', SUBSTRING(e.name, LOCATE('e', e.name))) "
                + "WHERE e.name='Ablahumeeth'";
        result = em.createQuery(query).executeUpdate();

        assertEquals(1, result, "the result is not 1");

        user = em.find(CompUser.class, userid1);
        em.refresh(user);

        assertNotNull(user, "the user is null");
        assertEquals("XYZeeth", user.getName(), "the users name is not XYZeeth");

        query = "UPDATE CompUser e SET e.name = " + "CONCAT('CAD', SUBSTRING(e.name, LOCATE('e', e.name, 5))) "
                + "WHERE e.name='XYZeeth'";
        result = em.createQuery(query).executeUpdate();

        assertEquals(1, result, "the result is not 1");

        user = em.find(CompUser.class, userid1);
        em.refresh(user);

        assertNotNull(user, "the user is null");
        assertEquals("CADeth", user.getName(), "the users name is not CADeth");

        endTx(em);
        endEm(em);
    }

    @Test
    void concatFunc2() {
        EntityManager em = currentEntityManager();
        startTx(em);

        CompUser user = em.find(CompUser.class, userid1);
        assertNotNull(user, "the user is null");
        assertEquals("Seetha", user.getName(), "the users name is not seetha");

        String query = "UPDATE CompUser e " + "SET e.name = " + "CONCAT('', '') WHERE e.name='Seetha'";
        int result = em.createQuery(query).executeUpdate();

        assertEquals(1, result);

        user = em.find(CompUser.class, userid1);
        em.refresh(user);
        assertNotNull(user);
        // Empty strings are stored as null on Oracle so the assertion below
        // must be handled differently on that DB.  The docs indicate that
        // this may not be the case in future releases so either result is
        // allowed.
        // The note in this section of Oracle doc explains the behavior:
        // http://download.oracle.com/docs/cd/B14117_01/server.101/ +
        // b10759/sql_elements005.htm#sthref511
        DBDictionary dict = ((JDBCConfiguration) getEmf().getConfiguration()).getDBDictionaryInstance();
        if (dict instanceof OracleDictionary) {
            assertTrue(user.getName() == null || "".equals(user.getName()));
        } else if (dict instanceof SybaseDictionary) {
            assertEquals(" ", user.getName());
        } else {
            assertEquals("", user.getName());
        }

        endTx(em);
        endEm(em);
    }

    @Test
    void concatFuncMoreThanThreeArguments() {
        EntityManager em = currentEntityManager();

        List<?> result = em.createQuery(
                        "SELECT CONCAT(e.name, '-', 'a', 'b') FROM CompUser e " + "WHERE e.name = 'Seetha'")
                .getResultList();
        assertEquals(List.of("Seetha-ab"), result);

        result = em.createQuery("SELECT e.name FROM CompUser e "
                        + "WHERE CONCAT(e.name, '-', e.computerName, '-', e.address.city) = 'Seetha-MAC-SF'")
                .getResultList();
        assertEquals(List.of("Seetha"), result);

        endEm(em);
    }

    @Test
    void trimFunc3() {
        EntityManager em = currentEntityManager();
        startTx(em);

        CompUser user = em.find(CompUser.class, userid2);
        assertNotNull(user);
        assertEquals(expectedShannonName, user.getName());

        String query = "UPDATE CompUser e SET " + "e.name = Trim(e.name) WHERE " + "e.name='Shannon '";
        int result = em.createQuery(query).executeUpdate();

        user = em.find(CompUser.class, userid2);
        em.refresh(user);
        assertNotNull(user);
        assertEquals("Shannon", user.getName());

        endTx(em);
        endEm(em);
    }

    /**
     * The trim character can be an input parameter, given as a char or as a
     * string (OPENJPA-3116).
     */
    @Test
    void trimCharacterParameter() {
        DBDictionary dict = getDbDictionary(getEmf());
        String trimLeading = dict.trimLeadingFunction;
        String trimBoth = dict.trimBothFunction;
        boolean charsAsNumbers = dict.storeCharsAsNumbers;
        try (EntityManager em = getEmf().createEntityManager()) {
            // a char parameter must still be bound as a string when the
            // dictionary binds other char values as numbers
            dict.storeCharsAsNumbers = true;
            // Derby trims only blanks by default, but accepts the trim
            // character of the standard TRIM as a statement parameter
            if (dict instanceof DerbyDictionary) {
                dict.trimLeadingFunction = "TRIM(LEADING {1} FROM {0})";
                dict.trimBothFunction = "TRIM(BOTH {1} FROM {0})";
            }
            if (!dict.trimLeadingFunction.contains("{1}") || !dict.trimBothFunction.contains("{1}")) {
                // the dictionary cannot trim another character than a blank
                em.createQuery("SELECT TRIM(LEADING :c FROM e.name) FROM CompUser e");
                return;
            }
            assertTrimmed(
                    em,
                    "SELECT TRIM(LEADING :c FROM e.name) FROM CompUser e " + "WHERE e.name = '_Jacob'",
                    '_',
                    "Jacob");
            assertTrimmed(em, "SELECT TRIM(?1 FROM e.name) FROM CompUser e " + "WHERE e.name = '_Jacob'", "_", "Jacob");
            assertTrimmed(
                    em,
                    "SELECT e.name FROM CompUser e " + "WHERE TRIM(LEADING :c FROM e.name) = 'Jacob'",
                    '_',
                    "_Jacob");
        } finally {
            dict.trimLeadingFunction = trimLeading;
            dict.trimBothFunction = trimBoth;
            dict.storeCharsAsNumbers = charsAsNumbers;
        }
    }

    private void assertTrimmed(EntityManager em, String jpql, Object trimChar, String expected) {
        // the second run executes the query from the prepared query cache
        for (int i = 0; i < 2; i++) {
            Query q = em.createQuery(jpql);
            if (jpql.contains("?1")) {
                q.setParameter(1, trimChar);
            } else {
                q.setParameter("c", trimChar);
            }
            assertEquals(List.of(expected), q.getResultList(), "run " + i);
        }
    }

    @Test
    void lowerFunc() {
        EntityManager em = currentEntityManager();
        startTx(em);

        CompUser user = em.find(CompUser.class, userid3);
        assertNotNull(user);
        assertEquals("Ugo", user.getName());

        String query = "UPDATE CompUser e SET " + "e.name = LOWER(e.name) WHERE e.name='Ugo'";

        int result = em.createQuery(query).executeUpdate();

        user = em.find(CompUser.class, userid3);
        em.refresh(user);
        assertNotNull(user);
        assertEquals("ugo", user.getName());

        endTx(em);
        endEm(em);
    }

    @Test
    void lowerClobFunc() {
        OpenJPAEntityManagerSPI em = (OpenJPAEntityManagerSPI) currentEntityManager();
        // some databases do not support case conversion on LOBs,
        // just skip this test case
        DBDictionary dict = ((JDBCConfiguration) em.getConfiguration()).getDBDictionaryInstance();
        if (!dict.supportsCaseConversionForLob) {
            return;
        }
        startTx(em);

        CompUser user = em.find(CompUser.class, userid5);
        assertNotNull(user);
        assertEquals("Famzy", user.getName());

        String query = "UPDATE CompUser e SET e.name = LOWER(e.name) WHERE LOWER(e.nameAsLob)='famzy'";

        int result = em.createQuery(query).executeUpdate();

        user = em.find(CompUser.class, userid5);
        em.refresh(user);
        assertNotNull(user);
        assertEquals("famzy", user.getName());

        endTx(em);
        endEm(em);
    }

    @Test
    void upperFunc() {
        EntityManager em = currentEntityManager();
        startTx(em);

        CompUser user = em.find(CompUser.class, userid3);
        assertNotNull(user);
        assertEquals("Ugo", user.getName());

        String query = "UPDATE CompUser e SET " + "e.name = UPPER(e.name) WHERE e.name='Ugo'";

        int result = em.createQuery(query).executeUpdate();

        user = em.find(CompUser.class, userid3);
        em.refresh(user);
        assertNotNull(user);
        assertEquals("UGO", user.getName());

        endTx(em);
        endEm(em);
    }

    @Test
    void upperClobFunc() {
        OpenJPAEntityManagerSPI em = (OpenJPAEntityManagerSPI) currentEntityManager();
        // some databases do not support case conversion on LOBs,
        // just skip this test case
        DBDictionary dict = ((JDBCConfiguration) em.getConfiguration()).getDBDictionaryInstance();
        if (!dict.supportsCaseConversionForLob) {
            return;
        }
        startTx(em);

        CompUser user = em.find(CompUser.class, userid5);
        assertNotNull(user);
        assertEquals("Famzy", user.getName());

        String query = "UPDATE CompUser e SET e.name = UPPER(e.name) WHERE UPPER(e.nameAsLob)='FAMZY'";

        int result = em.createQuery(query).executeUpdate();

        user = em.find(CompUser.class, userid5);
        em.refresh(user);
        assertNotNull(user);
        assertEquals("FAMZY", user.getName());

        endTx(em);
        endEm(em);
    }

    @Test
    void lengthFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT o.name " + "FROM CompUser o " + "WHERE LENGTH(o.address.country) = 3";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertTrue(result.contains(expectedShannonName));

        endEm(em);
    }

    @Test
    void left() {
        EntityManager em = currentEntityManager();
        String query = "SELECT LEFT(u.name, 3) FROM CompUser AS u WHERE LEFT(u.address.streetAd, 2) = '43'";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("See", (String) result.get(0));
        endEm(em);
    }

    @Test
    void right() {
        EntityManager em = currentEntityManager();
        String query = "SELECT RIGHT(u.name, 3) FROM CompUser AS u WHERE right(u.address.streetAd, 4) = 'some'";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("tha", (String) result.get(0));
        endEm(em);
    }

    @Test
    void leftWithParameterLength() {
        EntityManager em = currentEntityManager();
        String query = "SELECT LEFT(u.name, :len) FROM CompUser AS u WHERE u.name = 'Seetha'";
        List result = em.createQuery(query).setParameter("len", 4).getResultList();

        assertEquals(1, result.size());
        assertEquals("Seet", result.get(0));

        result = em.createQuery(query).setParameter("len", 2).getResultList();
        assertEquals(1, result.size());
        assertEquals("Se", result.get(0));
        endEm(em);
    }

    @Test
    void leftLongerThanString() {
        EntityManager em = currentEntityManager();
        String query = "SELECT LEFT(u.name, 10) FROM CompUser AS u WHERE u.name = 'Seetha'";
        List result = em.createQuery(query).getResultList();
        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));

        query = "SELECT LEFT(u.name, :len) FROM CompUser AS u WHERE u.name = 'Seetha'";
        result = em.createQuery(query).setParameter("len", 10).getResultList();
        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));
        endEm(em);
    }

    @Test
    void leftAndRightWithExpressionLength() {
        EntityManager em = currentEntityManager();
        String query = "SELECT LEFT(u.name, LENGTH(u.computerName)), RIGHT(u.name, LENGTH(u.computerName))"
                + " FROM CompUser AS u WHERE u.name = 'Seetha'";
        List<Object[]> result = em.createQuery(query).getResultList();

        assertEquals(1, result.size());
        assertEquals("See", result.get(0)[0]);
        assertEquals("tha", result.get(0)[1]);
        endEm(em);
    }

    @Test
    void rightWithParameterLength() {
        EntityManager em = currentEntityManager();
        String query = "SELECT RIGHT(u.name, :len) FROM CompUser AS u WHERE u.name = 'Seetha'";
        List result = em.createQuery(query).setParameter("len", 4).getResultList();

        assertEquals(1, result.size());
        assertEquals("etha", result.get(0));

        result = em.createQuery(query).setParameter("len", 2).getResultList();
        assertEquals(1, result.size());
        assertEquals("ha", result.get(0));
        endEm(em);
    }

    @Test
    void rightLongerThanString() {
        EntityManager em = currentEntityManager();
        String query = "SELECT RIGHT(u.name, 10) FROM CompUser AS u WHERE u.name = 'Seetha'";
        List result = em.createQuery(query).getResultList();
        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));

        query = "SELECT RIGHT(u.name, :len) FROM CompUser AS u WHERE u.name = 'Seetha'";
        result = em.createQuery(query).setParameter("len", 10).getResultList();
        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));
        endEm(em);
    }

    /**
     * SUBSTRING from a position behind the end of the string is the empty string, which Oracle
     * cannot tell apart from NULL.
     */
    @Test
    void substringBeyondString() {
        EntityManager em = currentEntityManager();
        String expected = getDbDictionary(getEmf()) instanceof OracleDictionary ? null : "";
        String query = "SELECT SUBSTRING(u.name, 10) FROM CompUser AS u WHERE u.name = 'Seetha'";
        List<?> result = em.createQuery(query).getResultList();
        assertEquals(1, result.size());
        assertEquals(expected, result.get(0));

        query = "SELECT SUBSTRING(u.name, 10, 2) FROM CompUser AS u WHERE u.name = 'Seetha'";
        result = em.createQuery(query).getResultList();
        assertEquals(1, result.size());
        assertEquals(expected, result.get(0));
        endEm(em);
    }

    /**
     * RIGHT(s, 0) is the empty string, which Oracle cannot tell apart from NULL.
     */
    @Test
    void rightWithZeroLength() {
        EntityManager em = currentEntityManager();
        String expected = getDbDictionary(getEmf()) instanceof OracleDictionary ? null : "";
        String query = "SELECT RIGHT(u.name, 0) FROM CompUser AS u WHERE u.name = 'Seetha'";
        List<?> result = em.createQuery(query).getResultList();
        assertEquals(1, result.size());
        assertEquals(expected, result.get(0));

        query = "SELECT RIGHT(u.name, :len) FROM CompUser AS u WHERE u.name = 'Seetha'";
        result = em.createQuery(query).setParameter("len", 0).getResultList();
        assertEquals(1, result.size());
        assertEquals(expected, result.get(0));
        endEm(em);
    }

    @Test
    void leftAndRightOnStringLiteral() {
        EntityManager em = currentEntityManager();
        String query = "SELECT u.name FROM CompUser AS u WHERE LEFT('Seetha', 2) = LEFT(u.name, 2)"
                + " AND RIGHT('Seetha', 3) = RIGHT(u.name, 3) AND LEFT('Seetha', 10) = u.name";
        List result = em.createQuery(query).getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));
        endEm(em);
    }

    @Test
    void leftAndRightOnStringParameter() {
        EntityManager em = currentEntityManager();
        String query = "SELECT u.name FROM CompUser AS u WHERE LEFT(:s, :len) = LEFT(u.name, 2)"
                + " AND RIGHT(:s, 3) = RIGHT(u.name, 3) AND RIGHT(:s, 10) = u.name";
        List result = em.createQuery(query)
                .setParameter("s", "Seetha")
                .setParameter("len", 2)
                .getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));
        endEm(em);
    }

    @Test
    void arithmFunc() {
        EntityManager em = currentEntityManager();
        startTx(em);

        CompUser user = em.find(CompUser.class, userid1);

        assertNotNull(user);
        assertEquals("Seetha", user.getName());
        assertEquals(36, user.getAge());

        String query = "UPDATE CompUser e SET e.age = ABS(e.age) WHERE e.name='Seetha'";
        int num = em.createQuery(query).executeUpdate();

        assertNotNull(num);
        assertEquals(1, num);

        user = em.find(CompUser.class, userid1);
        em.refresh(user);

        assertEquals(36, user.getAge());

        // ----------------------ABS Tested

        query = "UPDATE CompUser e SET e.age = SQRT(e.age) WHERE e.name='Seetha'";
        num = em.createQuery(query).executeUpdate();

        assertNotNull(num);
        assertEquals(1, num);

        user = em.find(CompUser.class, userid1);
        em.refresh(user);

        assertEquals(6, user.getAge());

        // -------------------------SQRT Tested

        query = "UPDATE CompUser e SET e.age = MOD(e.age, 4) WHERE e.name='Seetha'";
        num = em.createQuery(query).executeUpdate();

        assertNotNull(num);
        assertEquals(1, num);

        user = em.find(CompUser.class, userid1);
        em.refresh(user);

        assertEquals(2, user.getAge());

        // -------------------------MOD Tested

        query = "SELECT e.name FROM CompUser e WHERE SIZE(e.nicknames) = 6";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(0, result.size());

        // ------------------------SIZE Tested

        endTx(em);
        endEm(em);
    }

    @Test
    void groupByHavingClause() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c.name FROM CompUser c GROUP BY c.name " + "HAVING c.name LIKE 'S%'";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(3, result.size());
        assertTrue(result.contains(expectedShannonName));
        assertTrue(result.contains("Shade"));
        assertTrue(result.contains("Seetha"));

        endEm(em);
    }

    @Test
    void orderByClause() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c.name FROM CompUser c WHERE c.name LIKE 'S%' " + "ORDER BY c.name";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(3, result.size());
        assertTrue(result.contains(expectedShannonName));
        assertTrue(result.contains("Seetha"));
        assertTrue(result.contains("Shade"));

        endEm(em);
    }

    @Test
    void avgAggregFunc() {
        /**
         * To be Tested: AVG, COUNT, MAX, MIN, SUM
         */
        EntityManager em = currentEntityManager();

        String query = "SELECT AVG(e.age) FROM CompUser e";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(List.of(25.5), result);

        endEm(em);
    }

    /**
     * AVG returns a Double that is not truncated to the type of an integral
     * argument, in the projection, in a HAVING clause, in the criteria API and
     * in memory (OPENJPA-3121).
     */
    @Test
    void avgOfIntegralValueReturnsDouble() {
        try (EntityManager em = getEmf().createEntityManager()) {
            assertEquals(
                    23.4,
                    em.createQuery("SELECT AVG(DISTINCT e.age) FROM CompUser e", Double.class)
                            .getSingleResult(),
                    0.0001);

            // PC users are 36 and 19 years old, an average truncated to 27
            // would not match
            assertEquals(
                    List.of("PC"),
                    em.createQuery(
                                    "SELECT e.computerName FROM CompUser e "
                                            + "GROUP BY e.computerName HAVING AVG(e.age) BETWEEN 27.2 AND 30",
                                    String.class)
                            .getResultList());

            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Double> cq = cb.createQuery(Double.class);
            Root<CompUser> user = cq.from(CompUser.class);
            cq.select(cb.avg(user.<Integer>get("age")));
            assertEquals(25.5, em.createQuery(cq).getSingleResult(), 0.0001);

            List<?> users = em.createQuery("SELECT e FROM CompUser e").getResultList();
            // the query must differ from the ones above, which are kept in
            // the prepared query cache and do not take a candidate collection
            Query q = em.createQuery("SELECT AVG(m.age) FROM CompUser m");
            ((org.apache.openjpa.kernel.QueryImpl) ((QueryImpl<?>) q).getDelegate()).setCandidateCollection(users);
            assertEquals(List.of(25.5), q.getResultList());
        }
    }

    @Test
    void countAggregFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT COUNT(c.name) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertTrue(result.contains(6L));

        endEm(em);
    }

    @Test
    void maxAggregFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT DISTINCT MAX(c.age) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertTrue(result.contains(36));

        endEm(em);
    }

    @Test
    void minAggregFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT DISTINCT MIN(c.age) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertTrue(result.contains(10));

        endEm(em);
    }

    @Test
    void sumAggregFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT SUM(c.age) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertTrue(result.contains(153L));

        endEm(em);
    }

    @Test
    void ceilingFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT CEILING(SUM(c.age) + 0.4) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(154.0, result.get(0));

        endEm(em);
    }

    @Test
    void ceilingFuncNegative() {
        EntityManager em = currentEntityManager();

        String query = "SELECT CEILING(0.4 - SUM(c.age)) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(-152.0, result.get(0));

        endEm(em);
    }

    @Test
    void expFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT EXP(MIN(c.age)) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(Math.exp(10), (double) result.get(0));

        endEm(em);
    }

    @Test
    void floorFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT FLOOR(SUM(c.age) - 0.4) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(152.0, result.get(0));

        endEm(em);
    }

    @Test
    void floorFuncNegative() {
        EntityManager em = currentEntityManager();

        String query = "SELECT FLOOR(10.4 - SUM(c.age)) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(-143.0, result.get(0));

        endEm(em);
    }

    @Test
    void powerFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT POWER(MIN(c.age), 3) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(1000, ((Number) result.get(0)).intValue());

        endEm(em);
    }

    /**
     * POWER returns a Double for integral arguments, which is not truncated
     * for a negative or decimal exponent, both from the database and in
     * memory (OPENJPA-3121).
     */
    @Test
    void powerOfIntegralValuesReturnsDouble() {
        try (EntityManager em = getEmf().createEntityManager()) {
            String query = "SELECT POWER(c.age, 2) FROM CompUser c WHERE c.name = 'Ugo'";
            assertEquals(List.of(361.0), em.createQuery(query).getResultList());
            assertEquals(
                    1.0 / 19,
                    em.createQuery("SELECT POWER(c.age, -1) FROM CompUser c " + "WHERE c.name = 'Ugo'", Double.class)
                            .getSingleResult(),
                    0.0001);
            assertEquals(
                    Math.sqrt(19),
                    em.createQuery("SELECT POWER(c.age, 0.5) FROM CompUser c " + "WHERE c.name = 'Ugo'", Double.class)
                            .getSingleResult(),
                    0.0001);

            List<?> users = em.createQuery("SELECT e FROM CompUser e").getResultList();
            // the queries must differ from the ones above, which are kept in
            // the prepared query cache and do not take a candidate collection
            Query q = em.createQuery("SELECT POWER(m.age, 2) FROM CompUser m WHERE m.name = 'Ugo'");
            ((org.apache.openjpa.kernel.QueryImpl) ((QueryImpl<?>) q).getDelegate()).setCandidateCollection(users);
            assertEquals(List.of(361.0), q.getResultList());

            // a decimal exponent must not be truncated to an integer
            q = em.createQuery("SELECT POWER(m.age, 0.5) FROM CompUser m WHERE m.name = 'Ugo'");
            ((org.apache.openjpa.kernel.QueryImpl) ((QueryImpl<?>) q).getDelegate()).setCandidateCollection(users);
            assertEquals(Math.sqrt(19), (Double) q.getSingleResult(), 0.0001);
        }
    }

    @Test
    void roundFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT ROUND(SUM(c.age)/7.0, 3) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(21.857, (double) result.get(0));

        endEm(em);
    }

    @Test
    void signFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT SIGN(1 - SUM(c.age)) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(-1, ((Integer) result.get(0)).intValue());

        endEm(em);
    }

    @Test
    void lNFunc() {
        EntityManager em = currentEntityManager();

        String query = "SELECT LN(MIN(c.age)) FROM CompUser c";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(Math.log(10), (double) result.get(0));

        endEm(em);
    }

    @Test
    void extractDateFromInstant() {
        EntityManager em = currentEntityManager();

        String query =
                "SELECT c FROM CompUser AS c WHERE EXTRACT(DATE FROM {ts '2005-03-21 01:32:20'}) > {d '2005-02-10'}";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractTimeFromInstant() {
        EntityManager em = currentEntityManager();

        String query =
                "SELECT c FROM CompUser AS c WHERE EXTRACT(TIME FROM {ts '2005-03-21 01:32:21'}) = {t '01:32:21'}";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractDateFromLocalDateTime() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT(DATE FROM LOCAL DATETIME) > {d '2025-01-10'}";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractTimeFromLocalTime() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT(TIME FROM LOCAL TIME) = {t '01:32:20'}";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(0, result.size());
        endEm(em);
    }

    @Test
    void extractYear() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT (YEAR FROM {d '2006-03-21'}) > 2005";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractBirthYear() {
        EntityManager em = currentEntityManager();

        String query = "SELECT EXTRACT(YEAR FROM {d '2025-01-23'}) - c.age FROM CompUser AS c ORDER BY c.userid";

        List<Integer> result = em.createQuery(query, Integer.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        assertEquals(1989, (int) result.get(0));
        assertEquals(1989, (int) result.get(1));
        assertEquals(2006, (int) result.get(2));
        assertEquals(2015, (int) result.get(3));
        assertEquals(1996, (int) result.get(4));
        assertEquals(2002, (int) result.get(5));
        endEm(em);
    }

    @Test
    void extractQUARTER() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT (QUARTER FROM {d '2006-03-21'}) = 2";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(0, result.size());
        endEm(em);
    }

    @Test
    void extractMONTH() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT (MONTH FROM {d '2006-03-21'}) <= 3";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractWEEK() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT (WEEK FROM {d '2006-03-21'}) <= 12";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractDAY() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT (DAY FROM {ts '2006-03-21 18:19:23'}) = 21";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractHOUR() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT (HOUR FROM {ts '2006-03-21 18:19:23'}) <> 18";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(0, result.size());
        endEm(em);
    }

    @Test
    void extractMINUTE() {
        EntityManager em = currentEntityManager();

        String query = "SELECT c FROM CompUser AS c WHERE EXTRACT(MINUTE FROM {ts '2006-03-21 18:19:23'}) = 19";

        List<CompUser> result = em.createQuery(query, CompUser.class).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        endEm(em);
    }

    @Test
    void extractSECOND() {
        EntityManager em = currentEntityManager();

        String query =
                "SELECT EXTRACT(SECOND FROM {ts '2006-03-21 18:19:23'}) - c.age FROM CompUser AS c ORDER BY c.age";

        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        assertEquals(13f, (float) result.get(0));
        assertEquals(4f, (float) result.get(1));
        assertEquals(0f, (float) result.get(2));
        assertEquals(-6f, (float) result.get(3));
        assertEquals(-13f, (float) result.get(4));
        assertEquals(-13f, (float) result.get(5));
        endEm(em);
    }

    @Test
    void extractSecondKeepsFractionFromTimestamp() {
        EntityManager em = currentEntityManager();

        List<?> result = em.createQuery("SELECT EXTRACT(SECOND FROM {ts '2006-03-21 18:19:23.5'}), "
                        + "EXTRACT(SECOND FROM :ts) FROM CompUser AS c WHERE c.age = 23")
                .setParameter("ts", LocalDateTime.of(2006, 3, 21, 18, 19, 30, 250_000_000))
                .getResultList();

        assertEquals(1, result.size());
        Object[] row = (Object[]) result.get(0);
        assertEquals(23.5f, (float) row[0]);
        assertEquals(30.25f, (float) row[1]);
        endEm(em);
    }

    @Test
    void extractSecondKeepsFractionFromTime() {
        DBDictionary dict = getDbDictionary(getEmf());
        if (dict instanceof DerbyDictionary || dict instanceof OracleDictionary) {
            // Derby keeps only whole seconds in a TIME
            // Oracle does not have TIME data type
            return;
        }
        EntityManager em = currentEntityManager();

        List<?> result = em.createQuery("SELECT EXTRACT(SECOND FROM :t) FROM CompUser AS c WHERE c.age = 23")
                .setParameter("t", LocalTime.of(18, 19, 42, 750_000_000))
                .getResultList();

        assertEquals(1, result.size());
        assertEquals(42.75f, (float) result.get(0));
        endEm(em);
    }

    @Test
    void extractHourFromLocalTime() {
        EntityManager em = currentEntityManager();
        String query =
                "SELECT CURRENT_TIME, (EXTRACT(HOUR FROM LOCAL TIME) - c.age) FROM CompUser as c WHERE c.age = 23";

        List result = em.createQuery(query).getResultList();

        assertEquals(1, result.size());
        Object[] ret = (Object[]) result.get(0);
        assertEquals(2, ret.length);
        Time time = (Time) ret[0];
        LocalTime serverTime = time.toLocalTime();
        int expected = serverTime.get(ChronoField.HOUR_OF_DAY) - 23;

        assertEquals(expected, (int) ret[1]);

        endEm(em);
    }

    @Test
    void typecastAsString() {
        if (getDbDictionary(getEmf()) instanceof DerbyDictionary) {
            // Derby does not support CAST from integer to VARCHAR
            return;
        }
        EntityManager em = currentEntityManager();
        String query = "SELECT u FROM CompUser AS u WHERE CAST(u.age AS STRING) = '23'";

        List result = em.createQuery(query).getResultList();

        assertEquals(1, result.size());

        endEm(em);
    }

    @Test
    void typecastStringAsString() {
        EntityManager em = currentEntityManager();
        String query = "SELECT CAST(u.name AS STRING) FROM CompUser AS u WHERE CAST(u.name AS STRING) = 'Seetha'";
        List result = em.createQuery(query).getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha", result.get(0));
        endEm(em);
    }

    @Test
    void typecastAsStringOnSelect() {
        if (getDbDictionary(getEmf()) instanceof DerbyDictionary) {
            // Derby does not support CAST from integer to VARCHAR
            return;
        }
        EntityManager em = currentEntityManager();
        String query = "SELECT CAST(u.age AS STRING) FROM CompUser AS u WHERE u.age = 23";

        List result = em.createQuery(query).getResultList();

        assertEquals(1, result.size());
        assertEquals("23", result.get(0));

        endEm(em);
    }

    @Test
    void typecastAsInteger() {
        EntityManager em = currentEntityManager();
        String query = "SELECT u FROM CompUser AS u WHERE CAST(u.address.zipcode as integer) = :value";

        List result = em.createQuery(query).setParameter("value", 94104).getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha", ((CompUser) result.get(0)).getName());

        endEm(em);
    }

    @Test
    void typecastAsLong() {
        EntityManager em = currentEntityManager();
        String query = "SELECT u FROM CompUser AS u WHERE CAST(u.address.zipcode as LONG) = :value";

        List result = em.createQuery(query).setParameter("value", 94104l).getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha", ((CompUser) result.get(0)).getName());

        endEm(em);
    }

    @Test
    void typecastAsFloat() {
        EntityManager em = currentEntityManager();
        String query = "SELECT u FROM CompUser AS u WHERE CAST(u.age as float) = :value";

        List result = em.createQuery(query).setParameter("value", 29f).getResultList();

        assertEquals(1, result.size());
        assertEquals("Famzy", ((CompUser) result.get(0)).getName());

        endEm(em);
    }

    @Test
    void typecastAsDouble() {
        EntityManager em = currentEntityManager();
        String query = "SELECT CAST(u.age as double) FROM CompUser AS u WHERE CAST(u.age as double) = :value";

        List result = em.createQuery(query).setParameter("value", 29.0d).getResultList();

        assertEquals(1, result.size());
        assertEquals(29d, ((double) result.get(0)));

        endEm(em);
    }

    @Test
    void replace() {
        if (getDbDictionary(getEmf()) instanceof DerbyDictionary) {
            // Derby does not support REPLACE function
            return;
        }
        EntityManager em = currentEntityManager();
        String query =
                "SELECT replace(u.name, '_J', 'J') FROM CompUser AS u WHERE REPLACE(u.address.city, 'cester', 'st') = :value";

        List result = em.createQuery(query).setParameter("value", "Worst").getResultList();

        assertEquals(1, result.size());
        assertEquals("Jacob", (String) result.get(0));

        endEm(em);
    }

    @Test
    void stringConcatOperator() {
        EntityManager em = currentEntityManager();

        // test || in SELECT - concatenate name and computerName
        String query = "SELECT u.name || ' uses ' || u.computerName FROM CompUser AS u WHERE u.name = 'Seetha'";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("Seetha uses MAC", (String) result.get(0));

        endEm(em);
    }

    @Test
    void stringConcatOperatorInWhere() {
        EntityManager em = currentEntityManager();

        // test || in WHERE clause
        String query = "SELECT u.name FROM CompUser AS u WHERE u.name || u.computerName = :value";
        List result = em.createQuery(query).setParameter("value", "SeethaMAC").getResultList();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("Seetha", (String) result.get(0));

        endEm(em);
    }

    @Test
    void stringConcatOperatorInUpdate() {
        EntityManager em = currentEntityManager();
        startTx(em);

        // test || in UPDATE SET
        String query = "UPDATE CompUser e SET e.computerName = e.computerName || '_v2' WHERE e.name = 'Ugo'";
        int result = em.createQuery(query).executeUpdate();
        assertEquals(1, result);

        CompUser user = em.find(CompUser.class, userid3);
        em.refresh(user);
        assertEquals("PC_v2", user.getComputerName());

        endTx(em);
        endEm(em);
    }

    @Test
    void orderByNullsFirst() {
        EntityManager em = currentEntityManager();

        // address.country is null for users 5 and 6 - NULLS FIRST should put them first
        String query = "SELECT u.name FROM CompUser AS u ORDER BY u.address.country ASC NULLS FIRST";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        // first two results should be users with null country (Famzy, Shade)
        // The exact order between the two nulls is undefined, but they should come first
        String first = (String) result.get(0);
        String second = (String) result.get(1);
        assertTrue(
                (first.equals("Famzy") || first.equals("Shade")) && (second.equals("Famzy") || second.equals("Shade")),
                "Expected null-country users first, got: " + first + ", " + second);

        endEm(em);
    }

    @Test
    void orderByNullsLast() {
        EntityManager em = currentEntityManager();

        // NULLS LAST should put null-country users at the end
        String query = "SELECT u.name FROM CompUser AS u ORDER BY u.address.country ASC NULLS LAST";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());
        // last two results should be users with null country
        String fifth = (String) result.get(4);
        String sixth = (String) result.get(5);
        assertTrue(
                (fifth.equals("Famzy") || fifth.equals("Shade")) && (sixth.equals("Famzy") || sixth.equals("Shade")),
                "Expected null-country users last, got: " + fifth + ", " + sixth);

        endEm(em);
    }

    @Test
    void orderByNullsLastCOALESCE() {
        EntityManager em = currentEntityManager();

        // with COALESCE `NULLS LAST` is useless, but it will help to test parsing with Mysql/MariaDB and SQLServer
        String query = "SELECT u.name FROM CompVerUser AS u ORDER BY COALESCE(u.age, 0) ASC NULLS Last";
        List<String> result = em.createQuery(query, String.class).getResultList();

        assertNotNull(result);
        assertEquals(3, result.size());
        // first two results should be users with null age (Alice, Bob)
        // The exact order between the two nulls is undefined, but they should come first
        String first = (String) result.get(0);
        String second = (String) result.get(1);
        Set<String> firsts = Set.of(first, second);
        assertTrue(
                firsts.contains("Alice") && firsts.contains("Bob"),
                "Expected null-age users first, got: " + first + ", " + second);

        endEm(em);
    }

    @Test
    void idFunction() {
        EntityManager em = currentEntityManager();

        String query = "SELECT ID(u) FROM CompUser AS u WHERE u.name = :name";

        List result = em.createQuery(query, Integer.class)
                .setParameter("name", "Seetha")
                .getResultList();

        assertEquals(1, result.size());
        assertEquals(userid1, result.get(0));

        endEm(em);
    }

    @Test
    void idFunctionOnWhere() {
        EntityManager em = currentEntityManager();

        String query = "SELECT u.name FROM CompUser AS u WHERE id(u)= :code";

        List result = em.createQuery(query).setParameter("code", userid1).getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha", (String) result.get(0));

        endEm(em);
    }

    @Test
    void versionFunction() {
        EntityManager em = currentEntityManager();

        String query = "SELECT VERSION(u) FROM CompVerUser AS u WHERE u.name = :name";
        List result = em.createQuery(query).setParameter("name", "Seetha1").getResultList();

        assertEquals(1, result.size());
        int currentVersion = (int) result.get(0);

        query = "SELECT u FROM CompVerUser AS u WHERE u.name = :name AND version(u) = :version";
        result = em.createQuery(query)
                .setParameter("name", "Seetha1")
                .setParameter("version", currentVersion)
                .getResultList();

        assertEquals(1, result.size());
        assertEquals("Seetha1", ((CompVerUser) result.get(0)).getName());

        // a version that no row carries must match nothing. Without this the test
        // would still pass if version(u) were compared against another column,
        // such as the primary key, that happens to hold the same value
        result = em.createQuery(query)
                .setParameter("name", "Seetha1")
                .setParameter("version", currentVersion + 1)
                .getResultList();

        assertEquals(0, result.size());

        endEm(em);
    }

    @Test
    void versionFunctionOnOrderBy() {
        // give the three CompVerUser rows distinct versions, in an order that
        // deliberately differs from the order of their primary keys. They are
        // persisted as Bob, Alice, Seetha1, so ordering by the version column
        // must yield Seetha1, Bob, Alice
        bumpVersion("Alice", 2);
        bumpVersion("Bob", 1);

        EntityManager em = currentEntityManager();

        String query = "SELECT u.name, VERSION(u) FROM CompVerUser AS u ORDER BY VERSION(u)";
        List result = em.createQuery(query).getResultList();

        assertEquals(3, result.size());
        assertEquals("Seetha1", ((Object[]) result.get(0))[0]);
        assertEquals("Bob", ((Object[]) result.get(1))[0]);
        assertEquals("Alice", ((Object[]) result.get(2))[0]);

        assertVersionsOrdered(result, true);

        endEm(em);
    }

    @Test
    void versionFunctionOnOrderByDescending() {
        bumpVersion("Alice", 2);
        bumpVersion("Bob", 1);

        EntityManager em = currentEntityManager();

        String query = "SELECT u.name, VERSION(u) FROM CompVerUser AS u ORDER BY VERSION(u) DESC";
        List result = em.createQuery(query).getResultList();

        assertEquals(3, result.size());
        assertEquals("Alice", ((Object[]) result.get(0))[0]);
        assertEquals("Bob", ((Object[]) result.get(1))[0]);
        assertEquals("Seetha1", ((Object[]) result.get(2))[0]);

        assertVersionsOrdered(result, false);

        endEm(em);
    }

    @Test
    void versionFunctionOnOrderByAmongOtherOrderings() {
        // Alice and Bob end up on the same version, so the secondary ordering
        // by name decides between them
        bumpVersion("Alice", 1);
        bumpVersion("Bob", 1);

        EntityManager em = currentEntityManager();

        String query = "SELECT u.name FROM CompVerUser AS u ORDER BY VERSION(u) DESC, u.name ASC";
        List result = em.createQuery(query).getResultList();

        assertEquals(3, result.size());
        assertEquals("Alice", result.get(0));
        assertEquals("Bob", result.get(1));
        assertEquals("Seetha1", result.get(2));

        endEm(em);
    }

    @Test
    void versionFunctionOnUnversionedEntity() {
        EntityManager em = currentEntityManager();

        // CompUser has no version field and no version columns, so there is
        // nothing for VERSION() to order by
        String query = "SELECT u FROM CompUser AS u ORDER BY VERSION(u)";

        try {
            em.createQuery(query).getResultList();
            fail("Did not get ArgumentException for VERSION() on an unversioned type");
        } catch (ArgumentException ae) {
            String msg = String.valueOf(ae.getMessage());
            assertTrue(
                    msg.contains(CompUser.class.getName()), "the message does not name the unversioned type: " + msg);
            assertTrue(msg.contains("version"), "the message does not mention the missing version: " + msg);
            for (Throwable c = ae; c != null && c != c.getCause(); c = c.getCause()) {
                assertFalse(
                        c instanceof NullPointerException,
                        "VERSION() on an unversioned type must not fail with a " + "NullPointerException: " + c);
            }
        }

        endEm(em);
    }

    /**
     * Increment the version of the named CompVerUser the given number of times,
     * each time in its own transaction.
     */
    private void bumpVersion(String name, int times) {
        for (int i = 0; i < times; i++) {
            EntityManager em = currentEntityManager();
            startTx(em);

            CompVerUser user = (CompVerUser) em.createQuery("SELECT u FROM CompVerUser AS u WHERE u.name = :name")
                    .setParameter("name", name)
                    .getSingleResult();
            user.setAge(user.getAge() == null ? 1 : user.getAge() + 1);

            endTx(em);
            endEm(em);
        }
    }

    /**
     * Assert that the version values in the second position of each result row
     * are strictly ascending or strictly descending.
     */
    private void assertVersionsOrdered(List result, boolean asc) {
        for (int i = 1; i < result.size(); i++) {
            int previous = ((Number) ((Object[]) result.get(i - 1))[1]).intValue();
            int current = ((Number) ((Object[]) result.get(i))[1]).intValue();
            if (asc) {
                assertTrue(previous < current, "versions are not ascending: " + previous + ", " + current);
            } else {
                assertTrue(previous > current, "versions are not descending: " + previous + ", " + current);
            }
        }
    }

    @Test
    void unionProjection() {
        EntityManager em = currentEntityManager();

        String query = "SELECT u.name FROM CompUser u WHERE u.age > 30"
                + " UNION"
                + " SELECT u.name FROM CompUser u"
                + " WHERE u.name = 'Ugo'";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        // Seetha(36), Shannon(36) from first, Ugo from second
        // UNION removes duplicates
        assertEquals(3, result.size());

        // Results may be scalar Strings or Object[] arrays
        java.util.Set<String> names = new java.util.HashSet<>();
        for (Object o : result) {
            if (o instanceof Object[]) {
                names.add(String.valueOf(((Object[]) o)[0]));
            } else {
                names.add(String.valueOf(o));
            }
        }
        assertTrue(names.contains("Seetha"), "Expected Seetha: " + names);
        assertTrue(names.contains("Ugo"), "Expected Ugo: " + names);

        endEm(em);
    }

    @Test
    void unionAllProjection() {
        EntityManager em = currentEntityManager();

        String query = "SELECT u.name FROM CompUser u WHERE u.age > 25"
                + " UNION ALL"
                + " SELECT u.name FROM CompUser u"
                + " WHERE u.age > 30";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        // age>25: Seetha(36), Shannon(36), Famzy(29) = 3
        // age>30: Seetha(36), Shannon(36) = 2
        // UNION ALL keeps duplicates = 5 total
        assertEquals(5, result.size(), "UNION ALL result count");

        endEm(em);
    }

    @Test
    void exceptProjection() {
        EntityManager em = currentEntityManager();

        // age > 20: Seetha(36), Shannon(36), Famzy(29), Shade(23)
        // age > 30: Seetha(36), Shannon(36)
        // EXCEPT: Famzy(29), Shade(23)
        String query = "SELECT u.name FROM CompUser u WHERE u.age > 20"
                + " EXCEPT"
                + " SELECT u.name FROM CompUser u"
                + " WHERE u.age > 30";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(2, result.size(), "EXCEPT result count");

        java.util.Set<String> names = new java.util.HashSet<>();
        for (Object o : result) {
            if (o instanceof Object[]) {
                names.add(String.valueOf(((Object[]) o)[0]));
            } else {
                names.add(String.valueOf(o));
            }
        }
        assertTrue(names.contains("Famzy"), "Expected Famzy: " + names);
        assertTrue(names.contains("Shade"), "Expected Shade: " + names);

        endEm(em);
    }

    @Test
    void intersectProjection() {
        EntityManager em = currentEntityManager();

        // age > 20: Seetha(36), Shannon(36), Famzy(29), Shade(23)
        // age > 30: Seetha(36), Shannon(36)
        // INTERSECT: Seetha(36), Shannon(36)
        String query = "SELECT u.name FROM CompUser u WHERE u.age > 20"
                + " INTERSECT"
                + " SELECT u.name FROM CompUser u"
                + " WHERE u.age > 30";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(2, result.size(), "INTERSECT result count");

        endEm(em);
    }

    /**
     * A UNION ALL of "age &gt; 25" (Seetha, Shannon, Famzy) and "age &gt; 30"
     * (Seetha, Shannon), i.e. 5 rows, using the given identification
     * variable.
     */
    private String unionAllQuery(String var) {
        return "SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 25"
                + " UNION ALL SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 30";
    }

    /**
     * A UNION of "age &gt; 30" (Seetha, Shannon) and "name = 'Ugo'", i.e. 3
     * rows after duplicate elimination, using the given identification
     * variable.
     */
    private String unionQuery(String var) {
        return "SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 30"
                + " UNION SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".name = 'Ugo'";
    }

    /**
     * An INTERSECT of "age &gt; 20" and "age &gt; 30", i.e. 2 rows (Seetha,
     * Shannon), using the given identification variable.
     */
    private String intersectQuery(String var) {
        return "SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 20"
                + " INTERSECT SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 30";
    }

    /**
     * An EXCEPT of "age &gt; 20" and "age &gt; 30", i.e. 2 rows (Famzy, Shade),
     * using the given identification variable.
     */
    private String exceptQuery(String var) {
        return "SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 20"
                + " EXCEPT SELECT " + var + ".name FROM CompUser " + var
                + " WHERE " + var + ".age > 30";
    }

    /**
     * The same UNION as {@link #unionQuery(String)}, but selecting the entity
     * rather than a projection, so that the range is applied over an
     * InstanceResultObjectProvider instead of a ProjectionResultObjectProvider.
     */
    private String entityUnionQuery(String var) {
        return "SELECT " + var + " FROM CompUser " + var
                + " WHERE " + var + ".age > 30"
                + " UNION SELECT " + var + " FROM CompUser " + var
                + " WHERE " + var + ".name = 'Ugo'";
    }

    /**
     * OPENJPA-2964: setFirstResult()/setMaxResults() must be honoured for a
     * set operation. The range cannot be pushed into the SQL of a compound
     * statement, so it is applied in memory over the compound result.
     * <p>
     * Only the cardinality of the result is asserted: JPQL attaches an
     * ORDER BY to an individual select, so the row order of a compound set
     * operation is not defined and the identity of the rows on a given page
     * is unspecified.
     * <p>
     * Every execution uses its own JPQL string (the identification variable
     * differs), so that each one is compiled and executed afresh. Executing
     * the same set operation string again is tested by
     * {@link #setOperatorRepeatedExecution()}.
     */
    @Test
    void setOperatorRange() {
        EntityManager em = currentEntityManager();

        // UNION ALL, 3 rows + 2 rows = 5. The max-4 case is load-bearing:
        // it is unsatisfiable if the bound had been pushed into operand 1,
        // which yields only 3 rows.
        assertEquals(5, em.createQuery(unionAllQuery("a1")).getResultList().size());
        assertEquals(
                4,
                em.createQuery(unionAllQuery("a2"))
                        .setMaxResults(4)
                        .getResultList()
                        .size());
        assertEquals(
                2,
                em.createQuery(unionAllQuery("a3"))
                        .setFirstResult(3)
                        .getResultList()
                        .size());
        assertEquals(
                2,
                em.createQuery(unionAllQuery("a4"))
                        .setFirstResult(1)
                        .setMaxResults(2)
                        .getResultList()
                        .size());
        assertEquals(
                0,
                em.createQuery(unionAllQuery("a5"))
                        .setFirstResult(5)
                        .getResultList()
                        .size());

        // UNION (duplicate elimination), 3 distinct rows - same query as
        // testUnionProjection. setFirstResult(2) must yield 1, proving the
        // window is applied after the database's dedup (a window over the
        // 5-row pre-dedup stream would yield more).
        assertEquals(3, em.createQuery(unionQuery("b1")).getResultList().size());
        assertEquals(
                2,
                em.createQuery(unionQuery("b2"))
                        .setMaxResults(2)
                        .getResultList()
                        .size());
        assertEquals(
                1,
                em.createQuery(unionQuery("b3"))
                        .setFirstResult(2)
                        .getResultList()
                        .size());
        // a range wider than the result set is a no-op
        assertEquals(
                3,
                em.createQuery(unionQuery("b4"))
                        .setMaxResults(10)
                        .getResultList()
                        .size());

        // INTERSECT, 2 rows - same query as testIntersectProjection.
        assertEquals(
                1,
                em.createQuery(intersectQuery("c1"))
                        .setMaxResults(1)
                        .getResultList()
                        .size());
        assertEquals(
                1,
                em.createQuery(intersectQuery("c2"))
                        .setFirstResult(1)
                        .getResultList()
                        .size());
        assertEquals(
                0,
                em.createQuery(intersectQuery("c3"))
                        .setFirstResult(2)
                        .getResultList()
                        .size());

        // EXCEPT, 2 rows - same query as testExceptProjection.
        assertEquals(
                1,
                em.createQuery(exceptQuery("d1"))
                        .setMaxResults(1)
                        .getResultList()
                        .size());
        assertEquals(
                1,
                em.createQuery(exceptQuery("d2"))
                        .setFirstResult(1)
                        .getResultList()
                        .size());
        assertEquals(
                0,
                em.createQuery(exceptQuery("d3"))
                        .setFirstResult(2)
                        .getResultList()
                        .size());

        // the entity, not a projection: the other provider branch.
        assertEquals(3, em.createQuery(entityUnionQuery("e1")).getResultList().size());
        assertEquals(
                2,
                em.createQuery(entityUnionQuery("e2"))
                        .setMaxResults(2)
                        .getResultList()
                        .size());
        assertEquals(
                1,
                em.createQuery(entityUnionQuery("e3"))
                        .setFirstResult(2)
                        .getResultList()
                        .size());

        endEm(em);
    }

    /**
     * OPENJPA-3091: the result of a set operation has the shape of its first
     * operand. A single projection yields its values, not Object[] rows, both
     * without and with a result type, and UNION ALL keeps its duplicates.
     */
    @Test
    void setOperatorScalarResults() {
        EntityManager em = currentEntityManager();

        List<Object> union = sorted(List.of("Seetha", expectedShannonName, "Ugo"));
        assertEquals(union, sorted(em.createQuery(unionQuery("a1")).getResultList()));
        assertEquals(
                union, sorted(em.createQuery(unionQuery("a2"), String.class).getResultList()));

        List<Object> unionAll = sorted(List.of("Seetha", expectedShannonName, "Famzy", "Seetha", expectedShannonName));
        assertEquals(unionAll, sorted(em.createQuery(unionAllQuery("b1")).getResultList()));
        assertEquals(
                unionAll,
                sorted(em.createQuery(unionAllQuery("b2"), String.class).getResultList()));

        List<Object> intersect = sorted(List.of("Seetha", expectedShannonName));
        assertEquals(intersect, sorted(em.createQuery(intersectQuery("c1")).getResultList()));
        assertEquals(
                intersect,
                sorted(em.createQuery(intersectQuery("c2"), String.class).getResultList()));

        List<Object> except = sorted(List.of("Famzy", "Shade"));
        assertEquals(except, sorted(em.createQuery(exceptQuery("d1")).getResultList()));
        assertEquals(
                except, sorted(em.createQuery(exceptQuery("d2"), String.class).getResultList()));

        endEm(em);
    }

    /**
     * OPENJPA-3091: a set operation with more than one projection yields
     * Object[] rows, also with Object[] as the result type, and a set
     * operation over aggregates yields a row for each operand rather than
     * a single result.
     */
    @Test
    void setOperatorMultiColumnAndAggregateResults() {
        EntityManager em = currentEntityManager();

        assertEquals(
                sorted(List.of("Seetha 36", expectedShannonName + " 36", "Ugo 19")),
                sorted(nameAndAge(em.createQuery(nameAndAgeUnionQuery("a"), Object[].class)
                        .getResultList())));

        String counts = "SELECT COUNT(a) FROM CompUser a WHERE a.age > 30"
                + " UNION ALL SELECT COUNT(a) FROM CompUser a WHERE a.age > 25";
        assertEquals(sorted(List.of(2L, 3L)), sorted(em.createQuery(counts).getResultList()));
        assertEquals(
                sorted(List.of(2L, 3L)),
                sorted(em.createQuery(counts, Long.class).getResultList()));

        endEm(em);
    }

    /**
     * OPENJPA-3091: executing the same set operation string again must give
     * the same result. The prepared query SQL cache re-executes a cached
     * query as a single select, so set operations are not cached.
     */
    @Test
    void setOperatorRepeatedExecution() {
        OpenJPAEntityManagerSPI em = (OpenJPAEntityManagerSPI) currentEntityManager();

        String names = unionQuery("u");
        String rows = nameAndAgeUnionQuery("u");
        String entities = entityUnionQuery("u");
        List<Object> expectedNames = sorted(List.of("Seetha", expectedShannonName, "Ugo"));
        List<Object> expectedRows = sorted(List.of("Seetha 36", expectedShannonName + " 36", "Ugo 19"));
        for (int run = 1; run <= 2; run++) {
            assertEquals(expectedNames, sorted(em.createQuery(names).getResultList()), "run " + run);
            assertEquals(
                    expectedNames, sorted(em.createQuery(names, String.class).getResultList()), "run " + run);
            assertEquals(
                    expectedRows,
                    sorted(nameAndAge(em.createQuery(rows, Object[].class).getResultList())),
                    "run " + run);
            List<Object> entityNames = new ArrayList<>();
            for (CompUser user : em.createQuery(entities, CompUser.class).getResultList()) {
                entityNames.add(user.getName());
            }
            assertEquals(expectedNames, sorted(entityNames), "run " + run);
        }

        PreparedQueryCache cache = em.getConfiguration().getQuerySQLCacheInstance();
        assertNotNull(cache, "the prepared query SQL cache is in use");
        String single = "SELECT u.name FROM CompUser u WHERE u.age > 30";
        em.createQuery(single).getResultList();
        em.createQuery(single).getResultList();
        assertNotNull(cache.get(single), "a query without a set operation is cached");
        assertNull(cache.get(names));
        assertNull(cache.get(rows));
        assertNull(cache.get(entities));

        endEm(em);
    }

    /**
     * OPENJPA-3091: a set operation whose operands use a constructor
     * expression yields instances of the constructed class (JPA 3.2 section
     * 4.2.1), also when the constructor is one of several selections.
     */
    @Test
    void setOperatorConstructorResults() {
        EntityManager em = currentEntityManager();

        String dto = NameAndAge.class.getName();
        String constructed = "SELECT NEW " + dto + "(a.name, a.age) FROM CompUser a WHERE a.age > 30"
                + " UNION SELECT NEW " + dto + "(a.name, a.age) FROM CompUser a WHERE a.name = 'Ugo'";
        List<Object> expected = sorted(List.of("Seetha 36", expectedShannonName + " 36", "Ugo 19"));
        String mixed = "SELECT NEW " + dto + "(a.name, a.age), a.age FROM CompUser a WHERE a.age > 30"
                + " UNION SELECT NEW " + dto + "(a.name, a.age), a.age FROM CompUser a WHERE a.name = 'Ugo'";
        List<Object> expectedMixed = sorted(List.of("Seetha 36 36", expectedShannonName + " 36 36", "Ugo 19 19"));
        for (int run = 1; run <= 2; run++) {
            assertEquals(expected, constructed(em.createQuery(constructed).getResultList()), "run " + run);
            assertEquals(
                    expected,
                    constructed(em.createQuery(constructed, NameAndAge.class).getResultList()),
                    "run " + run);
            List<Object> rows = new ArrayList<>();
            for (Object[] row : em.createQuery(mixed, Object[].class).getResultList()) {
                assertEquals(2, row.length);
                assertInstanceOf(NameAndAge.class, row[0]);
                rows.add(row[0] + " " + row[1]);
            }
            assertEquals(expectedMixed, sorted(rows), "run " + run);
        }

        endEm(em);
    }

    /**
     * A UNION of name and age for "age &gt; 30" (Seetha, Shannon) and
     * "name = 'Ugo'", i.e. 3 rows, using the given identification variable.
     */
    private String nameAndAgeUnionQuery(String var) {
        return "SELECT " + var + ".name, " + var + ".age FROM CompUser " + var
                + " WHERE " + var + ".age > 30"
                + " UNION SELECT " + var + ".name, " + var + ".age FROM CompUser " + var
                + " WHERE " + var + ".name = 'Ugo'";
    }

    private static List<Object> constructed(List<?> results) {
        List<Object> result = new ArrayList<>();
        for (Object o : results) {
            assertInstanceOf(NameAndAge.class, o);
            result.add(o.toString());
        }
        return sorted(result);
    }

    private static List<Object> nameAndAge(List<Object[]> rows) {
        List<Object> result = new ArrayList<>();
        for (Object[] row : rows) {
            assertEquals(2, row.length);
            result.add(row[0] + " " + row[1]);
        }
        return result;
    }

    /**
     * The given results in a defined order, since a set operation does not
     * define one. The elements themselves are kept, so that a comparison
     * with expected values also checks their type.
     */
    private static List<Object> sorted(List<?> results) {
        List<Object> result = new ArrayList<>(results);
        result.sort(Comparator.comparing(String::valueOf));
        return result;
    }

    @Test
    void scalarOrderBy() {
        EntityManager em = currentEntityManager();

        // JPA 3.2: scalar expressions in ORDER BY
        String query = "SELECT u.name FROM CompUser u" + " ORDER BY LENGTH(u.name) DESC";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        assertEquals(6, result.size());

        // Verify ordering: longest names first
        int prevLen = Integer.MAX_VALUE;
        for (Object o : result) {
            String name;
            if (o instanceof Object[]) {
                name = String.valueOf(((Object[]) o)[0]);
            } else {
                name = String.valueOf(o);
            }
            assertTrue(
                    name.length() <= prevLen,
                    "Expected descending length order but '"
                            + name + "' (len=" + name.length()
                            + ") came after length " + prevLen);
            prevLen = name.length();
        }

        endEm(em);
    }

    @Test
    void optionalSelectClause() {
        EntityManager em = currentEntityManager();

        // JPA 3.2: SELECT clause is optional, defaults to SELECT this
        String query = "FROM CompUser u WHERE u.age > 30";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        // Seetha(36), Shannon(36)
        assertEquals(2, result.size());
        assertInstanceOf(CompUser.class, result.get(0));

        endEm(em);
    }

    @Test
    void optionalIdentificationVariable() {
        EntityManager em = currentEntityManager();

        // JPA 3.2: identification variable is optional,
        // implicit "this" variable is available
        String query = "SELECT this FROM CompUser" + " WHERE this.age > 30";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        // Seetha(36), Shannon(36)
        assertEquals(2, result.size());
        assertInstanceOf(CompUser.class, result.get(0));

        endEm(em);
    }

    @Test
    void optionalSelectAndIdentificationVariable() {
        EntityManager em = currentEntityManager();

        // JPA 3.2: both SELECT clause and identification
        // variable are optional
        String query = "FROM CompUser WHERE this.age > 30";
        List result = em.createQuery(query).getResultList();

        assertNotNull(result);
        // Seetha(36), Shannon(36)
        assertEquals(2, result.size());
        assertInstanceOf(CompUser.class, result.get(0));

        endEm(em);
    }

    public CompUser createUser(String name, String cName, Address add, int age, boolean isMale) {
        CompUser user = null;
        if (isMale) {
            user = new MaleUser();
            user.setName(name);
            user.setComputerName(cName);
            user.setAddress(add);
            user.setAge(age);
            user.setNameAsLob(name);
        } else {
            user = new FemaleUser();
            user.setName(name);
            user.setComputerName(cName);
            user.setAddress(add);
            user.setAge(age);
            user.setNameAsLob(name);
        }
        return user;
    }
}
