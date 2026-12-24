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
package org.apache.openjpa.persistence.callbacks;

import java.util.random.RandomGenerator;

import jakarta.persistence.PrePersist;

public class NonCDIListener {

    private int createdOnce;

    public NonCDIListener() {
        createdOnce = RandomGenerator.getDefault().nextInt(10000);
    }

    @PrePersist
    public void prePersist(CDIListenedEntity entity) {
        entity.setNonCDIStaticLoadedValue(createdOnce);
        entity.setNonCDIRandomLoadedValue(getRandomInt());
    }

    private int getRandomInt() {
        return RandomGenerator.getDefault().nextInt(10000);
    }
}
