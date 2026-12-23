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
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

/**
 * Entity that inherits its id from a mapped superclass and declares a
 * {@code @SequenceGenerator} without a name. The generator is named after
 * the entity, and the inherited {@code @GeneratedValue} without generator
 * uses it.
 */
@Entity(name = InheritedIdSeqGenEntity.ENTITY)
@Table(name = "OJPA3149_INH_ENT")
@SequenceGenerator(
        sequenceName = "OJPA3149_INH_SEQ",
        initialValue = InheritedIdSeqGenEntity.INITIAL,
        allocationSize = 1)
public class InheritedIdSeqGenEntity extends GeneratedIdBase {

    public static final String ENTITY = "OJPA3149InhEnt";
    public static final int INITIAL = 1900;
}
