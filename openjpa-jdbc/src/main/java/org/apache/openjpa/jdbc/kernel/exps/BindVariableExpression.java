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
import org.apache.openjpa.jdbc.meta.Discriminator;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.kernel.exps.ExpressionVisitor;
import org.apache.openjpa.meta.ClassMetaData;

/**
 * Binds a variable to a value. Typically, the {@link #initialize} and
 * {@link #getJoins} methods of this expression are not called. They are
 * only called if the variable being bound is otherwise unused in the filter,
 * in which case we must at least make the joins to the variable because the
 * act of binding a variable should at least guarantee that an instance
 * represting the variable could exist (i.e. the binding collection is not
 * empty).
 *
 * @author Abe White
 */
class BindVariableExpression
    extends EmptyExpression {

    
    private static final long serialVersionUID = 1L;
    private final Variable _var;

    /**
     * Constructor. Supply values.
     */
    public BindVariableExpression(Variable var, PCPath val, boolean key) {
        if (key)
            val.getKey();
        var.setPCPath(val);
        _var = var;
    }

    public Variable getVariable() {
        return _var;
    }

    @Override
    public ExpState initialize(Select sel, ExpContext ctx, Map contains) {
        return _var.initialize(sel, ctx, 0);
    }

    /**
     * Returns true if this variable was narrowed via TREAT to a subclass
     * and needs a discriminator condition.
     */
    boolean hasTreatDiscriminator() {
        // the ON condition of an outer join takes the discriminator condition
        return !_var.hasJoinCondition() && hasTreatDiscriminator(_var);
    }

    /**
     * Returns true if the given variable was narrowed via TREAT to a
     * subclass and needs a discriminator condition.
     */
    static boolean hasTreatDiscriminator(Variable var) {
        ClassMetaData varMeta = var.getMetaData();
        if (varMeta instanceof ClassMapping varMapping) {
            ClassMapping sup = varMapping;
            while (sup.getMappedPCSuperclassMapping() != null) {
                sup = sup.getMappedPCSuperclassMapping();
            }
            if (sup != varMapping) {
                Discriminator disc = sup.getDiscriminator();
                if (disc != null) {
                    Column[] cols = disc.getColumns();
                    return cols != null && cols.length > 0
                        && varMapping.getDiscriminator() != null
                        && varMapping.getDiscriminator()
                            .hasClassConditions(varMapping, true);
                }
            }
        }
        return false;
    }

    /**
     * Appends the discriminator condition for TREAT-narrowed variables.
     * The condition matches the treated class and all of its subclasses.
     */
    void appendTreatDiscriminator(Select sel, ExpContext ctx, ExpState state,
        SQLBuffer buf) {
        appendTreatDiscriminator(_var, sel, ctx, state, buf);
    }

    /**
     * Appends the discriminator condition for the given TREAT-narrowed
     * variable.
     */
    static void appendTreatDiscriminator(Variable var, Select sel,
        ExpContext ctx, ExpState state, SQLBuffer buf) {
        ClassMapping varMapping = (ClassMapping) var.getMetaData();
        Discriminator disc = varMapping.getDiscriminator();
        ctx.store.loadSubclasses(varMapping);
        buf.append(disc.getClassConditions(sel, state.joins, varMapping,
            true));
    }

    @Override
    public void appendTo(Select sel, ExpContext ctx, ExpState state,
        SQLBuffer buf) {
        if (hasTreatDiscriminator()) {
            appendTreatDiscriminator(sel, ctx, state, buf);
        } else {
            buf.append("1 = 1");
        }
    }

    @Override
    public void selectColumns(Select sel, ExpContext ctx, ExpState state,
        boolean pks) {
    }

    @Override
    public void acceptVisit(ExpressionVisitor visitor) {
        visitor.enter(this);
        _var.acceptVisit(visitor);
        visitor.exit(this);
    }
}
