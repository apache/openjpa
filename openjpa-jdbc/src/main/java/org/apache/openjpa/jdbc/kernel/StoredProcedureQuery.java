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
package org.apache.openjpa.jdbc.kernel;

import static java.util.Arrays.asList;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.openjpa.jdbc.meta.MappingRepository;
import org.apache.openjpa.jdbc.meta.QueryResultMapping;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.StoredProcedure;
import org.apache.openjpa.kernel.AbstractStoreQuery;
import org.apache.openjpa.kernel.QueryContext;
import org.apache.openjpa.kernel.QueryOperations;
import org.apache.openjpa.kernel.StoreQuery;
import org.apache.openjpa.lib.rop.ResultObjectProvider;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.MultiQueryMetaData;
import org.apache.openjpa.meta.QueryMetaData;
import org.apache.openjpa.util.InternalException;

/**
 * Executes a stored procedure.
 *
 * @author ppoddar
 *
 */
public class StoredProcedureQuery extends AbstractStoreQuery {
    private static final long serialVersionUID = 1L;

    private static final Object[] NO_PARAM = new Object[0];

    JDBCStore _store;
    StoredProcedure _proc;
    private MultiQueryMetaData _meta;

    public StoredProcedureQuery(JDBCStore store) {
        _store = store;
    }

    public int getOperation() {
        return QueryOperations.OP_SELECT;
    }

    public StoredProcedure getProcedure() {
        return _proc;
    }

    public DBDictionary getDictionary() {
        return _store.getDBDictionary();
    }

    @Override
    public boolean setQuery(Object meta) {
        if (meta == null || meta instanceof MultiQueryMetaData) {
            _meta = (MultiQueryMetaData) meta;
            return true;
        } else {
            throw new InternalException("Unknown " + meta);
        }
    }

    @Override
    public Executor newDataStoreExecutor(ClassMetaData meta, boolean subclasses) {
        List<QueryResultMapping> mappings = null;
        List<Class<?>> classes = null;
        if (_meta != null) {
            List<QueryMetaData> parts = _meta.getComponents();
            if (parts != null && !parts.isEmpty()) {
                mappings = new ArrayList<>();
                classes = new ArrayList<>();
                MappingRepository repos = _store.getConfiguration().getMappingRepositoryInstance();
                for (QueryMetaData part : parts) {
                    String mappingName = part.getResultSetMappingName();
                    if (mappingName != null) {
                        QueryResultMapping mapping =
                                repos.getQueryResultMapping(ctx.getResultMappingScope(), mappingName, null, true);
                        if (mapping != null) {
                            mappings.add(mapping);
                        }
                    }
                    if (part.getResultType() != null) {
                        classes.add(part.getResultType());
                    }
                }
            }
        }
        return new StoredProcedureQueryExecutor(this, mappings, classes);
    }

    @Override
    public boolean supportsParameterDeclarations() {
        return false;
    }

    @Override
    public boolean supportsDataStoreExecution() {
        return true;
    }

    @Override
    public boolean requiresCandidateType() {
        return false;
    }

    @Override
    public boolean requiresParameterDeclarations() {
        return false;
    }

    public class StoredProcedureQueryExecutor extends AbstractExecutor {
        private final List<Class<?>> _resultClasses;
        private final List<QueryResultMapping> _resultMappings;

        public StoredProcedureQueryExecutor(
                StoredProcedureQuery q, List<QueryResultMapping> resultMapping, List<Class<?>> classes) {
            QueryContext ctx = q.getContext();
            _resultMappings = resultMapping;
            _resultClasses = classes;
            // Look for the named Stored Procedure in the database
            String procName = ctx.getQueryString();
            _proc = getStoredProcedure(_store.getConnection(), _store.getDBDictionary(), procName);
            if (_proc == null) {
                throw new RuntimeException("Can not find stored procedure " + procName);
            }
        }

        StoredProcedure getStoredProcedure(Connection conn, DBDictionary dict, String procedureName) {
            try {
                StoredProcedure sp = dict.getStoredProcedure(conn.getMetaData(), null, null, procedureName);
                if (sp != null) {
                    return sp;
                }
            } catch (SQLException ex) {
                throw new RuntimeException(ex);
            } finally {
                try {
                    conn.close();
                } catch (SQLException ex) {

                }
            }
            throw new RuntimeException("Procedure [" + procedureName + "] not found");
        }

        @Override
        public ResultObjectProvider executeQuery(StoreQuery q, Object[] params, Range range) {
            Connection conn = null;
            CallableStatement stmnt = null;
            boolean resetAutoCommit = false;
            try {
                DBDictionary dict = _store.getDBDictionary();
                // inside a transaction, run the procedure on the connection of the datastore
                // transaction, as native and bulk updates do, so that commit and rollback apply to it
                if (_store.getContext().isActive()) {
                    _store.getContext().beginStore();
                }
                conn = _store.getConnection();

                // PostgreSQL requires auto-commit off for procedures
                // that return REF_CURSOR (cursor lives within transaction)
                if (conn.getAutoCommit() && _proc.getOutColumns().length > 0) {
                    conn.setAutoCommit(false);
                    resetAutoCommit = true;
                }

                stmnt = conn.prepareCall(dict.getStoredProcedureCallSQL(_proc));

                final StoredProcedureQuery spq = (StoredProcedureQuery) q;
                // no parameter values at all: leave the (un)binding to the driver
                final boolean bind = params != null && params.length > 0;
                for (Column c : spq.getProcedure().getInColumns()) {
                    if (bind) {
                        dict.setUnknown(stmnt, c.getIndex() + 1, params[c.getIndex()], c);
                    }
                }
                for (Column c : spq.getProcedure().getInOutColumns()) {
                    final int index = c.getIndex() + 1;
                    stmnt.registerOutParameter(index, c.getType());
                    if (bind) {
                        dict.setUnknown(stmnt, index, params[index - 1], c);
                    }
                }
                for (Column c : spq.getProcedure().getOutColumns()) {
                    stmnt.registerOutParameter(c.getIndex() + 1, c.getType());
                }

                // Collect OUT parameter positions for REF_CURSOR handling
                Column[] outCols = spq.getProcedure().getOutColumns();
                int[] cursorPositions = null;
                if (outCols.length > 0) {
                    cursorPositions = new int[outCols.length];
                    for (int i = 0; i < outCols.length; i++) {
                        cursorPositions[i] = outCols[i].getIndex() + 1;
                    }
                }

                JDBCFetchConfiguration fetch =
                        (JDBCFetchConfiguration) q.getContext().getFetchConfiguration();
                XROP rop = new XROP(_resultMappings, _resultClasses, _store, fetch, stmnt);
                if (cursorPositions != null) {
                    rop.setCursorOutParams(cursorPositions);
                }
                // A REF_CURSOR is only valid inside the transaction opened above, hence the
                // connection is owned by the provider and released when the provider is closed.
                rop.setConnection(conn, resetAutoCommit);
                rop.open();
                return rop;
            } catch (Exception e) {
                free(conn, stmnt, resetAutoCommit);
                throw new RuntimeException(e);
            }
        }

        /**
         * Releases the resources of a failed execution, restoring the auto-commit state
         * if it had been switched off for a procedure returning a REF_CURSOR.
         */
        void free(Connection conn, CallableStatement stmnt, boolean resetAutoCommit) {
            if (stmnt != null) {
                try {
                    stmnt.close();
                } catch (SQLException ex) {

                }
            }
            if (conn == null) {
                return;
            }
            try {
                if (resetAutoCommit) {
                    conn.rollback();
                    conn.setAutoCommit(true);
                }
            } catch (SQLException ex) {

            } finally {
                try {
                    conn.close();
                } catch (SQLException ex) {

                }
            }
        }

        @Override
        public Object[] toParameterArray(StoreQuery q, Map<?, ?> userParams) {
            if (userParams == null || userParams.isEmpty()) {
                return NO_PARAM;
            }
            StoredProcedureQuery storedProcedureQuery = (StoredProcedureQuery) q;
            Column[] inCols = storedProcedureQuery.getProcedure().getInColumns();
            Column[] inOutCols = storedProcedureQuery.getProcedure().getInOutColumns();
            if (inCols.length + inOutCols.length == 0) {
                return NO_PARAM;
            }
            // the values are indexed by the parameter position, OUT parameters leave a gap
            int paramCount = 0;
            for (final Column[] columns : asList(inCols, inOutCols)) {
                for (Column c : columns) {
                    paramCount = Math.max(paramCount, c.getIndex() + 1);
                }
            }
            Object[] array = new Object[paramCount];
            for (final Column[] columns : asList(inCols, inOutCols)) {
                for (Column c : columns) {
                    // Try by name first, then by 1-based position (matching user's declaration).
                    // An explicit null binding wins over a lookup by position.
                    String name = c.getIdentifier().getName();
                    Object val = null;
                    if (userParams.containsKey(name)) {
                        val = userParams.get(name);
                    } else if (userParams.containsKey(c.getIndex() + 1)) {
                        val = userParams.get(c.getIndex() + 1);
                    } else if (userParams.containsKey(c.getIndex())) {
                        val = userParams.get(c.getIndex());
                    }
                    array[c.getIndex()] = val;
                }
            }
            return array;
        }
    }
}
