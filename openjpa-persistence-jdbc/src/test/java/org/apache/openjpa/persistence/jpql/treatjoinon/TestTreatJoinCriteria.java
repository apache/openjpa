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
package org.apache.openjpa.persistence.jpql.treatjoinon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Collections;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.CollectionJoin;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * CriteriaBuilder.treat() over a join of a three level single table hierarchy must narrow the
 * join to instances of the treated class and of its subclasses, as the equivalent JPQL TREAT
 * join does (see {@link TestTreatSubclassDiscriminator}).
 */
class TestTreatJoinCriteria extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(TProduct.class, TSoftwareProduct.class, TGameProduct.class,
            TLineItem.class, TOrder.class, DROP_TABLES);

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();

            TProduct hw = new TProduct();
            hw.setName("Hardware");
            em.persist(hw);

            TSoftwareProduct sw = new TSoftwareProduct();
            sw.setName("Software");
            sw.setRevisionNumber(2.0);
            em.persist(sw);

            TGameProduct game = new TGameProduct();
            game.setName("Game");
            game.setRevisionNumber(2.0);
            game.setGenre("FPS");
            em.persist(game);

            TOrder order = new TOrder();
            order.getProducts().addAll(List.of(hw, sw, game));
            em.persist(order);

            for (TProduct p : new TProduct[] { hw, sw, game }) {
                TLineItem li = new TLineItem();
                li.setQuantity(1);
                li.setProduct(p);
                li.setOrder(order);
                em.persist(li);
            }

            em.getTransaction().commit();
        }
    }

    @Test
    void untreatedJoinReturnsAllProducts() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Join<TLineItem, TProduct> product = li.join("product");
            cq.select(product.<String>get("name"));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Game", "Hardware", "Software"), results);
        }
    }

    @Test
    void treatedJoinIncludesSubclasses() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Join<TLineItem, TProduct> product = li.join("product");
            Join<TLineItem, TSoftwareProduct> software = cb.treat(product, TSoftwareProduct.class);
            cq.select(software.<String>get("name"));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Game", "Software"), results);
        }
    }

    @Test
    void treatedJoinToLeafClass() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Join<TLineItem, TProduct> product = li.join("product");
            Join<TLineItem, TGameProduct> game = cb.treat(product, TGameProduct.class);
            cq.select(game.<String>get("name"));

            assertEquals(List.of("Game"), em.createQuery(cq).getResultList());
        }
    }

    /**
     * The narrowed join resolves attributes that are declared by the treated class only.
     */
    @Test
    void treatedJoinResolvesSubclassAttribute() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Join<TLineItem, TProduct> product = li.join("product");
            Join<TLineItem, TGameProduct> game = cb.treat(product, TGameProduct.class);
            cq.select(game.<String>get("name")).where(cb.equal(game.get("genre"), "FPS"));

            assertEquals(List.of("Game"), em.createQuery(cq).getResultList());
        }
    }

    @Test
    void treatedRootIncludesSubclasses() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TProduct> product = cq.from(TProduct.class);
            Root<TSoftwareProduct> software = cb.treat(product, TSoftwareProduct.class);
            cq.select(software.<String>get("name"));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Game", "Software"), results);
        }
    }

    @Test
    void treatedRootToLeafClass() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TProduct> product = cq.from(TProduct.class);
            Root<TGameProduct> game = cb.treat(product, TGameProduct.class);
            cq.select(game.<String>get("name"));

            assertEquals(List.of("Game"), em.createQuery(cq).getResultList());
        }
    }

    /**
     * A type that is not a subtype of the join can not be a TREAT target.
     */
    @Test
    void treatToUnrelatedTypeIsRejected() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Join<TLineItem, TProduct> product = li.join("product");
            try {
                cb.treat(product, (Class) TOrder.class);
                fail("Expected an IllegalArgumentException for an unrelated TREAT target");
            } catch (IllegalArgumentException expected) {
                // no-op
            }
        }
    }

    @Test
    void treatedCollectionJoinIncludesSubclasses() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TOrder> order = cq.from(TOrder.class);
            CollectionJoin<TOrder, TProduct> products = order.joinCollection("products");
            CollectionJoin<TOrder, TSoftwareProduct> software = cb.treat(products, TSoftwareProduct.class);
            cq.select(software.<String>get("name"));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Game", "Software"), results);
        }
    }

    /**
     * The narrowed collection join resolves attributes that are declared by the treated class only.
     */
    @Test
    void treatedCollectionJoinResolvesSubclassAttribute() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TOrder> order = cq.from(TOrder.class);
            CollectionJoin<TOrder, TProduct> products = order.joinCollection("products");
            CollectionJoin<TOrder, TGameProduct> game = cb.treat(products, TGameProduct.class);
            cq.select(game.<String>get("name")).where(cb.equal(game.get("genre"), "FPS"));

            assertEquals(List.of("Game"), em.createQuery(cq).getResultList());
        }
    }

    /**
     * A join that is correlated to an outer query carries no kernel variable of its own, so it
     * can not be narrowed. The attempt must be diagnosed instead of being silently ignored.
     */
    @Test
    void treatOfCorrelatedJoinIsRejected() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<TOrder> order = cq.from(TOrder.class);
            CollectionJoin<TOrder, TProduct> products = order.joinCollection("products");
            Subquery<Long> sq = cq.subquery(Long.class);
            CollectionJoin<TOrder, TProduct> correlated = sq.correlate(products);
            try {
                cb.treat(correlated, TGameProduct.class);
                fail("Expected an UnsupportedOperationException for TREAT of a correlated join");
            } catch (UnsupportedOperationException expected) {
                // no-op
            }
        }
    }

    /**
     * A single-valued association path that is narrowed by treat() resolves attributes that are
     * declared by the treated class only (JPA 6.3.7, example 2).
     */
    @Test
    void treatedPathResolvesSubclassAttribute() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Path<TGameProduct> game = cb.treat(li.<TProduct>get("product"), TGameProduct.class);
            cq.select(li.get("product").<String>get("name")).where(cb.equal(game.get("genre"), "FPS"));

            assertEquals(List.of("Game"), em.createQuery(cq).getResultList());
        }
    }

    /**
     * A predicate over a narrowed path is false for an instance that is not of the treated
     * type, as it is for the equivalent JPQL TREAT path.
     */
    @Test
    void treatedPathRestrictsToSubclasses() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Path<TSoftwareProduct> software = cb.treat(li.<TProduct>get("product"), TSoftwareProduct.class);
            cq.select(li.get("product").<String>get("name")).where(cb.notEqual(software.get("name"), "None"));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Game", "Software"), results);

            List<String> jpql = em.createQuery("SELECT p.name FROM TLineItem li JOIN li.product p "
                + "WHERE TREAT(p AS TSoftwareProduct).name <> 'None'", String.class).getResultList();
            Collections.sort(jpql);
            assertEquals(jpql, results);
        }
    }

    /**
     * The narrowed path restricts only the operand of a disjunction that uses it, as a JPQL TREAT
     * restricts only the predicate it occurs in.
     */
    @Test
    void treatedPathInDisjunctionRestrictsItsOperandOnly() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Path<TProduct> product = li.get("product");
            Path<TGameProduct> game = cb.treat(product, TGameProduct.class);
            cq.select(product.<String>get("name")).where(cb.or(
                cb.equal(game.get("genre"), "FPS"), cb.equal(product.get("name"), "Hardware")));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Game", "Hardware"), results);

            List<String> jpql = em.createQuery("SELECT p.name FROM TLineItem li JOIN li.product p "
                + "WHERE TREAT(p AS TGameProduct).genre = 'FPS' OR p.name = 'Hardware'", String.class)
                .getResultList();
            Collections.sort(jpql);
            assertEquals(jpql, results);
        }
    }

    /**
     * The negation of a predicate over the narrowed path is true for an instance that is not of
     * the treated type, as for NOT of a JPQL TREAT predicate. A double negation restricts again.
     */
    @Test
    void treatedPathInNegation() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Path<TProduct> product = li.get("product");
            Path<TGameProduct> game = cb.treat(product, TGameProduct.class);
            cq.select(product.<String>get("name")).where(cb.not(cb.equal(game.get("genre"), "FPS")));

            List<String> results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Hardware", "Software"), results);

            List<String> jpql = em.createQuery("SELECT p.name FROM TLineItem li JOIN li.product p "
                + "WHERE NOT (TREAT(p AS TGameProduct).genre = 'FPS')", String.class).getResultList();
            Collections.sort(jpql);
            assertEquals(jpql, results);

            cq.where(cb.not(cb.and(cb.equal(game.get("genre"), "FPS"), cb.equal(li.get("quantity"), 1))));
            results = em.createQuery(cq).getResultList();
            Collections.sort(results);
            assertEquals(List.of("Hardware", "Software"), results);

            cq.where(cb.equal(game.get("genre"), "FPS").not().not());
            assertEquals(List.of("Game"), em.createQuery(cq).getResultList());
        }
    }

    /**
     * The narrowed path used in the selection only restricts the query to instances of the
     * treated type.
     */
    @Test
    void treatedPathInSelectionRestrictsQuery() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Path<TGameProduct> game = cb.treat(li.<TProduct>get("product"), TGameProduct.class);
            cq.select(game.<String>get("genre"));

            assertEquals(List.of("FPS"), em.createQuery(cq).getResultList());
        }
    }

    /**
     * A type that is not a subtype of the path can not be a TREAT target.
     */
    @Test
    void treatOfPathToUnrelatedTypeIsRejected() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> cq = cb.createQuery(String.class);
            Root<TLineItem> li = cq.from(TLineItem.class);
            Path<TProduct> product = li.get("product");
            try {
                cb.treat(product, (Class) TOrder.class);
                fail("Expected an IllegalArgumentException for an unrelated TREAT target");
            } catch (IllegalArgumentException expected) {
                // no-op
            }
        }
    }
}
