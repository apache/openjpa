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

import java.util.Map;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.jdbc.meta.ValueMapping;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.jdbc.sql.JoinCondition;
import org.apache.openjpa.jdbc.sql.Joins;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.kernel.exps.ExpressionVisitor;

/**
 * The ON condition of an outer join to a variable. The condition goes to
 * the ON clause of the SQL join, so that the join keeps the rows it joins
 * to when no joined row matches. If the join to the variable is not an
 * outer join, it goes to the WHERE clause. Also the join to an entity, as in
 * the JPQL {@code JOIN Entity e ON ...}, whose condition may be null.
 */
class JoinOnExpression
    implements Exp {

    private static final long serialVersionUID = 1L;
    private final Variable _var;
    private final Exp _exp;
    private final PCPath _entityPath;
    private final boolean _outer;

    /**
     * Constructor. Supply the variable and the condition of its join.
     */
    public JoinOnExpression(Variable var, Exp exp) {
        _var = var;
        _exp = exp;
        _entityPath = null;
        _outer = true;
        _var.setJoinCondition(true);
    }

    /**
     * Constructor for the join to an entity. Supply the unbound variable, the
     * path that joins its table and the condition of the join, or null.
     */
    JoinOnExpression(Variable var, PCPath entityPath, boolean outer, Exp exp) {
        _var = var;
        _exp = exp;
        _entityPath = entityPath;
        _outer = outer;
        _var.setEntityJoin(outer);
    }

    /**
     * Whether this is the condition of an outer join.
     */
    boolean isOuter() {
        return _outer;
    }

    @Override
    public ExpState initialize(Select sel, ExpContext ctx, Map contains) {
        ExpState s1 = _entityPath == null ? _var.initialize(sel, ctx, 0)
            : _entityPath.initialize(sel, ctx, 0);
        ExpState s2 = _exp == null ? ExpState.NULL
            : _exp.initialize(sel, ctx, contains);
        JoinCondition cond = null;
        if (_outer) {
            ClassMapping rel = getRelatedMapping();
            cond = sel.joinCondition(s1.joins, s2.joins,
                rel == null ? null : rel.getTable(), isJoinTable(rel));
        }
        return new JoinOnExpState(sel.and(s1.joins, s2.joins), s1, s2, cond);
    }

    /**
     * The mapping of the declared type of the relation the variable is
     * bound to, or null if the variable is not bound to a relation.
     */
    private ClassMapping getRelatedMapping() {
        if (_entityPath != null) {
            return (ClassMapping) _var.getMetaData();
        }
        PCPath path = _var.getPCPath();
        if (path == null || !(path.last() instanceof FieldMapping)) {
            return null;
        }
        FieldMapping fm = (FieldMapping) path.last();
        ValueMapping vm = fm.isTypePC() ? fm.getValueMapping()
            : fm.getElementMapping();
        return vm.getTypeMapping();
    }

    /**
     * Whether the relation the variable is bound to goes through a join
     * table, which is neither the table of the owner nor the table of the
     * related type.
     */
    private boolean isJoinTable(ClassMapping rel) {
        if (rel == null || _entityPath != null) {
            return false;
        }
        FieldMapping fm = (FieldMapping) _var.getPCPath().last();
        Table table = fm.getTable();
        return table != null && table != rel.getTable()
            && table != fm.getDefiningMapping().getTable();
    }

    @Override
    public void appendTo(Select sel, ExpContext ctx, ExpState state,
        SQLBuffer buf) {
        JoinOnExpState jstate = (JoinOnExpState) state;
        if (jstate.cond == null) {
            appendCondition(sel, ctx, jstate, buf);
            return;
        }

        SQLBuffer sql = new SQLBuffer(ctx.store.getDBDictionary());
        appendCondition(sel, ctx, jstate, sql);
        jstate.cond.setSQL(sql);
        buf.append("1 = 1");
    }

    /**
     * Append the condition, with the discriminator condition of a TREAT
     * join or of a joined entity subclass if any.
     */
    private void appendCondition(Select sel, ExpContext ctx,
        JoinOnExpState state, SQLBuffer buf) {
        if (BindVariableExpression.hasTreatDiscriminator(_var)) {
            BindVariableExpression.appendTreatDiscriminator(_var, sel, ctx,
                state.state1, buf);
            if (_exp == null) {
                return;
            }
            buf.append(" AND ");
        } else if (_exp == null) {
            buf.append("1 = 1");
            return;
        }
        boolean or = _exp instanceof OrExpression;
        if (or) {
            buf.append("(");
        }
        _exp.appendTo(sel, ctx, state.state2, buf);
        if (or) {
            buf.append(")");
        }
    }

    @Override
    public void selectColumns(Select sel, ExpContext ctx, ExpState state,
        boolean pks) {
        if (_exp != null) {
            _exp.selectColumns(sel, ctx, ((JoinOnExpState) state).state2,
                pks);
        }
    }

    @Override
    public void acceptVisit(ExpressionVisitor visitor) {
        visitor.enter(this);
        _var.acceptVisit(visitor);
        if (_exp != null) {
            _exp.acceptVisit(visitor);
        }
        visitor.exit(this);
    }

    /**
     * Expression state with the condition that goes to the ON clause.
     */
    private static class JoinOnExpState
        extends BinaryOpExpState {

        public final JoinCondition cond;

        public JoinOnExpState(Joins joins, ExpState state1, ExpState state2,
            JoinCondition cond) {
            super(joins, state1, state2);
            this.cond = cond;
        }
    }
}
