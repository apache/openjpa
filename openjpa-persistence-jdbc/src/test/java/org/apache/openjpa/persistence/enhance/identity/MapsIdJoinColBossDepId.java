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
package org.apache.openjpa.persistence.enhance.identity;

import java.util.Objects;

import jakarta.persistence.Embeddable;

/**
 * Embedded id of {@link MapsIdJoinColAide} and {@link MapsIdJoinColCar};
 * {@code bossKey} is mapped by the join column of the relationship to
 * {@link MapsIdJoinColBoss}.
 */
@Embeddable
public class MapsIdJoinColBossDepId {
    private String name;

    private long bossKey;

    public MapsIdJoinColBossDepId() {
    }

    public MapsIdJoinColBossDepId(String name, long bossKey) {
        this.name = name;
        this.bossKey = bossKey;
    }

    public String getName() {
        return name;
    }

    public long getBossKey() {
        return bossKey;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MapsIdJoinColBossDepId other)) {
            return false;
        }
        return bossKey == other.bossKey && Objects.equals(name, other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, bossKey);
    }
}
