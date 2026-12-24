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

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.meta.ClassMetaData;

/**
 * Compares two values.
 *
 * @author Abe White
 */
class EqualExpression extends CompareEqualExpression {

    private static final long serialVersionUID = 1L;

    /**
     * Constructor. Supply values to compare.
     */
    public EqualExpression(Val val1, Val val2) {
        super(val1, val2);
    }

    @Override
    public void appendTo(
            Select sel, ExpContext ctx, BinaryOpExpState bstate, SQLBuffer buf, boolean val1Null, boolean val2Null) {
        if (val1Null && val2Null) {
            buf.append("1 = 1");
        } else if (val1Null || val2Null) {
            Val val = (val1Null) ? getValue2() : getValue1();
            ExpState state = (val1Null) ? bstate.state2 : bstate.state1;
            if (!isDirectComparison()) {
                int len = val.length(sel, ctx, state);
                for (int i = 0; i < len; i++) {
                    if (i > 0) {
                        buf.append(" AND ");
                    }
                    val.appendTo(sel, ctx, state, buf, i);
                    buf.append(" IS ").appendValue(null);
                }
            } else {
                val.appendIsNull(sel, ctx, state, buf);
            }
        } else {
            Val val1 = getValue1();
            Val val2 = getValue2();
            if (val1.length(sel, ctx, bstate.state1) == 1 && val2.length(sel, ctx, bstate.state2) == 1) {
                ctx.store
                        .getDBDictionary()
                        .comparison(
                                buf,
                                "=",
                                new FilterValueImpl(sel, ctx, bstate.state1, val1),
                                new FilterValueImpl(sel, ctx, bstate.state2, val2));
            } else {
                int lenVal1 = val1.length(sel, ctx, bstate.state1);
                int lenVal2 = val2.length(sel, ctx, bstate.state2);
                int len = java.lang.Math.min(lenVal1, lenVal2);

                // OPENJPA-2631: Detect and handle slightly differently the
                // case where a composite PK is in use. When an equals comparison
                // is created by CriteriaBuilder, and the comparison is done against
                // an entity with a composite PK, 'val2' can be either a:
                // 1) Lit - in this case a Lit is hard coded to return a length of 1.
                // 2) Param - in this case the metadata is null so length will return 1.
                // Given this, first look to see if lenVal1 is greater than lenVal2.
                if (lenVal1 > lenVal2 && comparesAllColumns(val1.getMetaData(), lenVal1)) {
                    // If here, val1 holds all the columns of the compared value
                    // (for example all the PK columns of an entity with a composite
                    // PK). Use this length in order to create an equal expression
                    // with the right number of 'AND' statements.
                    len = lenVal1;
                }

                for (int i = 0; i < len; i++) {
                    if (i > 0) {
                        buf.append(" AND ");
                    }

                    val1.appendTo(sel, ctx, bstate.state1, buf, i);
                    buf.append(" = ");
                    val2.appendTo(sel, ctx, bstate.state2, buf, i);
                }
            }
        }
    }

    /**
     * Whether all the given number of columns of a value with the given
     * metadata must be compared (OPENJPA-2631, OPENJPA-2931). This is the
     * case for an embedded value, and for an entity whose primary key is
     * embedded or a basic value, or whose primary key columns, possibly
     * derived from a relation, are exactly the given columns.
     */
    private static boolean comparesAllColumns(ClassMetaData meta, int len) {
        if (!(meta instanceof ClassMapping cm)) {
            return false;
        }
        if (cm.getEmbeddingMetaData() != null || cm.isEmbeddedOnly()) {
            return true;
        }
        FieldMapping[] fmsPK = cm.getPrimaryKeyFieldMappings();
        if (fmsPK.length > 0 && fmsPK[0].isEmbedded()) {
            return true;
        }
        return cm.getPrimaryKeyColumns().length == len;
    }
}
