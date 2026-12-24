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
package org.apache.openjpa.persistence.criteria;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CollectionJoin;
import jakarta.persistence.criteria.CompoundSelection;
import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.persistence.criteria.CriteriaSelect;
import jakarta.persistence.criteria.CriteriaUpdate;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.ListJoin;
import jakarta.persistence.criteria.LocalDateField;
import jakarta.persistence.criteria.LocalDateTimeField;
import jakarta.persistence.criteria.LocalTimeField;
import jakarta.persistence.criteria.MapJoin;
import jakarta.persistence.criteria.Nulls;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.ParameterExpression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Predicate.BooleanOperator;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import jakarta.persistence.criteria.SetJoin;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.criteria.TemporalField;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.Metamodel;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.kernel.ExpressionStoreQuery;
import org.apache.openjpa.kernel.exps.DateTimeExtractField;
import org.apache.openjpa.kernel.exps.DateTimeExtractPart;
import org.apache.openjpa.kernel.exps.ExpressionFactory;
import org.apache.openjpa.kernel.exps.ExpressionParser;
import org.apache.openjpa.kernel.exps.QueryExpressions;
import org.apache.openjpa.kernel.exps.Value;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.persistence.meta.MetamodelImpl;
import org.apache.openjpa.persistence.meta.Types;

/**
 * Factory for Criteria query expressions.
 *
 * Acts as an adapter to OpenJPA ExpressionFactory.
 *
 * @author Pinaki Poddar
 * @author Fay Wang
 *
 * @since 2.0.0
 *
 */
public class CriteriaBuilderImpl implements OpenJPACriteriaBuilder, ExpressionParser {
    private static final Localizer _loc = Localizer.forPackage(CriteriaBuilderImpl.class);

    private static final long serialVersionUID = 1L;

    /**
     * The temporal fields EXTRACT accepts, keyed by the constants defined by the specification.
     * These constants are not enums, but they are the only instances their classes hand out, so
     * they are matched by identity rather than by their (locale sensitive, lower case) name.
     */
    private static final Map<TemporalField<?, ?>, DateTimeExtractField> EXTRACT_FIELDS;

    static {
        Map<TemporalField<?, ?>, DateTimeExtractField> fields = new IdentityHashMap<>();
        fields.put(LocalDateField.YEAR, DateTimeExtractField.YEAR);
        fields.put(LocalDateField.QUARTER, DateTimeExtractField.QUARTER);
        fields.put(LocalDateField.MONTH, DateTimeExtractField.MONTH);
        fields.put(LocalDateField.WEEK, DateTimeExtractField.WEEK);
        fields.put(LocalDateField.DAY, DateTimeExtractField.DAY);
        fields.put(LocalTimeField.HOUR, DateTimeExtractField.HOUR);
        fields.put(LocalTimeField.MINUTE, DateTimeExtractField.MINUTE);
        fields.put(LocalTimeField.SECOND, DateTimeExtractField.SECOND);
        fields.put(LocalDateTimeField.YEAR, DateTimeExtractField.YEAR);
        fields.put(LocalDateTimeField.QUARTER, DateTimeExtractField.QUARTER);
        fields.put(LocalDateTimeField.MONTH, DateTimeExtractField.MONTH);
        fields.put(LocalDateTimeField.WEEK, DateTimeExtractField.WEEK);
        fields.put(LocalDateTimeField.DAY, DateTimeExtractField.DAY);
        fields.put(LocalDateTimeField.HOUR, DateTimeExtractField.HOUR);
        fields.put(LocalDateTimeField.MINUTE, DateTimeExtractField.MINUTE);
        fields.put(LocalDateTimeField.SECOND, DateTimeExtractField.SECOND);
        EXTRACT_FIELDS = Collections.unmodifiableMap(fields);
    }

    /**
     * The temporal fields EXTRACT returns as a part of the datetime rather than as a number.
     */
    private static final Map<TemporalField<?, ?>, DateTimeExtractPart> EXTRACT_PARTS;

    static {
        Map<TemporalField<?, ?>, DateTimeExtractPart> parts = new IdentityHashMap<>();
        parts.put(LocalDateTimeField.DATE, DateTimeExtractPart.DATE);
        parts.put(LocalDateTimeField.TIME, DateTimeExtractPart.TIME);
        EXTRACT_PARTS = Collections.unmodifiableMap(parts);
    }

    private MetamodelImpl _model;

    public OpenJPACriteriaBuilder setMetaModel(MetamodelImpl model) {
        _model = model;
        return this;
    }

    /**
     * Creates a snapshot of the given criteria query, delete, or update object.
     * Per JPA spec, createQuery() should capture the query state at that point.
     * Subsequent modifications to the original criteria object should NOT affect
     * the already-created Query.
     *
     * @param criteria a CriteriaQuery, CriteriaDelete, or CriteriaUpdate
     * @return a snapshot copy that is isolated from future changes to the original
     */
    public static Object snapshotQuery(Object criteria) {
        if (criteria instanceof CriteriaQueryImpl<?>) {
            return ((CriteriaQueryImpl<?>) criteria).snapshot();
        }
        if (criteria instanceof CriteriaDeleteImpl<?>) {
            return ((CriteriaDeleteImpl<?>) criteria).snapshot();
        }
        if (criteria instanceof CriteriaUpdateImpl<?>) {
            return ((CriteriaUpdateImpl<?>) criteria).snapshot();
        }
        return criteria;
    }

    @Override
    public Metamodel getMetamodel() {
        return _model;
    }

    @Override
    public QueryExpressions eval(
            Object parsed, ExpressionStoreQuery query, ExpressionFactory factory, ClassMetaData candidate) {
        // Translating a criteria tree to a kernel expression tree mutates the
        // tree itself: the alias, variable and value maps of the query are
        // (re-)populated and a subquery records the kernel subquery it was
        // translated to. A criteria query registered as a named query is shared
        // by every replay, so the translation must be serialized. The tree is
        // not a usable monitor for that - a snapshot shares its mutable state
        // with the original query and with every other snapshot - so lock on the
        // identity of that shared state instead. A set operation translates two
        // independent trees and holds both their locks, in their natural order
        // so that two set operations over the same operands cannot deadlock.
        List<TranslationLock> locks = new ArrayList<>(translationLocksOf(parsed));
        Collections.sort(locks);
        return evalLocked(parsed, factory, locks, 0);
    }

    private static Set<TranslationLock> translationLocksOf(Object parsed) {
        if (parsed instanceof CriteriaSelectImpl) {
            Set<TranslationLock> locks = new HashSet<>();
            ((CriteriaSelectImpl<?>) parsed).collectTranslationLocks(locks);
            return locks;
        }
        if (parsed instanceof CriteriaDeleteImpl) {
            return Collections.singleton(((CriteriaDeleteImpl<?>) parsed).getTranslationLock());
        }
        if (parsed instanceof CriteriaUpdateImpl) {
            return Collections.singleton(((CriteriaUpdateImpl<?>) parsed).getTranslationLock());
        }
        return Collections.singleton(((CriteriaQueryImpl<?>) parsed).getTranslationLock());
    }

    private QueryExpressions evalLocked(
            Object parsed, ExpressionFactory factory, List<TranslationLock> locks, int index) {
        if (index == locks.size()) {
            return translate(parsed, factory);
        }
        synchronized (locks.get(index)) {
            return evalLocked(parsed, factory, locks, index + 1);
        }
    }

    private QueryExpressions translate(Object parsed, ExpressionFactory factory) {
        if (parsed instanceof CriteriaSelectImpl) {
            return ((CriteriaSelectImpl<?>) parsed).getQueryExpressions(factory);
        }
        if (parsed instanceof CriteriaDeleteImpl) {
            return ((CriteriaDeleteImpl<?>) parsed).getQueryExpressions(factory);
        }
        if (parsed instanceof CriteriaUpdateImpl) {
            return ((CriteriaUpdateImpl<?>) parsed).getQueryExpressions(factory);
        }
        CriteriaQueryImpl<?> c = (CriteriaQueryImpl<?>) parsed;
        return c.getQueryExpressions(factory);
    }

    @Override
    public Value[] eval(String[] vals, ExpressionStoreQuery query, ExpressionFactory factory, ClassMetaData candidate) {
        return null;
    }

    @Override
    public String getLanguage() {
        return LANG_CRITERIA;
    }

    /**
     *  Create a Criteria query object with the specified result type.
     *  @param resultClass  type of the query result
     *  @return query object
     */
    @Override
    public <T> OpenJPACriteriaQuery<T> createQuery(Class<T> resultClass) {
        return new CriteriaQueryImpl<>(_model, resultClass);
    }

    /**
     *  Create a Criteria query object that returns a tuple of
     *  objects as its result.
     *  @return query object
     */
    @Override
    public OpenJPACriteriaQuery<Tuple> createTupleQuery() {
        return new CriteriaQueryImpl<>(_model, Tuple.class);
    }

    @Override
    public <T> CriteriaUpdate<T> createCriteriaUpdate(Class<T> targetEntity) {
        return new CriteriaUpdateImpl<>(_model, targetEntity);
    }

    @Override
    public <T> CriteriaDelete<T> createCriteriaDelete(Class<T> targetEntity) {
        return new CriteriaDeleteImpl<>(_model, targetEntity);
    }

    @Override
    public Object parse(String ql, ExpressionStoreQuery query) {
        throw new AbstractMethodError();
    }

    @Override
    public void populate(Object parsed, ExpressionStoreQuery query) {
        query.invalidateCompilation();
        if (parsed instanceof CriteriaDeleteImpl<?> cd) {
            query.getContext().setCandidateType(cd.getRoot().getJavaType(), true);
            query.setQuery(cd);
            return;
        }
        if (parsed instanceof CriteriaUpdateImpl<?> cu) {
            query.getContext().setCandidateType(cu.getRoot().getJavaType(), true);
            query.setQuery(cu);
            return;
        }
        CriteriaQueryImpl<?> leaf = getLeftmostQuery(parsed);
        query.getContext().setCandidateType(leaf.getRoot().getJavaType(), true);
        query.setQuery(parsed);
    }

    private CriteriaQueryImpl<?> getLeftmostQuery(Object parsed) {
        if (parsed instanceof CriteriaSelectImpl) {
            return getLeftmostQuery(((CriteriaSelectImpl<?>) parsed).getLeft());
        }
        return (CriteriaQueryImpl<?>) parsed;
    }

    @Override
    public <N extends Number> Expression<N> abs(Expression<N> x) {
        return new Expressions.Abs<>(x);
    }

    @Override
    public <N extends Number> Expression<N> ceiling(Expression<N> x) {
        return new Expressions.Ceiling<>(x);
    }

    @Override
    public Expression<Double> exp(Expression<? extends Number> x) {
        return new Expressions.Exponential(x);
    }

    @Override
    public <N extends Number> Expression<N> floor(Expression<N> x) {
        return new Expressions.Floor<>(x);
    }

    @Override
    public Expression<Double> ln(Expression<? extends Number> x) {
        return new Expressions.NaturalLogarithm(x);
    }

    @Override
    public Expression<Integer> sign(Expression<? extends Number> x) {
        return new Expressions.Sign(x);
    }

    @Override
    public Expression<Double> power(Expression<? extends Number> x, Number y) {
        return new Expressions.Power<>(x, y);
    }

    @Override
    public Expression<Double> power(Expression<? extends Number> x, Expression<? extends Number> y) {
        return new Expressions.Power<>(x, y);
    }

    @Override
    public <T extends Number> Expression<T> round(Expression<T> x, Integer n) {
        return new Expressions.Round<>(x, new Expressions.Constant<>(n));
    }

    @Override
    public <Y> Expression<Y> all(Subquery<Y> subquery) {
        return new Expressions.All<>(subquery);
    }

    @Override
    public Predicate and(Predicate... restrictions) {
        return new PredicateImpl.And(restrictions);
    }

    @Override
    public Predicate and(Expression<Boolean> x, Expression<Boolean> y) {
        return new PredicateImpl.And(x, y);
    }

    @Override
    public <Y> Expression<Y> any(Subquery<Y> subquery) {
        return new Expressions.Any<>(subquery);
    }

    @Override
    public Order asc(Expression<?> x) {
        return new OrderImpl(x, true);
    }

    @Override
    public <N extends Number> Expression<Double> avg(Expression<N> x) {
        return new Expressions.Avg(x);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate between(
            Expression<? extends Y> v, Expression<? extends Y> x, Expression<? extends Y> y) {
        return new Expressions.Between(v, x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate between(Expression<? extends Y> v, Y x, Y y) {
        return new Expressions.Between(v, x, y);
    }

    @Override
    public <T> Coalesce<T> coalesce() {
        return new Expressions.Coalesce(Object.class);
    }

    @Override
    public <Y> Expression<Y> coalesce(Expression<? extends Y> x, Expression<? extends Y> y) {
        return new Expressions.Coalesce(x.getJavaType()).value(x).value(y);
    }

    @Override
    public <Y> Expression<Y> coalesce(Expression<? extends Y> x, Y y) {
        return new Expressions.Coalesce(x.getJavaType()).value(x).value(y);
    }

    @Override
    public Expression<String> concat(Expression<String> x, Expression<String> y) {
        return new Expressions.Concat(x, y);
    }

    @Override
    public Expression<String> concat(Expression<String> x, String y) {
        return new Expressions.Concat(x, y);
    }

    @Override
    public Expression<String> concat(String x, Expression<String> y) {
        return new Expressions.Concat(x, y);
    }

    @Override
    public Predicate conjunction() {
        return new PredicateImpl.And();
    }

    @Override
    public Expression<Long> count(Expression<?> x) {
        return new Expressions.Count(x);
    }

    @Override
    public Expression<Long> countDistinct(Expression<?> x) {
        return new Expressions.Count(x, true);
    }

    @Override
    public OpenJPACriteriaQuery<Object> createQuery() {
        return new CriteriaQueryImpl<>(_model, Object.class);
    }

    @Override
    public Expression<Date> currentDate() {
        return new Expressions.CurrentDate();
    }

    @Override
    public Expression<Time> currentTime() {
        return new Expressions.CurrentTime();
    }

    @Override
    public Expression<Timestamp> currentTimestamp() {
        return new Expressions.CurrentTimestamp();
    }

    @Override
    public Order desc(Expression<?> x) {
        return new OrderImpl(x, false);
    }

    @Override
    public <N extends Number> Expression<N> diff(Expression<? extends N> x, Expression<? extends N> y) {
        return new Expressions.Diff<>(replaceExpressionForBinaryOperator(x), replaceExpressionForBinaryOperator(y));
    }

    @Override
    public <N extends Number> Expression<N> diff(Expression<? extends N> x, N y) {
        return new Expressions.Diff<>(replaceExpressionForBinaryOperator(x), y);
    }

    @Override
    public <N extends Number> Expression<N> diff(N x, Expression<? extends N> y) {
        return new Expressions.Diff<>(x, replaceExpressionForBinaryOperator(y));
    }

    @Override
    public Predicate disjunction() {
        return new PredicateImpl.Or();
    }

    @Override
    public Predicate equal(Expression<?> x, Expression<?> y) {
        if (y == null) {
            return new Expressions.IsNull((ExpressionImpl<?>) x);
        }
        return new Expressions.Equal(replaceExpressionForBinaryOperator(x), replaceExpressionForBinaryOperator(y));
    }

    private <T> Expression<T> replaceExpressionForBinaryOperator(final Expression<T> expression) {
        if (expression == PredicateImpl.TRUE()) {
            return (Expression<T>) PredicateImpl.TRUE_CONSTANT;
        }
        if (expression == PredicateImpl.FALSE()) {
            return (Expression<T>) PredicateImpl.FALSE_CONSTANT;
        }
        return expression;
    }

    @Override
    public Predicate equal(Expression<?> x, Object y) {
        if (y == null) {
            return new Expressions.IsNull((ExpressionImpl<?>) x);
        }
        return new Expressions.Equal(x, y);
    }

    @Override
    public Predicate exists(Subquery<?> subquery) {
        return new Expressions.Exists(subquery);
    }

    @Override
    public <T> Expression<T> function(String name, Class<T> type, Expression<?>... args) {
        return new Expressions.DatabaseFunction(name, type, args);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X, T, V extends T> Join<X, V> treat(Join<X, T> join, Class<V> type) {
        return (Join<X, V>) narrow(join, type);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X, T, E extends T> CollectionJoin<X, E> treat(CollectionJoin<X, T> join, Class<E> type) {
        return (CollectionJoin<X, E>) narrow(join, type);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X, T, E extends T> SetJoin<X, E> treat(SetJoin<X, T> join, Class<E> type) {
        return (SetJoin<X, E>) narrow(join, type);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X, T, E extends T> ListJoin<X, E> treat(ListJoin<X, T> join, Class<E> type) {
        return (ListJoin<X, E>) narrow(join, type);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X, K, T, V extends T> MapJoin<X, K, V> treat(MapJoin<X, K, T> join, Class<V> type) {
        return (MapJoin<X, K, V>) narrow(join, type);
    }

    /**
     * Narrows the given join to the given subtype. The join resolves its attributes against the
     * narrowed type and binds its kernel variable to the narrowed metadata, which restricts the
     * join to instances of the given type and of its subtypes, as a JPQL TREAT join does.
     *
     * @return the given join, narrowed to the given type
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private <T> Join<?, ?> narrow(Join<?, ?> join, Class<T> type) {
        FromImpl<?, ?> from = (FromImpl<?, ?>) join;
        if (!from.getJavaType().isAssignableFrom(type)) {
            throw new IllegalArgumentException(type.getName() + " is not a subtype of "
                    + from.getJavaType().getName() + " and hence can not be a TREAT target of " + join);
        }
        // A join that is correlated to an outer query, or that is reached from such a join, is not
        // bound to a kernel variable of its own, so there is no variable that could carry the
        // narrowed metadata. Fail loudly rather than narrowing such a join without any effect.
        if (from.getCorrelatedJoin(from) != null) {
            throw new UnsupportedOperationException("TREAT(" + join + " AS " + type.getName()
                    + ") is not supported for a join that is correlated to an outer query; "
                    + "use TREAT in a JPQL query to narrow such a join.");
        }
        ((FromImpl) from).setTreatAs((Types.Entity<T>) _model.entity(type));
        return join;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X, T extends X> Path<T> treat(Path<X> path, Class<T> type) {
        if (path instanceof Root) {
            return (Path<T>) treat((Root<X>) path, type);
        }
        if (path instanceof Join) {
            return (Path<T>) narrow((Join<?, ?>) path, type);
        }
        if (!path.getJavaType().isAssignableFrom(type)) {
            throw new IllegalArgumentException(type.getName() + " is not a subtype of "
                    + path.getJavaType().getName() + " and hence can not be a TREAT target of " + path);
        }
        // A path that does not navigate an attribute, such as the key of a map join, and a path
        // reached from a join correlated to an outer query are not converted through the treated
        // path, so they could not be restricted to the given type. Fail loudly instead.
        PathImpl<?, X> impl = (PathImpl<?, X>) path;
        if (impl.getParentPath() == null || impl.getCorrelatedJoin(impl) != null) {
            throw new UnsupportedOperationException(
                    _loc.get("treat-path-unsupported", path, type.getName()).getMessage());
        }
        return new PathImpl.TreatedPath<>(impl, (Types.Entity<T>) _model.entity(type));
    }

    @Override
    public <X, T extends X> Root<T> treat(Root<X> root, Class<T> type) {
        Types.Entity<T> targetEntity = (Types.Entity<T>) _model.entity(type);
        return new RootImpl.TreatedRoot<>(targetEntity, (RootImpl<X>) root);
    }

    @Override
    public Predicate ge(Expression<? extends Number> x, Expression<? extends Number> y) {
        return new Expressions.GreaterThanEqual(x, y);
    }

    @Override
    public Predicate ge(Expression<? extends Number> x, Number y) {
        return new Expressions.GreaterThanEqual(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate greaterThan(
            Expression<? extends Y> x, Expression<? extends Y> y) {
        return new Expressions.GreaterThan(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate greaterThan(Expression<? extends Y> x, Y y) {
        return new Expressions.GreaterThan(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate greaterThanOrEqualTo(
            Expression<? extends Y> x, Expression<? extends Y> y) {
        return new Expressions.GreaterThanEqual(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate greaterThanOrEqualTo(Expression<? extends Y> x, Y y) {
        return new Expressions.GreaterThanEqual(x, y);
    }

    @Override
    public <X extends Comparable<? super X>> Expression<X> greatest(Expression<X> x) {
        return new Expressions.Max<>(x);
    }

    @Override
    public Predicate gt(Expression<? extends Number> x, Expression<? extends Number> y) {
        return new Expressions.GreaterThan(x, y);
    }

    @Override
    public Predicate gt(Expression<? extends Number> x, Number y) {
        return new Expressions.GreaterThan(x, y);
    }

    @Override
    public <T> In<T> in(Expression<? extends T> expression) {
        return new Expressions.In<>(expression);
    }

    @Override
    public <C extends Collection<?>> Predicate isEmpty(Expression<C> collection) {
        return new Expressions.IsEmpty(collection);
    }

    @Override
    public Predicate isFalse(Expression<Boolean> x) {
        return new Expressions.Equal(x, false);
    }

    @Override
    public <E, C extends Collection<E>> Predicate isMember(E e, Expression<C> c) {
        return new Expressions.IsMember<>(e, c);
    }

    @Override
    public <E, C extends Collection<E>> Predicate isMember(Expression<E> e, Expression<C> c) {
        return new Expressions.IsMember<>(e, c);
    }

    @Override
    public <C extends Collection<?>> Predicate isNotEmpty(Expression<C> collection) {
        return new Expressions.IsNotEmpty(collection);
    }

    @Override
    public <E, C extends Collection<E>> Predicate isNotMember(E e, Expression<C> c) {
        return isMember(e, c).not();
    }

    @Override
    public <E, C extends Collection<E>> Predicate isNotMember(Expression<E> e, Expression<C> c) {
        return isMember(e, c).not();
    }

    @Override
    public Predicate isTrue(Expression<Boolean> x) {
        if (x instanceof PredicateImpl predicate) {
            if (predicate.isEmpty()) {
                return predicate.getOperator() == BooleanOperator.AND ? PredicateImpl.TRUE() : PredicateImpl.FALSE();
            }
        }
        return new Expressions.Equal(x, true);
    }

    @Override
    public <K, M extends Map<K, ?>> Expression<Set<K>> keys(M map) {
        return new Expressions.Constant<>(map == null ? Collections.EMPTY_SET : map.keySet());
    }

    @Override
    public Predicate le(Expression<? extends Number> x, Expression<? extends Number> y) {
        return new Expressions.LessThanEqual(x, y);
    }

    @Override
    public Predicate le(Expression<? extends Number> x, Number y) {
        return new Expressions.LessThanEqual(x, y);
    }

    @Override
    public <X extends Comparable<? super X>> Expression<X> least(Expression<X> x) {
        return new Expressions.Min<>(x);
    }

    @Override
    public Expression<Integer> length(Expression<String> x) {
        return new Expressions.Length(x);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate lessThan(Expression<? extends Y> x, Expression<? extends Y> y) {
        return new Expressions.LessThan(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate lessThan(Expression<? extends Y> x, Y y) {
        return new Expressions.LessThan(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate lessThanOrEqualTo(
            Expression<? extends Y> x, Expression<? extends Y> y) {
        return new Expressions.LessThanEqual(x, y);
    }

    @Override
    public <Y extends Comparable<? super Y>> Predicate lessThanOrEqualTo(Expression<? extends Y> x, Y y) {
        return new Expressions.LessThanEqual(x, y);
    }

    @Override
    public Predicate like(Expression<String> x, Expression<String> pattern) {
        return new Expressions.Like(x, pattern);
    }

    @Override
    public Predicate like(Expression<String> x, String pattern) {
        return new Expressions.Like(x, pattern);
    }

    @Override
    public Predicate like(Expression<String> x, Expression<String> pattern, Expression<Character> escapeChar) {
        return new Expressions.Like(x, pattern, escapeChar);
    }

    @Override
    public Predicate like(Expression<String> x, Expression<String> pattern, char escapeChar) {
        return new Expressions.Like(x, pattern, escapeChar);
    }

    @Override
    public Predicate like(Expression<String> x, String pattern, Expression<Character> escapeChar) {
        return new Expressions.Like(x, pattern, escapeChar);
    }

    @Override
    public Predicate like(Expression<String> x, String pattern, char escapeChar) {
        return new Expressions.Like(x, pattern, escapeChar);
    }

    @Override
    public <T> Expression<T> literal(T value) {
        if (value == null) {
            throw new IllegalArgumentException("CriteriaBuilder.literal() does not accept null");
        }
        if (Boolean.TRUE.equals(value)) {
            return (Expression<T>) PredicateImpl.TRUE();
        }
        if (Boolean.FALSE.equals(value)) {
            return (Expression<T>) PredicateImpl.FALSE();
        }
        return new Expressions.Constant<>(value);
    }

    @Override
    public Expression<Integer> locate(Expression<String> x, Expression<String> pattern) {
        return new Expressions.Locate(x, pattern);
    }

    @Override
    public Expression<Integer> locate(Expression<String> x, String pattern) {
        return new Expressions.Locate(x, pattern);
    }

    @Override
    public Expression<Integer> locate(Expression<String> x, Expression<String> pattern, Expression<Integer> from) {
        return new Expressions.Locate(x, pattern, from);
    }

    @Override
    public Expression<Integer> locate(Expression<String> x, String pattern, int from) {
        return new Expressions.Locate(x, pattern, from);
    }

    @Override
    public Expression<String> lower(Expression<String> x) {
        return new Expressions.Lower(x);
    }

    @Override
    public Predicate lt(Expression<? extends Number> x, Expression<? extends Number> y) {
        return new Expressions.LessThan(x, y);
    }

    @Override
    public Predicate lt(Expression<? extends Number> x, Number y) {
        return new Expressions.LessThan(x, y);
    }

    @Override
    public <N extends Number> Expression<N> max(Expression<N> x) {
        return new Expressions.Max<>(x);
    }

    @Override
    public <N extends Number> Expression<N> min(Expression<N> x) {
        return new Expressions.Min<>(x);
    }

    @Override
    public Expression<Integer> mod(Expression<Integer> x, Expression<Integer> y) {
        return new Expressions.Mod(x, y);
    }

    @Override
    public Expression<Integer> mod(Expression<Integer> x, Integer y) {
        return new Expressions.Mod(x, y);
    }

    @Override
    public Expression<Integer> mod(Integer x, Expression<Integer> y) {
        return new Expressions.Mod(x, y);
    }

    @Override
    public <N extends Number> Expression<N> neg(Expression<N> x) {
        return new Expressions.Diff<>(0, x);
    }

    @Override
    public Predicate not(Expression<Boolean> restriction) {
        return ((Predicate) restriction).not();
    }

    @Override
    public Predicate notEqual(Expression<?> x, Expression<?> y) {
        return new Expressions.NotEqual(x, y);
    }

    @Override
    public Predicate notEqual(Expression<?> x, Object y) {
        return new Expressions.NotEqual(x, y);
    }

    @Override
    public Predicate notLike(Expression<String> x, Expression<String> pattern) {
        return like(x, pattern).not();
    }

    @Override
    public Predicate notLike(Expression<String> x, String pattern) {
        return like(x, pattern).not();
    }

    @Override
    public Predicate notLike(Expression<String> x, Expression<String> pattern, Expression<Character> escapeChar) {
        return like(x, pattern, escapeChar).not();
    }

    @Override
    public Predicate notLike(Expression<String> x, Expression<String> pattern, char escapeChar) {
        return like(x, pattern, escapeChar).not();
    }

    @Override
    public Predicate notLike(Expression<String> x, String pattern, Expression<Character> escapeChar) {
        return like(x, pattern, escapeChar).not();
    }

    @Override
    public Predicate notLike(Expression<String> x, String pattern, char escapeChar) {
        return like(x, pattern, escapeChar).not();
    }

    @Override
    public <Y> Expression<Y> nullif(Expression<Y> x, Expression<?> y) {
        return new Expressions.Nullif(x, y);
    }

    @Override
    public <Y> Expression<Y> nullif(Expression<Y> x, Y y) {
        return new Expressions.Nullif(x, y);
    }

    @Override
    public Predicate or(Predicate... restrictions) {
        return new PredicateImpl.Or(restrictions);
    }

    @Override
    public Predicate or(Expression<Boolean> x, Expression<Boolean> y) {
        return new PredicateImpl.Or(x, y);
    }

    /**
     * Construct a ParameterExpression with a null name as key.
     * The name of this parameter will be assigned automatically
     * when this parameter expression is
     * {@linkplain CriteriaQueryImpl#registerParameter(ParameterExpressionImpl)
     * registered} in a Criteriaquery during tree traversal.
     *
     * @see ParameterExpressionImpl#ParameterExpressionImpl(Class, String)
     */
    @Override
    public <T> ParameterExpression<T> parameter(Class<T> paramClass) {
        return new ParameterExpressionImpl<>(paramClass, null);
    }

    @Override
    public <T> ParameterExpression<T> parameter(Class<T> paramClass, String name) {
        return new ParameterExpressionImpl<>(paramClass, name);
    }

    @Override
    public <N extends Number> Expression<N> prod(Expression<? extends N> x, Expression<? extends N> y) {
        return new Expressions.Product<>(x, y);
    }

    @Override
    public <N extends Number> Expression<N> prod(Expression<? extends N> x, N y) {
        return new Expressions.Product<>(x, y);
    }

    @Override
    public <N extends Number> Expression<N> prod(N x, Expression<? extends N> y) {
        return new Expressions.Product<>(x, y);
    }

    @Override
    public Expression<Number> quot(Expression<? extends Number> x, Expression<? extends Number> y) {
        return new Expressions.Quotient<>(x, y);
    }

    @Override
    public Expression<Number> quot(Expression<? extends Number> x, Number y) {
        return new Expressions.Quotient<>(x, y);
    }

    @Override
    public Expression<Number> quot(Number x, Expression<? extends Number> y) {
        return new Expressions.Quotient<>(x, y);
    }

    /**
     * Define a select list item corresponding to a constructor.
     * @param result  class whose instance is to be constructed
     * @param selections  arguments to the constructor
     * @return selection item
     */
    @Override
    public <Y> CompoundSelection<Y> construct(Class<Y> result, Selection<?>... selections) {
        return new CompoundSelections.NewInstance<>(result, selections);
    }

    @Override
    public <R> Case<R> selectCase() {
        return new Expressions.Case(Object.class);
    }

    @Override
    public <C, R> SimpleCase<C, R> selectCase(Expression<? extends C> expression) {
        return new Expressions.SimpleCase(expression);
    }

    @Override
    public <C extends Collection<?>> Expression<Integer> size(C collection) {
        return new Expressions.Size(collection);
    }

    @Override
    public <C extends Collection<?>> Expression<Integer> size(Expression<C> collection) {
        return new Expressions.Size(collection);
    }

    @Override
    public <Y> Expression<Y> some(Subquery<Y> subquery) {
        // some and any are synonymous
        return new Expressions.Any<>(subquery);
    }

    @Override
    public Expression<Double> sqrt(Expression<? extends Number> x) {
        return new Expressions.Sqrt(x);
    }

    @Override
    public Expression<String> substring(Expression<String> x, Expression<Integer> from) {
        return new Expressions.Substring(x, from);
    }

    @Override
    public Expression<String> substring(Expression<String> x, int from) {
        return new Expressions.Substring(x, from);
    }

    @Override
    public Expression<String> substring(Expression<String> x, Expression<Integer> from, Expression<Integer> len) {
        return new Expressions.Substring(x, from, len);
    }

    @Override
    public Expression<String> substring(Expression<String> x, int from, int len) {
        return new Expressions.Substring(x, from, len);
    }

    @Override
    public <N extends Number> Expression<N> sum(Expression<N> x) {
        return new Expressions.Sum<>(x);
    }

    @Override
    public <N extends Number> Expression<N> sum(Expression<? extends N> x, Expression<? extends N> y) {
        return new Expressions.Sum<>(x, y);
    }

    @Override
    public <N extends Number> Expression<N> sum(Expression<? extends N> x, N y) {
        return new Expressions.Sum<>(x, y);
    }

    @Override
    public <N extends Number> Expression<N> sum(N x, Expression<? extends N> y) {
        return new Expressions.Sum<>(x, y);
    }

    @Override
    public Expression<Long> sumAsLong(Expression<Integer> x) {
        return sum(x).as(Long.class);
    }

    @Override
    public Expression<Double> sumAsDouble(Expression<Float> x) {
        return sum(x).as(Double.class);
    }

    @Override
    public Expression<BigDecimal> toBigDecimal(Expression<? extends Number> number) {
        return new Expressions.Cast<>(number, BigDecimal.class);
    }

    @Override
    public Expression<BigInteger> toBigInteger(Expression<? extends Number> number) {
        return new Expressions.Cast<>(number, BigInteger.class);
    }

    @Override
    public Expression<Double> toDouble(Expression<? extends Number> number) {
        return new Expressions.Cast<>(number, Double.class);
    }

    @Override
    public Expression<Float> toFloat(Expression<? extends Number> number) {
        return new Expressions.Cast<>(number, Float.class);
    }

    @Override
    public Expression<Integer> toInteger(Expression<? extends Number> number) {
        return new Expressions.Cast<>(number, Integer.class);
    }

    @Override
    public Expression<Long> toLong(Expression<? extends Number> number) {
        return new Expressions.Cast<>(number, Long.class);
    }

    @Override
    public Expression<String> toString(Expression<Character> character) {
        return new Expressions.Cast<>(character, String.class);
    }

    @Override
    public Expression<String> trim(Expression<String> x) {
        return new Expressions.Trim(x);
    }

    @Override
    public Expression<String> trim(Trimspec ts, Expression<String> x) {
        return new Expressions.Trim(x, ts);
    }

    @Override
    public Expression<String> trim(Expression<Character> t, Expression<String> x) {
        return new Expressions.Trim(x, t);
    }

    @Override
    public Expression<String> trim(char t, Expression<String> x) {
        return new Expressions.Trim(x, t);
    }

    @Override
    public Expression<String> trim(Trimspec ts, Expression<Character> t, Expression<String> x) {
        return new Expressions.Trim(x, t, ts);
    }

    @Override
    public Expression<String> trim(Trimspec ts, char t, Expression<String> x) {
        return new Expressions.Trim(x, t, ts);
    }

    @Override
    public Expression<String> upper(Expression<String> x) {
        return new Expressions.Upper(x);
    }

    @Override
    public <V, M extends Map<?, V>> Expression<Collection<V>> values(M map) {
        return new Expressions.Constant<>(map == null ? Collections.EMPTY_LIST : map.values());
    }

    @Override
    public CompoundSelection<Object[]> array(Selection<?>... terms) {
        assertNoCompoundSelections(terms);
        return new CompoundSelections.Array<>(Object[].class, terms);
    }

    @Override
    public Predicate isNotNull(Expression<?> x) {
        return new Expressions.IsNotNull((ExpressionImpl<?>) x);
    }

    @Override
    public Predicate isNull(Expression<?> x) {
        return new Expressions.IsNull((ExpressionImpl<?>) x);
    }

    @Override
    public <T> Expression<T> nullLiteral(Class<T> t) {
        return new Expressions.Constant<>(t, null);
    }

    /**
     * Define a tuple-valued selection item
     * @param selections  selection items
     * @return tuple-valued compound selection
     * @throws IllegalArgumentException if an argument is a tuple- or
     *          array-valued selection item
     */
    @Override
    public CompoundSelection<Tuple> tuple(Selection<?>... selections) {
        assertNoCompoundSelections(selections);
        return new CompoundSelections.Tuple(selections);
    }

    /**
     * Create a predicate based upon the attribute values of a given
     * "example" entity instance. The predicate is the conjunction
     * or disjunction of predicates for subset of attribute of the entity.
     * <br>
     * By default, all the singular entity attributes (the basic, embedded
     * and uni-cardinality relations) that have a non-null or non-default
     * value for the example instance and are not an identity or version
     * attribute are included. The comparable attributes can be further
     * pruned by specifying variable list of attributes as the final argument.
     *
     * @param example an instance of an entity class
     *
     * @param style specifies various aspects of comparison such as whether
     * non-null attribute values be included, how string-valued attribute be
     * compared, whether the individual attribute based predicates are ANDed
     * or ORed etc.
     *
     * @param excludes list of attributes that are excluded from comparison.
     *
     * @return a predicate
     */
    @Override
    public <T> Predicate qbe(From<?, T> from, T example, ComparisonStyle style, Attribute<?, ?>... excludes) {
        if (from == null) {
            throw new NullPointerException();
        }
        if (example == null) {
            return from.isNull();
        }
        ManagedType<T> type = (ManagedType<T>) _model.managedType(example.getClass());
        return new CompareByExample<>(this, type, from, example, style == null ? qbeStyle() : style, excludes);
    }

    @Override
    public <T> Predicate qbe(From<?, T> from, T example, ComparisonStyle style) {
        return qbe(from, example, style);
    }

    @Override
    public <T> Predicate qbe(From<?, T> from, T example, Attribute<?, ?>... excludes) {
        return qbe(from, example, qbeStyle(), excludes);
    }

    @Override
    public <T> Predicate qbe(From<?, T> from, T example) {
        return qbe(from, example, qbeStyle());
    }

    /**
     * Create a style to tune different aspects of comparison by example.
     */
    @Override
    public ComparisonStyle qbeStyle() {
        return new ComparisonStyle.Default();
    }

    @Override
    public Expression<LocalDate> localDate() {
        return new Expressions.CurrentLocalDate();
    }

    @Override
    public Expression<LocalDateTime> localDateTime() {
        return new Expressions.CurrentLocalDateTime();
    }

    @Override
    public Expression<LocalTime> localTime() {
        return new Expressions.CurrentLocalTime();
    }

    @Override
    public CompoundSelection<Tuple> tuple(List<Selection<?>> selections) {
        return tuple(selections.toArray(new Selection<?>[0]));
    }

    @Override
    public CompoundSelection<Object[]> array(List<Selection<?>> selections) {
        return array(selections.toArray(new Selection<?>[0]));
    }

    @Override
    public Order asc(Expression<?> expression, Nulls nullPrecedence) {
        return new OrderImpl(expression, true, nullPrecedence);
    }

    @Override
    public Order desc(Expression<?> expression, Nulls nullPrecedence) {
        return new OrderImpl(expression, false, nullPrecedence);
    }

    @Override
    public Predicate and(List<Predicate> restrictions) {
        return and(restrictions.toArray(new Predicate[0]));
    }

    @Override
    public Predicate or(List<Predicate> restrictions) {
        return or(restrictions.toArray(new Predicate[0]));
    }

    @Override
    public Expression<String> concat(List<Expression<String>> expressions) {
        if (expressions == null || expressions.isEmpty()) {
            throw new IllegalArgumentException("concat requires at least one expression");
        }
        Expression<String> result = expressions.get(0);
        for (int i = 1; i < expressions.size(); i++) {
            result = new Expressions.Concat(result, expressions.get(i));
        }
        return result;
    }

    @Override
    public Expression<String> left(Expression<String> x, int len) {
        return new Expressions.Left(x, len);
    }

    @Override
    public Expression<String> left(Expression<String> x, Expression<Integer> len) {
        return new Expressions.Left(x, len);
    }

    @Override
    public Expression<String> right(Expression<String> x, int len) {
        return new Expressions.Right(x, len);
    }

    @Override
    public Expression<String> right(Expression<String> x, Expression<Integer> len) {
        return new Expressions.Right(x, len);
    }

    @Override
    public Expression<String> replace(
            Expression<String> str, Expression<String> substring, Expression<String> replacement) {
        return new Expressions.Replace(str, substring, replacement);
    }

    @Override
    public Expression<String> replace(Expression<String> str, String substring, Expression<String> replacement) {
        return new Expressions.Replace(str, new Expressions.Constant<String>(substring), replacement);
    }

    @Override
    public Expression<String> replace(Expression<String> str, Expression<String> substring, String replacement) {
        return new Expressions.Replace(str, substring, new Expressions.Constant<String>(replacement));
    }

    @Override
    public Expression<String> replace(Expression<String> str, String substring, String replacement) {
        return new Expressions.Replace(
                str, new Expressions.Constant<String>(substring), new Expressions.Constant<String>(replacement));
    }

    @Override
    public <N, T extends Temporal> Expression<N> extract(TemporalField<N, T> field, Expression<T> temporal) {
        DateTimeExtractPart extractPart = EXTRACT_PARTS.get(field);
        if (extractPart != null) {
            @SuppressWarnings("unchecked")
            Class<N> partType =
                    (Class<N>) (extractPart == DateTimeExtractPart.DATE ? LocalDate.class : LocalTime.class);
            return new Expressions.ExtractPart<>(partType, extractPart, temporal);
        }
        DateTimeExtractField extractField = EXTRACT_FIELDS.get(field);
        if (extractField == null) {
            throw new IllegalArgumentException("Unsupported temporal field for EXTRACT: " + field);
        }
        @SuppressWarnings("unchecked")
        Class<N> resultType = (Class<N>) (extractField == DateTimeExtractField.SECOND ? Double.class : Integer.class);
        return new Expressions.ExtractField<>(resultType, extractField, temporal);
    }

    @Override
    public <T> CriteriaSelect<T> union(CriteriaSelect<? extends T> left, CriteriaSelect<? extends T> right) {
        return new CriteriaSelectImpl<>(QueryExpressions.SET_OP_UNION, left, right, getResultClass(left));
    }

    @Override
    public <T> CriteriaSelect<T> unionAll(CriteriaSelect<? extends T> left, CriteriaSelect<? extends T> right) {
        return new CriteriaSelectImpl<>(QueryExpressions.SET_OP_UNION_ALL, left, right, getResultClass(left));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> CriteriaSelect<T> intersect(CriteriaSelect<? super T> left, CriteriaSelect<? super T> right) {
        return new CriteriaSelectImpl<>(
                QueryExpressions.SET_OP_INTERSECT, left, right, (Class<T>) getResultClass(left));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> CriteriaSelect<T> intersectAll(CriteriaSelect<? super T> left, CriteriaSelect<? super T> right) {
        return new CriteriaSelectImpl<>(
                QueryExpressions.SET_OP_INTERSECT_ALL, left, right, (Class<T>) getResultClass(left));
    }

    @Override
    public <T> CriteriaSelect<T> except(CriteriaSelect<T> left, CriteriaSelect<?> right) {
        return new CriteriaSelectImpl<>(QueryExpressions.SET_OP_EXCEPT, left, right, getResultClass(left));
    }

    @Override
    public <T> CriteriaSelect<T> exceptAll(CriteriaSelect<T> left, CriteriaSelect<?> right) {
        return new CriteriaSelectImpl<>(QueryExpressions.SET_OP_EXCEPT_ALL, left, right, getResultClass(left));
    }

    @SuppressWarnings("unchecked")
    private <T> Class<T> getResultClass(CriteriaSelect<? extends T> select) {
        if (select instanceof CriteriaQueryImpl) {
            return ((CriteriaQueryImpl<T>) select).getResultType();
        }
        if (select instanceof CriteriaSelectImpl) {
            return ((CriteriaSelectImpl<T>) select).getResultClass();
        }
        return (Class<T>) Object.class;
    }

    /**
     * Validates that none of the given selections is a compound (tuple or array) selection.
     * Per JPA spec, tuple() and array() must not accept compound selection arguments. The
     * compatibility option <code>AllowNestedCompoundSelection</code> restores the historic
     * OpenJPA extension that allowed arbitrarily nested tuple and array selections.
     */
    private void assertNoCompoundSelections(Selection<?>... selections) {
        if (isNestedCompoundSelectionAllowed()) {
            return;
        }
        for (Selection<?> s : selections) {
            if (s.isCompoundSelection()) {
                throw new IllegalArgumentException(
                        "A compound selection (tuple or array) must not contain another compound selection");
            }
        }
    }

    private boolean isNestedCompoundSelectionAllowed() {
        if (_model == null) {
            return false;
        }
        OpenJPAConfiguration conf = _model.getConfiguration();
        return conf != null
                && conf.getCompatibilityInstance() != null
                && conf.getCompatibilityInstance().getAllowNestedCompoundSelection();
    }
}
