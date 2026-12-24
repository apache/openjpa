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
package org.apache.openjpa.persistence.sequence;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.TableGenerator;

/**
 * Declares the table generator that {@link GlobalTableGenUser} uses. No
 * test may touch this class: the generator must be found although the class
 * has not been loaded when the user is persisted.
 */
@Entity
@Table(name = "OJPA3174_TG_OWNER")
@TableGenerator(
        name = GlobalTableGenOwner.GENERATOR,
        table = GlobalTableGenOwner.TABLE,
        pkColumnName = GlobalTableGenOwner.PK_COLUMN,
        valueColumnName = GlobalTableGenOwner.VALUE_COLUMN,
        pkColumnValue = "SHARED",
        initialValue = GlobalTableGenOwner.INITIAL,
        allocationSize = 1)
public class GlobalTableGenOwner {

    public static final String GENERATOR = "OJPA3174TableGen";
    public static final String TABLE = "OJPA3174_GEN_TABLE";
    public static final String PK_COLUMN = "GEN_NAME";
    public static final String VALUE_COLUMN = "GEN_VALUE";
    public static final int INITIAL = 3174;

    @Id
    @GeneratedValue(strategy = GenerationType.TABLE, generator = GENERATOR)
    private long id;
}
