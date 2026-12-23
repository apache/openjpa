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
package org.apache.openjpa.persistence.fields;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * Entity with a field of a nested enum type.
 */
@Entity
public class NestedEnumHolder {

    public enum NumberType {
        ONE,
        PRIME,
        COMPOSITE;

        public enum Parity {
            EVEN,
            ODD
        }
    }

    @Id
    private long id;

    private boolean odd;

    private NumberType numType;

    private NumberType.Parity parity;

    protected NestedEnumHolder() {}

    public NestedEnumHolder(long id, boolean odd, NumberType numType, NumberType.Parity parity) {
        this.id = id;
        this.odd = odd;
        this.numType = numType;
        this.parity = parity;
    }

    public long getId() {
        return id;
    }
}
