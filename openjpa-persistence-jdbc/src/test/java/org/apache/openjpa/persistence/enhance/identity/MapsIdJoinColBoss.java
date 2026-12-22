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

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Parent entity with a renamed primary key column and inverse relationships
 * to two dependents that map an id attribute with {@code MapsId}.
 */
@Entity
@Table(name = "MIJC_BOSS")
public class MapsIdJoinColBoss {
    @Id
    @Column(name = "BOSS_NO")
    private long id;

    private String bossName;

    @OneToMany(mappedBy = "boss")
    private List<MapsIdJoinColAide> aides = new ArrayList<>();

    @OneToOne(mappedBy = "boss")
    private MapsIdJoinColCar car;

    public MapsIdJoinColBoss() {
    }

    public MapsIdJoinColBoss(long id, String bossName) {
        this.id = id;
        this.bossName = bossName;
    }

    public long getId() {
        return id;
    }

    public String getBossName() {
        return bossName;
    }

    public List<MapsIdJoinColAide> getAides() {
        return aides;
    }

    public MapsIdJoinColCar getCar() {
        return car;
    }

    public void setCar(MapsIdJoinColCar car) {
        this.car = car;
    }
}
