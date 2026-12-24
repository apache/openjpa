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
package org.apache.openjpa.jdbc.kernel.exps;

import java.util.Locale;
import java.util.Map;

import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.Joins;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.kernel.exps.ExpressionVisitor;
import org.apache.openjpa.kernel.exps.Parameter;
import org.apache.openjpa.lib.util.StringUtil;

/**
 * Test if a string matches a regexp.
 *
 * @author Abe White
 */
class MatchesExpression implements Exp {

    private static final long serialVersionUID = 1L;
    private final Val _val;
    private final Const _const;
    private final String _single;
    private final String _multi;
    private final String _escape;
    private final Const _escapeVal;

    /**
     * Constructor. Supply values.
     */
    public MatchesExpression(Val val, Const con, String single, String multi, String escape) {
        _val = val;
        _const = con;
        _single = single;
        _multi = multi;
        _escape = escape;
        _escapeVal = null;
    }

    /**
     * Constructor. Supply values; the escape character is given by a value
     * such as an input parameter, and is bound as a parameter of the
     * statement.
     */
    public MatchesExpression(Val val, Const con, String single, String multi, Const escape) {
        _val = val;
        _const = con;
        _single = single;
        _multi = multi;
        _escape = null;
        _escapeVal = escape;
    }

    @Override
    public ExpState initialize(Select sel, ExpContext ctx, Map contains) {
        ExpState s1 = _val.initialize(sel, ctx, 0);
        ExpState s2 = _const.initialize(sel, ctx, 0);
        if (_escapeVal == null) {
            return new BinaryOpExpState(sel.and(s1.joins, s2.joins), s1, s2);
        }
        ExpState s3 = _escapeVal.initialize(sel, ctx, 0);
        return new MatchesExpState(sel.and(sel.and(s1.joins, s2.joins), s3.joins), s1, s2, s3);
    }

    /**
     * Expression state that also holds the state of the escape value.
     */
    private static class MatchesExpState extends BinaryOpExpState {

        public final ExpState escapeState;

        public MatchesExpState(Joins joins, ExpState state1, ExpState state2, ExpState escapeState) {
            super(joins, state1, state2);
            this.escapeState = escapeState;
        }
    }

    @Override
    public void appendTo(Select sel, ExpContext ctx, ExpState state, SQLBuffer buf) {
        BinaryOpExpState bstate = (BinaryOpExpState) state;
        _val.calculateValue(sel, ctx, bstate.state1, _const, bstate.state2);
        _const.calculateValue(sel, ctx, bstate.state2, _val, bstate.state1);

        Column col = null;
        if (_val instanceof PCPath) {
            Column[] cols = ((PCPath) _val).getColumns(bstate.state1);
            if (cols.length == 1) {
                col = cols[0];
            }
        }

        Object o = _const.getValue(ctx, bstate.state2);
        if (o == null) {
            buf.append("1 <> 1");
        } else {
            // look for ignore case flag and strip it out if present
            boolean ignoreCase = false;
            String str = o.toString();
            int idx = str.indexOf("(?i)");
            if (idx != -1) {
                ignoreCase = true;
                if (idx + 4 < str.length()) {
                    str = str.substring(0, idx) + str.substring(idx + 4);
                } else {
                    str = str.substring(0, idx);
                }
                str = str.toLowerCase(Locale.ROOT);
            }

            // append target
            if (ignoreCase) {
                buf.append("LOWER(");
            }
            _val.appendTo(sel, ctx, bstate.state1, buf, 0);
            if (ignoreCase) {
                buf.append(")");
            }

            // create a DB wildcard string by replacing the
            // multi token (e.g., '.*') and the single token (e.g., ".")
            // with '%' and '.' with '_'
            str = replaceEscape(str, _multi, "%", _escape);
            str = replaceEscape(str, _single, "_", _escape);
            buf.append(" LIKE ").appendValue(str, col, _const instanceof Parameter ? (Parameter) _const : null);

            // escape out characters by using the database's escape sequence
            DBDictionary dict = ctx.store.getDBDictionary();
            if (_escapeVal != null) {
                // bind the escape character as a parameter, as a string so
                // that a char value is not stored as a number
                ExpState escapeState = ((MatchesExpState) state).escapeState;
                _escapeVal.calculateValue(sel, ctx, escapeState, null, null);
                Object escape = _escapeVal.getValue(ctx, escapeState);
                buf.append(" ESCAPE ")
                        .appendValue(
                                escape == null ? null : escape.toString(),
                                null,
                                _escapeVal instanceof Parameter ? (Parameter) _escapeVal : null);
            }
            // an empty escape character means the same as none at all; the
            // JPQL grammar accepts ESCAPE '' and some databases reject it
            else if (StringUtil.isNotEmpty(_escape)) {
                if (_escape.equals("\\")) {
                    buf.append(" ESCAPE '").append(dict.searchStringEscape).append("'");
                } else {
                    buf.append(" ESCAPE '").append(_escape.replace("'", "''")).append("'");
                }
            } else if (dict.requiresSearchStringEscapeForLike) {
                // The query gave no ESCAPE clause, so only '%' and '_' are
                // special. A database whose LIKE defaults to an escape
                // character of its own has to be told that there is none,
                // otherwise the same pattern means different things on
                // different databases (OPENJPA-3009).
                buf.append(" ESCAPE ").append(dict.searchStringNoEscape);
            }
        }
        sel.append(buf, state.joins);
    }

    /**
     * Perform a string replacement with simplistic escape handing.
     *
     * @param  str      the source string
     * @param  from     the string to find
     * @param  to       the string to replace
     * @param  escape   the string to use to escape replacement
     * @return          the replaced string
     */
    private static String replaceEscape(String str, String from, String to, String escape) {
        String[] parts = StringUtil.split(str, from, Integer.MAX_VALUE);
        StringBuilder repbuf = new StringBuilder();

        boolean same = from.equals(to);

        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                // if the previous part ended with an escape character, then
                // escape the character and remove the previous escape;
                // this doesn't support any double-escaping or other more
                // sophisticated features
                if (!same && parts[i - 1].endsWith(escape)) {
                    repbuf.setLength(repbuf.length() - 1);
                    repbuf.append(from);
                } else {
                    repbuf.append(to);
                }
            }
            repbuf.append(parts[i]);
        }
        return repbuf.toString();
    }

    @Override
    public void selectColumns(Select sel, ExpContext ctx, ExpState state, boolean pks) {
        BinaryOpExpState bstate = (BinaryOpExpState) state;
        _val.selectColumns(sel, ctx, bstate.state1, true);
        _const.selectColumns(sel, ctx, bstate.state2, true);
        if (_escapeVal != null) {
            _escapeVal.selectColumns(sel, ctx, ((MatchesExpState) state).escapeState, true);
        }
    }

    @Override
    public void acceptVisit(ExpressionVisitor visitor) {
        visitor.enter(this);
        _val.acceptVisit(visitor);
        _const.acceptVisit(visitor);
        if (_escapeVal != null) {
            _escapeVal.acceptVisit(visitor);
        }
        visitor.exit(this);
    }
}
