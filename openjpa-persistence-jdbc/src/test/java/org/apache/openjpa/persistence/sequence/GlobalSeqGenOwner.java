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
 * Declares the sequence generator that {@link GlobalSeqGenUser} uses. No
 * test may touch this class: the generator must be found although the class
 * has not been loaded when the user is persisted.
 */
@Entity
@Table(name = "OJPA3174_SG_OWNER")
@SequenceGenerator(
        name = GlobalSeqGenOwner.GENERATOR,
        sequenceName = GlobalSeqGenOwner.SEQUENCE,
        initialValue = GlobalSeqGenOwner.INITIAL,
        allocationSize = 1)
public class GlobalSeqGenOwner {

    public static final String GENERATOR = "OJPA3174SeqGen";
    public static final String SEQUENCE = "OJPA3174_SEQ";
    public static final int INITIAL = 3174;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = GENERATOR)
    private long id;
}
