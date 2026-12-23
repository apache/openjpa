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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.Subgraph;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.Bindable;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.MapAttribute;
import jakarta.persistence.metamodel.PluralAttribute;

import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.meta.ValueMetaData;
import org.apache.openjpa.persistence.meta.Members;
import org.apache.openjpa.persistence.meta.MetamodelImpl;

/**
 * Implementation of {@link Subgraph}.
 *
 * @since 4.2.0
 */
public class SubgraphImpl<T> implements Subgraph<T> {

    private static final Localizer _loc = Localizer.forPackage(SubgraphImpl.class);

    private final Class<T> classType;
    private final Map<String, AttributeNodeImpl<?>> nodes = new LinkedHashMap<>();
    private final MetamodelImpl metamodel;
    private boolean immutable;

    public SubgraphImpl(Class<T> classType, MetamodelImpl metamodel) {
        this.classType = classType;
        this.metamodel = metamodel;
    }

    @Override
    public Class<T> getClassType() {
        return classType;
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
        return (AttributeNode<Y>) nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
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
            throw new NoSuchElementException(
                    _loc.get("graph-no-attribute-node", attributeName).getMessage());
        }
        return (AttributeNode<Y>) node;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <Y> AttributeNode<Y> getAttributeNode(Attribute<? super T, Y> attribute) {
        AttributeNodeImpl<?> node = nodes.get(attribute.getName());
        if (node == null) {
            throw new NoSuchElementException(
                    _loc.get("graph-no-attribute-node", attribute.getName()).getMessage());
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
            ManagedType<T> managedType = metamodel.managedType(classType);
            nodes.entrySet().removeIf(entry -> {
                try {
                    Attribute<? super T, ?> attr = managedType.getAttribute(entry.getKey());
                    return attr.getPersistentAttributeType() == nodeTypes;
                } catch (IllegalArgumentException e) {
                    return false;
                }
            });
        } catch (IllegalArgumentException e) {
            // type not in metamodel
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
        Class<X> type = (Class<X>) managedTargetType(attribute, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    public <Y> Subgraph<Y> addTreatedSubgraph(Attribute<? super T, ? super Y> attribute, Class<Y> type) {
        assertMutable();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<Y> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings({"unchecked", "deprecation"})
    public <X> Subgraph<? extends X> addSubgraph(Attribute<? super T, X> attribute, Class<? extends X> type) {
        assertMutable();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<? extends X> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addSubgraph(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        ManagedType<T> managedType = metamodel.managedType(classType);
        Attribute<? super T, ?> attr = managedType.getAttribute(attributeName);
        Class<X> type = (Class<X>) managedTargetType(attr, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    public <X> Subgraph<X> addSubgraph(String attributeName, Class<X> type) {
        assertMutable();
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E> Subgraph<E> addElementSubgraph(PluralAttribute<? super T, ?, E> attribute) {
        assertMutable();
        Class<E> type = (Class<E>) managedTargetType(attribute, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<E> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    public <E> Subgraph<E> addTreatedElementSubgraph(
            PluralAttribute<? super T, ?, ? super E> attribute, Class<E> type) {
        assertMutable();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<E> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addElementSubgraph(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        ManagedType<T> managedType = metamodel.managedType(classType);
        Attribute<? super T, ?> attr = managedType.getAttribute(attributeName);
        Class<X> type = (Class<X>) managedTargetType(attr, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    public <X> Subgraph<X> addElementSubgraph(String attributeName, Class<X> type) {
        assertMutable();
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addSubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <K> Subgraph<K> addMapKeySubgraph(MapAttribute<? super T, K, ?> attribute) {
        assertMutable();
        Class<K> type = (Class<K>) managedKeyType(attribute, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<K> sg = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, sg);
        return sg;
    }

    @Override
    public <K> Subgraph<K> addTreatedMapKeySubgraph(MapAttribute<? super T, ? super K, ?> attribute, Class<K> type) {
        assertMutable();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<K> sg = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings({"unchecked", "deprecation"})
    public <X> Subgraph<X> addKeySubgraph(Attribute<? super T, X> attribute) {
        assertMutable();
        Class<X> type = (Class<X>) managedKeyType(attribute, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings({"unchecked", "deprecation"})
    public <X> Subgraph<? extends X> addKeySubgraph(Attribute<? super T, X> attribute, Class<? extends X> type) {
        assertMutable();
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attribute.getName(), AttributeNodeImpl::new);
        SubgraphImpl<? extends X> sg = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, sg);
        return sg;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> Subgraph<X> addKeySubgraph(String attributeName) {
        assertMutable();
        validateAttribute(attributeName);
        ManagedType<T> managedType = metamodel.managedType(classType);
        Attribute<? super T, ?> attr = managedType.getAttribute(attributeName);
        Class<X> type = (Class<X>) managedKeyType(attr, metamodel);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, sg);
        return sg;
    }

    @Override
    public <X> Subgraph<X> addKeySubgraph(String attributeName, Class<X> type) {
        assertMutable();
        validateAttribute(attributeName);
        AttributeNodeImpl<?> node = nodes.computeIfAbsent(attributeName, AttributeNodeImpl::new);
        SubgraphImpl<X> sg = new SubgraphImpl<>(type, metamodel);
        node.addKeySubgraph(type, sg);
        return sg;
    }

    @Override
    public List<AttributeNode<?>> getAttributeNodes() {
        return new ArrayList<>(nodes.values());
    }

    // ---- Internal helpers ----

    private void validateAttribute(String attributeName) {
        if (metamodel == null) {
            return;
        }
        try {
            ManagedType<T> managedType = metamodel.managedType(classType);
            managedType.getAttribute(attributeName);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "The attribute [" + attributeName
                            + "] is not present in the managed type ["
                            + classType.getName() + "]",
                    e);
        }
    }

    /**
     * Deep copy of this subgraph, reusing the copies already made in the given map.
     */
    @SuppressWarnings("unchecked")
    SubgraphImpl<T> copy(Map<SubgraphImpl<?>, SubgraphImpl<?>> copies) {
        SubgraphImpl<?> existing = copies.get(this);
        if (existing != null) {
            return (SubgraphImpl<T>) existing;
        }
        SubgraphImpl<T> clone = new SubgraphImpl<>(classType, metamodel);
        copies.put(this, clone);
        for (Map.Entry<String, AttributeNodeImpl<?>> entry : nodes.entrySet()) {
            clone.nodes.put(entry.getKey(), entry.getValue().copy(copies));
        }
        return clone;
    }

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
     * Make this subgraph and its subgraphs reject modifications.
     */
    void makeImmutable() {
        if (immutable) {
            return;
        }
        immutable = true;
        for (AttributeNodeImpl<?> node : nodes.values()) {
            node.makeImmutable();
        }
    }

    private void assertMutable() {
        if (immutable) {
            throw new IllegalStateException(
                    _loc.get("subgraph-immutable", classType.getName()).getMessage());
        }
    }

    /**
     * Return the target type of the given attribute: the element type of a plural attribute, the
     * attribute type otherwise. A target entity given in the mapping, such as
     * {@code @ManyToOne(targetEntity=...)} on a field of an interface type, takes precedence over
     * the declared type.
     *
     * @throws IllegalArgumentException if the target type is not a managed type
     */
    static Class<?> managedTargetType(Attribute<?, ?> attribute, MetamodelImpl metamodel) {
        Class<?> type =
                attribute instanceof Bindable<?> bindable ? bindable.getBindableJavaType() : attribute.getJavaType();
        if (attribute instanceof Members.Member<?, ?> member) {
            FieldMetaData fmd = member.fmd;
            ValueMetaData value = attribute instanceof PluralAttribute ? fmd.getElement() : fmd.getValue();
            type = overriddenType(value, type);
        }
        return requireManagedType(attribute, type, metamodel);
    }

    /**
     * Return the key type of the given map attribute.
     *
     * @throws IllegalArgumentException if the attribute is not a map attribute or its key type is
     * not a managed type
     */
    static Class<?> managedKeyType(Attribute<?, ?> attribute, MetamodelImpl metamodel) {
        if (!(attribute instanceof MapAttribute<?, ?, ?> map)) {
            throw new IllegalArgumentException(
                    _loc.get("graph-not-map-attribute", attribute.getName()).getMessage());
        }
        Class<?> type = map.getKeyJavaType();
        if (attribute instanceof Members.Member<?, ?> member) {
            type = overriddenType(member.fmd.getKey(), type);
        }
        return requireManagedType(attribute, type, metamodel);
    }

    /**
     * Return the type set by a type override of the given value, or the given declared type if
     * the value has no type override.
     */
    private static Class<?> overriddenType(ValueMetaData value, Class<?> declaredType) {
        if (value == null || value.getTypeOverride() == null || value.getType() == null) {
            return declaredType;
        }
        return value.getType();
    }

    private static Class<?> requireManagedType(Attribute<?, ?> attribute, Class<?> type, MetamodelImpl metamodel) {
        if (metamodel == null) {
            return type;
        }
        try {
            metamodel.managedType(type);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    _loc.get("graph-target-not-managed", type.getName(), attribute.getName())
                            .getMessage(),
                    e);
        }
        return type;
    }
}
