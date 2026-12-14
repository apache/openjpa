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

import java.util.BitSet;

/**
 * A condition that goes to the ON clause of an outer join instead of the
 * WHERE clause, such as the ON condition of a JPQL LEFT JOIN. It is added
 * to the outer join that brings the table of the variable into the FROM
 * clause.
 *
 * @see Select#joinCondition
 */
public class JoinCondition {

    private final BitSet _aliases;
    private final BitSet _varAliases;
    private final int _varAlias;
    private final boolean _joinTable;
    private SQLBuffer _sql = null;

    JoinCondition(BitSet aliases, BitSet varAliases, int varAlias,
        boolean joinTable) {
        _aliases = aliases;
        _varAliases = varAliases;
        _varAlias = varAlias;
        _joinTable = joinTable;
    }

    /**
     * The SQL of the condition, or null if it has not been set.
     */
    public SQLBuffer getSQL() {
        return _sql;
    }

    /**
     * Set the SQL of the condition.
     */
    public void setSQL(SQLBuffer sql) {
        _sql = sql;
    }

    /**
     * The indexes of the table aliases the condition uses.
     */
    BitSet getAliases() {
        return _aliases;
    }

    /**
     * The indexes of the table aliases the joins to the variable bring
     * into the FROM clause.
     */
    BitSet getVarAliases() {
        return _varAliases;
    }

    /**
     * The index of the table alias of the variable, or -1 if not known.
     * The outer join that brings it into the FROM clause takes the
     * condition.
     */
    int getVarAlias() {
        return _varAlias;
    }

    /**
     * Whether the joined relation goes through a join table, so that the
     * join table and the related table form one outer join.
     */
    boolean isJoinTable() {
        return _joinTable;
    }

    /**
     * Return a copy of this condition with its own SQL buffer.
     */
    JoinCondition copy() {
        JoinCondition copy = new JoinCondition(_aliases, _varAliases,
            _varAlias, _joinTable);
        if (_sql != null) {
            copy._sql = new SQLBuffer(_sql);
        }
        return copy;
    }
}
