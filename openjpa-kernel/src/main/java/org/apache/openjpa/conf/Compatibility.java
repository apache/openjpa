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
package org.apache.openjpa.conf;

/**
 * Struct encompassing backwards-compatibility options.
 */
public class Compatibility {

    /**
     * If a JPQL statement is not compliant with the JPA specification,
     * fail to parse it.
     *
     * @since 1.1.0
     */
    public static final int JPQL_STRICT = 0;

    /**
     * If a JPQL statement is not compliant with the JPA specification,
     * warn the first time that statement is parsed.
     *
     * @since 1.1.0
     */
    public static final int JPQL_WARN = 1;

    /**
     * Allow non-compliant extensions of JPQL.
     *
     * @since 1.1.0
     */
    public static final int JPQL_EXTENDED = 2;

    private boolean _strictIdValues = false;
    private boolean _hollowLookups = true;
    private boolean _checkStore = false;
    private boolean _copyIds = false;
    private boolean _closeOnCommit = true;
    private boolean _quotedNumbers = false;
    private boolean _nonOptimisticVersionCheck = false;
    private int _jpql = JPQL_WARN;
    private boolean _storeMapCollectionInEntityAsBlob = false;
    private boolean _flushBeforeDetach = false;
    private boolean _cascadeWithDetach = false;
    private boolean _useJPA2DefaultOrderColumnName = true;
    private boolean _useSpecDefaultMapKeyColumnName = true;
    private boolean _copyOnDetach = false;
    private boolean _privatePersistentProperties = false;
    private boolean _autoOff = true;
    private boolean _superclassDiscriminatorStrategyByDefault = true;
    private boolean _isAbstractMappingUniDirectional = false;
    private boolean _isNonDefaultMappingAllowed = false;
    private boolean _reloadOnDetach = false;
    private boolean _ignoreDetachedStateFieldForProxySerialization = false;
    private boolean _checkDatabaseForCascadePersistToDetachedEntity = false;
    private boolean _overrideContextClassloader = true;
    private boolean _parseAnnotationsForQueryMode = true;
    private boolean _convertPositionalParametersToNamed = false;

    private boolean _useListAttributeForArrays = false;
    private boolean _metaFactoriesAreStrict = false;
    private boolean _resetFlushFlagForCascadePersist = true; // OPENJPA-2051
    private boolean _singletonLifecycleEventManager = false;
    private boolean _filterPCRegistryClasses = false; // OPENJPA-2288
    private boolean _returnNullOnEmptyAggregateResult = true; // OPENJPA-1794
    private boolean _cacheNonDefaultFetchPlanQueries = false; // OPENJPA-2414
    private boolean _specCompliantSchemaGeneration = false; // OPENJPA-2940
    private boolean _materializeQueryResultList = true; // OPENJPA-2989
    private boolean _cleanupOwnedTablesOnBulkDelete = true; // OPENJPA-2990
    private boolean _mapAutoApplyConvertedFields = true; // OPENJPA-3073
    private boolean _emulateNativeSequences = true; // OPENJPA-3014
    private boolean _allowNestedCompoundSelection = false; // OPENJPA-2991
    private boolean _flushAfterInMemoryBulkOperation = true; // OPENJPA-2951
    private boolean _resolveConverterTypeHierarchy = true; // OPENJPA-2944
    private boolean _updatedReservedWords = true; // OPENJPA-3074
    private boolean _compareConvertedValuesByEquals = true; // OPENJPA-3106
    private boolean _applyEntityResultOptimisticLock = false; // OPENJPA-3150
    private boolean _useGeneratorNamedAfterEntity = false; // OPENJPA-3149
    private boolean _joinClassAsAttribute = false; // OPENJPA-3112
    private boolean _applyXmlConverters = true; // OPENJPA-3137
    private boolean _decimalLiteralsAsBigDecimal = false; // OPENJPA-3117
    private boolean _autoApplyToPrimitivesAndCollections = true; // OPENJPA-3153
    private boolean _immutableNamedEntityGraphs = true; // OPENJPA-3136
    private boolean _convertBasicMapKeyAndValue = true; // OPENJPA-3154
    private boolean _fetchJoinRootOnce = true; // OPENJPA-3175
    private boolean _mapsIdColumnsNamedAfterIdAttribute = false; // OPENJPA-2485
    private boolean _secondaryTablesUseTableOptions = false; // OPENJPA-3146

    /**
     * Whether to require exact identity value types when creating object
     * ids from a class and value. Defaults to false.
     */
    public boolean getStrictIdentityValues() {
        return _strictIdValues;
    }

    /**
     * Whether to require exact identity value types when creating object
     * ids from a class and value. Defaults to false.
     */
    public void setStrictIdentityValues(boolean strictVals) {
        _strictIdValues = strictVals;
    }

    /**
     * Whether to turn collection/map tracing off in case of more number of modifications.
     * Defaults to true.
     */
    public boolean getAutoOff() {
        return _autoOff;
    }

    /**
     * Whether to turn collection/map tracing off in case of more number of modifications.
     * Defaults to true.
     */
    public void setAutoOff(boolean autoOff) {
        _autoOff = autoOff;
    }

    /**
     * Whether to add class criteria for super class discreminator strategy.
     * Defaults to false.
     */
    public boolean getSuperclassDiscriminatorStrategyByDefault() {
        return _superclassDiscriminatorStrategyByDefault;
    }

    /**
     * Whether to add class criteria for super class discreminator strategy.
     * Defaults to false.
     */
    public void setSuperclassDiscriminatorStrategyByDefault(boolean superclassDiscriminatorStrategyByDefault) {
        _superclassDiscriminatorStrategyByDefault = superclassDiscriminatorStrategyByDefault;
    }

    /**
     * Whether to interpret quoted numbers in query strings as numbers.
     * OpenJPA versions 0.3.1 and prior treated them as numbers; more recent
     * versions treat them as strings.
     */
    public boolean getQuotedNumbersInQueries() {
        return _quotedNumbers;
    }

    /**
     * Whether to interpret quoted numbers in query strings as numbers.
     * OpenJPA versions 0.3.1 and prior treated them as numbers; more recent
     * versions treat them as strings.
     */
    public void setQuotedNumbersInQueries(boolean quotedNumbers) {
        _quotedNumbers = quotedNumbers;
    }

    /**
     * Whether to return hollow instances to broker lookups with a
     * <code>validate</code> parameter of false. OpenJPA versions prior to
     * 0.4.0 did not return hollow instances without special configuration
     * (the <code>ObjectLookupMode</code>). Beginning with 0.4.0, hollow
     * objects are the default.
     */
    public boolean getValidateFalseReturnsHollow() {
        return _hollowLookups;
    }

    /**
     * Whether to return hollow instances to broker lookups with a
     * <code>validate</code> parameter of false. OpenJPA versions prior to
     * 0.4.0 did not return hollow instances without special configuration
     * (the <code>ObjectLookupMode</code>). Beginning with 0.4.0, hollow
     * objects are the default.
     */
    public void setValidateFalseReturnsHollow(boolean hollow) {
        _hollowLookups = hollow;
    }

    /**
     * Whether to check the datastore for the existence of a nontransactional
     * cached object in broker lookups with a <code>validate</code> parameter
     * of true. OpenJPA versions prior to 0.4.0 checked the datastore.
     */
    public boolean getValidateTrueChecksStore() {
        return _checkStore;
    }

    /**
     * Whether to check the datastore for the existence of a nontransactional
     * cached object in broker lookups with a <code>validate</code> parameter
     * of true. OpenJPA versions prior to 0.4.0 checked the datastore.
     */
    public void setValidateTrueChecksStore(boolean check) {
        _checkStore = check;
    }

    /**
     * Whether to copy identity objects before returning them to client code.
     * Versions of OpenJPA prior to 0.3.0 always copied identity objects. Also,
     * you should configure OpenJPA to copy identity objects if you mutate them
     * after use.
     */
    public boolean getCopyObjectIds() {
        return _copyIds;
    }

    /**
     * Whether to copy identity objects before returning them to client code.
     * Versions of OpenJPA prior to 0.3.0 always copied identity objects. Also,
     * you should configure OpenJPA to copy identity objects if you mutate them
     * after use.
     */
    public void setCopyObjectIds(boolean copy) {
        _copyIds = copy;
    }

    /**
     * Whether to close the broker when the managed transaction commits.
     * Versions of OpenJPA prior to 0.3.0 did not close the broker.
     */
    public boolean getCloseOnManagedCommit() {
        return _closeOnCommit;
    }

    /**
     * Whether to close the broker when the managed transaction commits.
     * Versions of OpenJPA prior to 0.3.0 did not close the broker.
     */
    public void setCloseOnManagedCommit(boolean close) {
        _closeOnCommit = close;
    }

    /**
     * Whether or not to perform a version check on instances being updated
     * in a datastore transaction. Version of OpenJPA prior to 0.4.1 always
     * forced a version check.
     */
    public void setNonOptimisticVersionCheck(boolean nonOptimisticVersionCheck) {
        _nonOptimisticVersionCheck = nonOptimisticVersionCheck;
    }

    /**
     * Whether or not to perform a version check on instances being updated
     * in a datastore transaction. Version of OpenJPA prior to 0.4.1 always
     * forced a version check.
     */
    public boolean getNonOptimisticVersionCheck() {
        return _nonOptimisticVersionCheck;
    }

    /**
     * Whether or not JPQL extensions are allowed. Defaults to
     * {@link #JPQL_STRICT}.
     *
     * @since 1.1.0
     * @see #JPQL_WARN
     * @see #JPQL_STRICT
     * @see #JPQL_EXTENDED
     */
    public int getJPQL() {
        return _jpql;
    }

    /**
     * Whether or not JPQL extensions are allowed. Possible values: "warn",
     * "strict", "extended".
     *
     * @since 1.1.0
     * @see #JPQL_WARN
     * @see #JPQL_STRICT
     * @see #JPQL_EXTENDED
     */
    public void setJPQL(String jpql) {
        if ("warn".equals(jpql)) {
            _jpql = JPQL_WARN;
        } else if ("strict".equals(jpql)) {
            _jpql = JPQL_STRICT;
        } else if ("extended".equals(jpql)) {
            _jpql = JPQL_EXTENDED;
        } else {
            throw new IllegalArgumentException(jpql);
        }
    }

    /**
     * Whether if map and collection in entity are stored as blob.
     * Defaults to <code>false</code>.
     *
     * @since 1.1.0
     */
    public boolean getStoreMapCollectionInEntityAsBlob() {
        return _storeMapCollectionInEntityAsBlob;
    }

    /**
     * Whether if map and collection in entity are stored as blob.
     * Defaults to <code>false</code>.
     *
     * @since 1.1.0
     */
    public void setStoreMapCollectionInEntityAsBlob(boolean storeAsBlob) {
        _storeMapCollectionInEntityAsBlob = storeAsBlob;
    }

    /**
     * Whether OpenJPA should flush changes before detaching or serializing an
     * entity. In JPA this is usually false, but other persistence frameworks
     * (ie JDO) may expect it to be true.
     * <P>Prior to version 1.0.3 and 1.2.0 changes were always flushed.
     *
     * @since 1.0.3
     * @since 1.2.0
     * @return true if changes should be flushed, otherwise false.
     */
    public boolean getFlushBeforeDetach() {
        return _flushBeforeDetach;
    }

    /**
     * Whether OpenJPA should ignore the DetachedStateField value when
     * determining if our Proxy classes should be removed during serialization.
     * <P>Starting with version 2.0.0, when the DetachedStateFiled==true, the
     * build time $proxy classes will not be removed.
     * <P>Prior to version 2.0.0, the DetachedStateFiled was not used and
     * the $proxy classes were not being removed during serialization after
     * the Persistence context was cleared.
     *
     * @param ignoreDSF if true the old Proxy serialization behavior will be used.
     *
     * @since 2.0.0
     */
    public void setIgnoreDetachedStateFieldForProxySerialization(boolean ignoreDSF) {
        _ignoreDetachedStateFieldForProxySerialization = ignoreDSF;
    }

    /**
     * Whether OpenJPA should ignore the DetachedStateField value when
     * determining if our Proxy classes should be removed during serialization.
     * <P>Starting with version 2.0.0, when the DetachedStateFiled==true, the
     * build time $proxy classes will not be removed.
     * <P>Prior to version 2.0.0, the DetachedStateFiled was not used and
     * the $proxy classes were not being removed during serialization after
     * the Persistence context was cleared.
     *
     * @since 2.0.0
     * @return true if the old Proxy serialization will be used, otherwise false.
     */
    public boolean getIgnoreDetachedStateFieldForProxySerialization() {
        return _ignoreDetachedStateFieldForProxySerialization;
    }

    public boolean getConvertPositionalParametersToNamed() {
        return _convertPositionalParametersToNamed;
    }

    public void setConvertPositionalParametersToNamed(boolean c) {
        _convertPositionalParametersToNamed = c;
    }

    /**
     * Whether OpenJPA should flush changes before detaching or serializing an
     * entity. In JPA this is usually false, but other persistence frameworks
     * (ie JDO) may expect it to be true.
     * <P>Prior to version 1.0.3 and 1.2.0 changes were always flushed.
     *
     * @param beforeDetach if true changes will be flushed before detaching or
     * serializing an entity.
     *
     * @since 1.0.3
     * @since 1.2.0
     */
    public void setFlushBeforeDetach(boolean beforeDetach) {
        _flushBeforeDetach = beforeDetach;
    }

    /**
     * Affirms if detached entities are copy of the managed instances.
     * Before this option is introduced, detached entities were by default
     * copies of the managed entities unless the entire cache is detached, only
     * then the detachment was in-place.
     * This option changes the default behavior such that detachment is now
     * in-place by default. To emulate the previous copy-on-detach behavior
     * set this option to true.
     *
     * If the entire cache is being detached (when the persistence context is
     * closed, for example), the detachement
     *
     * @since 2.0.0
     */
    public boolean getCopyOnDetach() {
        return _copyOnDetach;
    }

    /**
     * Sets if detached entities are copy of the managed instances.
     * Before this option is introduced, detached entities were by default
     * copies of the managed entities unless the entire cache is detached, only
     * then the detachment was in-place.
     * This option changes the default behavior such that detachment is now
     * in-place by default. To emulate the previous copy-on-detach behavior
     * set this option to true.
     *
     * @since 2.0.0
     */
    public void setCopyOnDetach(boolean copyOnDetach) {
        _copyOnDetach = copyOnDetach;
    }

    /**
     * Whether openjpa will always cascade on detach, regardless of the
     * cascade setting.
     *
     * @return true if cascade will always occur, false if cascade will only
     * occur if it is specified in metadata
     *
     * @since 2.0.0
     */
    public boolean getCascadeWithDetach() {
        return _cascadeWithDetach;
    }

    /**
     * Whether openjpa should always cascade on detach, regardless of the
     * cascade setting.
     *
     * @param cascadeWithDetach true if cascade should always occur, false if
     * it should only occur if specified in metadata
     *
     * @since 2.0.0
     */
    public void setCascadeWithDetach(boolean cascadeWithDetach) {
        _cascadeWithDetach = cascadeWithDetach;
    }

    /**
     * Whether OpenJPA should use the new default order column name defined
     * by JPA 2.0: name; "_"; "ORDER" or the pre-JPA 2.0 default name "ordr".
     *
     * @since 2.0.0
     * @return true if the JPA2 default name should be used
     */
    public boolean getUseJPA2DefaultOrderColumnName() {
        return _useJPA2DefaultOrderColumnName;
    }

    /**
     * Whether OpenJPA should use the new default order column name defined
     * by JPA 2.0: name; "_"; "ORDER" or the pre-JPA 2.0 default name "ordr".
     *
     * @param useJPA2Name true if the JPA 2.0 default name should be used.  false if
     * the 1.x name should be used.
     *
     * @since 2.0.0
     */
    public void setUseJPA2DefaultOrderColumnName(boolean useJPA2Name) {
        _useJPA2DefaultOrderColumnName = useJPA2Name;
    }

    /**
     * Whether OpenJPA should use the default map key column name defined by
     * section 11.1.35 of the specification: name; "_"; "KEY" or the name used
     * before OpenJPA 4.2.0, "key" (which dictionaries usually turn into
     * "KEY0", as "KEY" is a reserved word).
     *
     * @since 4.2.0
     * @return true if the specification default name should be used
     */
    public boolean getUseSpecDefaultMapKeyColumnName() {
        return _useSpecDefaultMapKeyColumnName;
    }

    /**
     * Whether OpenJPA should use the default map key column name defined by
     * section 11.1.35 of the specification: name; "_"; "KEY" or the name used
     * before OpenJPA 4.2.0, "key" (which dictionaries usually turn into
     * "KEY0", as "KEY" is a reserved word).
     *
     * @param useSpecName true if the specification default name should be
     * used.  false if the pre-4.2.0 name should be used.
     *
     * @since 4.2.0
     */
    public void setUseSpecDefaultMapKeyColumnName(boolean useSpecName) {
        _useSpecDefaultMapKeyColumnName = useSpecName;
    }

    /**
     * Whether OpenJPA allows private, non-transient properties to be
     * persistent.  Prior to OpenJPA 2.0, if property access was used,
     * private properties were considered persistent. This is contrary to the
     * JPA specification, which states that persistent properties must be
     * public or protected.  The default value is false.
     *
     * @since 2.0.0
     * @return true if non-transient private properties should be persistent
     */
    public boolean getPrivatePersistentProperties() {
        return _privatePersistentProperties;
    }

    /**
     * Whether OpenJPA allows private, non-transient properties to be
     * persistent.  Prior to OpenJPA 2.0, if property access was used,
     * private properties were considered persistent. This is contrary to the
     * JPA specification, which states that persistent properties must be
     * public or protected.
     *
     * @param privateProps true if non-transient private properties
     *        should be persistent
     * @since 2.0.0
     */
    public void setPrivatePersistentProperties(boolean privateProps) {
        _privatePersistentProperties = privateProps;
    }

    /**
     * Whether OpenJPA allows bi-directional relationship in the MappedSuperclass.
     * Prior to OpenJPA 2.0, the bi-directional relationship in the MappedSuperclass,
     * is not blocked. This is contrary to the JPA specification, which states that
     * persistent relationships defined by a mapped superclass must be
     * unidirectional.
     *
     * @param isAbstractMappingUniDirectional true if relationship defined in the
     *        MappedSuperclass must be uni-directional
     * @since 2.0.0
     */
    public void setAbstractMappingUniDirectional(boolean isAbstractMappingUniDirectional) {
        _isAbstractMappingUniDirectional = isAbstractMappingUniDirectional;
    }

    /**
     * Whether OpenJPA allows bi-directional relationship in the MappedSuperclass.
     * Prior to OpenJPA 2.0, the bi-directional relationship in the MappedSuperclass,
     * is not blocked. This is contrary to the JPA specification, which states that
     * persistent relationships defined by a mapped superclass must be
     * unidirectional. The default value is false.
     *
     * @since 2.0.0
     */
    public boolean isAbstractMappingUniDirectional() {
        return _isAbstractMappingUniDirectional;
    }

    /**
     * Whether OpenJPA allows non-default entity relationship mapping.
     * Prior to OpenJPA 2.0, the non-default entity relationship mapping
     * is not allowed. JPA 2.0 spec relaxes this restriction. The
     * default value is false.
     * @since 2.0.0
     */
    public void setNonDefaultMappingAllowed(boolean isNonDefaultMappingAllowed) {
        _isNonDefaultMappingAllowed = isNonDefaultMappingAllowed;
    }

    /**
     * Whether OpenJPA allows non-default entity relationship mapping.
     * Prior to OpenJPA 2.0, the non-default entity relationship mapping
     * is not allowed. JPA 2.0 spec relaxes this restriction. The
     * default value is false.
     * @since 2.0.0
     */
    public boolean isNonDefaultMappingAllowed() {
        return _isNonDefaultMappingAllowed;
    }

    /**
     * Whether OpenJPA should attempt to load fields when the DetachState
     * option is set to loaded. This also determines whether a
     * redundant copy of the version field is made. Beginning in 2.0
     * it defaults to false.
     *
     * @return the _reloadOnDetach
     *
     * @since 1.2.2
     */
    public boolean getReloadOnDetach() {
        return _reloadOnDetach;
    }

    /**
     * Whether OpenJPA should attempt to load fields when the DetachState
     * option is set to loaded. This also determines whether a
     * redundant copy of the version field is made. Beginning in 2.0
     * it defaults to false.
     *
     * @param reloadOnDetach the _reloadOnDetach to set
     *
     * @since 1.2.2
     */
    public void setReloadOnDetach(boolean reloadOnDetach) {
        _reloadOnDetach = reloadOnDetach;
    }

    /**
     * Whether OpenJPA will check the database for an Entity when cascading a persist to another Entity. This property
     * only applies for the case where we are trying to cascade a persist to an Entity which doesn't have a StateManager
     * and we can't determine if it is detached.
     *
     * @since 2.1.1
     */
    public boolean getCheckDatabaseForCascadePersistToDetachedEntity() {
        return _checkDatabaseForCascadePersistToDetachedEntity;
    }

    /**
     * Whether OpenJPA will check the database for an Entity when cascading a persist to another Entity. This property
     * only applies for the case where we are trying to cascade a persist to an Entity which doesn't have a StateManager
     * and we can't determine if it is detached.
     *
     * @since 2.1.1
     */
    public void setCheckDatabaseForCascadePersistToDetachedEntity(boolean b) {
        _checkDatabaseForCascadePersistToDetachedEntity = b;
    }

    /**
     * Whether to temporally override the thread's Context Classloader when processing
     * ORM XML documents to avoid deadlock potential with certain Classloader hierarchy
     * configurations.  Defaults to false.
     */
    public boolean getOverrideContextClassloader() {
        return _overrideContextClassloader;
    }

    /**
     * Whether to temporally override the thread's Context Classloader when processing
     * ORM XML documents to avoid deadlock potential with certain Classloader hierarchy
     * configurations.  Defaults to false.
     */
    public void setOverrideContextClassloader(boolean overrideContextClassloader) {
        _overrideContextClassloader = overrideContextClassloader;
    }

    /**
     * Whether OpenJPA will scan every persistent class in an XML mapping file for annotations prior to executing a
     * query. In practice this scan is rarely needed, but the option to enable it is present for compatibility with
     * prior releases.
     * @since 2.0.2
     * @return true if the annotations should be re-parsed when resolving MetaData in MODE_QUERY.
     */
    public boolean getParseAnnotationsForQueryMode() {
        return _parseAnnotationsForQueryMode;
    }

    /**
     * Whether OpenJPA will scan every persistent class in an XML mapping file for annotations prior to executing a
     * query. In practice this scan is rarely needed, but the option to enable it is present for compatibility with
     * prior releases.
     * @since 2.0.2
     */
    public void setParseAnnotationsForQueryMode(boolean parseAnnotationsForQueryMode) {
        _parseAnnotationsForQueryMode = parseAnnotationsForQueryMode;
    }

    /**
     * This property can be used to allow OpenJPA to use ListAttributes for all types of Arrays, not just those with the
     * &#064; PersistentCollection annotation. If the canonical metamodel classes were generated in an early version of
     * OpenJPA (e.g. 2.0.0, 2.0.1, or 2.1.0) it is recommended to set this property to true. If
     * you have generated your metamodel classes on later versions of OpenJPA (e.g. 2.2.0) you may
     * want to have this set to false.
     *
     * @since 2.2.0
     * @return true if OpenJPA will use ListAttributes for <b>all</b> arrays, false if OpenJPA will use ListAttributes
     *         for <b>only</b> arrays which use the @PersistentCollection annotation.
     */
    public boolean getUseListAttributeForArrays() {
        return _useListAttributeForArrays;
    }

    /**
     * This property can be used to allow OpenJPA to use ListAttributes for all types of Arrays, not just those with the
     * &#064;PersistentCollection annotation. If the canonical metamodel classes were generated in an early version of
     * OpenJPA (e.g. 2.0.0, 2.0.1, or 2.1.0) it is recommended to set this property to true. If
     * you have generated your metamodel classes on later versions of OpenJPA (e.g. 2.2.0) you may
     * want to have this set to false.
     * @since 2.2.0
     * @param useListAttribute
     *            whether OpenJPA will use ListAttributes for all arrays.
     */
    public void setUseListAttributeForArrays(boolean useListAttribute) {
        _useListAttributeForArrays = useListAttribute;
    }

    /**
     * Whether the MetaDataFactory and MappingFactory should be set to strict mode. If strict mode is used a
     * MetaDataFactory will only resolve MetaData (no JDBC mappings), and a MappingFactory will only resolve Mapping
     * information.
     *
     * @since 2.2.0
     * @return Whether strict mode should be used.
     */
    public boolean getMetaFactoriesAreStrict() {
        return _metaFactoriesAreStrict;
    }

    /**
     * Set whether MetaDataFactories and MappingFactories will be strictly separate.
     *
     * @since 2.2.0
     *
     * @param metaFactoriesAreStrict
     *            True if the MetaDataFactory should only process metadata, and the MappingFactory should only process
     *            mappings.
     */
    public void setMetaFactoriesAreStrict(boolean metaFactoriesAreStrict) {
        _metaFactoriesAreStrict = metaFactoriesAreStrict;
    }

    /**
     * Whether OpenJPA should reset the internal state (flush flag) when cascading a persist to another
     * Entity. That is, when a flush is performed, OpenJPA keep state to indicate the flush has been
     * performed.  In certain cascade persist scenarios the fact that a flush has been performed prior to
     * a cascade persist can cause certain entities to not be written to the database given the prior
     * flush.  This property, when set, will cause the flush flag to be reset in cascade scenarios. For more
     * details see JIRA OPENJPA-2051
     *
     * @since 2.0.x
     */
    public boolean getResetFlushFlagForCascadePersist() {
        return _resetFlushFlagForCascadePersist;
    }

    /**
     * Whether OpenJPA should reset the internal state (flush flag) when cascading a persist to another
     * Entity. That is, when a flush is performed, OpenJPA keep state to indicate the flush has been
     * performed.  In certain cascade persist scenarios the fact that a flush has been performed prior to
     * a cascade persist can cause certain entities to not be written to the database given the prior
     * flush.  This property, when set, will cause the flush flag to be reset in cascade scenarios. For more
     * details see JIRA OPENJPA-2051
     *
     * @since 2.0.x
     */
    public void setResetFlushFlagForCascadePersist(boolean b) {
        _resetFlushFlagForCascadePersist = b;
    }

    /**
     * Returns true if life cycle event manager is a singleton configuration.
     */
    public boolean isSingletonLifecycleEventManager() {
        return _singletonLifecycleEventManager;
    }

    /**
     * This property set whether each EntityManager has its own life cycle event manager.
     * By default, each EntityManager only fires events to the registered listeners to the entities
     * it manages. If the life cycle event manager is a singleton, events will be fired to listeners
     * registered to all instances of EntityManager in the same persistence unit.
     */
    public void setSingletonLifecycleEventManager(boolean singleton) {
        _singletonLifecycleEventManager = singleton;
    }

    /**
     * Whether the metadata processor should filter classes dispatched by the PCRegistry listener system.
     **/
    public boolean getFilterPCRegistryClasses() {
        return _filterPCRegistryClasses;
    }

    /**
     * Whether the metadata processor should filter classes dispatched by the PCRegistry listener system.
     **/
    public void setFilterPCRegistryClasses(boolean bool) {
        _filterPCRegistryClasses = bool;
    }

    /**
     * This property is used to specify whether the aggregate query functions
     * SUM, AVG, MAX, and MIN return null if there is no query result.  This will occur
     * if no rows are returned for the specified query predicate. The default is
     * false, meaning that 0 will be returned for functions operating on numeric
     * data.
     *
     * In compliance with the JPA specification, the default value is true.
     *
     * @return true if the result of an aggregate with an empty query result returns null.
     * @since
     *
     */
    public boolean getReturnNullOnEmptyAggregateResult() {
        return _returnNullOnEmptyAggregateResult;
    }

    /**
     * This property is used to specify whether the aggregate query functions
     * SUM, AVG, MAX, and MIN return null if there is no query result.  This will occur
     * if no rows are returned for the specified query predicate. The default is
     * false, meaning that 0 will be returned for functions operating on numeric
     * data.
     *
     * In compliance with the JPA specification, the default value is true.
     *
     * @since
     * @param returnNullOnEmptyAggregateResult whether OpenJPA will return null for aggregate
     * expressions when the query result is empty.
     */
    public void setReturnNullOnAggregateResult(boolean returnNullOnEmptyAggregateResult) {
        _returnNullOnEmptyAggregateResult = returnNullOnEmptyAggregateResult;
    }

    /**
     * Whether the SQL generated for queries executed with a modified fetch plan are cached.
     */
    public boolean getCacheNonDefaultFetchPlanQueries() {
        return _cacheNonDefaultFetchPlanQueries;
    }

    /**
     * Whether the SQL generated for queries executed with a modified fetch plan are cached.
     */
    public void setCacheNonDefaultFetchPlanQueries(boolean bool) {
        _cacheNonDefaultFetchPlanQueries = bool;
    }

    /**
     * Whether to enable JPA spec-compliant schema generation behavior.
     * When true, an explicit {@code database.action=drop} via
     * {@code Persistence.generateSchema()} will suppress a subsequent
     * {@code SynchronizeMappings=buildSchema} from re-creating tables
     * for the same JDBC URL. Defaults to false.
     *
     * @since 4.2.0
     */
    public boolean getSpecCompliantSchemaGeneration() {
        return _specCompliantSchemaGeneration;
    }

    /**
     * Whether to enable JPA spec-compliant schema generation behavior.
     *
     * @since 4.2.0
     */
    public void setSpecCompliantSchemaGeneration(boolean b) {
        _specCompliantSchemaGeneration = b;
    }

    /**
     * Whether <code>Query.getResultList()</code> copies the query result into a
     * {@link java.util.ArrayList}. When true (the default) the complete result is
     * materialized before it is returned, so the list is mutable and remains usable
     * after the query or the <code>EntityManager</code> has been closed. When false,
     * the lazy <code>org.apache.openjpa.lib.rop.ResultList</code> of releases before
     * 4.2.0 is returned, which streams rows on demand according to
     * <code>openjpa.FetchBatchSize</code> and becomes invalid on close.
     *
     * @since 4.2.0
     */
    public boolean getMaterializeQueryResultList() {
        return _materializeQueryResultList;
    }

    /**
     * Whether <code>Query.getResultList()</code> copies the query result into a
     * {@link java.util.ArrayList}. Set to false to restore the lazy, streaming
     * result list of releases before 4.2.0.
     *
     * @since 4.2.0
     */
    public void setMaterializeQueryResultList(boolean b) {
        _materializeQueryResultList = b;
    }

    /**
     * Whether <code>CriteriaBuilder.tuple()</code> and <code>CriteriaBuilder.array()</code>
     * accept compound selections as arguments. The specification forbids nesting a compound
     * selection in another one, which OpenJPA rejects with an
     * <code>IllegalArgumentException</code> by default. Set to true to restore the historic
     * OpenJPA extension that allowed arbitrarily nested tuple and array selections.
     *
     * @since 4.2.0
     */
    public boolean getAllowNestedCompoundSelection() {
        return _allowNestedCompoundSelection;
    }

    /**
     * Whether <code>CriteriaBuilder.tuple()</code> and <code>CriteriaBuilder.array()</code>
     * accept compound selections as arguments.
     *
     * @since 4.2.0
     */
    public void setAllowNestedCompoundSelection(boolean b) {
        _allowNestedCompoundSelection = b;
    }

    /**
     * Whether a bulk delete removes the rows of the join tables and element
     * collection tables owned by the deleted entities. A bulk delete never
     * cascades to related entities, but the rows of the tables owned by a
     * deleted entity are not entities themselves and would dangle on deleted
     * primary keys otherwise. Defaults to true; set to false to leave those
     * rows behind. A candidate that owns a bi-directional join table then has
     * to be deleted in memory, because the SQL bulk delete cannot maintain
     * that table; the in-memory path loads the matching instances and deletes
     * them one row at a time rather than with a single bulk statement.
     *<p>
     * A delete without any criteria empties the owned tables outright. A
     * filtered delete materializes the primary keys of the matching candidates
     * first and deletes by those keys, so it holds them in memory, spends a
     * configured query timeout per statement rather than per operation, and
     * evaluates the criteria in a statement of its own.
     *
     * @since 4.2.0
     */
    public boolean getCleanupOwnedTablesOnBulkDelete() {
        return _cleanupOwnedTablesOnBulkDelete;
    }

    /**
     * Whether a bulk delete removes the rows of the join tables and element
     * collection tables owned by the deleted entities.
     *
     * @since 4.2.0
     */
    public void setCleanupOwnedTablesOnBulkDelete(boolean b) {
        _cleanupOwnedTablesOnBulkDelete = b;
    }

    /**
     * Whether a bulk update or delete that has to be executed in memory
     * flushes the persistence context afterwards. The in-memory path applies
     * the operation to the managed instances rather than to the database, so
     * without the flush <code>executeUpdate()</code> reports a row count that
     * no statement has carried to the database yet, and the operation is lost
     * altogether if the context is cleared before it is committed. Defaults to
     * true.
     *<p>
     * The flush is not restricted to the affected instances - the kernel only
     * flushes the whole transactional cache - so unrelated pending changes of
     * the same context are written as well. Jakarta Persistence 3.1 section
     * 4.10 states that "the persistence context is not synchronized with the
     * result of the bulk update or delete", so neither flushing nor not
     * flushing is mandated; set this to false to restore the 4.1.x timing, in
     * which nothing is written until the next flush or commit. Suppressing the
     * flush does not suppress the operation itself: the matching instances are
     * still modified or marked for deletion in the persistence context and are
     * written by the next flush or at commit.
     *<p>
     * The flush also decides when the lifecycle callbacks of the affected
     * instances run: <code>@PostRemove</code> and <code>@PostUpdate</code>
     * (<code>AFTER_DELETE_PERFORMED</code> and
     * <code>AFTER_UPDATE_PERFORMED</code>) fire during a flush, so they run
     * inside <code>executeUpdate()</code> by default and at the next flush or
     * at commit when this is false.
     *<p>
     * The flush after the operation is skipped regardless of this setting when
     * the runtime cannot flush incrementally, that is when
     * {@link OpenJPAConfiguration#OPTION_INC_FLUSH} is not supported or a
     * savepoint is set that the configured
     * {@link org.apache.openjpa.kernel.SavepointManager} cannot flush
     * incrementally. The behaviour is then the same as with this option turned
     * off. This covers the flush after the operation only: the flush before the
     * candidate query is not guarded against a savepoint, so an operation
     * issued with pending changes and a savepoint set still fails.
     *
     * @since 4.2.0
     */
    public boolean getFlushAfterInMemoryBulkOperation() {
        return _flushAfterInMemoryBulkOperation;
    }

    /**
     * Whether a bulk update or delete that has to be executed in memory
     * flushes the persistence context afterwards.
     *
     * @since 4.2.0
     */
    public void setFlushAfterInMemoryBulkOperation(boolean b) {
        _flushAfterInMemoryBulkOperation = b;
    }

    /**
     * Whether an attribute without a mapping annotation of its own whose type
     * is not serializable is mapped as a basic attribute when an auto-apply
     * converter (<code>@Converter(autoApply = true)</code>) is registered for
     * its type. Defaults to true, as Jakarta Persistence 3.2 section 3.9
     * requires: a converted attribute is a basic attribute, and an auto-apply
     * converter applies to all attributes of its target type. The attribute is
     * stored in a column of the converter's database type.
     *<p>
     * Set to false to restore the OpenJPA 4.1.x mapping, in which such an
     * attribute had no persistence strategy and was left out of the mapping
     * with only a warning, so that its value was not stored. Attributes of a
     * serializable type and attributes annotated with <code>@Basic</code> are
     * not affected by this option.
     *<p>
     * The enhancer decides which fields of a class are persistent, so the
     * option has to be set where the enhancer sees it as well, e.g. in
     * <code>persistence.xml</code>, and build-time enhanced classes have to be
     * enhanced again after it changes. A class enhanced with the default keeps
     * such an attribute persistent when the option is set to false at runtime
     * only.
     *
     * @since 4.2.0
     */
    public boolean getMapAutoApplyConvertedFields() {
        return _mapAutoApplyConvertedFields;
    }

    /**
     * Whether an attribute whose type is not serializable is mapped as a basic
     * attribute when an auto-apply converter is registered for its type.
     *
     * @since 4.2.0
     */
    public void setMapAutoApplyConvertedFields(boolean b) {
        _mapAutoApplyConvertedFields = b;
    }

    /**
     * Whether a named generator that asks for a database sequence is backed by
     * a table sequence when the database has no sequence objects at all, i.e.
     * when the dictionary defines no <code>NextSequenceQuery</code>. Defaults
     * to true. Set to false to get the historical behaviour, where such a
     * generator fails to configure with
     * <code>&quot;Your database dictionary does not support native
     * sequences&quot;</code>.
     *<p>
     * The substitution keys the emulated sequence by the sequence name, so
     * entities sharing one generator share one counter, and
     * <code>initialValue</code> and <code>allocationSize</code> are honoured
     * either way. It changes which object holds the identifier state, however:
     * a schema built by an earlier OpenJPA release does not have the sequence
     * table, and an application that generated identifiers elsewhere - a
     * sequence created by hand plus an explicit
     * <code>NextSequenceQuery</code>, for instance - should configure that
     * query rather than rely on the fallback.
     *
     * @since 4.2.0
     */
    public boolean getEmulateNativeSequences() {
        return _emulateNativeSequences;
    }

    /**
     * Whether a named generator that asks for a database sequence is backed by
     * a table sequence when the database has no sequence objects at all.
     *
     * @since 4.2.0
     */
    public void setEmulateNativeSequences(boolean b) {
        _emulateNativeSequences = b;
    }

    /**
     * Whether the type arguments of an {@code AttributeConverter<X, Y>}
     * are resolved through the whole type hierarchy of the converter class.
     * Defaults to true: a converter that gets its attribute type {@code X} or
     * its database type {@code Y} from a generic superclass, such as
     * {@code Base<X, Y> implements AttributeConverter<X, Y>}, or from an
     * interface that extends {@code AttributeConverter} maps its attribute to a column
     * of the database type, and such a converter, like one whose attribute
     * type is parameterized, is registered when it is declared
     * <code>autoApply</code>.
     *<p>
     * Set to false to restore the OpenJPA 4.1.x mapping for attributes whose
     * converter declares its types through a generic superclass or interface:
     * only a class in the superclass chain of the converter that implements
     * <code>AttributeConverter</code> directly with concrete type arguments is
     * considered, so such a serializable attribute is mapped as a serialized
     * object (a BLOB, BYTEA on PostgreSQL) as in 4.1.x, and an
     * <code>autoApply</code> converter of that kind or of a parameterized
     * attribute type is not applied, as 4.1.x ignored <code>autoApply</code>.
     * Converters that implement <code>AttributeConverter</code> directly with
     * concrete type arguments are not affected by this option.
     *
     * @since 4.2.0
     */
    public boolean getResolveConverterTypeHierarchy() {
        return _resolveConverterTypeHierarchy;
    }

    /**
     * Whether the type arguments of an <code>AttributeConverter</code> are
     * resolved through the whole type hierarchy of the converter class.
     *
     * @since 4.2.0
     */
    public void setResolveConverterTypeHierarchy(boolean b) {
        _resolveConverterTypeHierarchy = b;
    }

    /**
     * Whether the dictionaries use the reserved words of the current database
     * versions that were added in 4.2.0, and the naming that comes with them.
     * Defaults to true. Set to false to keep the table and column names an
     * earlier release generated, e.g. for a schema that is still used under
     * its original names. Which words and names are affected is described by
     * the dictionaries that honour this option, currently
     * <code>MySQLDictionary</code> and <code>MariaDBDictionary</code>.
     *
     * @since 4.2.0
     */
    public boolean getUpdatedReservedWords() {
        return _updatedReservedWords;
    }

    /**
     * Whether the dictionaries use the reserved words of the current database
     * versions that were added in 4.2.0.
     *
     * @since 4.2.0
     */
    public void setUpdatedReservedWords(boolean b) {
        _updatedReservedWords = b;
    }

    /**
     * Whether a value converted as a whole by a converter that converts the
     * same value differently on each call, such as one that encrypts with a
     * random salt, is compared by <code>equals</code> with the value
     * converted back from its last loaded or flushed column value to find
     * whether it changed. A change made in place to state that
     * <code>equals</code> does not cover is then not written. Defaults to
     * true. Set to false to write such a value at every flush, as before
     * 4.3.0.
     *
     * @since 4.3.0
     */
    public boolean getCompareConvertedValuesByEquals() {
        return _compareConvertedValuesByEquals;
    }

    /**
     * Whether a value converted as a whole by a converter that converts the
     * same value differently on each call is compared by <code>equals</code>.
     *
     * @since 4.3.0
     */
    public void setCompareConvertedValuesByEquals(boolean b) {
        _compareConvertedValuesByEquals = b;
    }

    /**
     * Whether a native query executed in a transaction obtains an
     * <code>OPTIMISTIC</code> or <code>READ</code> lock mode of an entity
     * result (<code>@EntityResult(lockMode)</code> or the
     * <code>lock-mode</code> of an <code>entity-result</code> in
     * <code>orm.xml</code>) on the entities it returns. Defaults to false:
     * <code>OPTIMISTIC</code> is the default lock mode of an entity result,
     * and a mapping cannot tell it from an explicit one, so these entities
     * are loaded without a lock, as before 4.3.0. The other lock modes of an
     * entity result are obtained regardless of this option.
     *<p>
     * Set to true for the behaviour Jakarta Persistence requires. The version
     * of each returned versioned entity is then checked for concurrent
     * changes at commit, which takes one additional <code>SELECT</code> per
     * entity, and with <code>openjpa.LockManager=pessimistic</code> the row of
     * each returned entity is locked.
     *
     * @since 4.3.0
     */
    public boolean getApplyEntityResultOptimisticLock() {
        return _applyEntityResultOptimisticLock;
    }

    /**
     * Whether a native query executed in a transaction obtains an
     * <code>OPTIMISTIC</code> or <code>READ</code> lock mode of an entity
     * result on the entities it returns.
     *
     * @since 4.3.0
     */
    public void setApplyEntityResultOptimisticLock(boolean b) {
        _applyEntityResultOptimisticLock = b;
    }

    /**
     * Whether a <code>GeneratedValue</code> of strategy <code>SEQUENCE</code>
     * or <code>TABLE</code> that names no generator uses a generator that
     * declares the entity name as its name, as the specification requires.
     * Defaults to false: such a field takes its values from the system
     * sequence, as before 4.3.0, so that an existing generator that was
     * never referenced does not start to hand out values already in use.
     * A generator that declares no name, or one created from an unnamed
     * generator of the package, is used in either case.
     *
     * @since 4.3.0
     */
    public boolean getUseGeneratorNamedAfterEntity() {
        return _useGeneratorNamedAfterEntity;
    }

    /**
     * Whether a <code>GeneratedValue</code> that names no generator uses a
     * generator that declares the entity name as its name.
     *
     * @since 4.3.0
     */
    public void setUseGeneratorNamedAfterEntity(boolean b) {
        _useGeneratorNamedAfterEntity = b;
    }

    /**
     * Whether the Criteria <code>From.join(Class)</code> and
     * <code>From.join(EntityType)</code> join the first single-valued
     * attribute of the given type, as before 4.3.0. Defaults to false: they
     * join the given entity, as the specification requires.
     *
     * @since 4.3.0
     */
    public boolean getJoinClassAsAttribute() {
        return _joinClassAsAttribute;
    }

    /**
     * Whether the Criteria <code>From.join(Class)</code> joins the first
     * single-valued attribute of the given type.
     *
     * @since 4.3.0
     */
    public void setJoinClassAsAttribute(boolean b) {
        _joinClassAsAttribute = b;
    }

    /**
     * Whether the <code>converter</code>, <code>convert</code> and
     * <code>map-key-convert</code> elements of a mapping file are applied.
     * Defaults to true. Set to false to ignore them, as before 4.3.0.
     *
     * @since 4.3.0
     */
    public boolean getApplyXmlConverters() {
        return _applyXmlConverters;
    }

    /**
     * Whether the converter elements of a mapping file are applied.
     *
     * @since 4.3.0
     */
    public void setApplyXmlConverters(boolean b) {
        _applyXmlConverters = b;
    }

    /**
     * Whether a JPQL floating point literal without the suffix
     * <code>BD</code> is a <code>BigDecimal</code>, as before 4.3.0.
     * Defaults to false: as the specification requires, such a literal is a
     * <code>Double</code>, or a <code>Float</code> with the suffix
     * <code>F</code>.
     *
     * @since 4.3.0
     */
    public boolean getDecimalLiteralsAsBigDecimal() {
        return _decimalLiteralsAsBigDecimal;
    }

    /**
     * Whether a JPQL floating point literal without the suffix
     * <code>BD</code> is a <code>BigDecimal</code>.
     *
     * @since 4.3.0
     */
    public void setDecimalLiteralsAsBigDecimal(boolean b) {
        _decimalLiteralsAsBigDecimal = b;
    }

    /**
     * Whether an auto-apply converter is applied to primitive attributes of
     * its wrapper type and to the elements of element collections and the
     * keys and values of maps of its type, and whether a converter named by
     * <code>@Convert</code> is applied to the values of map element
     * collections, as the specification requires. Defaults to true. Set it
     * to false to apply converters as before 4.3.0.
     *
     * @since 4.3.0
     */
    public boolean getAutoApplyToPrimitivesAndCollections() {
        return _autoApplyToPrimitivesAndCollections;
    }

    /**
     * Whether converters are applied to primitive attributes and to the
     * elements, keys and values of collections and maps.
     *
     * @see #getAutoApplyToPrimitivesAndCollections
     * @since 4.3.0
     */
    public void setAutoApplyToPrimitivesAndCollections(boolean b) {
        _autoApplyToPrimitivesAndCollections = b;
    }

    /**
     * Whether named entity graphs, as returned by <code>getEntityGraph</code>,
     * throw <code>IllegalStateException</code> when they are modified, as the
     * specification requires. Defaults to true. Set to false to allow
     * modifying them, as before 4.3.0.
     *
     * @since 4.3.0
     */
    public boolean getImmutableNamedEntityGraphs() {
        return _immutableNamedEntityGraphs;
    }

    /**
     * Whether named entity graphs reject modifications.
     *
     * @since 4.3.0
     */
    public void setImmutableNamedEntityGraphs(boolean b) {
        _immutableNamedEntityGraphs = b;
    }

    /**
     * Whether a <code>Convert</code> with the attribute name <code>key</code>
     * or <code>value</code> on a map converts its basic key or value, as the
     * specification requires. Defaults to true. Set to false to restore the
     * behaviour before 4.3.0: such a converter is ignored, or converts the
     * attribute of that name of an embeddable map value.
     *
     * @since 4.3.0
     */
    public boolean getConvertBasicMapKeyAndValue() {
        return _convertBasicMapKeyAndValue;
    }

    /**
     * Whether a <code>Convert</code> with the attribute name <code>key</code>
     * or <code>value</code> on a map converts its basic key or value.
     *
     * @since 4.3.0
     */
    public void setConvertBasicMapKeyAndValue(boolean b) {
        _convertBasicMapKeyAndValue = b;
    }

    /**
     * Whether a query with a fetch join over a collection or map returns the
     * root instance once when the root and its collection are already loaded
     * in the persistence context, as when the collection is not loaded yet.
     * Defaults to true. Set to false to restore the behaviour before 4.3.0,
     * which returns the root once per joined element in that case, as
     * section 4.4.5.3 of the Jakarta Persistence 3.2 specification
     * describes.
     *
     * @since 4.3.0
     */
    public boolean getFetchJoinRootOnce() {
        return _fetchJoinRootOnce;
    }

    /**
     * Whether a query with a fetch join over a collection or map returns the
     * root instance once when the root and its collection are already loaded
     * in the persistence context.
     *
     * @since 4.3.0
     */
    public void setFetchJoinRootOnce(boolean b) {
        _fetchJoinRootOnce = b;
    }

    /**
     * Whether the columns of an id attribute that is mapped by a relationship
     * with <code>MapsId</code> are named after the id attribute, as before
     * 4.3.0. Defaults to false: as the specification requires, the id
     * attribute is mapped by the join columns of the relationship, whose
     * default names are the relationship name, an underscore and the name of
     * the referenced primary key column.
     *
     * @since 4.3.0
     */
    public boolean getMapsIdColumnsNamedAfterIdAttribute() {
        return _mapsIdColumnsNamedAfterIdAttribute;
    }

    /**
     * Whether the columns of an id attribute mapped by a relationship with
     * <code>MapsId</code> are named after the id attribute.
     *
     * @see #getMapsIdColumnsNamedAfterIdAttribute
     * @since 4.3.0
     */
    public void setMapsIdColumnsNamedAfterIdAttribute(boolean b) {
        _mapsIdColumnsNamedAfterIdAttribute = b;
    }

    /**
     * Whether a secondary table that has no options of its own gets the
     * options of the primary table of the entity in its generated DDL, as in
     * 4.2.0. Defaults to false: as the specification requires, a secondary
     * table only gets the options of its <code>SecondaryTable</code>.
     *
     * @since 4.3.0
     */
    public boolean getSecondaryTablesUseTableOptions() {
        return _secondaryTablesUseTableOptions;
    }

    /**
     * Whether a secondary table without options of its own gets the options
     * of the primary table.
     *
     * @see #getSecondaryTablesUseTableOptions
     * @since 4.3.0
     */
    public void setSecondaryTablesUseTableOptions(boolean b) {
        _secondaryTablesUseTableOptions = b;
    }
}
