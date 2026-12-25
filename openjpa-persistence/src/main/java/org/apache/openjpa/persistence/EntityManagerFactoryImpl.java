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

import java.io.IOException;
import java.io.ObjectInputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Function;

import jakarta.persistence.Cache;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnitTransactionType;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.persistence.Query;
import jakarta.persistence.SchemaManager;
import jakarta.persistence.SynchronizationType;
import jakarta.persistence.TypedQueryReference;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.spi.LoadState;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.enhance.RuntimeUnenhancedClassesModes;
import org.apache.openjpa.kernel.AbstractBrokerFactory;
import org.apache.openjpa.kernel.AutoDetach;
import org.apache.openjpa.kernel.Broker;
import org.apache.openjpa.kernel.BrokerFactory;
import org.apache.openjpa.kernel.DelegatingBrokerFactory;
import org.apache.openjpa.kernel.DelegatingFetchConfiguration;
import org.apache.openjpa.kernel.FetchConfiguration;
import org.apache.openjpa.lib.conf.Configurations;
import org.apache.openjpa.lib.conf.Value;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.meta.SourceTracker;
import org.apache.openjpa.lib.util.Closeable;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.StringUtil;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.EntityGraphMetaData;
import org.apache.openjpa.meta.MetaDataModes;
import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.meta.QueryMetaData;
import org.apache.openjpa.persistence.criteria.CriteriaBuilderImpl;
import org.apache.openjpa.persistence.criteria.OpenJPACriteriaBuilder;
import org.apache.openjpa.persistence.meta.MetamodelImpl;
import org.apache.openjpa.persistence.query.OpenJPAQueryBuilder;
import org.apache.openjpa.persistence.query.QueryBuilderImpl;
import org.apache.openjpa.util.Exceptions;
import org.apache.openjpa.util.ImplHelper;

/**
 * Implementation of {@link EntityManagerFactory} that acts as a
 * facade to a {@link BrokerFactory}.
 *
 * @author Marc Prud'hommeaux
 */
public class EntityManagerFactoryImpl
        implements OpenJPAEntityManagerFactory, OpenJPAEntityManagerFactorySPI, Closeable, PersistenceUnitUtil {

    private static final long serialVersionUID = 1L;

    private static final Localizer _loc = Localizer.forPackage(EntityManagerFactoryImpl.class);

    // the factories a deserialized metamodel resolves against, in creation order
    private static final List<WeakReference<EntityManagerFactoryImpl>> _factories = new ArrayList<>();

    private DelegatingBrokerFactory _factory = null;
    private transient Constructor<FetchPlan> _plan = null;
    private transient StoreCache _cache = null;
    private transient QueryResultCache _queryCache = null;
    private transient volatile MetamodelImpl _metaModel;
    // internal lock: must stay serializable, this factory is serialized as-is
    private final ReentrantLock _metaModelLock = new ReentrantLock();
    private final java.util.concurrent.ConcurrentHashMap<String, EntityGraphImpl<?>> _entityGraphs =
            new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean _entityGraphsInitialized;
    // internal lock: must stay serializable, this factory is serialized as-is
    private final ReentrantLock _namedQueriesLock = new ReentrantLock();
    private volatile boolean _namedQueriesInitialized;
    private transient volatile boolean _persistentTypesPrepared;
    private transient Map<String, Object> properties;
    private transient Map<String, Object> emEmptyPropsProperties;

    /**
     * Default constructor provided for auto-instantiation.
     */
    public EntityManagerFactoryImpl() {}

    /**
     * Supply delegate on construction.
     */
    public EntityManagerFactoryImpl(BrokerFactory factory) {
        setBrokerFactory(factory);
    }

    /**
     * Delegate.
     */
    public BrokerFactory getBrokerFactory() {
        return _factory.getDelegate();
    }

    /**
     * Delegate must be provided before use.
     */
    public void setBrokerFactory(BrokerFactory factory) {
        _factory = new DelegatingBrokerFactory(factory, PersistenceExceptions.TRANSLATOR);
        register(this);
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        register(this);
    }

    private static void register(EntityManagerFactoryImpl emf) {
        synchronized (_factories) {
            _factories.removeIf(EntityManagerFactoryImpl::isClosed);
            _factories.add(new WeakReference<>(emf));
        }
    }

    private static boolean isClosed(WeakReference<EntityManagerFactoryImpl> ref) {
        EntityManagerFactoryImpl emf = ref.get();
        return emf == null || !emf.isOpen();
    }

    /**
     * Gets the metamodel of an open factory of the given persistence unit, which a deserialized
     * metamodel resolves to. The metamodel of the given id is preferred, then the metamodel that
     * manages most of the given classes, then the most recently created factory. For internal use.
     *
     * @param managedClasses names of the classes the serialized metamodel managed
     * @return null if no factory of the persistence unit is open
     * @since 4.3.0
     */
    public static MetamodelImpl findMetamodel(String unitName, String metamodelId, Collection<String> managedClasses) {
        List<EntityManagerFactoryImpl> candidates = new ArrayList<>();
        synchronized (_factories) {
            _factories.removeIf(EntityManagerFactoryImpl::isClosed);
            for (int i = _factories.size() - 1; i >= 0; i--) {
                EntityManagerFactoryImpl emf = _factories.get(i).get();
                if (emf != null
                        && emf.isOpen()
                        && Objects.equals(unitName, emf.getConfiguration().getId())) {
                    candidates.add(emf);
                }
            }
        }
        for (EntityManagerFactoryImpl emf : candidates) {
            MetamodelImpl model = emf._metaModel;
            if (model != null && model.getId().equals(metamodelId)) {
                return model;
            }
        }
        MetamodelImpl best = null;
        long bestCount = -1;
        for (EntityManagerFactoryImpl emf : candidates) {
            MetamodelImpl model = emf.getMetamodel();
            long count = model.getManagedTypes().stream()
                    .filter(type -> managedClasses.contains(type.getJavaType().getName()))
                    .count();
            if (count > bestCount) {
                best = model;
                bestCount = count;
            }
        }
        return best;
    }

    @Override
    public OpenJPAConfiguration getConfiguration() {
        return _factory.getConfiguration();
    }

    @Override
    public Map<String, Object> getProperties() {
        if (_factory.isClosed()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }
        if (properties == null) {
            Map<String, Object> props = _factory.getProperties();
            // Keep factory properties scoped to the factory. EntityManager properties
            // are runtime values and may not be valid factory configuration inputs.
            // no need to sync or volatile, worse case concurrent threads create 2 instances
            // we just want to avoid to do it after some "init" phase
            this.properties = props;
        }
        return properties;
    }

    @Override
    public Object putUserObject(Object key, Object val) {
        return _factory.putUserObject(key, val);
    }

    @Override
    public Object getUserObject(Object key) {
        return _factory.getUserObject(key);
    }

    @Override
    public StoreCache getStoreCache() {
        _factory.lock();
        try {
            if (_cache == null) {
                OpenJPAConfiguration conf = _factory.getConfiguration();
                _cache = new StoreCacheImpl(
                        this, conf.getDataCacheManagerInstance().getSystemDataCache());
            }
            return _cache;
        } finally {
            _factory.unlock();
        }
    }

    @Override
    public StoreCache getStoreCache(String cacheName) {
        return new StoreCacheImpl(
                this, _factory.getConfiguration().getDataCacheManagerInstance().getDataCache(cacheName, true));
    }

    @Override
    public QueryResultCache getQueryResultCache() {
        _factory.lock();
        try {
            if (_queryCache == null) {
                _queryCache = new QueryResultCacheImpl(_factory.getConfiguration()
                        .getDataCacheManagerInstance()
                        .getSystemQueryCache());
            }
            return _queryCache;
        } finally {
            _factory.unlock();
        }
    }

    @Override
    public OpenJPAEntityManagerSPI createEntityManager() {
        return createEntityManager((Map) null);
    }

    @Override
    public OpenJPAEntityManagerSPI createEntityManager(SynchronizationType synchronizationType) {
        return createEntityManager(synchronizationType, null);
    }

    @Override
    public OpenJPAEntityManagerSPI createEntityManager(Map props) {
        return doCreateEM(props, false, false);
    }

    /**
     * Creates and configures a entity manager with the given properties.
     *
     * The property keys in the given map can be either qualified or not.
     *
     * @return list of exceptions raised or empty list.
     */
    @Override
    public OpenJPAEntityManagerSPI createEntityManager(SynchronizationType synchronizationType, Map props) {
        if (_factory.isClosed()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }
        if (synchronizationType == null) {
            throw new NullPointerException("SynchronizationType must not be null");
        }
        // Per JPA spec, SynchronizationType is only for JTA EntityManagerFactories.
        // A RESOURCE_LOCAL EMF must throw IllegalStateException for any type.
        if (getTransactionType() == PersistenceUnitTransactionType.RESOURCE_LOCAL) {
            throw new IllegalStateException("createEntityManager(SynchronizationType) is not supported for "
                    + "RESOURCE_LOCAL EntityManagerFactory.");
        }
        return doCreateEM(props, false, synchronizationType == SynchronizationType.UNSYNCHRONIZED);
    }

    private OpenJPAEntityManagerSPI doCreateEM(Map props, boolean byPassSynchronizeMappings, boolean unsynchronized) {
        if (_factory.isClosed()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }

        if (props == null) {
            props = Collections.EMPTY_MAP;
        } else if (!props.isEmpty()) {
            props = new HashMap(props);
        }

        boolean canCacheGetProperties = props.isEmpty(); // nominal case

        OpenJPAConfiguration conf = getConfiguration();
        Log log = conf.getLog(OpenJPAConfiguration.LOG_RUNTIME);
        String user = (String) Configurations.removeProperty("ConnectionUserName", props);
        if (user == null) {
            user = conf.getConnectionUserName();
        }
        String pass = (String) Configurations.removeProperty("ConnectionPassword", props);
        if (pass == null) {
            pass = conf.getConnectionPassword();
        }

        Object obj = Configurations.removeProperty("TransactionMode", props);
        boolean managed;
        if (obj == null) {
            managed = conf.isTransactionModeManaged();
        } else if (obj instanceof Boolean bool) {
            managed = bool;
        } else {
            Value val = conf.getValue("TransactionMode");
            managed = Boolean.parseBoolean(val.unalias((String) obj));
        }

        obj = Configurations.removeProperty("ConnectionRetainMode", props);
        int retainMode;
        if (obj instanceof Number number) {
            retainMode = number.intValue();
        } else if (obj instanceof ConnectionRetainMode mode) {
            retainMode = mode.toKernelConstant();
        } else if (obj == null) {
            retainMode = conf.getConnectionRetainModeConstant();
        } else {
            Value val = conf.getValue("ConnectionRetainMode");
            try {
                retainMode = Integer.parseInt(val.unalias((String) obj));
            } catch (Exception e) {
                throw new ArgumentException(
                        _loc.get("bad-em-prop", "openjpa.ConnectionRetainMode", obj), new Throwable[] {e}, obj, true);
            }
        }

        // jakarta.persistence.jtaDataSource and openjpa.ConnectionFactory name are equivalent.
        // prefer jakarta.persistence for now.
        String cfName = (String) Configurations.removeProperty("jtaDataSource", props);
        if (cfName == null) {
            cfName = (String) Configurations.removeProperty("ConnectionFactoryName", props);
        }

        String cf2Name = (String) Configurations.removeProperty("nonJtaDataSource", props);

        if (cf2Name == null) {
            cf2Name = (String) Configurations.removeProperty("ConnectionFactory2Name", props);
        }
        // the names the factory is configured with do not switch the data source
        if (cfName != null && cfName.equals(conf.getConnectionFactoryName())) {
            cfName = null;
        }
        if (cf2Name != null && cf2Name.equals(conf.getConnectionFactory2Name())) {
            cf2Name = null;
        }

        if (log != null && log.isTraceEnabled()) {
            if (StringUtil.isNotEmpty(cfName)) {
                log.trace("Found ConnectionFactoryName from props: " + cfName);
            }
            if (StringUtil.isNotEmpty(cf2Name)) {
                log.trace("Found ConnectionFactory2Name from props: " + cf2Name);
            }
        }
        validateCfNameProps(conf, cfName, cf2Name);

        Broker broker = byPassSynchronizeMappings
                ? conf.newBrokerInstance(user, pass)
                : _factory.newBroker(user, pass, managed, retainMode, false, cfName, cf2Name, unsynchronized);

        // add autodetach for close and rollback conditions to the configuration
        broker.setAutoDetach(AutoDetach.DETACH_CLOSE, true);
        broker.setAutoDetach(AutoDetach.DETACH_ROLLBACK, true);
        broker.setDetachedNew(false);

        EntityManagerImpl em = newEntityManagerImpl(broker);

        // allow setting of other bean properties of EM
        if (!props.isEmpty()) {
            em.setInitialProperties(props);
        }
        if (canCacheGetProperties) {
            if (emEmptyPropsProperties == null) {
                emEmptyPropsProperties = em.getProperties();
            } else {
                em.setProperties(emEmptyPropsProperties);
            }
        }
        if (log != null && log.isTraceEnabled()) {
            log.trace(this + " created EntityManager " + em + ".");
        }
        return em;
    }

    /**
     * Create a new entity manager around the given broker.
     */
    protected EntityManagerImpl newEntityManagerImpl(Broker broker) {
        return new EntityManagerImpl(this, broker);
    }

    @Override
    public void addLifecycleListener(Object listener, Class... classes) {
        _factory.addLifecycleListener(listener, classes);
    }

    @Override
    public void removeLifecycleListener(Object listener) {
        _factory.removeLifecycleListener(listener);
    }

    @Override
    public void addTransactionListener(Object listener) {
        _factory.addTransactionListener(listener);
    }

    @Override
    public void removeTransactionListener(Object listener) {
        _factory.removeTransactionListener(listener);
    }

    @Override
    public void close() {
        if (_factory.isClosed()) {
            throw new IllegalStateException("EntityManagerFactory is already closed.");
        }
        Log log = _factory.getConfiguration().getLog(OpenJPAConfiguration.LOG_RUNTIME);
        if (log.isTraceEnabled()) {
            log.trace(this + ".close() invoked.");
        }
        _factory.close();
    }

    @Override
    public boolean isOpen() {
        return !_factory.isClosed();
    }

    @Override
    public int hashCode() {
        return (_factory == null) ? 0 : _factory.hashCode();
    }

    @Override
    public boolean equals(Object other) {
        if (other == this) {
            return true;
        }
        if ((other == null) || (other.getClass() != this.getClass())) {
            return false;
        }
        if (_factory == null) {
            return false;
        }
        return _factory.equals(((EntityManagerFactoryImpl) other)._factory);
    }

    /**
     * Create a store-specific facade for the given fetch configuration.
     * If no facade class exists, we use the default {@link FetchPlan}.
     */
    FetchPlan toFetchPlan(Broker broker, FetchConfiguration fetch) {
        if (fetch == null) {
            return null;
        }

        if (fetch instanceof DelegatingFetchConfiguration) {
            fetch = ((DelegatingFetchConfiguration) fetch).getInnermostDelegate();
        }

        try {
            if (_plan == null) {
                Class storeType = (broker == null)
                        ? null
                        : broker.getStoreManager().getInnermostDelegate().getClass();
                Class cls = _factory.getConfiguration()
                        .getStoreFacadeTypeRegistry()
                        .getImplementation(FetchPlan.class, storeType, FetchPlanImpl.class);
                _plan = cls.getConstructor(FetchConfiguration.class);
            }
            return _plan.newInstance(fetch);
        } catch (InvocationTargetException ite) {
            throw PersistenceExceptions.toPersistenceException(ite.getTargetException());
        } catch (Exception e) {
            throw PersistenceExceptions.toPersistenceException(e);
        }
    }

    @Override
    public Cache getCache() {
        _factory.assertOpen();
        return getStoreCache();
    }

    @Override
    public OpenJPACriteriaBuilder getCriteriaBuilder() {
        if (_factory.isClosed()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }
        return new CriteriaBuilderImpl().setMetaModel(getMetamodel());
    }

    @Override
    public OpenJPAQueryBuilder getDynamicQueryBuilder() {
        return new QueryBuilderImpl(this);
    }

    @Override
    public Set<String> getSupportedProperties() {
        return _factory.getSupportedProperties();
    }

    @Override
    public MetamodelImpl getMetamodel() {
        if (!isOpen()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }
        MetamodelImpl mm = _metaModel;
        if (mm != null) {
            return mm;
        }
        _metaModelLock.lock();
        try {
            if (_metaModel == null) {
                preparePersistentTypes();
                MetaDataRepository mdr = getConfiguration().getMetaDataRepositoryInstance();
                mdr.setValidate(MetaDataRepository.VALIDATE_RUNTIME, true);
                mdr.setResolve(MetaDataModes.MODE_MAPPING_INIT, true);
                MetamodelImpl created = new MetamodelImpl(mdr);
                // set the TypedQueryReference and EntityGraph fields before the metamodel is published
                created.populateNamedReferences(
                        this::getNamedQueryReferences, () -> getNamedEntityGraphReferences(created));
                _metaModel = created;
            }
            return _metaModel;
        } finally {
            _metaModelLock.unlock();
        }
    }

    /**
     * Gets the named queries with the class that declares each of them, to set the
     * TypedQueryReference fields of the metamodel.
     */
    private List<MetamodelImpl.NamedReference> getNamedQueryReferences() {
        Map<String, TypedQueryReference<Object>> queries = getNamedQueries(Object.class);
        List<MetamodelImpl.NamedReference> result = new ArrayList<>();
        for (QueryMetaData qmd :
                getConfiguration().getMetaDataRepositoryInstance().getQueryMetaDatas()) {
            TypedQueryReference<Object> query = queries.get(qmd.getName());
            if (query == null) {
                continue;
            }
            Class<?> declaringType = qmd.getDefiningType();
            if (declaringType == null && qmd.getSourceScope() instanceof Class<?> scope) {
                // a named native query declared by annotation only records its class as scope
                declaringType = scope;
            }
            result.add(new MetamodelImpl.NamedReference(qmd.getName(), declaringType, query));
        }
        return result;
    }

    /**
     * Gets the named entity graphs with their entity types, to set the EntityGraph fields of the
     * given metamodel while it is created.
     */
    private List<MetamodelImpl.NamedReference> getNamedEntityGraphReferences(MetamodelImpl mm) {
        initEntityGraphs(mm);
        List<MetamodelImpl.NamedReference> result = new ArrayList<>();
        for (Map.Entry<String, EntityGraphImpl<?>> entry : _entityGraphs.entrySet()) {
            result.add(new MetamodelImpl.NamedReference(
                    entry.getKey(), entry.getValue().getEntityType(), entry.getValue()));
        }
        return result;
    }

    /**
     * Prepare the persistent types the way the first broker of the factory
     * does, so that metadata can be handed out before the first
     * EntityManager: the runtime subclasses of unenhanced types only exist,
     * and are only registered in the PCRegistry, once they were prepared.
     * The broker factory prepares the types only once. A closed factory
     * prepares nothing.
     */
    private void preparePersistentTypes() {
        if (_persistentTypesPrepared || _factory.isClosed()) {
            return;
        }
        if (getConfiguration().getRuntimeUnenhancedClassesConstant() != RuntimeUnenhancedClassesModes.SUPPORTED) {
            return;
        }
        if (_factory.getInnermostDelegate() instanceof AbstractBrokerFactory factory) {
            factory.loadPersistentTypes(Thread.currentThread().getContextClassLoader());
        }
        _persistentTypesPrepared = true;
    }

    @Override
    public String getName() {
        return (String) _factory.getProperties().get("openjpa.Id");
    }

    @Override
    public PersistenceUnitUtil getPersistenceUnitUtil() {
        if (_factory.isClosed()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }
        return this;
    }

    @Override
    public void addNamedQuery(String name, Query query) {
        QueryImpl<?> queryImpl = (QueryImpl<?>) query;
        org.apache.openjpa.kernel.Query kernelQuery = queryImpl.getDelegate();
        MetaDataRepository repos = _factory.getConfiguration().getMetaDataRepositoryInstance();
        QueryMetaData metaData = repos.newQueryMetaData(null, name);

        // A Criteria query must not be re-labeled as JPQL: the only string
        // available for it is the CQL rendering of the CriteriaQuery, and that
        // rendering is not guaranteed to be parseable JPQL (string literals are
        // not escaped, subqueries are not parenthesized, ...). Keep the compiled
        // criteria form instead so that createNamedQuery replays the query as a
        // criteria query. Compile before the metadata is captured: the candidate
        // and result type of a query are only known once it has been compiled,
        // and a Criteria query has no query string they could be recovered from
        // later. Render the identifier of the compiled form here as well, while
        // this thread is still the only one holding the tree; every replay then
        // reuses it instead of rendering the shared tree again.
        if (OpenJPACriteriaBuilder.LANG_CRITERIA.equals(kernelQuery.getLanguage())) {
            kernelQuery.compile();
            Object parsed = kernelQuery.getCompilation();
            metaData.setParsedQuery(parsed);
            metaData.setParsedQueryId(parsed == null ? null : parsed.toString());
        }

        metaData.setFrom(kernelQuery);

        // Capture JPA-level query properties per JPA 3.2 spec
        // FlushMode
        jakarta.persistence.FlushModeType fm = query.getFlushMode();
        if (fm != null) {
            metaData.setFlushType(EntityManagerImpl.toFlushBeforeQueries(fm));
        }

        // MaxResults
        int maxResults = query.getMaxResults();
        if (maxResults != Integer.MAX_VALUE) {
            metaData.setMaxResults(maxResults);
        }

        // LockMode
        try {
            jakarta.persistence.LockModeType lm = query.getLockMode();
            if (lm != null) {
                metaData.setLockMode(lm.name());
            }
        } catch (IllegalStateException ise) {
            // per spec getLockMode() throws ISE unless the query is a JPQL or
            // criteria SELECT query; there is no lock mode to capture then
        }

        // Remove any existing query with this name, then add the new one
        repos.removeQueryMetaData(repos.getQueryMetaData(
                null,
                name,
                _factory.getConfiguration().getClassResolverInstance().getClassLoader(null, null),
                false));
        repos.addQueryMetaData(metaData);
    }

    @Override
    public <T> T unwrap(Class<T> cls) {
        if (cls.isInstance(this)) {
            return cls.cast(this);
        }
        throw new jakarta.persistence.PersistenceException(this + " is not a " + cls);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> void addNamedEntityGraph(String graphName, EntityGraph<T> entityGraph) {
        initEntityGraphs();
        if (entityGraph instanceof EntityGraphImpl) {
            EntityGraphImpl<T> copy = ((EntityGraphImpl<T>) entityGraph).copyWithName(graphName);
            registerEntityGraph(copy);
        } else {
            throw new IllegalArgumentException("Unknown EntityGraph implementation: " + entityGraph.getClass());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E> Map<String, EntityGraph<? extends E>> getNamedEntityGraphs(Class<E> entityType) {
        initEntityGraphs();
        Map<String, EntityGraph<? extends E>> result = new HashMap<>();
        for (Map.Entry<String, EntityGraphImpl<?>> entry : _entityGraphs.entrySet()) {
            if (entityType.isAssignableFrom(entry.getValue().getEntityType())) {
                result.put(entry.getKey(), (EntityGraph<? extends E>) entry.getValue());
            }
        }
        return result;
    }

    EntityGraphImpl<?> getEntityGraphImpl(String graphName) {
        initEntityGraphs();
        return _entityGraphs.get(graphName);
    }

    @SuppressWarnings("unchecked")
    <T> List<EntityGraph<? super T>> getEntityGraphsForType(Class<T> entityClass) {
        initEntityGraphs();
        List<EntityGraph<? super T>> result = new ArrayList<>();
        for (EntityGraphImpl<?> eg : _entityGraphs.values()) {
            if (entityClass.isAssignableFrom(eg.getEntityType())
                    || eg.getEntityType().isAssignableFrom(entityClass)) {
                result.add((EntityGraph<? super T>) eg);
            }
        }
        return result;
    }

    private void initEntityGraphs() {
        if (_entityGraphsInitialized) {
            return;
        }
        // creating the metamodel initializes the graphs if it has EntityGraph fields to set
        initEntityGraphs(getMetamodel());
    }

    @SuppressWarnings("unchecked")
    private void initEntityGraphs(MetamodelImpl mm) {
        if (_entityGraphsInitialized) {
            return;
        }
        synchronized (_entityGraphs) {
            if (_entityGraphsInitialized) {
                return;
            }
            MetaDataRepository mdr = getConfiguration().getMetaDataRepositoryInstance();

            // First, check MDR for annotation-parser-sourced metadata
            Collection<EntityGraphMetaData> metas = mdr.getEntityGraphMetaDatas();

            if (metas.stream().noneMatch(egm -> egm.getSourceType() == SourceTracker.SRC_ANNOTATIONS)) {
                // Annotation parser may not have run in the right mode.
                // Scan entity classes directly for @NamedEntityGraph.
                for (org.apache.openjpa.meta.ClassMetaData cmd : mdr.getMetaDatas()) {
                    Class<?> cls = cmd.getDescribedType();
                    scanNamedEntityGraphs(cls, mdr);
                }
                metas = mdr.getEntityGraphMetaDatas();
            }

            for (EntityGraphMetaData egm : metas) {
                registerEntityGraph(buildEntityGraph(egm, mm));
            }
            _entityGraphsInitialized = true;
        }
    }

    /**
     * Register the given graph as named entity graph, immutable unless the
     * ImmutableNamedEntityGraphs compatibility option is off.
     */
    private void registerEntityGraph(EntityGraphImpl<?> graph) {
        if (getConfiguration().getCompatibilityInstance().getImmutableNamedEntityGraphs()) {
            graph.makeImmutable();
        }
        _entityGraphs.put(graph.getName(), graph);
    }

    private void scanNamedEntityGraphs(Class<?> cls, MetaDataRepository mdr) {
        jakarta.persistence.NamedEntityGraphs negs = cls.getAnnotation(jakarta.persistence.NamedEntityGraphs.class);
        if (negs != null) {
            for (jakarta.persistence.NamedEntityGraph neg : negs.value()) {
                addEntityGraphFromAnnotation(cls, neg, mdr);
            }
        }
        jakarta.persistence.NamedEntityGraph neg = cls.getAnnotation(jakarta.persistence.NamedEntityGraph.class);
        if (neg != null) {
            addEntityGraphFromAnnotation(cls, neg, mdr);
        }
    }

    private void addEntityGraphFromAnnotation(
            Class<?> cls, jakarta.persistence.NamedEntityGraph graph, MetaDataRepository mdr) {
        String graphName = graph.name();
        if (graphName == null || graphName.isEmpty()) {
            jakarta.persistence.Entity entityAnno = cls.getAnnotation(jakarta.persistence.Entity.class);
            if (entityAnno != null
                    && entityAnno.name() != null
                    && !entityAnno.name().isEmpty()) {
                graphName = entityAnno.name();
            } else {
                graphName = cls.getSimpleName();
            }
        }
        // a named-entity-graph of a mapping file overrides the annotation with the same name
        EntityGraphMetaData existing = mdr.getEntityGraphMetaData(graphName);
        if (existing != null && existing.getSourceType() == SourceTracker.SRC_XML) {
            return;
        }

        EntityGraphMetaData egm = new EntityGraphMetaData();
        egm.setName(graphName);
        egm.setEntityClass(cls);
        egm.setIncludeAllAttributes(graph.includeAllAttributes());
        egm.setSourceType(SourceTracker.SRC_ANNOTATIONS);

        for (jakarta.persistence.NamedAttributeNode node : graph.attributeNodes()) {
            egm.getAttributeNodes()
                    .add(new EntityGraphMetaData.AttributeNodeData(node.value(), node.subgraph(), node.keySubgraph()));
        }

        for (jakarta.persistence.NamedSubgraph sg : graph.subgraphs()) {
            EntityGraphMetaData.SubgraphData sgData = new EntityGraphMetaData.SubgraphData(sg.name(), sg.type());
            for (jakarta.persistence.NamedAttributeNode node : sg.attributeNodes()) {
                sgData.getAttributeNodes()
                        .add(new EntityGraphMetaData.AttributeNodeData(
                                node.value(), node.subgraph(), node.keySubgraph()));
            }
            egm.getSubgraphs().add(sgData);
        }

        for (jakarta.persistence.NamedSubgraph sg : graph.subclassSubgraphs()) {
            EntityGraphMetaData.SubgraphData sgData = new EntityGraphMetaData.SubgraphData(sg.name(), sg.type());
            for (jakarta.persistence.NamedAttributeNode node : sg.attributeNodes()) {
                sgData.getAttributeNodes()
                        .add(new EntityGraphMetaData.AttributeNodeData(
                                node.value(), node.subgraph(), node.keySubgraph()));
            }
            egm.getSubclassSubgraphs().add(sgData);
        }

        mdr.addEntityGraphMetaData(graphName, egm);
    }

    /**
     * Materialise a named entity graph from its annotation data.
     */
    private EntityGraphImpl<?> buildEntityGraph(EntityGraphMetaData egm, MetamodelImpl mm) {
        return buildEntityGraph(egm, egm.getEntityClass(), mm);
    }

    private <T> EntityGraphImpl<T> buildEntityGraph(EntityGraphMetaData egm, Class<T> root, MetamodelImpl mm) {
        EntityGraphImpl<T> eg = new EntityGraphImpl<>(egm.getName(), root, mm);
        Map<String, List<EntityGraphMetaData.SubgraphData>> named = new HashMap<>();
        for (EntityGraphMetaData.SubgraphData sgData : egm.getSubgraphs()) {
            named.computeIfAbsent(sgData.getName(), n -> new ArrayList<>()).add(sgData);
        }
        Map<List<Object>, SubgraphImpl<?>> built = new HashMap<>();

        if (egm.isIncludeAllAttributes()) {
            ManagedType<T> type = managedTypeOrNull(mm, root);
            if (type != null) {
                for (Attribute<? super T, ?> attr : type.getAttributes()) {
                    eg.addAttributeNodeDirect(attr.getName());
                }
            }
        }
        for (EntityGraphMetaData.AttributeNodeData nodeData : egm.getAttributeNodes()) {
            eg.addAttributeNodeDirect(nodeData.attributeName());
            wireSubgraphs(eg.getOrCreateNode(nodeData.attributeName()), root, nodeData, named, built, mm);
        }
        for (EntityGraphMetaData.SubgraphData sgData : egm.getSubclassSubgraphs()) {
            Class<?> type = isDefaultType(sgData.getType()) ? root : sgData.getType();
            fillSubgraph(eg.treatedSubgraph(type), sgData, named, built, mm);
        }
        return eg;
    }

    /**
     * Attach the subgraph and key subgraph referenced by the given named attribute node to the given node.
     * A subgraph without a type takes the target type of the attribute, its key type for a key subgraph.
     */
    private void wireSubgraphs(
            AttributeNodeImpl<?> node,
            Class<?> owner,
            EntityGraphMetaData.AttributeNodeData nodeData,
            Map<String, List<EntityGraphMetaData.SubgraphData>> named,
            Map<List<Object>, SubgraphImpl<?>> built,
            MetamodelImpl mm) {
        for (boolean key : new boolean[] {false, true}) {
            String ref = key ? nodeData.keySubgraphName() : nodeData.subgraphName();
            if (ref == null || ref.isEmpty() || !named.containsKey(ref)) {
                continue;
            }
            for (EntityGraphMetaData.SubgraphData sgData : named.get(ref)) {
                Class<?> type = sgData.getType();
                if (isDefaultType(type)) {
                    type = targetType(mm, owner, nodeData.attributeName(), key);
                    if (type == null) {
                        continue;
                    }
                }
                List<Object> id = List.of(sgData, type);
                SubgraphImpl<?> sg = built.get(id);
                if (sg == null) {
                    sg = new SubgraphImpl<>(type, mm);
                    // registered before filling, so a subgraph referencing itself terminates
                    built.put(id, sg);
                    fillSubgraph(sg, sgData, named, built, mm);
                }
                if (key) {
                    node.addKeySubgraph(type, sg);
                } else {
                    node.addSubgraph(type, sg);
                }
            }
        }
    }

    private void fillSubgraph(
            SubgraphImpl<?> sg,
            EntityGraphMetaData.SubgraphData sgData,
            Map<String, List<EntityGraphMetaData.SubgraphData>> named,
            Map<List<Object>, SubgraphImpl<?>> built,
            MetamodelImpl mm) {
        for (EntityGraphMetaData.AttributeNodeData nodeData : sgData.getAttributeNodes()) {
            sg.addAttributeNodeDirect(nodeData.attributeName());
            wireSubgraphs(sg.getOrCreateNode(nodeData.attributeName()), sg.getClassType(), nodeData, named, built, mm);
        }
    }

    private static boolean isDefaultType(Class<?> type) {
        return type == null || type == void.class || type == Object.class;
    }

    /**
     * Return the managed target (or key) type of the given attribute, or null if it can not be resolved.
     */
    private static Class<?> targetType(MetamodelImpl mm, Class<?> owner, String attribute, boolean key) {
        ManagedType<?> type = managedTypeOrNull(mm, owner);
        if (type == null) {
            return null;
        }
        try {
            Attribute<?, ?> attr = type.getAttribute(attribute);
            return key ? SubgraphImpl.managedKeyType(attr, mm) : SubgraphImpl.managedTargetType(attr, mm);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static <T> ManagedType<T> managedTypeOrNull(MetamodelImpl mm, Class<T> cls) {
        if (mm == null || cls == null) {
            return null;
        }
        try {
            return mm.managedType(cls);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Get the identifier for the specified entity.  If not managed by any
     * of the em's in this PU or not persistence capable, return null.
     */
    @Override
    public Object getIdentifier(Object entity) {
        assertEntity("getIdentifier", entity);
        Object id = OpenJPAPersistenceUtil.getIdentifier(this, entity);
        if (id != null) {
            return id;
        }
        // For unmanaged entities (new, detached, or not yet persisted),
        // read the identity field value directly from the entity using
        // metadata and reflection.
        return getIdentifierFromFields(entity);
    }

    /**
     * Throws an {@link IllegalArgumentException} if the given object is not an
     * instance of an entity class of this persistence unit.
     *
     * @return the metadata of the entity class
     */
    private ClassMetaData assertEntity(String method, Object entity) {
        boolean manageable = ImplHelper.isManageable(entity);
        if (!manageable && entity != null) {
            // an unenhanced type is only manageable once it was prepared
            preparePersistentTypes();
            manageable = ImplHelper.isManageable(entity);
        }
        ClassMetaData meta = manageable ? getEntityMetaData(entity.getClass()) : null;
        if (meta == null) {
            throw new IllegalArgumentException(
                    _loc.get("invalid_entity_argument", method, entity == null ? "null" : Exceptions.toString(entity))
                            .getMessage());
        }
        return meta;
    }

    /**
     * Returns the metadata of the given class if it is an entity class of this
     * persistence unit, or null if it is not, such as an embeddable or a mapped
     * superclass.
     */
    private ClassMetaData getEntityMetaData(Class<?> cls) {
        if (cls == null) {
            return null;
        }
        MetaDataRepository repos = _factory.getConfiguration().getMetaDataRepositoryInstance();
        ClassMetaData meta = repos.getMetaData(cls, null, false);
        if (meta == null || meta.isEmbeddedOnly() || meta.isAbstract()) {
            return null;
        }
        return meta;
    }

    /**
     * Throws an {@link IllegalArgumentException} if the given object is not an
     * instance of a persistent type, or a {@link jakarta.persistence.PersistenceException}
     * if it is not managed by an open entity manager of this factory.
     */
    private void assertManagedEntity(String method, Object entity) {
        assertEntity(method, entity);
        if (!OpenJPAPersistenceUtil.isManagedBy(this, entity)) {
            throw new jakarta.persistence.PersistenceException(
                    _loc.get("invalid_entity_argument", method, Exceptions.toString(entity))
                            .getMessage());
        }
    }

    /**
     * Reads the identity field value directly from the entity using
     * metadata, supporting both enhanced and unenhanced entities.
     */
    private Object getIdentifierFromFields(Object entity) {
        try {
            MetaDataRepository repos = _factory.getConfiguration().getMetaDataRepositoryInstance();
            Class<?> cls = entity.getClass();
            ClassMetaData meta = repos.getMetaData(cls, null, false);
            if (meta == null) {
                return null;
            }
            org.apache.openjpa.meta.FieldMetaData[] pkFields = meta.getPrimaryKeyFields();
            if (pkFields == null || pkFields.length == 0) {
                return null;
            }
            if (pkFields.length == 1) {
                return readField(entity, pkFields[0]);
            }
        } catch (Exception e) {
            // If reflection fails, return null
        }
        return null;
    }

    /**
     * Reads the value of the given field directly from the entity through its
     * backing member. Returns null if the field is null or cannot be read.
     */
    private static Object readField(Object entity, org.apache.openjpa.meta.FieldMetaData fmd) {
        if (fmd == null) {
            return null;
        }
        try {
            java.lang.reflect.Member member = fmd.getBackingMember();
            if (member instanceof java.lang.reflect.Field f) {
                f.setAccessible(true);
                return f.get(entity);
            } else if (member instanceof java.lang.reflect.Method m) {
                m.setAccessible(true);
                return m.invoke(entity);
            }
        } catch (Exception e) {
            // If reflection fails, return null
        }
        return null;
    }

    @Override
    public boolean isLoaded(Object entity) {
        return isLoaded(entity, (String) null);
    }

    @Override
    public boolean isLoaded(Object entity, String attribute) {
        if (entity == null) {
            return false;
        }
        return (OpenJPAPersistenceUtil.isManagedBy(this, entity)
                && (OpenJPAPersistenceUtil.isLoaded(entity, attribute) == LoadState.LOADED));
    }

    @Override
    public <E> boolean isLoaded(E entity, Attribute<? super E, ?> attribute) {
        return isLoaded(entity, attribute.getName());
    }

    @Override
    public SchemaManager getSchemaManager() {
        if (!this.isOpen()) {
            throw new IllegalStateException("EntityManagerFactory is closed.");
        }
        return new SchemaManagerImpl(_factory);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R> R callInTransaction(Function<EntityManager, R> work) {
        EntityManager em = createEntityManager();
        boolean startedTransaction = false;
        boolean jtaTransaction = getTransactionType() == PersistenceUnitTransactionType.JTA;
        Broker broker = em.unwrap(Broker.class);
        try {
            if (jtaTransaction) {
                if (!broker.syncWithManagedTransaction()) {
                    broker.begin();
                    startedTransaction = true;
                }
            } else {
                em.getTransaction().begin();
                startedTransaction = true;
            }
            R result = work.apply(em);
            if (startedTransaction) {
                if (jtaTransaction) {
                    broker.commit();
                } else {
                    em.getTransaction().commit();
                }
            }
            // For unenhanced (runtime-subclassed) entities, the user's function
            // may return an original POJO that was passed to persist().
            // Entities loaded via find() on other EMs are subclass instances,
            // causing getClass() mismatches in equals(). To ensure consistent
            // class identity, re-find managed entities from the database so that
            // the returned instance is a subclass (matching what find() returns).
            // Enhanced entities implements PersistenceCapable directly according
            // to OpenJPAPersistenceUtil#toPC
            if (result != null
                    && !(result instanceof PersistenceCapable)
                    && ImplHelper.isManagedType(getConfiguration(), result.getClass())
                    && em.contains(result)) {
                try {
                    Object id = getPersistenceUnitUtil().getIdentifier(result);
                    if (id != null) {
                        Class<R> entityClass = (Class<R>) result.getClass();
                        em.clear();
                        R refound = em.find(entityClass, id);
                        if (refound != null) {
                            result = refound;
                        }
                    }
                } catch (Exception e) {
                    // If re-find fails, return original result
                }
            }
            return result;
        } catch (Throwable ex) {
            // roll back and rethrow the exception or error of the function or
            // of the commit unchanged, as required by the specification
            try {
                if (jtaTransaction) {
                    if (startedTransaction) {
                        broker.rollback();
                    } else {
                        broker.setRollbackOnly();
                    }
                } else if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
            } catch (Exception rollbackEx) {
                ex.addSuppressed(rollbackEx);
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    @Override
    public void runInTransaction(Consumer<EntityManager> work) {
        callInTransaction(em -> {
            work.accept(em);
            return null;
        });
    }

    @Override
    public <T> Class<? extends T> getClass(T entity) {
        assertManagedEntity("getClass", entity);
        return OpenJPAPersistenceUtil.getClass(this, entity);
    }

    /**
     * Return the named queries whose declared result type is assignable to the given result type.
     * <p>
     * The declared result type of a query is {@link QueryMetaData#getResultType()} if set, otherwise
     * {@link QueryMetaData#getCandidateType()} - managed result classes are recorded as the candidate
     * type by the metadata parsers, exactly as {@code createNamedQuery(name, resultClass)} would do.
     * Named queries without any declared result type (i.e. a JPQL {@code @NamedQuery} without
     * {@code resultClass}, or a query declared in XML - the bundled orm_3_2 schema does not allow a
     * {@code result-class} attribute on {@code named-query}) are returned only for
     * {@code Object.class}, which means all queries, with {@code Object} as their result type.
     * For any other result type they are skipped, because their result type cannot be proven.
     * <p>
     * The hints carried by the returned references are the hints of the named query, including the
     * OpenJPA specific hints synthesized by the parsers (e.g. {@code openjpa.FetchPlan.ReadLockMode}
     * derived from {@code @NamedQuery.lockMode()}); these are exactly the hints replayed by
     * {@code createNamedQuery}.
     * <p>
     * A freshly computed, modifiable map is returned on every call; it is not a live view of the
     * metadata repository.
     */
    @Override
    @SuppressWarnings("unchecked")
    public <R> Map<String, TypedQueryReference<R>> getNamedQueries(Class<R> resultType) {
        if (resultType == null) {
            throw new IllegalArgumentException("resultType is required");
        }
        _factory.assertOpen();
        loadQueryMetaData();
        Map<String, TypedQueryReference<R>> result = new HashMap<>();
        for (QueryMetaData qmd :
                getConfiguration().getMetaDataRepositoryInstance().getQueryMetaDatas()) {
            Class<?> declared = qmd.getResultType();
            if (declared == null) {
                declared = qmd.getCandidateType();
            }
            if (declared == null && resultType == Object.class) {
                declared = Object.class;
            }
            if (declared == null || !resultType.isAssignableFrom(declared)) {
                continue;
            }
            String[] keys = qmd.getHintKeys();
            Object[] values = qmd.getHintValues();
            Map<String, Object> hints = new LinkedHashMap<>();
            for (int i = 0; i < keys.length && i < values.length; i++) {
                hints.put(keys[i], values[i]);
            }
            result.put(
                    qmd.getName(), new TypedQueryReferenceImpl<>(qmd.getName(), (Class<? extends R>) declared, hints));
        }
        return result;
    }

    /**
     * Force loading of all persistent types so that their named queries are registered in the
     * metadata repository. Mirrors the private {@code MetaDataRepository.resolveAll()} that
     * {@code getQueryMetaData(...)} uses for the same reason: on a cold repository
     * {@code getQueryMetaDatas()} would otherwise return an empty array.
     */
    private void loadQueryMetaData() {
        if (_namedQueriesInitialized) {
            return;
        }
        _namedQueriesLock.lock();
        try {
            if (_namedQueriesInitialized) {
                return;
            }
            MetaDataRepository mdr = getConfiguration().getMetaDataRepositoryInstance();
            ClassLoader loader = getConfiguration().getClassResolverInstance().getClassLoader(null, null);
            for (Class<?> cls : mdr.loadPersistentTypes(false, loader)) {
                mdr.getMetaData(cls, loader, false);
            }
            _namedQueriesInitialized = true;
        } finally {
            _namedQueriesLock.unlock();
        }
    }

    @Override
    public PersistenceUnitTransactionType getTransactionType() {
        return "managed".equalsIgnoreCase(_factory.getConfiguration().getTransactionMode())
                ? PersistenceUnitTransactionType.JTA
                : PersistenceUnitTransactionType.RESOURCE_LOCAL;
    }

    @Override
    public Object getVersion(Object entity) {
        ClassMetaData meta = assertEntity("getVersion", entity);
        if (OpenJPAPersistenceUtil.isManagedBy(this, entity)) {
            return OpenJPAPersistenceUtil.getVersion(this, entity);
        }
        // For unmanaged entities (new or detached) read the version field
        return readField(entity, meta.getVersionField());
    }

    @Override
    public boolean isInstance(Object entity, Class<?> entityClass) {
        assertManagedEntity("isInstance", entity);
        if (getEntityMetaData(entityClass) == null) {
            throw new IllegalArgumentException(_loc.get(
                            "invalid_entity_class_argument",
                            "isInstance",
                            entityClass == null ? "null" : entityClass.getName())
                    .getMessage());
        }
        // Use the metadata's described type to handle unenhanced entity subclasses
        Class<?> entityType = OpenJPAPersistenceUtil.getClass(this, entity);
        if (entityType != null) {
            return entityClass.isAssignableFrom(entityType);
        }
        return entityClass.isAssignableFrom(entity.getClass());
    }

    @Override
    public void load(Object entity) {
        assertManagedEntity("load", entity);
        OpenJPAPersistenceUtil.load(this, entity);
    }

    @Override
    public void load(Object entity, String attributeName) {
        assertManagedEntity("load", entity);
        OpenJPAPersistenceUtil.load(this, entity, attributeName);
    }

    @Override
    public <E> void load(E entity, Attribute<? super E, ?> attribute) {
        load(entity, attribute.getName());
    }

    private void validateCfNameProps(OpenJPAConfiguration conf, String cfName, String cf2Name) {
        if (StringUtil.isNotEmpty(cfName) || StringUtil.isNotEmpty(cf2Name)) {
            if (conf.getDataCache() != "false" && conf.getDataCache() != null) {
                throw new ArgumentException(
                        _loc.get("invalid-cfname-prop", new Object[] {"openjpa.DataCache (L2 Cache)", cfName, cf2Name}),
                        null,
                        null,
                        true);
            }
            if (conf.getQueryCache() != "false" && conf.getQueryCache() != null) {
                throw new ArgumentException(
                        _loc.get("invalid-cfname-prop", new Object[] {"openjpa.QueryCache", cfName, cf2Name}),
                        null,
                        null,
                        true);
            }
            // check the effective value: the properties map holds the default "false"
            // once it was filled with the defaults, and "false" synchronizes nothing
            Value syncMap = conf.getValue("jdbc.SynchronizeMappings");
            if (syncMap != null && syncMap.get() != null) {
                throw new ArgumentException(
                        _loc.get(
                                "invalid-cfname-prop",
                                new Object[] {"openjpa.jdbc.SynchronizeMappings", cfName, cf2Name}),
                        null,
                        null,
                        true);
            }
        }
    }
}
