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
package org.apache.openjpa.persistence.jpql.fetchjoin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Has a relation to itself and two relations to the same table, with column
 * names that have to be delimited.
 */
@Entity
public class FetchJoinNode {
    @Id
    private int id;

    @Column(name = "\"Node Name\"")
    private String name;

    @Column(name = "\"select\"")
    private int position;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "\"Parent Id\"")
    private FetchJoinNode parent;

    @ManyToOne(fetch = FetchType.LAZY)
    private FetchJoinTag firstTag;

    @ManyToOne(fetch = FetchType.LAZY)
    private FetchJoinTag secondTag;

    public FetchJoinNode() {}

    public FetchJoinNode(int id, FetchJoinNode parent, FetchJoinTag firstTag, FetchJoinTag secondTag) {
        this.id = id;
        this.name = "node" + id;
        this.position = 100 + id;
        this.parent = parent;
        this.firstTag = firstTag;
        this.secondTag = secondTag;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getPosition() {
        return position;
    }

    public FetchJoinNode getParent() {
        return parent;
    }

    public FetchJoinTag getFirstTag() {
        return firstTag;
    }

    public FetchJoinTag getSecondTag() {
        return secondTag;
    }
}
