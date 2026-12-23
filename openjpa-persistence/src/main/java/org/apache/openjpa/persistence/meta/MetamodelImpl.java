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
package org.apache.openjpa.persistence.meta;

import static jakarta.persistence.metamodel.Type.PersistenceType.BASIC;
import static jakarta.persistence.metamodel.Type.PersistenceType.EMBEDDABLE;
import static jakarta.persistence.metamodel.Type.PersistenceType.ENTITY;
import static jakarta.persistence.metamodel.Type.PersistenceType.MAPPED_SUPERCLASS;

import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamException;
import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.TypedQueryReference;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EmbeddableType;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.MappedSuperclassType;
import jakarta.persistence.metamodel.Metamodel;
import jakarta.persistence.metamodel.PluralAttribute.CollectionType;
import jakarta.persistence.metamodel.StaticMetamodel;
import jakarta.persistence.metamodel.Type;
import jakarta.persistence.metamodel.Type.PersistenceType;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.kernel.QueryContext;
import org.apache.openjpa.kernel.exps.AggregateListener;
import org.apache.openjpa.kernel.exps.FilterListener;
import org.apache.openjpa.kernel.exps.Resolver;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.persistence.EntityManagerFactoryImpl;
import org.apache.openjpa.persistence.meta.Members.Member;
import org.apache.openjpa.util.Exceptions;
import org.apache.openjpa.util.InternalException;

/**
 * Adapts JPA Metamodel to OpenJPA meta-data repository.
 *
 * @author Pinaki Poddar
 *
 */
public class MetamodelImpl implements Metamodel, Resolver, Serializable {
    private static final long serialVersionUID = 1L;

    private final transient MetaDataRepository repos;
    private final transient String _id = UUID.randomUUID().toString();
    private Map<Class<?>, Type<?>> _basics = new HashMap<>();
    private Map<Class<?>, EntityType<?>> _entities = new HashMap<>();
    private Set<EntityType<?>> _entitiesOnlySet = null;
    private Map<Class<?>, EmbeddableType<?>> _embeddables = new HashMap<>();
    private Map<Class<?>, MappedSuperclassType<?>> _mappedsupers = new HashMap<>();
    private Map<Class<?>, Types.PseudoEntity<?>> _pseudos = new HashMap<>();
    // TypedQueryReference and EntityGraph fields of the metamodel classes, with their managed types
    private final Map<Field, Class<?>> _namedReferenceFields = new LinkedHashMap<>();

    private static Localizer _loc = Localizer.forPackage(MetamodelImpl.class);

    /**
     * Name of the JPA 3.2 metamodel field that holds the managed type itself.
     */
    private static final String MANAGED_TYPE_FIELD = "class_";

    /**
     * Constructs a model with the current content of the supplied non-null repository.
     *
     */
    public MetamodelImpl(MetaDataRepository repos) {
        this.repos = repos;
        Collection<Class<?>> classes = repos.loadPersistentTypes(true, null);
        for (Class<?> cls : classes) {
            if (repos.skipMetadata(cls)) { // AttributeConverters, enums etc....
                continue;
            }

            ClassMetaData meta = repos.getMetaData(cls, null, false);
            if (meta == null) {
                // OPENJPA-2940 / OPENJPA-2992: a class listed in a <class>
                // element that resolves to no metadata is skipped rather
                // than failing. Jakarta Persistence 3.2 chapter 8 says
                // nothing about a listed class that is not an entity,
                // embeddable, mapped superclass or converter, so the
                // behaviour is provider defined, and both Hibernate and
                // EclipseLink skip. The Jakarta Persistence TCK requires
                // tolerating it: its persistence units list plain classes
                // such as LineItemException alongside real entities.
                // The skip is logged so that a forgotten @Entity annotation
                // or a missing orm.xml entry stays diagnosable.
                Log log = repos.getLog();
                if (log.isWarnEnabled()) {
                    log.warn(_loc.get("skip-unmanaged-class", cls.getName()));
                }
                continue;
            }
            PersistenceType type = getPersistenceType(meta);
            switch (type) {
                case ENTITY:
                    find(cls, _entities, ENTITY, false);
                    if (meta.isEmbeddable()) {
                        find(cls, _embeddables, EMBEDDABLE, false);
                    }
                    break;
                case EMBEDDABLE:
                    find(cls, _embeddables, EMBEDDABLE, false);
                    break;
                case MAPPED_SUPERCLASS:
                    find(cls, _mappedsupers, MAPPED_SUPERCLASS, false);
                    break;
                default:
            }
        }
    }

    public MetaDataRepository getRepository() {
        return repos;
    }

    /**
     * Gets the identifier of this metamodel, unique across JVMs.
     *
     * @since 4.3.0
     */
    public String getId() {
        return _id;
    }

    /**
     * Writes this metamodel as its persistence unit name and managed classes, see {@link SerializedMetamodel}.
     */
    private Object writeReplace() {
        Set<String> managed = new HashSet<>();
        for (ManagedType<?> type : getManagedTypes()) {
            managed.add(type.getJavaType().getName());
        }
        return new SerializedMetamodel(repos.getConfiguration().getId(), _id, managed);
    }

    private void readObject(ObjectInputStream in) throws InvalidObjectException {
        throw new InvalidObjectException(
                _loc.get("serial-proxy-required", getClass().getName()).getMessage());
    }

    /**
     * Serialized form of a metamodel. It resolves to the metamodel of an open persistence unit of
     * the same name, preferring the metamodel it was written from, then the one that manages most
     * of its classes.
     */
    private record SerializedMetamodel(String unitName, String id, Set<String> managedClasses) implements Serializable {
        private Object readResolve() throws ObjectStreamException {
            MetamodelImpl model = EntityManagerFactoryImpl.findMetamodel(unitName, id, managedClasses);
            if (model == null) {
                throw new InvalidObjectException(
                        _loc.get("serial-no-unit", unitName).getMessage());
            }
            return model;
        }
    }

    /**
     *  Return the metamodel embeddable type representing the embeddable class.
     *
     *  @param clazz  the type of the represented embeddable class
     *  @return the metamodel embeddable type
     *  @throws IllegalArgumentException if not an embeddable class
     */
    @Override
    public <X> EmbeddableType<X> embeddable(Class<X> clazz) {
        EmbeddableType<X> result = (EmbeddableType<X>) find(clazz, _embeddables, EMBEDDABLE, false);
        if (result == null) {
            throw new IllegalArgumentException(_loc.get("type-not-embeddable", clazz == null ? "null" : clazz.getName())
                    .getMessage());
        }
        return result;
    }

    @Override
    public EntityType<?> entity(String entityName) {
        return getEntityValuesOnly().parallelStream()
                .filter(et -> et.getName().contentEquals(entityName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(_loc.get(
                                "invalid_entity_argument",
                                "load",
                                entityName == null ? "null" : Exceptions.toString(entityName))
                        .getMessage()));
    }

    /**
     *  Return the metamodel entity type representing the entity.
     *  @param clazz  the type of the represented entity
     *  @return the metamodel entity type
     *  @throws IllegalArgumentException if not an entity
     */
    @Override
    public <X> EntityType<X> entity(Class<X> clazz) {
        EntityType<X> result = (EntityType<X>) find(clazz, _entities, ENTITY, false);
        if (result == null) {
            throw new IllegalArgumentException(_loc.get("type-not-entity", clazz == null ? "null" : clazz.getName())
                    .getMessage());
        }
        return result;
    }

    public <X> EntityType<X> entityImpl(Class<X> clazz) {
        return (EntityType<X>) find(clazz, _entities, ENTITY, true);
    }

    /*
     * Return the most up-to-date entity only set in the current meta model.
     */
    private Collection<EntityType<?>> getEntityValuesOnly() {
        if (_entitiesOnlySet == null) {
            _entitiesOnlySet = new HashSet<>();
            for (Class<?> cls : _entities.keySet()) {
                // if key indicates it is a embeddable, do not add to the _entitiesOnlySet.
                if (!_embeddables.containsKey(cls)) {
                    _entitiesOnlySet.add(_entities.get(cls));
                }
            }
        }
        return _entitiesOnlySet;
    }

    /**
     * Return the metamodel embeddable types.
     * @return the metamodel embeddable types
     */
    @Override
    public Set<EmbeddableType<?>> getEmbeddables() {
        return unmodifiableSet(_embeddables.values());
    }

    /**
     * Return the metamodel entity types.
     * @return the metamodel entity types
     */
    @Override
    public Set<EntityType<?>> getEntities() {
        return unmodifiableSet(getEntityValuesOnly());
    }

    /**
     *  Return the metamodel managed types.
     *  @return the metamodel managed types
     */
    @Override
    public Set<ManagedType<?>> getManagedTypes() {
        Set<ManagedType<?>> result = new HashSet<>();
        result.addAll(getEntityValuesOnly());
        result.addAll(_embeddables.values());
        result.addAll(_mappedsupers.values());
        return result;
    }

    /**
     *  Return the metamodel managed type representing the
     *  entity, mapped superclass, or embeddable class.
     *  @param clazz the type of the represented managed class
     *  @return the metamodel managed type
     *  @throws IllegalArgumentException if not a managed class
     */
    @Override
    public <X> ManagedType<X> managedType(Class<X> clazz) {
        if (_embeddables.containsKey(clazz)) {
            return (EmbeddableType<X>) _embeddables.get(clazz);
        }
        if (_entities.containsKey(clazz)) {
            return (EntityType<X>) _entities.get(clazz);
        }
        if (_mappedsupers.containsKey(clazz)) {
            return (MappedSuperclassType<X>) _mappedsupers.get(clazz);
        }
        throw new IllegalArgumentException(_loc.get("type-not-managed", clazz).getMessage());
    }

    /**
     *  Return the type representing the basic, entity, mapped superclass, or embeddable class.
     *  This method differs from {@linkplain #managedType(Class)} as it also creates a basic or pesudo
     *  type for the given class argument if not already available in this receiver.
     *
     *  @param cls  the type of the represented managed class
     *  @return the metamodel managed type
     *  @throws IllegalArgumentException if not a managed class
     */
    public <X> Type<X> getType(Class<X> cls) {
        try {
            return managedType(cls);
        } catch (IllegalArgumentException ex) {
            if (_basics.containsKey(cls)) {
                return (Type<X>) _basics.get(cls);
            }
            if (_pseudos.containsKey(cls)) {
                return (Type<X>) _pseudos.get(cls);
            }
            if (java.util.Map.class.isAssignableFrom(cls)) {
                Types.PseudoEntity<X> pseudo = new Types.PseudoEntity(cls, this);
                _pseudos.put(cls, pseudo);
                return pseudo;
            } else {
                Type<X> basic = new Types.Basic<>(cls);
                _basics.put(cls, basic);
                return basic;
            }
        }
    }

    public static PersistenceType getPersistenceType(ClassMetaData meta) {
        if (meta == null) {
            return BASIC;
        }
        if (meta.isAbstract()) {
            return MAPPED_SUPERCLASS;
        }
        if (meta.isEmbeddable()) {
            return EMBEDDABLE;
        }
        return ENTITY;
    }

    /**
     * Looks up the given container for the managed type representing the given Java class.
     * The managed type may become instantiated as a side-effect.
     */
    private <V extends ManagedType<?>> V find(
            Class<?> cls, Map<Class<?>, V> container, PersistenceType expected, boolean implFind) {
        if (container.containsKey(cls)) {
            if (implFind || expected != ENTITY || !_embeddables.containsKey(cls)) {
                return container.get(cls);
            }
        }
        ClassMetaData meta = repos.getMetaData(cls, null, false);
        if (meta != null) {
            instantiate(cls, meta, container, expected);
        }
        return container.get(cls);
    }

    /**
     * Instantiate
     * @param <X>
     * @param <V>
     * @param cls
     * @param container
     * @param expected
     */
    private <X, V extends ManagedType<?>> void instantiate(
            Class<X> cls, ClassMetaData meta, Map<Class<?>, V> container, PersistenceType expected) {
        PersistenceType actual = getPersistenceType(meta);
        if (actual != expected) {
            if (!meta.isEmbeddable() || actual != PersistenceType.ENTITY || expected != PersistenceType.EMBEDDABLE) {
                throw new IllegalArgumentException(
                        _loc.get("type-wrong-category", cls, actual, expected).getMessage());
            }
        }
        switch (actual) {
            case EMBEDDABLE:
                Types.Embeddable<X> embedded = new Types.Embeddable<>(meta, this);
                _embeddables.put(cls, embedded);
                populate(embedded);
            // no break : embeddables are stored as both entity and embeddable containers
            case ENTITY:
                Types.Entity<X> entity = new Types.Entity<>(meta, this);
                _entities.put(cls, entity);
                _entitiesOnlySet = null;
                populate(entity);
                break;
            case MAPPED_SUPERCLASS:
                Types.MappedSuper<X> mapped = new Types.MappedSuper<>(meta, this);
                _mappedsupers.put(cls, mapped);
                populate(mapped);
                break;
            default:
                throw new InternalException(cls.getName());
        }
    }

    public <T> Set<T> unmodifiableSet(Collection<T> coll) {
        HashSet<T> result = new HashSet<>();
        for (T t : coll) {
            result.add(t);
        }
        return result;
    }

    static CollectionType categorizeCollection(Class<?> cls) {
        if (Set.class.isAssignableFrom(cls)) {
            return CollectionType.SET;
        }
        if (List.class.isAssignableFrom(cls)) {
            return CollectionType.LIST;
        }
        if (Collection.class.isAssignableFrom(cls)) {
            return CollectionType.COLLECTION;
        }
        if (Map.class.isAssignableFrom(cls)) {
            return CollectionType.MAP;
        }

        throw new InternalException(cls.getName() + " not a collection");
    }

    /**
     * Populate the static fields of the canonical type.
     */
    public <X> void populate(AbstractManagedType<X> type) {
        Class<X> cls = type.getJavaType();
        Class<?> mcls = repos.getMetaModel(cls, true);
        if (mcls == null) {
            return;
        }
        StaticMetamodel anno = mcls.getAnnotation(StaticMetamodel.class);
        if (anno == null) {
            throw new IllegalArgumentException(
                    _loc.get("meta-class-no-anno", mcls.getName(), cls.getName(), StaticMetamodel.class.getName())
                            .getMessage());
        }

        if (cls != anno.value()) {
            throw new IllegalStateException(_loc.get("meta-class-mismatch", mcls.getName(), cls.getName(), anno.value())
                    .getMessage());
        }

        for (Field mf : mcls.getDeclaredFields()) {
            int mod = mf.getModifiers();
            if (Modifier.isStatic(mod) && Modifier.isFinal(mod)) {
                // JPA 3.2 String constants such as QUERY_ and MAPPING_
                continue;
            }
            if (MANAGED_TYPE_FIELD.equals(mf.getName()) && ManagedType.class.isAssignableFrom(mf.getType())) {
                populateManagedTypeField(mf, type);
                continue;
            }
            if (TypedQueryReference.class.isAssignableFrom(mf.getType())
                    || EntityGraph.class.isAssignableFrom(mf.getType())) {
                // set by populateNamedReferences
                _namedReferenceFields.put(mf, cls);
                continue;
            }
            if (!Attribute.class.isAssignableFrom(mf.getType())) {
                Log log = repos.getLog();
                if (log.isTraceEnabled()) {
                    log.trace(_loc.get("meta-field-not-param", mcls, mf.getName(), toTypeName(mf.getGenericType()))
                            .getMessage());
                }
                continue;
            }
            ParameterizedType mfType = null;
            Attribute<? super X, ?> f = null;
            try {
                mfType = getParameterizedType(mf); // metamodel type
                if (mfType == null) {
                    continue;
                }
                f = type.getAttribute(mf.getName()); // persistent type

                // populate the static field with persistent type information
                mf.set(null, f);
            } catch (Exception e) {
                throw new RuntimeException(
                        _loc.get("meta-field-mismatch", new Object[] {
                                    mf.getName(),
                                    mcls.getName(),
                                    mfType == null ? toTypeName(mf.getGenericType()) : toTypeName(mfType),
                                    f == null ? "none" : f.getJavaType().getName()
                                })
                                .getMessage(),
                        e);
            }
        }
    }

    /**
     * Sets the JPA 3.2 TypedQueryReference and EntityGraph fields of the canonical metamodel
     * classes. A field is matched to the named query or named entity graph whose name gives the
     * name of the field, as derived by {@link #toQueryReferenceFieldName(String)} and
     * {@link #toEntityGraphFieldName(String)}. If several names give the same field name, the
     * one declared by the managed type of the metamodel class is taken; if that does not decide,
     * the field is left unset. The suppliers are only called if a metamodel class declares a
     * field of the respective type.
     *
     * @param queries the named queries with the classes that declare them
     * @param graphs the named entity graphs with their entity types
     */
    public void populateNamedReferences(
            Supplier<? extends Collection<NamedReference>> queries,
            Supplier<? extends Collection<NamedReference>> graphs) {
        Map<String, List<NamedReference>> queryFields = null;
        Map<String, List<NamedReference>> graphFields = null;
        for (Map.Entry<Field, Class<?>> entry : _namedReferenceFields.entrySet()) {
            Field mf = entry.getKey();
            List<NamedReference> candidates;
            if (TypedQueryReference.class.isAssignableFrom(mf.getType())) {
                if (queryFields == null) {
                    queryFields = byFieldName(queries.get(), true);
                }
                candidates = queryFields.get(mf.getName());
            } else {
                if (graphFields == null) {
                    graphFields = byFieldName(graphs.get(), false);
                }
                candidates = graphFields.get(mf.getName());
            }
            NamedReference ref = selectNamedReference(mf, entry.getValue(), candidates);
            if (ref == null || !mf.getType().isInstance(ref.value())) {
                continue;
            }
            try {
                mf.set(null, ref.value());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static Map<String, List<NamedReference>> byFieldName(Collection<NamedReference> refs, boolean query) {
        Map<String, List<NamedReference>> result = new HashMap<>();
        for (NamedReference ref : refs) {
            String fieldName = query ? toQueryReferenceFieldName(ref.name()) : toEntityGraphFieldName(ref.name());
            result.computeIfAbsent(fieldName, k -> new ArrayList<>()).add(ref);
        }
        return result;
    }

    /**
     * Selects the named query or graph for a field of the metamodel class of the given managed
     * type among those whose names give the name of the field. Returns null and logs a warning
     * if the choice is ambiguous.
     */
    private NamedReference selectNamedReference(Field mf, Class<?> managedType, List<NamedReference> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        NamedReference declared = null;
        for (NamedReference ref : candidates) {
            if (ref.declaringType() == managedType) {
                if (declared != null) {
                    declared = null;
                    break;
                }
                declared = ref;
            }
        }
        if (declared == null) {
            List<String> names = new ArrayList<>();
            for (NamedReference ref : candidates) {
                names.add(ref.name());
            }
            Log log = repos.getLog();
            if (log.isWarnEnabled()) {
                log.warn(_loc.get(
                                "meta-field-ambiguous-name",
                                mf.getDeclaringClass().getName(),
                                mf.getName(),
                                names)
                        .getMessage());
            }
        }
        return declared;
    }

    /**
     * A named query or named entity graph to set in the fields of the canonical metamodel classes.
     *
     * @param name the name of the query or graph
     * @param declaringType the class that declares the query, or the entity type of the graph;
     * null if not known
     * @param value the TypedQueryReference or EntityGraph
     */
    public record NamedReference(String name, Class<?> declaringType, Object value) {}

    /**
     * Gets the name of the JPA 3.2 metamodel field that holds the TypedQueryReference of the
     * named query of the given name: the name with any character that is not allowed in a Java
     * identifier replaced by an underscore, enclosed in underscores.
     */
    public static String toQueryReferenceFieldName(String queryName) {
        return toEntityGraphFieldName(queryName) + '_';
    }

    /**
     * Gets the name of the JPA 3.2 metamodel field that holds the named entity graph of the
     * given name: the name with any character that is not allowed in a Java identifier replaced
     * by an underscore, prefixed with an underscore.
     */
    public static String toEntityGraphFieldName(String graphName) {
        StringBuilder sb = new StringBuilder("_");
        for (int i = 0; i < graphName.length(); i++) {
            char c = graphName.charAt(i);
            if (Character.isJavaIdentifierPart(c) && !Character.isIdentifierIgnorable(c)) {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    /**
     * Sets the JPA 3.2 class_ field of a canonical metamodel class to the given managed type.
     * An embeddable is populated as embeddable and then as entity, the embeddable type is
     * preferred if the field can hold it.
     */
    private void populateManagedTypeField(Field mf, AbstractManagedType<?> type) {
        Class<?> fieldType = mf.getType();
        EmbeddableType<?> embeddable = _embeddables.get(type.getJavaType());
        ManagedType<?> value = fieldType.isInstance(embeddable) ? embeddable : type;
        if (!fieldType.isInstance(value)) {
            if (value == embeddable) {
                // the entity pass follows
                return;
            }
            throw new IllegalStateException(managedTypeFieldMismatch(mf, type));
        }
        try {
            mf.set(null, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(managedTypeFieldMismatch(mf, type), e);
        }
    }

    private String managedTypeFieldMismatch(Field mf, AbstractManagedType<?> type) {
        return _loc.get("meta-class-field-mismatch", new Object[] {
                    mf.getName(),
                    mf.getDeclaringClass().getName(),
                    toTypeName(mf.getGenericType()),
                    type.getPersistenceType()
                })
                .getMessage();
    }

    /**
     * Gets the parameterized type of the given field after validating.
     *
     * @return the field's type as a parameterized type. If the field
     * is not parameterized type (that can happen for non-canonical
     * metamodel or weaving process introducing synthetic fields),
     * returns null.
     */
    ParameterizedType getParameterizedType(Field mf) {
        java.lang.reflect.Type t = mf.getGenericType();
        if (!(t instanceof ParameterizedType)) {
            repos.getLog()
                    .warn(_loc.get("meta-field-not-param", mf.getDeclaringClass(), mf.getName(), toTypeName(t))
                            .getMessage());
            return null;
        }
        ParameterizedType mfType = (ParameterizedType) t;
        java.lang.reflect.Type[] args = mfType.getActualTypeArguments();
        if (args.length < 2) {
            throw new IllegalStateException(
                    _loc.get("meta-field-less-param", mf.getDeclaringClass(), mf.getName(), toTypeName(t))
                            .getMessage());
        }

        return mfType;
    }

    /**
     * Pretty prints a Type.
     */
    String toTypeName(java.lang.reflect.Type type) {
        if (type instanceof GenericArrayType) {
            return toTypeName(((GenericArrayType) type).getGenericComponentType()) + "[]";
        }
        if (type instanceof Class<?> cls) {
            return cls.getName();
        }
        if (!(type instanceof ParameterizedType)) {
            return type.getTypeName();
        }
        ParameterizedType pType = (ParameterizedType) type;
        java.lang.reflect.Type[] args = pType.getActualTypeArguments();
        StringBuilder tmp = new StringBuilder(pType.getRawType().toString());
        for (int i = 0; i < args.length; i++) {
            tmp.append((i == 0) ? '<' : ',');
            tmp.append(toTypeName(args[i]));
            if (i == args.length - 1) {
                tmp.append('>');
            }
        }
        return tmp.toString();
    }

    /**
     * Validates the given field of the meta class matches the given
     * FieldMetaData and
     * @param <X>
     * @param <Y>
     * @param mField
     * @param member
     */
    void validate(Field metaField, FieldMetaData fmd) {}

    <X, Y> void validate(Field mField, Member<X, Y> member) {
        if (!ParameterizedType.class.isInstance(mField.getGenericType())) {
            throw new IllegalArgumentException(
                    _loc.get("meta-bad-field", mField).getMessage());
        }
        ParameterizedType mfType = (ParameterizedType) mField.getGenericType();
        java.lang.reflect.Type[] args = mfType.getActualTypeArguments();
        java.lang.reflect.Type owner = args[0];
        if (member.getDeclaringType().getJavaType() != owner) {
            throw new IllegalArgumentException(
                    _loc.get("meta-bad-field-owner", mField, owner).getMessage());
        }
    }

    @Override
    public Class classForName(String name, String[] imports) {
        throw new UnsupportedOperationException();
    }

    @Override
    public AggregateListener getAggregateListener(String tag) {
        throw new UnsupportedOperationException();
    }

    @Override
    public OpenJPAConfiguration getConfiguration() {
        return repos.getConfiguration();
    }

    @Override
    public FilterListener getFilterListener(String tag) {
        throw new UnsupportedOperationException();
    }

    @Override
    public QueryContext getQueryContext() {
        throw new UnsupportedOperationException();
    }
}
