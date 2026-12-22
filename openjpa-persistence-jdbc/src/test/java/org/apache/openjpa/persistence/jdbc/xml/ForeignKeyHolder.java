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
package org.apache.openjpa.persistence.jdbc.xml;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;

/**
 * Entity whose relations and their foreign keys are declared in a mapping
 * file.
 */
@Entity
public class ForeignKeyHolder extends ForeignKeyBase {

    @Id
    private long id;

    @Embedded
    private ForeignKeyEmbed emb = new ForeignKeyEmbed();

    @OneToOne
    private ForeignKeyTarget single;

    @OneToMany
    private Set<ForeignKeyTarget> many = new HashSet<>();

    @ManyToOne
    private ForeignKeyPairTarget pair;

    @ManyToOne
    private ForeignKeyTarget loose;

    @ElementCollection
    private Set<String> tags = new HashSet<>();

    @ElementCollection
    private Map<ForeignKeyTarget, String> ranks = new HashMap<>();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public ForeignKeyEmbed getEmb() {
        return emb;
    }

    public void setEmb(ForeignKeyEmbed emb) {
        this.emb = emb;
    }

    public ForeignKeyTarget getSingle() {
        return single;
    }

    public void setSingle(ForeignKeyTarget single) {
        this.single = single;
    }

    public Set<ForeignKeyTarget> getMany() {
        return many;
    }

    public void setMany(Set<ForeignKeyTarget> many) {
        this.many = many;
    }

    public ForeignKeyPairTarget getPair() {
        return pair;
    }

    public void setPair(ForeignKeyPairTarget pair) {
        this.pair = pair;
    }

    public ForeignKeyTarget getLoose() {
        return loose;
    }

    public void setLoose(ForeignKeyTarget loose) {
        this.loose = loose;
    }

    public Set<String> getTags() {
        return tags;
    }

    public void setTags(Set<String> tags) {
        this.tags = tags;
    }

    public Map<ForeignKeyTarget, String> getRanks() {
        return ranks;
    }

    public void setRanks(Map<ForeignKeyTarget, String> ranks) {
        this.ranks = ranks;
    }
}
