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

import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Calendar;

import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.Raw;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.kernel.Filters;
import org.apache.openjpa.kernel.QueryHints;
import org.apache.openjpa.kernel.StateManagerImpl;
import org.apache.openjpa.kernel.exps.Literal;

/**
 * A literal value in a filter.
 *
 * @author Abe White
 */
public class Lit extends Const implements Literal {
    private static final long serialVersionUID = 1L;
    private Object _val;
    private int _ptype;
    private boolean _isRaw;

    /**
     * Constructor. Supply literal value.
     */
    public Lit(Object val, int ptype) {
        _val = val;
        _ptype = ptype;
        _isRaw = _ptype == Literal.TYPE_DATE || _ptype == Literal.TYPE_TIME || _ptype == Literal.TYPE_TIMESTAMP;
    }

    @Override
    public Class getType() {
        if (_val == null) {
            return Object.class;
        }
        return _val.getClass();
    }

    @Override
    public void setImplicitType(Class type) {
        _val = Filters.convert(_val, type);
    }

    @Override
    public int getParseType() {
        return _ptype;
    }

    @Override
    public Object getValue() {
        return _val;
    }

    @Override
    public void setValue(Object val) {
        _val = val;
    }

    @Override
    public Object getValue(Object[] params) {
        return getValue();
    }

    public boolean isRaw() {
        return _isRaw;
    }

    public void setRaw(boolean isRaw) {
        _isRaw = isRaw;
    }

    @Override
    public ExpState initialize(Select sel, ExpContext ctx, int flags) {
        return new LitExpState();
    }

    /**
     * Expression state.
     */
    private static class LitExpState extends ConstExpState {
        public Object sqlValue;
        public int otherLength;
    }

    @Override
    public void calculateValue(Select sel, ExpContext ctx, ExpState state, Val other, ExpState otherState) {
        super.calculateValue(sel, ctx, state, other, otherState);
        LitExpState lstate = (LitExpState) state;
        if (other != null) {
            lstate.sqlValue = other.toDataStoreValue(sel, ctx, otherState, _val);
            lstate.otherLength = other.length(sel, ctx, otherState);
        } else {
            lstate.sqlValue = _val;
        }
    }

    @Override
    public void appendTo(Select sel, ExpContext ctx, ExpState state, SQLBuffer sql, int index) {
        LitExpState lstate = (LitExpState) state;
        if (lstate.otherLength > 1) {
            sql.appendValue(((Object[]) lstate.sqlValue)[index], lstate.getColumn(index));
            // OPENJPA-2631:  Return so as not to go into sql.appendValue a second time below.
            return;
        }
        if (_isRaw) {
            int parseType = getParseType();
            switch (parseType) {
                case Literal.TYPE_SQ_STRING:
                case Literal.TYPE_STRING:
                    lstate.sqlValue = toRawString(ctx, _val, lstate.sqlValue);
                    break;
                case Literal.TYPE_BOOLEAN:
                    Boolean boolVal = (Boolean) _val;
                    Object dbRepresentation = ctx.store
                            .getDBDictionary()
                            .getBooleanRepresentation()
                            .getRepresentation(boolVal);
                    if (dbRepresentation instanceof String) {
                        lstate.sqlValue = new Raw("'" + dbRepresentation.toString() + "'");
                    } else if (dbRepresentation instanceof Boolean || dbRepresentation instanceof Integer) {
                        lstate.sqlValue = new Raw(dbRepresentation.toString());
                    } else {
                        // continue without Raw
                        lstate.sqlValue = _val;
                    }
                    break;
                case Literal.TYPE_ENUM:
                    if (lstate.sqlValue instanceof Integer) {
                        lstate.sqlValue = new Raw(lstate.sqlValue.toString());
                    } else {
                        lstate.sqlValue = toRawString(ctx, lstate.sqlValue, lstate.sqlValue);
                    }
                    break;
                case Literal.TYPE_DATE:
                case Literal.TYPE_TIME:
                case Literal.TYPE_TIMESTAMP:
                    lstate.sqlValue = new Raw(
                            ctx.store.getDBDictionary().toJDBCEscapedDateTimeLiteral(_val.toString(), parseType));
                    break;
                case Literal.TYPE_NUMBER:
                    lstate.sqlValue = new Raw(_val.toString());
                    break;
                default:
                    // OPENJPA-2935: only values with a known literal form are written into the
                    // SQL text, the toString() of any other value is not valid SQL
                    if (_val instanceof String) {
                        lstate.sqlValue = toRawString(ctx, _val, lstate.sqlValue);
                    } else if (_val instanceof Number) {
                        lstate.sqlValue = new Raw(_val.toString());
                    } else {
                        // a date-time literal renders the same in the select list, ORDER BY and
                        // GROUP BY and has a known type, unlike a parameter; other values are bound
                        Raw temporal = toDateTimeLiteral(ctx, lstate.getColumn(index), _val);
                        if (temporal != null) {
                            lstate.sqlValue = temporal;
                        }
                    }
                    break;
            }
        }
        Object useLiteral = ctx.fetch.getHint(QueryHints.HINT_USE_LITERAL_IN_SQL);
        boolean useParamToken = useLiteral != null ? !(Boolean) useLiteral : true;
        sql.appendValue(lstate.sqlValue, lstate.getColumn(index), null, useParamToken);
    }

    /**
     * Return the given value as a raw string literal of the dictionary, or
     * the given SQL value if the dictionary cannot write the value as a
     * literal, so that it is bound as a parameter.
     */
    private static Object toRawString(ExpContext ctx, Object val, Object sqlValue) {
        String literal = ctx.store.getDBDictionary().toStringLiteral(String.valueOf(val));
        return literal == null ? sqlValue : new Raw(literal);
    }

    /**
     * Return the given date, time or timestamp value as a JDBC escaped date-time literal of the
     * dictionary, converted to the JDBC type the same way as when it is bound as a parameter,
     * or null if the value has no such literal form.
     */
    private static Raw toDateTimeLiteral(ExpContext ctx, Column col, Object val) {
        DBDictionary dict = ctx.store.getDBDictionary();
        if (val instanceof java.sql.Date || val instanceof LocalDate) {
            Date date = val instanceof LocalDate ld ? Date.valueOf(ld) : (Date) val;
            return new Raw(dict.toJDBCEscapedDateTimeLiteral("{d '" + date + "'}", Literal.TYPE_DATE));
        }
        if (val instanceof Time || val instanceof LocalTime) {
            Time time = val instanceof LocalTime lt ? Time.valueOf(lt) : (Time) val;
            return new Raw(dict.toJDBCEscapedDateTimeLiteral("{t '" + time + "'}", Literal.TYPE_TIME));
        }
        Timestamp ts;
        if (val instanceof Timestamp t) {
            ts = t;
        } else if (val instanceof java.util.Date d) {
            ts = new Timestamp(d.getTime());
        } else if (val instanceof Calendar c) {
            ts = new Timestamp(c.getTimeInMillis());
        } else if (val instanceof LocalDateTime ldt) {
            ts = Timestamp.valueOf(ldt);
        } else {
            return null;
        }
        ts = StateManagerImpl.roundTimestamp(ts, dict.getTimestampPrecision(col));
        return new Raw(dict.toJDBCEscapedDateTimeLiteral("{ts '" + ts + "'}", Literal.TYPE_TIMESTAMP));
    }
}
