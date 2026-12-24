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
package org.apache.openjpa.persistence;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.Subgraph;

/**
 * Implementation of {@link AttributeNode}.
 *
 * @since 4.2.0
 */
public class AttributeNodeImpl<T> implements AttributeNode<T> {

    private final String attributeName;
    private final Map<Class, Subgraph> subgraphs = new HashMap<>();
    private final Map<Class, Subgraph> keySubgraphs = new HashMap<>();

    public AttributeNodeImpl(String attributeName) {
        this.attributeName = attributeName;
    }

    @Override
    public String getAttributeName() {
        return attributeName;
    }

    @Override
    public Map<Class, Subgraph> getSubgraphs() {
        return Collections.unmodifiableMap(subgraphs);
    }

    @Override
    public Map<Class, Subgraph> getKeySubgraphs() {
        return Collections.unmodifiableMap(keySubgraphs);
    }

    void addSubgraph(Class type, Subgraph subgraph) {
        subgraphs.put(type, subgraph);
    }

    void addKeySubgraph(Class type, Subgraph subgraph) {
        keySubgraphs.put(type, subgraph);
    }

    /**
     * Make the subgraphs of this node reject modifications.
     */
    void makeImmutable() {
        for (Subgraph<?> sg : subgraphs.values()) {
            if (sg instanceof SubgraphImpl<?> impl) {
                impl.makeImmutable();
            }
        }
        for (Subgraph<?> sg : keySubgraphs.values()) {
            if (sg instanceof SubgraphImpl<?> impl) {
                impl.makeImmutable();
            }
        }
    }

    /**
     * Deep copy of this node. Subgraphs already copied are taken from the given map, which keeps
     * shared and self-referencing subgraphs intact.
     */
    AttributeNodeImpl<T> copy(Map<SubgraphImpl<?>, SubgraphImpl<?>> copies) {
        AttributeNodeImpl<T> clone = new AttributeNodeImpl<>(attributeName);
        copySubgraphs(subgraphs, clone.subgraphs, copies);
        copySubgraphs(keySubgraphs, clone.keySubgraphs, copies);
        return clone;
    }

    private static void copySubgraphs(
            Map<Class, Subgraph> source, Map<Class, Subgraph> target, Map<SubgraphImpl<?>, SubgraphImpl<?>> copies) {
        for (Map.Entry<Class, Subgraph> entry : source.entrySet()) {
            Subgraph<?> sg = entry.getValue();
            target.put(entry.getKey(), sg instanceof SubgraphImpl<?> impl ? impl.copy(copies) : sg);
        }
    }
}
