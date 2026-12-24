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

import java.io.Serializable;
import java.util.Objects;

import org.apache.openjpa.jdbc.identifier.DBIdentifier;

/**
 * A check constraint of a table or column, as declared in the mapping
 * metadata. Only used for schema generation.
 *
 * @since 4.3.0
 */
public class CheckConstraint implements Serializable {

    private static final long serialVersionUID = 1L;

    private final DBIdentifier _name;
    private final String _constraint;
    private final String _options;

    /**
     * Constructor.
     *
     * @param name the constraint name, or {@link DBIdentifier#NULL}
     * @param constraint the SQL condition of the constraint
     * @param options SQL fragment appended to the constraint, or null
     */
    public CheckConstraint(DBIdentifier name, String constraint, String options) {
        _name = (name == null) ? DBIdentifier.NULL : name;
        _constraint = constraint;
        _options = options;
    }

    /**
     * The constraint name, or {@link DBIdentifier#NULL} if none.
     */
    public DBIdentifier getIdentifier() {
        return _name;
    }

    /**
     * The SQL condition of the constraint.
     */
    public String getConstraint() {
        return _constraint;
    }

    /**
     * SQL fragment appended to the constraint, or null.
     */
    public String getOptions() {
        return _options;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CheckConstraint check)) {
            return false;
        }
        return Objects.equals(_name, check._name)
                && Objects.equals(_constraint, check._constraint)
                && Objects.equals(_options, check._options);
    }

    @Override
    public int hashCode() {
        return Objects.hash(_name, _constraint, _options);
    }

    @Override
    public String toString() {
        return DBIdentifier.isNull(_name) ? _constraint : _name + ": " + _constraint;
    }
}
