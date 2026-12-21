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

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

/**
 * Dependent of {@link MapsIdJoinColBoss} through a {@code ManyToOne}.
 */
@Entity
@Table(name = "MIJC_AIDE")
public class MapsIdJoinColAide {
    @EmbeddedId
    private MapsIdJoinColBossDepId id;

    @MapsId("bossKey")
    @ManyToOne
    private MapsIdJoinColBoss boss;

    public MapsIdJoinColAide() {
    }

    public MapsIdJoinColAide(MapsIdJoinColBossDepId id, MapsIdJoinColBoss boss) {
        this.id = id;
        this.boss = boss;
    }

    public MapsIdJoinColBossDepId getId() {
        return id;
    }

    public MapsIdJoinColBoss getBoss() {
        return boss;
    }
}
