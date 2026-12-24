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

import static org.apache.openjpa.kernel.QueryLanguages.LANG_PREPARED_SQL;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;
import jakarta.persistence.FlushModeType;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NoResultException;
import jakarta.persistence.NonUniqueResultException;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;

import org.apache.openjpa.conf.Compatibility;
import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.kernel.Broker;
import org.apache.openjpa.kernel.DataCacheRetrieveMode;
import org.apache.openjpa.kernel.DataCacheStoreMode;
import org.apache.openjpa.kernel.DelegatingQuery;
import org.apache.openjpa.kernel.DelegatingResultList;
import org.apache.openjpa.kernel.DistinctResultList;
import org.apache.openjpa.kernel.FetchConfiguration;
import org.apache.openjpa.kernel.FetchConfigurationImpl;
import org.apache.openjpa.kernel.PreparedQuery;
import org.apache.openjpa.kernel.PreparedQueryCache;
import org.apache.openjpa.kernel.QueryHints;
import org.apache.openjpa.kernel.QueryLanguages;
import org.apache.openjpa.kernel.QueryOperations;
import org.apache.openjpa.kernel.QueryStatistics;
import org.apache.openjpa.kernel.exps.AggregateListener;
import org.apache.openjpa.kernel.exps.FilterListener;
import org.apache.openjpa.kernel.jpql.JPQLParser;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.rop.ResultList;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.OrderedMap;
import org.apache.openjpa.meta.QueryMetaData;
import org.apache.openjpa.persistence.criteria.OpenJPACriteriaBuilder;
import org.apache.openjpa.util.ImplHelper;
import org.apache.openjpa.util.RuntimeExceptionTranslator;
import org.apache.openjpa.util.UserException;

/**
 * Implementation of {@link Query} interface.
 *
 * @author Marc Prud'hommeaux
 * @author Abe White
 */
public class QueryImpl<X> extends AbstractQuery<X> implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Localizer _loc = Localizer.forPackage(QueryImpl.class);
    private transient FetchPlan _fetch;

    private String _id;
    private transient ReentrantLock _lock = null;
    private HintHandler _hintHandler;
    private DelegatingQuery _query;
    // true once a lock mode is set on this query with setLockMode or a read lock hint, as opposed to the
    // read lock level a query takes on from a pessimistic transaction it was created in
    private boolean _lockModeSpecified;
    /**
     * Constructor; supply factory exception translator and delegate.
     *
     * @param em  The EntityManager which created this query
     * @param ret Exception translator for this query
     * @param query The underlying "kernel" query.
     */
    public QueryImpl(
            EntityManagerImpl em,
            RuntimeExceptionTranslator ret,
            org.apache.openjpa.kernel.Query query,
            QueryMetaData qmd) {
        super(qmd, em);
        _query = new DelegatingQuery(query, ret);
        _lock = new ReentrantLock();
        if (query.getLanguage() == QueryLanguages.LANG_SQL) {
            _convertPositionalParams = false;
        } else {
            Compatibility compat = query.getStoreContext().getConfiguration().getCompatibilityInstance();
            _convertPositionalParams = compat.getConvertPositionalParametersToNamed();
        }
    }

    /**
     * Constructor; supply factory and delegate.
     *
     * @deprecated
     */
    @Deprecated
    public QueryImpl(EntityManagerImpl em, RuntimeExceptionTranslator ret, org.apache.openjpa.kernel.Query query) {
        this(em, ret, query, null);
    }

    /**
     * Constructor; supply factory and delegate.
     *
     * @deprecated
     */
    @Deprecated
    public QueryImpl(EntityManagerImpl em, org.apache.openjpa.kernel.Query query) {
        this(em, null, query, null);
    }

    /**
     * Delegate.
     */
    public org.apache.openjpa.kernel.Query getDelegate() {
        return _query.getDelegate();
    }

    @Override
    public OpenJPAEntityManager getEntityManager() {
        return _em;
    }

    @Override
    public String getLanguage() {
        return _query.getLanguage();
    }

    @Override
    public QueryOperationType getOperation() {
        return QueryOperationType.fromKernelConstant(_query.getOperation());
    }

    @Override
    public FetchPlan getFetchPlan() {
        _em.assertNotCloseInvoked();
        _query.assertNotSerialized();
        _query.lock();
        try {
            if (_fetch == null) {
                _fetch = ((EntityManagerFactoryImpl) _em.getEntityManagerFactory())
                        .toFetchPlan(_query.getBroker(), _query.getFetchConfiguration());
            }
            return _fetch;
        } finally {
            _query.unlock();
        }
    }

    @Override
    public String getQueryString() {
        String result = _query.getQueryString();
        return result != null ? result : _id;
    }

    @Override
    public boolean getIgnoreChanges() {
        return _query.getIgnoreChanges();
    }

    @Override
    public OpenJPAQuery<X> setIgnoreChanges(boolean ignore) {
        _em.assertNotCloseInvoked();
        _query.setIgnoreChanges(ignore);
        return this;
    }

    @Override
    public OpenJPAQuery<X> addFilterListener(FilterListener listener) {
        _em.assertNotCloseInvoked();
        _query.addFilterListener(listener);
        return this;
    }

    @Override
    public OpenJPAQuery<X> removeFilterListener(FilterListener listener) {
        _em.assertNotCloseInvoked();
        _query.removeFilterListener(listener);
        return this;
    }

    @Override
    public OpenJPAQuery<X> addAggregateListener(AggregateListener listener) {
        _em.assertNotCloseInvoked();
        _query.addAggregateListener(listener);
        return this;
    }

    @Override
    public OpenJPAQuery<X> removeAggregateListener(AggregateListener listener) {
        _em.assertNotCloseInvoked();
        _query.removeAggregateListener(listener);
        return this;
    }

    @Override
    public Collection<?> getCandidateCollection() {
        return _query.getCandidateCollection();
    }

    @Override
    public OpenJPAQuery<X> setCandidateCollection(Collection coll) {
        _em.assertNotCloseInvoked();
        _query.setCandidateCollection(coll);
        return this;
    }

    @Override
    public Class getResultClass() {
        Class res = _query.getResultType();
        if (res != null) {
            return res;
        }
        return _query.getCandidateType();
    }

    @Override
    public OpenJPAQuery<X> setResultClass(Class cls) {
        _em.assertNotCloseInvoked();
        if (ImplHelper.isManagedType(_em.getConfiguration(), cls)) {
            _query.setCandidateType(cls, true);
        } else {
            _query.setResultType(cls);
        }
        return this;
    }

    @Override
    public boolean hasSubclasses() {
        return _query.hasSubclasses();
    }

    @Override
    public OpenJPAQuery<X> setSubclasses(boolean subs) {
        _em.assertNotCloseInvoked();
        Class<?> cls = _query.getCandidateType();
        _query.setCandidateExtent(_query.getBroker().newExtent(cls, subs));
        return this;
    }

    @Override
    public int getFirstResult() {
        _em.assertNotCloseInvoked();
        return asInt(_query.getStartRange());
    }

    @Override
    public OpenJPAQuery<X> setFirstResult(int startPosition) {
        _em.assertNotCloseInvoked();
        long end;
        if (_query.getEndRange() == Long.MAX_VALUE) {
            end = Long.MAX_VALUE;
        } else {
            end = startPosition + (_query.getEndRange() - _query.getStartRange());
        }
        _query.setRange(startPosition, end);
        return this;
    }

    @Override
    public int getMaxResults() {
        _em.assertNotCloseInvoked();
        return asInt(_query.getEndRange() - _query.getStartRange());
    }

    @Override
    public OpenJPAQuery<X> setMaxResults(int max) {
        _em.assertNotCloseInvoked();
        long start = _query.getStartRange();
        if (max == Integer.MAX_VALUE) {
            _query.setRange(start, Long.MAX_VALUE);
        } else {
            _query.setRange(start, start + max);
        }
        return this;
    }

    @Override
    public OpenJPAQuery<X> compile() {
        _em.assertNotCloseInvoked();
        _query.compile();
        return this;
    }

    private Object execute() {
        if (!isNative() && _query.getOperation() != QueryOperations.OP_SELECT) {
            throw new InvalidStateException(_loc.get("not-select-query", getQueryString()), null, null, false);
        }
        // JPA 3.11.3: a query with a lock mode other than NONE must be executed in a transaction
        if (_lockModeSpecified
                && getFetchPlan().getReadLockMode() != LockModeType.NONE
                && !_query.getBroker().isActive()) {
            throw new TransactionRequiredException(
                    _loc.get("lock-query-no-transaction", getQueryString()), null, null, false);
        }
        try {
            lock();
            Map params = getParameterValues();
            boolean registered = preExecute(params);
            Object result = _query.execute(params);
            if (registered) {
                postExecute(result);
            }
            return result;
        } catch (LockTimeoutException e) {
            throw new QueryTimeoutException(e.getMessage(), new Throwable[] {e}, this);
        } finally {
            unlock();
        }
    }

    @Override
    public List getResultList() {
        _em.assertNotCloseInvoked();
        boolean queryFetchPlanUsed = pushQueryFetchPlan();
        try {
            Object ob = execute();
            if (ob instanceof List ret) {
                if (ret instanceof ResultList) {
                    RuntimeExceptionTranslator trans = PersistenceExceptions.getRollbackTranslator(_em);
                    List delegate;
                    if (_query.isDistinct()) {
                        delegate = new DistinctResultList((ResultList) ret, trans);
                    } else {
                        delegate = new DelegatingResultList((ResultList) ret, trans);
                    }
                    // Materializing the result keeps the returned List mutable and usable
                    // after the query and the EntityManager have been closed (introduced for
                    // TCK compliance in OPENJPA-2940). It is the default, but can be turned
                    // off to restore the lazy, streaming result list.
                    return isMaterializedResultList() ? new ArrayList<>(delegate) : delegate;
                } else {
                    return ret;
                }
            }
            return Collections.singletonList(ob);
        } finally {
            popQueryFetchPlan(queryFetchPlanUsed);
        }
    }

    /**
     * Whether the lazy result list is copied into an {@link ArrayList}.
     *
     * @see Compatibility#getMaterializeQueryResultList()
     */
    private boolean isMaterializedResultList() {
        OpenJPAConfiguration conf = _query.getStoreContext().getConfiguration();
        return conf.getCompatibilityInstance().getMaterializeQueryResultList();
    }

    /**
     * Execute a query that returns a single result.
     */
    @Override
    public X getSingleResult() {
        _em.assertNotCloseInvoked();
        setHint(QueryHints.HINT_RESULT_COUNT, 1); // for DB2 optimization
        boolean queryFetchPlanUsed = pushQueryFetchPlan();
        try {
            List result = getResultList();
            if (result == null || result.isEmpty()) {
                throw new NoResultException(
                        _loc.get("no-result", getQueryString()).getMessage());
            }
            if (result.size() > 1) {
                throw new NonUniqueResultException(_loc.get("non-unique-result", getQueryString(), result.size())
                        .getMessage());
            }
            try {
                return (X) result.get(0);
            } catch (Exception e) {
                throw new NoResultException(
                        _loc.get("no-result", getQueryString()).getMessage());
            }
        } finally {
            popQueryFetchPlan(queryFetchPlanUsed);
        }
    }

    private boolean pushQueryFetchPlan() {
        boolean fcPushed = false;
        if (_hintHandler != null) {
            FetchConfiguration fc = _fetch == null ? null : ((FetchPlanImpl) _fetch).getDelegate();
            _em.pushFetchPlan(fc);
            return true;
        }
        if (_fetch != null && _hintHandler != null) {
            switch (_fetch.getReadLockMode()) {
                case PESSIMISTIC_READ:
                case PESSIMISTIC_WRITE:
                case PESSIMISTIC_FORCE_INCREMENT:
                    // push query fetch plan to em if pessisimistic lock and any
                    // hints are set
                    _em.pushFetchPlan(((FetchPlanImpl) _fetch).getDelegate());
                    fcPushed = true;
            }
        }
        return fcPushed;
    }

    private void popQueryFetchPlan(boolean queryFetchPlanUsed) {
        if (queryFetchPlanUsed) {
            _em.popFetchPlan();
        }
    }

    @Override
    public int executeUpdate() {
        _em.assertNotCloseInvoked();
        Map<?, ?> paramValues = getParameterValues();
        try {
            if (_query.getOperation() == QueryOperations.OP_DELETE) {
                return asInt(paramValues.isEmpty() ? _query.deleteAll() : _query.deleteAll(paramValues));
            }
            if (_query.getOperation() == QueryOperations.OP_UPDATE) {
                return asInt(paramValues.isEmpty() ? _query.updateAll() : _query.updateAll(paramValues));
            }
        } catch (RuntimeException re) {
            _em.markRollbackOnException(re);
            throw re;
        }
        RuntimeException ex =
                new InvalidStateException(_loc.get("not-update-delete-query", getQueryString()), null, null, false);
        _em.markRollbackOnException(ex);
        throw ex;
    }

    /**
     * Cast the specified long down to an int, first checking for overflow.
     */
    private static int asInt(long l) {
        if (l > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (l < Integer.MIN_VALUE) { // unlikely, but we might as well check
            return Integer.MIN_VALUE;
        }
        return (int) l;
    }

    @Override
    public FlushModeType getFlushMode() {
        _em.assertNotCloseInvoked();
        return EntityManagerImpl.fromFlushBeforeQueries(
                _query.getFetchConfiguration().getFlushBeforeQueries());
    }

    @Override
    public OpenJPAQuery<X> setFlushMode(FlushModeType flushMode) {
        _em.assertNotCloseInvoked();
        _query.getFetchConfiguration().setFlushBeforeQueries(EntityManagerImpl.toFlushBeforeQueries(flushMode));
        return this;
    }

    /**
     * Asserts that this query is a JPQL or Criteria Query.
     */
    void assertJPQLOrCriteriaQuery() {
        String language = getLanguage();
        if (JPQLParser.LANG_JPQL.equals(language)
                || QueryLanguages.LANG_PREPARED_SQL.equals(language)
                || OpenJPACriteriaBuilder.LANG_CRITERIA.equals(language)) {
        } else {
            throw new IllegalStateException(
                    _loc.get("not-jpql-or-criteria-query").getMessage());
        }
    }

    /**
     * Asserts that this query is a SELECT query. Per JPA spec,
     * getLockMode() and setLockMode() must throw IllegalStateException
     * for UPDATE or DELETE queries.
     */
    void assertSelectQuery() {
        if (_query.getOperation() != QueryOperations.OP_SELECT) {
            throw new IllegalStateException(
                    _loc.get("not-select-query", getQueryString()).getMessage());
        }
    }

    @Override
    public OpenJPAQuery<X> closeAll() {
        _query.closeAll();
        return this;
    }

    @Override
    public String[] getDataStoreActions(Map params) {
        return _query.getDataStoreActions(params);
    }

    @Override
    public LockModeType getLockMode() {
        _em.assertNotCloseInvoked();
        assertJPQLOrCriteriaQuery();
        assertSelectQuery();
        return getFetchPlan().getReadLockMode();
    }

    /**
     * Sets lock mode on the given query.
     * If the target query has been prepared and cached, then ignores the cached version.
     * A lock mode other than NONE can be set outside a transaction; the query then
     * requires a transaction when it is executed.
     * @see #ignorePreparedQuery()
     */
    @Override
    public TypedQuery<X> setLockMode(LockModeType lockMode) {
        String language = getLanguage();
        if (QueryLanguages.LANG_PREPARED_SQL.equals(language)) {
            ignorePreparedQuery();
        }
        assertJPQLOrCriteriaQuery();
        assertSelectQuery();
        // set the level on the fetch configuration directly, as the fetch plan requires an active transaction
        FetchPlanImpl fetch = (FetchPlanImpl) getFetchPlan();
        fetch.getDelegate().setReadLockLevel(MixedLockLevelsHelper.toLockLevel(lockMode));
        _lockModeSpecified = true;
        return this;
    }

    @Override
    public int hashCode() {
        return (_query == null) ? 0 : _query.hashCode();
    }

    @Override
    public boolean equals(Object other) {
        if (other == this) {
            return true;
        }
        if ((other == null) || (other.getClass() != this.getClass())) {
            return false;
        }
        if (_query == null) {
            return false;
        }
        return _query.equals(((QueryImpl) other)._query);
    }

    /**
     * Get all the active hints and their values.
     *
     */
    // TODO: JPA 2.0 Hints that are not set to FetchConfiguration
    @Override
    public Map<String, Object> getHints() {
        _em.assertNotCloseInvoked();
        if (_hintHandler == null) {
            return Collections.emptyMap();
        }
        return _hintHandler.getHints();
    }

    @Override
    public OpenJPAQuery<X> setHint(String key, Object value) {
        _em.assertNotCloseInvoked();
        if (_hintHandler == null) {
            _hintHandler = new HintHandler(this);
        }
        _hintHandler.setHint(key, value);
        if (isReadLockHint(key)) {
            _lockModeSpecified = true;
        }
        return this;
    }

    /**
     * Affirms if the given hint key sets the read lock mode of this query.
     */
    private static boolean isReadLockHint(String key) {
        return "openjpa.ReadLockMode".equals(key)
                || "openjpa.FetchPlan.ReadLockMode".equals(key)
                || "openjpa.ReadLockLevel".equals(key)
                || "openjpa.FetchPlan.ReadLockLevel".equals(key);
    }

    /**
     * Applies the entity graph named by a {@code jakarta.persistence.fetchgraph} or
     * {@code jakarta.persistence.loadgraph} hint to the fetch plan of this query. Because the query pushes its
     * own fetch plan for the duration of the execution, the graph affects this query only, not the entity
     * manager it was created from.
     *
     * @param value the hint value, either a {@code jakarta.persistence.EntityGraph} or the name of a named
     * entity graph
     * @param fetchGraph whether the hint key was the fetch graph one
     */
    void applyGraphHint(Object value, boolean fetchGraph) {
        _em.applyGraphHint(getFetchPlan(), value, fetchGraph);
    }

    @Override
    public Set<String> getSupportedHints() {
        if (_hintHandler == null) {
            _hintHandler = new HintHandler(this);
        }
        return _hintHandler.getSupportedHints();
    }

    /**
     * Unwraps this receiver to an instance of the given class, if possible.
     *
     * @exception if the given class is null, generic <code>Object.class</code> or a class
     * that is not wrapped by this receiver.
     *
     * @since 2.0.0
     */
    @Override
    public <T> T unwrap(Class<T> cls) {
        Object[] delegates = new Object[] {_query.getInnermostDelegate(), _query.getDelegate(), _query, this};
        for (Object o : delegates) {
            if (cls != null && cls != Object.class && cls.isInstance(o)) {
                return (T) o;
            }
        }
        // Set this transaction to rollback only (as per spec) here because the raised exception
        // does not go through normal exception translation pathways
        RuntimeException ex =
                new PersistenceException(_loc.get("unwrap-query-invalid", cls).toString(), null, this, false);
        if (_em.isActive()) {
            _em.setRollbackOnly(ex);
        }
        throw ex;
    }

    // =======================================================================
    // Prepared Query Cache related methods
    // =======================================================================

    /**
     * Invoked before a query is executed.
     * If this receiver is cached as a {@linkplain PreparedQuery prepared query}
     * then re-parameterizes the given user parameters. The given map is cleared
     * and re-parameterized values are filled in.
     *
     * @param params user supplied parameter key-values. Always supply a
     * non-null map even if the user has not specified any parameter, because
     * the same map will to be populated by re-parameterization.
     *
     * @return true if this invocation caused the query being registered in the
     * cache.
     */
    private boolean preExecute(Map params) {

        PreparedQueryCache cache = _em.getPreparedQueryCache();
        if (cache == null) {
            return false;
        }
        FetchConfiguration fetch = _query.getFetchConfiguration();
        if (fetch.getReadLockLevel() != 0) {
            if (cache.get(_id) != null) {
                ignorePreparedQuery();
            }
            return false;
        }

        // Determine if the query has NULL parameters.  If so, then do not use a PreparedQuery from the cache
        for (Object val : params.values()) {
            if (val == null) {
                ignorePreparedQuery();
                return false;
            }
        }

        Boolean registered = cache.register(_id, _query, fetch);
        boolean alreadyCached = (registered == null);
        String lang = _query.getLanguage();
        QueryStatistics<String> stats = cache.getStatistics();
        if (alreadyCached && LANG_PREPARED_SQL.equals(lang)) {
            // This value is expected to be non-null as it was just registered
            PreparedQuery pq = _em.getPreparedQuery(_id);
            if (pq.isInitialized()) {
                try {
                    Map rep = pq.reparametrize(params, _em.getBroker());
                    params.clear();
                    params.putAll(rep);
                } catch (UserException ue) {
                    invalidatePreparedQuery();
                    Log log = _em.getConfiguration().getLog(OpenJPAConfiguration.LOG_RUNTIME);
                    if (log.isWarnEnabled()) {
                        log.warn(ue.getMessage());
                    }
                    return false;
                }
            }
            stats.recordExecution(pq.getOriginalQuery());
        } else {
            stats.recordExecution(getQueryString());
        }
        return registered == Boolean.TRUE;
    }

    /**
     * Initialize the registered Prepared Query from the given opaque object.
     *
     * @param result an opaque object representing execution result of a query
     *
     * @return true if the prepared query can be initialized.
     */
    private boolean postExecute(Object result) {
        PreparedQueryCache cache = _em.getPreparedQueryCache();
        if (cache == null) {
            return false;
        }
        return cache.initialize(_id, result) != null;
    }

    /**
     * Remove this query from PreparedQueryCache.
     */
    boolean invalidatePreparedQuery() {
        PreparedQueryCache cache = _em.getPreparedQueryCache();
        if (cache == null) {
            return false;
        }
        ignorePreparedQuery();
        return cache.invalidate(_id);
    }

    /**
     * Ignores this query from PreparedQueryCache by recreating the original
     * query if it has been cached.
     */
    void ignorePreparedQuery() {
        // Critical assumption: Only JPQL queries are cached and more
        // importantly, the identifier of the prepared query is the original
        // JPQL String. A query of another language is identified by something
        // else - a criteria query by the CQL rendering of its tree, which can
        // coincide with the string of an unrelated JPQL query - and must never
        // be rebuilt by parsing its own identifier as JPQL, no matter what is
        // cached under it.
        String language = _query.getLanguage();
        if (!JPQLParser.LANG_JPQL.equals(language) && !LANG_PREPARED_SQL.equals(language)) {
            return;
        }
        PreparedQuery cached = _em.getPreparedQuery(_id);
        if (cached == null) {
            return;
        }
        Broker broker = _em.getBroker();
        String JPQL = JPQLParser.LANG_JPQL;
        String jpql = _id;

        org.apache.openjpa.kernel.Query newQuery = broker.newQuery(JPQL, jpql);
        newQuery.getFetchConfiguration().copy(_query.getFetchConfiguration());
        newQuery.compile();
        _query = new DelegatingQuery(newQuery, _em.getExceptionTranslator());
    }

    // package protected
    QueryImpl setId(String id) {
        _id = id;
        return this;
    }
    // ================ End of Prepared Query related methods =====================

    @Override
    protected void lock() {
        if (_lock != null) {
            _lock.lock();
        }
    }

    @Override
    protected void unlock() {
        if (_lock != null) {
            _lock.unlock();
        }
    }

    @Override
    protected void assertOpen() {
        _query.assertOpen();
    }

    @Override
    public OrderedMap<Object, Class<?>> getParamTypes() {
        return _query.getOrderedParameterTypes();
    }

    @Override
    public String toString() {
        String result = _query.getQueryString();
        return result != null ? result : _id;
    }

    @Override
    public X getSingleResultOrNull() {
        _em.assertNotCloseInvoked();
        setHint(QueryHints.HINT_RESULT_COUNT, 1);
        boolean queryFetchPlanUsed = pushQueryFetchPlan();
        // Two rows is enough to distinguish none/one/more-than-one;
        // don't override a tighter user-supplied limit.
        int originalMax = getMaxResults();
        if (originalMax > 2) {
            setMaxResults(2);
        }
        try {
            List result = getResultList();
            if (result == null || result.isEmpty()) {
                return null;
            }
            if (result.size() > 1) {
                throw new NonUniqueResultException(_loc.get("non-unique-result", getQueryString(), result.size())
                        .getMessage());
            }
            return (X) result.get(0);
        } finally {
            if (originalMax > 2) {
                setMaxResults(originalMax);
            }
            popQueryFetchPlan(queryFetchPlanUsed);
        }
    }

    @Override
    public TypedQuery<X> setCacheRetrieveMode(CacheRetrieveMode cacheRetrieveMode) {
        setHint(JPAProperties.CACHE_RETRIEVE_MODE, cacheRetrieveMode);
        return this;
    }

    /**
     * The cache retrieve mode this query executes with: the mode set on this
     * query, through this method or a hint, or else the mode of the entity
     * manager the query was created with.
     */
    @Override
    public CacheRetrieveMode getCacheRetrieveMode() {
        _em.assertNotCloseInvoked();
        DataCacheRetrieveMode mode = _query.getFetchConfiguration().getCacheRetrieveMode();
        return mode == DataCacheRetrieveMode.BYPASS ? CacheRetrieveMode.BYPASS : CacheRetrieveMode.USE;
    }

    /**
     * The cache store mode this query executes with: the mode set on this
     * query, through this method or a hint, or else the mode of the entity
     * manager the query was created with.
     */
    @Override
    public CacheStoreMode getCacheStoreMode() {
        _em.assertNotCloseInvoked();
        DataCacheStoreMode mode = _query.getFetchConfiguration().getCacheStoreMode();
        if (mode == DataCacheStoreMode.BYPASS) {
            return CacheStoreMode.BYPASS;
        }
        return mode == DataCacheStoreMode.REFRESH ? CacheStoreMode.REFRESH : CacheStoreMode.USE;
    }

    @Override
    public TypedQuery<X> setCacheStoreMode(CacheStoreMode cacheStoreMode) {
        setHint(JPAProperties.CACHE_STORE_MODE, cacheStoreMode);
        return this;
    }

    /**
     * The timeout set on this query, or null if none was set on it. Reported
     * from the fetch configuration rather than from the recorded hint, so that
     * it cannot disagree with the timeout the query will actually use.
     */
    @Override
    public Integer getTimeout() {
        FetchConfiguration fetch = _query.getFetchConfiguration();
        if (!fetch.isHintSet(JPAProperties.QUERY_TIMEOUT)) {
            return null;
        }
        return fetch.getQueryTimeout();
    }

    /**
     * Sets the query timeout in milliseconds. A null timeout clears the
     * timeout of this query, whether it was set through this method, through
     * the <code>jakarta.persistence.query.timeout</code> hint or on the fetch
     * plan, and restores the timeout its entity manager carries at that point,
     * rather than leaving the previous value in place. It does not restore the
     * timeout configured for the persistence unit.
     */
    @Override
    public TypedQuery<X> setTimeout(Integer timeout) {
        if (timeout != null) {
            setHint(JPAProperties.QUERY_TIMEOUT, timeout);
            return this;
        }
        FetchConfiguration fetch = _query.getFetchConfiguration();
        if (fetch instanceof FetchConfigurationImpl) {
            // drop the recorded hint, so that the timeout is no longer set on
            // this query at all rather than being set to the inherited value
            ((FetchConfigurationImpl) fetch).removeHint(JPAProperties.QUERY_TIMEOUT);
        }
        fetch.setQueryTimeout(inheritedQueryTimeout());
        return this;
    }

    /**
     * The timeout this query would use had none been set on it, i.e. the one
     * its entity manager carries now. The query's own fetch configuration was
     * cloned from the broker when the query was created, so this is the
     * entity manager's current value, not necessarily the cloned one.
     */
    private int inheritedQueryTimeout() {
        return _em.getFetchPlan().getQueryTimeout();
    }
}
