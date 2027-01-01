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
package org.apache.openjpa.persistence.relations;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import org.apache.openjpa.jdbc.kernel.JDBCFetchConfiguration;
import org.apache.openjpa.jdbc.kernel.JDBCStore;
import org.apache.openjpa.jdbc.meta.strats.RelationFieldStrategy;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.kernel.OpenJPAStateManager;
import org.apache.openjpa.persistence.jdbc.EagerFetchMode;
import org.apache.openjpa.persistence.jdbc.FetchMode;
import org.apache.openjpa.persistence.jdbc.Strategy;

/**
 * Entity with a lazy relation whose strategy always needs the select of the primary row.
 */
@Entity
public class PrimarySelectRelation {

    @Id
    private int id;

    @ManyToOne(fetch = FetchType.LAZY)
    @EagerFetchMode(FetchMode.NONE)
    @Strategy("org.apache.openjpa.persistence.relations.PrimarySelectRelation$PrimarySelectStrategy")
    private TblParent parent;

    protected PrimarySelectRelation() {}

    public PrimarySelectRelation(int id, TblParent parent) {
        this.id = id;
        this.parent = parent;
    }

    public TblParent getParent() {
        return parent;
    }

    public static class PrimarySelectStrategy extends RelationFieldStrategy {

        private static final long serialVersionUID = 1L;

        @Override
        public int select(
                Select sel, OpenJPAStateManager sm, JDBCStore store, JDBCFetchConfiguration fetch, int eagerMode) {
            sel.select(field.getColumns(), field.join(sel));
            return 1;
        }
    }
}
