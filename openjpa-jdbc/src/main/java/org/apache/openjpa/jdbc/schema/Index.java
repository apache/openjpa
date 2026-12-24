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
package org.apache.openjpa.jdbc.schema;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.apache.openjpa.jdbc.identifier.DBIdentifier;

/**
 * Represents a database index. Can also represent a partial index,
 * aligning with {@link java.sql.DatabaseMetaData}.
 *
 * @author Abe White
 * @author Stephen Kim
 */
public class Index extends LocalConstraint {
    private static final long serialVersionUID = 1L;
    private boolean _unique = false;
    private Map<String, Boolean> _columnDesc = null;

    /**
     * Default constructor.
     */
    public Index() {}

    /**
     * Constructor.
     *
     * @param name the name of the index
     * @param table the table of the index
     * @deprecated
     */
    @Deprecated
    public Index(String name, Table table) {
        super(name, table);
    }

    public Index(DBIdentifier name, Table table) {
        super(name, table);
    }

    /**
     * Return true if this is a UNIQUE index.
     */
    public boolean isUnique() {
        return _unique;
    }

    /**
     * Set whether this is a UNIQUE index.
     */
    public void setUnique(boolean unique) {
        _unique = unique;
    }

    /**
     * Set the sort direction for a column in this index.
     * @param col the column identifier
     * @param descending true for DESC, false for ASC (default)
     */
    public void setColumnSortDirection(DBIdentifier col, boolean descending) {
        if (descending) {
            if (_columnDesc == null) {
                _columnDesc = new HashMap<>();
            }
            _columnDesc.put(col.getName().toUpperCase(Locale.ROOT), Boolean.TRUE);
        }
    }

    /**
     * Whether the given column is sorted in descending order.
     */
    public boolean isColumnDescending(Column col) {
        if (_columnDesc == null) {
            return false;
        }
        String name = col.getIdentifier().getName();
        if (name == null) {
            return false;
        }
        Boolean desc = _columnDesc.get(name.toUpperCase(Locale.ROOT));
        return desc != null && desc;
    }

    @Override
    public boolean isLogical() {
        return false;
    }

    /**
     * @deprecated
     */
    @Deprecated
    @Override
    public String getFullName() {
        return getFullIdentifier().getName();
    }

    @Override
    public DBIdentifier getFullIdentifier() {
        return getQualifiedPath().getIdentifier();
    }

    /**
     * Indexes are equal if they have the same name, the same columns, and
     * are both unique/not unique.
     */
    public boolean equalsIndex(Index idx) {
        if (idx == this) {
            return true;
        }
        if (idx == null) {
            return false;
        }

        if (isUnique() != idx.isUnique()) {
            return false;
        }
        if (!getQualifiedPath().equals(idx.getQualifiedPath())) {
            return false;
        }
        return equalsLocalConstraint(idx);
    }
}
