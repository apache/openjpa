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

import java.sql.Types;

import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.meta.JavaTypes;

/**
 * Average.
 *
 * @author Abe White
 */
class Avg extends NullableAggregateUnaryOp { // OPENJPA-1794
    private static final long serialVersionUID = 1L;

    /**
     * Constructor. Provide the value to operate on.
     */
    public Avg(Val val) {
        super(val);
    }

    @Override
    protected String getOperator() {
        return "AVG";
    }

    /**
     * AVG returns a Double, whatever the type of its argument.
     */
    @Override
    protected Class getType(Class c) {
        return Double.class;
    }

    @Override
    public boolean isAggregate() {
        return true;
    }

    @Override
    public void appendTo(Select sel, ExpContext ctx, ExpState state, SQLBuffer sql, int index) {
        DBDictionary dict = ctx.store.getDBDictionary();
        Val val = getValue();
        boolean distinct = val instanceof Distinct;
        if (distinct) {
            val = ((Distinct) val).getValue();
        }
        if (!dict.requiresCastForAverage || !isIntegral(val, state)) {
            super.appendTo(sel, ctx, state, sql, index);
            return;
        }

        // the database would return the average of an integral value with
        // the type of the value, so average the value as a DOUBLE instead
        SQLBuffer operand = new SQLBuffer(dict);
        val.appendTo(sel, ctx, state, operand, 0);
        sql.append(getOperator()).append("(");
        if (distinct) {
            sql.append("DISTINCT ");
        }
        dict.appendCast(sql, operand, Types.DOUBLE);
        sql.append(")");
    }

    /**
     * Return whether the given value holds integral values only. The column
     * of a path decides, as the type of a path can be changed by a cast in a
     * criteria query, which does not change the SQL.
     */
    private static boolean isIntegral(Val val, ExpState state) {
        if (val instanceof PCPath path) {
            Column[] cols = path.getColumns(state);
            if (cols.length == 1) {
                switch (cols[0].getType()) {
                    case Types.TINYINT:
                    case Types.SMALLINT:
                    case Types.INTEGER:
                    case Types.BIGINT:
                        return true;
                    default:
                        break;
                }
            }
        }
        Class<?> type = val.getType();
        if (type == null) {
            return false;
        }
        switch (JavaTypes.getTypeCode(type)) {
            case JavaTypes.BYTE:
            case JavaTypes.BYTE_OBJ:
            case JavaTypes.SHORT:
            case JavaTypes.SHORT_OBJ:
            case JavaTypes.INT:
            case JavaTypes.INT_OBJ:
            case JavaTypes.LONG:
            case JavaTypes.LONG_OBJ:
            case JavaTypes.BIGINTEGER:
                return true;
            default:
                return false;
        }
    }
}
