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
package org.apache.openjpa.persistence.jpql.entityjoin;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.DerbyDictionary;
import org.apache.openjpa.jdbc.sql.Join;
import org.apache.openjpa.jdbc.sql.SQLBuffer;
import org.apache.openjpa.util.UnsupportedException;

/**
 * Joins to an entity on a database that uses its native join syntax by
 * default and has no native outer join. An outer join to an entity uses
 * SQL-92 joins.
 */
class TestEntityJoinDatabaseJoinSyntax extends TestEntityJoin {

    @Override
    protected Object[] getProperties() {
        return new Object[] {
            "openjpa.jdbc.DBDictionary",
            NativeJoinDerbyDictionary.class.getName(),
        };
    }

    @Override
    protected boolean isSupported(DBDictionary dict) {
        return dict instanceof DerbyDictionary;
    }

    /**
     * Not run: loading a department outer joins its location, which the
     * dictionary does not support.
     */
    @Override
    void selectJoinedEntity() {
    }

    /**
     * Derby with the native join syntax by default and no outer join in it.
     */
    public static class NativeJoinDerbyDictionary extends DerbyDictionary {

        public NativeJoinDerbyDictionary() {
            joinSyntax = SYNTAX_DATABASE;
        }

        @Override
        public SQLBuffer toNativeJoin(Join join) {
            if (join.getType() == Join.TYPE_OUTER) {
                throw new UnsupportedException("no native outer join");
            }
            return toTraditionalJoin(join);
        }
    }
}
