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

import java.sql.SQLException;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.sql.Result;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.jdbc.sql.SelectExecutor;
import org.apache.openjpa.jdbc.sql.Union;
import org.apache.openjpa.util.proxy.ProxyCalendar;

/**
 * Object provider implementation wrapped around a {@link Select}.
 *
 * @author Abe White
 */
public class InstanceResultObjectProvider extends SelectResultObjectProvider {

    private final ClassMapping _mapping;
    private final boolean _skipFetchJoinRows;

    // id of the instance in the row returned last by next() when fetch join
    // rows are skipped, null otherwise
    private Object _lastOid;

    /**
     * Constructor.
     *
     * @param sel the select to execute
     * @param mapping the mapping for the base class of the result objects
     * @param store the store to delegate loading to
     * @param fetch the fetch configuration, or null for default
     */
    public InstanceResultObjectProvider(
            SelectExecutor sel, ClassMapping mapping, JDBCStore store, JDBCFetchConfiguration fetch) {
        this(sel, mapping, store, fetch, true);
    }

    /**
     * Constructor.
     *
     * @param sel the select to execute
     * @param mapping the mapping for the base class of the result objects
     * @param store the store to delegate loading to
     * @param fetch the fetch configuration, or null for default
     * @param oneRowPerInstance whether each instance is returned once when the
     * select has a to-many eager join; pass false when the select joins
     * other to-many relations itself, whose rows are results of their own
     * @since 4.3.0
     */
    public InstanceResultObjectProvider(
            SelectExecutor sel,
            ClassMapping mapping,
            JDBCStore store,
            JDBCFetchConfiguration fetch,
            boolean oneRowPerInstance) {
        super(sel, store, fetch);
        _mapping = mapping;
        _skipFetchJoinRows = oneRowPerInstance
                && hasEagerToManyJoin(sel)
                && store.getConfiguration().getCompatibilityInstance().getFetchJoinRootOnce();
    }

    private static boolean hasEagerToManyJoin(SelectExecutor sel) {
        if (sel instanceof Union union) {
            for (Select s : union.getSelects()) {
                if (s.hasEagerJoin(true)) {
                    return true;
                }
            }
            return false;
        }
        return sel instanceof Select s && s.hasEagerJoin(true);
    }

    @Override
    public void open() throws SQLException {
        _lastOid = null;
        super.open();
    }

    /**
     * Skips the remaining rows of the instance returned last when the select
     * has a to-many eager join. Loading the joined collection reads these
     * rows, but an instance whose collection is already loaded does not, and
     * would otherwise be returned once per joined row.
     */
    @Override
    public boolean next() throws SQLException {
        if (!_skipFetchJoinRows) {
            return super.next();
        }
        while (super.next()) {
            Object oid = getObjectId(getResult());
            if (oid == null || !oid.equals(_lastOid)) {
                _lastOid = oid;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean absolute(int pos) throws SQLException {
        _lastOid = null;
        return super.absolute(pos);
    }

    @Override
    public Object getResultObject() throws SQLException {
        Result res = getResult();
        ClassMapping mapping = res.getBaseMapping();
        if (mapping == null) {
            mapping = _mapping;
        }
        Object ret = res.load(mapping, getStore(), getFetchConfiguration());
        if (ret != null && ret instanceof ProxyCalendar) {
            ret = ((ProxyCalendar) ret).copy(ret);
        }
        return ret;
    }

    /**
     * The id of the instance in the current row, as
     * {@link JDBCStoreManager#load} computes it.
     */
    private Object getObjectId(Result res) throws SQLException {
        ClassMapping base = res.getBaseMapping();
        if (base == null) {
            base = _mapping;
        }
        while (base.getJoinablePCSuperclassMapping() != null) {
            base = base.getJoinablePCSuperclassMapping();
        }
        return base.getObjectId(getStore(), res, null, true, null);
    }
}
