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
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

/**
 * Entity that declares a {@code @SequenceGenerator} without a name on its
 * class. The generator is named after the entity, and the
 * {@code @GeneratedValue} without generator uses it.
 */
@Entity(name = ClassUnnamedSeqGenEntity.ENTITY)
@Table(name = "OJPA3149_CLS_SEQ_ENT")
@SequenceGenerator(
        sequenceName = "OJPA3149_CLS_SEQ",
        initialValue = ClassUnnamedSeqGenEntity.INITIAL,
        allocationSize = 1)
public class ClassUnnamedSeqGenEntity {

    public static final String ENTITY = "OJPA3149ClsSeqEnt";
    public static final int INITIAL = 1300;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private long id;

    public long getId() {
        return id;
    }
}
