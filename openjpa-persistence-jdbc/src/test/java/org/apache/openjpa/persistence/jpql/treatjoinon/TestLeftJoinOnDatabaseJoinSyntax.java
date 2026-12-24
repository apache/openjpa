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
package org.apache.openjpa.persistence.jpql.treatjoinon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.DerbyDictionary;
import org.apache.openjpa.jdbc.sql.Join;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.lib.jdbc.JDBCListener;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.FilteringJDBCListener;
import org.apache.openjpa.util.UnsupportedException;
import org.junit.jupiter.api.Test;

/**
 * The ON condition of a LEFT JOIN on a database that uses its native join
 * syntax by default, as Oracle does with (+). Derby has no native outer
 * join syntax, so a dictionary that uses it fails on an outer join that is
 * not rendered with SQL-92 joins. The tests of {@link TestLeftJoinOn} run
 * with that dictionary, so a query with the ON condition of an outer join
 * has to use SQL-92 joins. Other queries keep the native syntax.
 */
class TestLeftJoinOnDatabaseJoinSyntax extends TestLeftJoinOn {

    private final List<String> _sql = new ArrayList<>();

    @Override
    protected Object[] getProperties() {
        return new Object[] {
            "openjpa.jdbc.DBDictionary",
            NativeJoinDerbyDictionary.class.getName(),
            "openjpa.jdbc.JDBCListeners",
            new JDBCListener[] {new FilteringJDBCListener(_sql)},
        };
    }

    @Override
    protected boolean isSupported(DBDictionary dict) {
        return dict instanceof DerbyDictionary;
    }

    @Test
    void leftJoinOnUsesSQL92Joins() {
        _sql.clear();
        assertEquals(
                List.of("o1 li1", "o2 null", "o3 li4", "o4 null"),
                rows("SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l" + " ON l.quantity > 5"));
        assertSQL("SELECT t0.id, t1.id FROM TORDER t0"
                + " LEFT OUTER JOIN TLINEITEM t1"
                + " ON t0.id = t1.ORDER_ID AND (t1.quantity > ?)");
    }

    @Test
    void leftJoinOnInSubqueryUsesSQL92Joins() {
        _sql.clear();
        assertEquals(
                List.of("o2", "o4"),
                rows("SELECT o.id FROM TOrder o WHERE o.id IN"
                        + " (SELECT o2.id FROM TOrder o2 LEFT JOIN o2.lineItems l"
                        + " ON l.quantity > 5 WHERE l.id IS NULL)"));
        assertSQL("SELECT t0.id FROM TORDER t0 WHERE (t0.id IN"
                + " (SELECT t1.id FROM TORDER t1 LEFT OUTER JOIN TLINEITEM t2"
                + " ON t1.id = t2.ORDER_ID AND (t2.quantity > ?)"
                + " WHERE (t2.id IS NULL AND 1 = 1)))");
    }

    /**
     * A query without the ON condition of an outer join keeps the native
     * join syntax.
     */
    @Test
    void otherQueriesKeepNativeJoins() {
        _sql.clear();
        assertEquals(
                List.of("o1 li1", "o1 li2", "o2 li3", "o3 li4"),
                rows("SELECT o.id, l.id FROM TOrder o JOIN o.lineItems l"));
        assertSQL("SELECT t0.id, t1.id FROM TORDER t0, TLINEITEM t1" + " WHERE t0.id = t1.ORDER_ID");

        // a LEFT JOIN without ON condition is rendered with the native
        // syntax, which this dictionary does not have for outer joins
        try {
            rows("SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l");
            fail("expected the native outer join to be used");
        } catch (RuntimeException e) {
            assertTrue(hasCause(e, NativeJoinDerbyDictionary.NO_OUTER_JOIN), e.toString());
        }
    }

    /**
     * With the traditional join syntax there is no outer join and no ON
     * clause, so the ON condition stays in the WHERE clause, as before.
     */
    @Test
    void traditionalJoinSyntaxKeepsConditionInWhere() {
        List<String> sql = new ArrayList<>();
        OpenJPAEntityManagerFactorySPI tradEMF = createEMF(
                TProduct.class,
                TSoftwareProduct.class,
                TLineItem.class,
                TOrder.class,
                "openjpa.jdbc.DBDictionary",
                "derby(JoinSyntax=traditional)",
                "openjpa.jdbc.JDBCListeners",
                new JDBCListener[] {new FilteringJDBCListener(sql)});
        try (EntityManager em = tradEMF.createEntityManager()) {
            assertEquals(
                    List.of("o1 li1", "o3 li4"),
                    toRows(em.createQuery(
                                    "SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l" + " ON l.quantity > 5")
                            .getResultList()));
            assertEquals(
                    List.of("o1 li1", "o3 li4"),
                    toRows(em.createQuery("SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l"
                                    + " ON l.product.name LIKE 'Software%'")
                            .getResultList()));
        } finally {
            closeEMF(tradEMF);
        }
        assertTrue(
                sql.contains("SELECT t0.id, t1.id"
                        + " FROM TORDER t0, TLINEITEM t1"
                        + " WHERE (t1.quantity > ?) AND t0.id = t1.ORDER_ID"),
                sql.toString());
        assertTrue(
                sql.contains("SELECT t0.id, t1.id"
                        + " FROM TORDER t0, TLINEITEM t1, TPRODUCT t2"
                        + " WHERE (t2.name LIKE ?) AND t0.id = t1.ORDER_ID"
                        + " AND t1.PRODUCT_ID = t2.id"),
                sql.toString());
    }

    private void assertSQL(String expected) {
        assertTrue(_sql.contains(expected), _sql.toString());
    }

    private static boolean hasCause(Throwable t, String message) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c.getMessage() != null && c.getMessage().contains(message)) {
                return true;
            }
            if (c.getCause() == c) {
                break;
            }
        }
        return false;
    }

    /**
     * A Derby dictionary that uses the native join syntax by default, like
     * the Oracle dictionary. An inner join is rendered in the WHERE clause.
     * Derby has no native outer join, so rendering one fails.
     */
    public static class NativeJoinDerbyDictionary extends DerbyDictionary {

        static final String NO_OUTER_JOIN = "Derby has no native outer join";

        public NativeJoinDerbyDictionary() {
            joinSyntax = SYNTAX_DATABASE;
        }

        @Override
        public SQLBuffer toNativeJoin(Join join) {
            if (join.getType() == Join.TYPE_OUTER) {
                throw new UnsupportedException(NO_OUTER_JOIN);
            }
            return toTraditionalJoin(join);
        }
    }
}
