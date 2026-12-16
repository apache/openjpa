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

/**
 * The unnamed generators of this package are the recipes for the default
 * generators of its entities.
 */
@SequenceGenerator(sequenceName = "OJPA3149_PKG_SEQ", initialValue = 900, allocationSize = 1)
@TableGenerator(table = "OJPA3149_PKG_GEN", initialValue = 1100, allocationSize = 1)
package org.apache.openjpa.persistence.sequence.pkggen;

import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.TableGenerator;
