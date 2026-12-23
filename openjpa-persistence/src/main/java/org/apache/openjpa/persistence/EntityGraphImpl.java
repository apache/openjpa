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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.Subgraph;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.MapAttribute;
import jakarta.persistence.metamodel.PluralAttribute;

import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.persistence.meta.MetamodelImpl;

/**
 * Implementation of {@link EntityGraph}.
 *
 * @since 4.2.0
 */
public class EntityGraphImpl<T> implements EntityGraph<T> {

    private static final Localizer _loc = Localizer.forPackage(EntityGraphImpl.class);

    private final String name;
    private final Class<T> entityType;
    private final Map<String, AttributeNodeImpl<?>> nodes = new LinkedHashMap<>();
    private final Map<Class<?>, SubgraphImpl<?>> treatedSubgraphs = new LinkedHashMap<>();
    private final MetamodelImpl metamodel;
    private boolean immutable;

    public EntityGraphImpl(Class<T> entityType, MetamodelImpl metamodel) {
        this(null, entityType, metamodel);
    }

    public EntityGraphImpl(String name, Class<T> entityType, MetamodelImpl metamodel) {
        this.name = name;
        this.entityType = entityType;
        this.metamodel = metamodel;
    }

    @Override
    public String getName() {
        return name;
    }

    public Class<T> getEntityType() {
        return entityType;
    }

    // ---- Graph<T> methods ----

    @Override
    @SuppressWarnings("unchecked")
    public <Y> AttributeNode<Y> addAttributeNode(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        return (AttributeNode<Y>) nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <Y> AttributeNode<Y> addAttributeNode(Attribute<? super T, Y> attribute) {
        assertMutable();
        String attrName = attribute.getName();
        return (AttributeNode<Y>) nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
    }

    @Override
    public boolean hasAttributeNode(String attributeName) {
        validateAttribute(attributeName);
        return nodes.containsKey(attributeName);
    }

    @Override
    public boolean hasAttributeNode(Attribute<? super T, ?> attribute) {
        return nodes.containsKey(attribute.getName());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <Y> AttributeNode<Y> getAttributeNode(String attributeName) {
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.get(attributeName);
        if (node == null) {
            throw new NoSuchElementException("No attribute node for: " + attributeName);
        }
        return (AttributeNode<Y>) node;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <Y> AttributeNode<Y> getAttributeNode(Attribute<? super T, Y> attribute) {
        AttributeNodeImpl<?> node = nodes.get(attribute.getName());
        if (node == null) {
            throw new NoSuchElementException("No attribute node for: " + attribute.getName());
        }
        return (AttributeNode<Y>) node;
    }

    @Override
    public void removeAttributeNode(String attributeName) {
        assertMutable();
        nodes.remove(attributeName);
    }

    @Override
    public void removeAttributeNode(Attribute<? super T, ?> attribute) {
        assertMutable();
        nodes.remove(attribute.getName());
    }

    @Override
    public void removeAttributeNodes(Attribute.PersistentAttributeType nodeTypes) {
        assertMutable();
        if (metamodel == null) {
            return;
        }
        try {
            ManagedType<T> managedType = metamodel.managedType(entityType);
            nodes.entrySet().removeIf(entry -> {
                try {
                    Attribute<? super T, ?> attr = managedType.getAttribute(entry.getKey());
                    return attr.getPersistentAttributeType() == nodeTypes;
                } catch (IllegalArgumentException e) {
                    return false;
                }
            });
        } catch (IllegalArgumentException e) {
            // entity type not in metamodel
        }
    }

    @Override
    public void addAttributeNodes(String... attributeNames) {
        assertMutable();
        for (String name : attributeNames) {
            validateAttribute(name);
            nodes.computeIfAbsent(name, AttributeNodeImpl::new);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void addAttributeNodes(Attribute<? super T, ?>... attributes) {
        assertMutable();
        for (Attribute<? super T, ?> attr : attributes) {
            nodes.computeIfAbsent(attr.getName(), AttributeNodeImpl::new);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addSubgraph(Attribute<? super T, X> attribute) {
        assertMutable();
        Class<X> type = (Class<X>) SubgraphImpl.managedTargetType(attribute, metamodel);
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <Y> Subgraph<Y> addTreatedSubgraph(Attribute<? super T, ? super Y> attribute, Class<Y> type) {
        assertMutable();
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<Y> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings({"unchecked", "deprecation"})
    public <X> Subgraph<? extends X> addSubgraph(Attribute<? super T, X> attribute, Class<? extends X> type) {
        assertMutable();
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<? extends X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addSubgraph(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        ManagedType<T> managedType = metamodel.managedType(entityType);
        Attribute<? super T, ?> attr = managedType.getAttribute(attributeName);
        Class<X> type = (Class<X>) SubgraphImpl.managedTargetType(attr, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addSubgraph(String attributeName, Class<X> type) {
        assertMutable();
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E> Subgraph<E> addElementSubgraph(PluralAttribute<? super T, ?, E> attribute) {
        assertMutable();
        Class<E> elementType = (Class<E>) SubgraphImpl.managedTargetType(attribute, metamodel);
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<E> subgraph = new SubgraphImpl<>(elementType, metamodel);
        node.addSubgraph(elementType, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E> Subgraph<E> addTreatedElementSubgraph(
            PluralAttribute<? super T, ?, ? super E> attribute, Class<E> type) {
        assertMutable();
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<E> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addElementSubgraph(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        ManagedType<T> managedType = metamodel.managedType(entityType);
        Attribute<? super T, ?> attr = managedType.getAttribute(attributeName);
        Class<X> type = (Class<X>) SubgraphImpl.managedTargetType(attr, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    public <X> Subgraph<X> addElementSubgraph(String attributeName, Class<X> type) {
        assertMutable();
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <K> Subgraph<K> addMapKeySubgraph(MapAttribute<? super T, K, ?> attribute) {
        assertMutable();
        Class<K> keyType = (Class<K>) SubgraphImpl.managedKeyType(attribute, metamodel);
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<K> subgraph = new SubgraphImpl<>(keyType, metamodel);
        node.addKeySubgraph(keyType, subgraph);
        return subgraph;
    }

    @Override
    public <K> Subgraph<K> addTreatedMapKeySubgraph(MapAttribute<? super T, ? super K, ?> attribute, Class<K> type) {
        assertMutable();
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<K> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings({"unchecked", "deprecation"})
    public <X> Subgraph<X> addKeySubgraph(Attribute<? super T, X> attribute) {
        assertMutable();
        Class<X> type = (Class<X>) SubgraphImpl.managedKeyType(attribute, metamodel);
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings({"unchecked", "deprecation"})
    public <X> Subgraph<? extends X> addKeySubgraph(Attribute<? super T, X> attribute, Class<? extends X> type) {
        assertMutable();
        String attrName = attribute.getName();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attrName, AttributeNodeImpl::new);
        SubgraphImpl<? extends X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addKeySubgraph(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        ManagedType<T> managedType = metamodel.managedType(entityType);
        Attribute<? super T, ?> attr = managedType.getAttribute(attributeName);
        Class<X> type = (Class<X>) SubgraphImpl.managedKeyType(attr, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    public <X> Subgraph<X> addKeySubgraph(String attributeName, Class<X> type) {
        assertMutable();
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> subgraph = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, subgraph);
        return subgraph;
    }

    @Override
    public List<AttributeNode<?>> getAttributeNodes() {
        return new ArrayList<>(nodes.values());
    }

    // ---- EntityGraph-specific methods ----

    @Override
    public <S extends T> Subgraph<S> addTreatedSubgraph(Class<S> type) {
        assertMutable();
        return validatedTreatedSubgraph(type);
    }

    @Override
    @SuppressWarnings("deprecation")
    public <X> Subgraph<? extends X> addSubclassSubgraph(Class<? extends X> type) {
        assertMutable();
        return validatedTreatedSubgraph(type);
    }

    /**
     * Subgraphs adding attributes of subclasses of the root type, keyed by subclass.
     */
    public Map<Class<?>, SubgraphImpl<?>> getTreatedSubgraphs() {
        return Collections.unmodifiableMap(treatedSubgraphs);
    }

    // ---- Internal helpers ----

    /**
     * Return the subgraph for the given subclass of the entity type, which must be an entity.
     *
     * @throws IllegalArgumentException if the type is not an entity type that is a subtype of
     * the entity type of this graph
     */
    private <S> SubgraphImpl<S> validatedTreatedSubgraph(Class<S> type) {
        if (type == null || !entityType.isAssignableFrom(type)) {
            throw new IllegalArgumentException(
                    _loc.get("graph-treated-not-subtype", type == null ? null : type.getName(), entityType.getName())
                            .getMessage());
        }
        if (metamodel != null) {
            // throws IllegalArgumentException if the type is not an entity type
            metamodel.entity(type);
        }
        return treatedSubgraph(type);
    }

    @SuppressWarnings("unchecked")
    <S> SubgraphImpl<S> treatedSubgraph(Class<S> type) {
        return (SubgraphImpl<S>) treatedSubgraphs.computeIfAbsent(type, t -> new SubgraphImpl<>(t, metamodel));
    }

    private void validateAttribute(String attributeName) {
        if (metamodel == null) {
            return;
        }
        try {
            ManagedType<T> managedType = metamodel.managedType(entityType);
            managedType.getAttribute(attributeName);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "The attribute [" + attributeName
                            + "] is not present in the managed type ["
                            + entityType.getName() + "]",
                    e);
        }
    }

    /**
     * Add an attribute node without metamodel validation.
     * Used during materialisation from annotation metadata.
     */
    void addAttributeNodeDirect(String attributeName) {
        nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
    }

    /**
     * Get or create an attribute node without validation, for internal wiring.
     */
    AttributeNodeImpl<?> getOrCreateNode(String attributeName) {
        return nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
    }

    /**
     * Make this graph and its subgraphs reject modifications, as a named entity graph does.
     */
    void makeImmutable() {
        immutable = true;
        for (AttributeNodeImpl<?> node : nodes.values()) {
            node.makeImmutable();
        }
        for (SubgraphImpl<?> treated : treatedSubgraphs.values()) {
            treated.makeImmutable();
        }
    }

    private void assertMutable() {
        if (immutable) {
            throw new IllegalStateException(_loc.get("graph-immutable", name).getMessage());
        }
    }

    /**
     * Create a mutable deep copy of this graph.
     */
    public EntityGraphImpl<T> copy() {
        return copyWithName(null);
    }

    /**
     * Create a mutable deep copy with the given name.
     */
    public EntityGraphImpl<T> copyWithName(String newName) {
        EntityGraphImpl<T> clone = new EntityGraphImpl<>(newName, entityType, metamodel);
        copyNodesTo(clone);
        return clone;
    }

    private void copyNodesTo(EntityGraphImpl<T> target) {
        Map<SubgraphImpl<?>, SubgraphImpl<?>> copies = new IdentityHashMap<>();
        for (Map.Entry<String, AttributeNodeImpl<?>> entry : nodes.entrySet()) {
            target.nodes.put(entry.getKey(), entry.getValue().copy(copies));
        }
        for (Map.Entry<Class<?>, SubgraphImpl<?>> entry : treatedSubgraphs.entrySet()) {
            target.treatedSubgraphs.put(entry.getKey(), entry.getValue().copy(copies));
        }
    }
}
