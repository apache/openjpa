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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.OpenJPAQuery;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The ON condition of a LEFT JOIN restricts the joined values only: a row
 * without a matching joined value is returned with null for the join
 * variable, and only the matching joined values are returned.
 */
class TestLeftJoinOn extends SingleEMFTestCase {

    // names of the entities by id, to compare results
    private final Map<Long, String> _names = new HashMap<>();

    @BeforeEach
    public void setUp() {
        List<Object> props = new ArrayList<>(
                List.of(TProduct.class, TSoftwareProduct.class, TLineItem.class, TOrder.class, DROP_TABLES));
        props.addAll(List.of(getProperties()));
        setUp(props.toArray());

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();

            TSoftwareProduct sw1 = new TSoftwareProduct();
            sw1.setName("Software A");
            sw1.setRevisionNumber(1.0);
            TSoftwareProduct sw2 = new TSoftwareProduct();
            sw2.setName("Software B");
            sw2.setRevisionNumber(2.0);
            TProduct hw = new TProduct();
            hw.setName("Hardware X");
            em.persist(sw1);
            em.persist(sw2);
            em.persist(hw);

            // o1 has a line item with quantity 10 and one with quantity 1,
            // o2 one with quantity 1, o3 one with quantity 10, o4 none
            TOrder o1 = new TOrder();
            o1.getProducts().add(sw2);
            o1.getProducts().add(hw);
            TOrder o2 = new TOrder();
            o2.getProducts().add(hw);
            TOrder o3 = new TOrder();
            o3.getProducts().add(sw1);
            TOrder o4 = new TOrder();
            em.persist(o1);
            em.persist(o2);
            em.persist(o3);
            em.persist(o4);

            TLineItem li1 = newLineItem(em, o1, 10, sw2);
            TLineItem li2 = newLineItem(em, o1, 1, hw);
            TLineItem li3 = newLineItem(em, o2, 1, hw);
            TLineItem li4 = newLineItem(em, o3, 10, sw1);
            em.getTransaction().commit();

            _names.put(sw1.getId(), "sw1");
            _names.put(sw2.getId(), "sw2");
            _names.put(hw.getId(), "hw");
            _names.put(o1.getId(), "o1");
            _names.put(o2.getId(), "o2");
            _names.put(o3.getId(), "o3");
            _names.put(o4.getId(), "o4");
            _names.put(li1.getId(), "li1");
            _names.put(li2.getId(), "li2");
            _names.put(li3.getId(), "li3");
            _names.put(li4.getId(), "li4");
        }
    }

    /**
     * Return the additional properties of the persistence unit.
     */
    protected Object[] getProperties() {
        return new Object[0];
    }

    private static TLineItem newLineItem(EntityManager em, TOrder order, int quantity, TProduct product) {
        TLineItem li = new TLineItem();
        li.setOrder(order);
        li.setQuantity(quantity);
        li.setProduct(product);
        em.persist(li);
        return li;
    }

    @Test
    void leftJoinOnMappedByCollection() {
        assertEquals(
                List.of("o1 li1", "o2 null", "o3 li4", "o4 null"),
                rows("SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l" + " ON l.quantity > 5"));
    }

    @Test
    void leftJoinOnJoinTableCollection() {
        assertEquals(
                List.of("o1 sw2", "o2 null", "o3 sw1", "o4 null"),
                rows("SELECT o.id, p.id FROM TOrder o LEFT JOIN o.products p" + " ON p.name LIKE 'Software%'"));
    }

    @Test
    void leftJoinOnSingleValuedAssociation() {
        assertEquals(
                List.of("li1 null", "li2 hw", "li3 hw", "li4 null"),
                rows("SELECT l.id, p.id FROM TLineItem l LEFT JOIN l.product p" + " ON p.name = 'Hardware X'"));
    }

    @Test
    void leftJoinTreatOn() {
        assertEquals(
                List.of("o1 sw2", "o2 null", "o3 null", "o4 null"),
                rows("SELECT o.id, s.id FROM TOrder o"
                        + " LEFT JOIN TREAT(o.products AS TSoftwareProduct) s"
                        + " ON s.revisionNumber > 1"));
        assertEquals(
                List.of("li1 sw2", "li2 null", "li3 null", "li4 null"),
                rows("SELECT l.id, s.id FROM TLineItem l"
                        + " LEFT JOIN TREAT(l.product AS TSoftwareProduct) s"
                        + " ON s.revisionNumber > 1"));
    }

    @Test
    void leftJoinOnEarlierVariable() {
        assertEquals(
                List.of("o1 li1 sw2", "o1 li2 null", "o2 li3 null", "o3 li4 sw1", "o4 null null"),
                rows("SELECT o.id, l.id, p.id FROM TOrder o"
                        + " LEFT JOIN o.lineItems l"
                        + " LEFT JOIN o.products p ON p = l.product AND l.quantity > 5"));
        assertEquals(
                List.of("o1 li1 sw2", "o1 li2 null", "o2 li3 null", "o3 li4 sw1", "o4 null null"),
                rows("SELECT o.id, l.id, p.id FROM TOrder o"
                        + " LEFT JOIN o.lineItems l"
                        + " LEFT JOIN l.product p ON p.name LIKE 'Software%'"));
    }

    @Test
    void leftJoinOnPathFromVariable() {
        // the join to the product of the line item is nested in the outer
        // join to the line item
        assertEquals(
                List.of("o1 li1", "o2 null", "o3 li4", "o4 null"),
                rows("SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l"
                        + " ON l.product.name LIKE 'Software%'"));
    }

    @Test
    void leftJoinOnPathFromOuterSide() {
        // the inner join to the product of the line item comes before the
        // outer join to the order
        assertEquals(
                List.of("li1 o1", "li2 null", "li3 null", "li4 o3"),
                rows("SELECT l.id, o.id FROM TLineItem l LEFT JOIN l.order o" + " ON l.product.name LIKE 'Software%'"));
    }

    @Test
    void leftJoinOnOrCondition() {
        assertEquals(
                List.of("o1 li1", "o2 null", "o3 li4", "o4 null"),
                rows("SELECT o.id, l.id FROM TOrder o LEFT JOIN o.lineItems l"
                        + " ON l.quantity > 5 OR l.quantity < 0"));
    }

    @Test
    void leftJoinOnWithParameters() {
        try (EntityManager em = emf.createEntityManager()) {
            Query q = em.createQuery("SELECT o.id, l.id FROM TOrder o"
                    + " LEFT JOIN o.lineItems l ON l.quantity > :quantity"
                    + " WHERE o.id <> :id");
            q.setParameter("quantity", 5);
            q.setParameter("id", idOf("o2"));
            assertEquals(List.of("o1 li1", "o3 li4", "o4 null"), toRows(q.getResultList()));

            // again with other values, which may reuse the cached SQL
            q = em.createQuery("SELECT o.id, l.id FROM TOrder o"
                    + " LEFT JOIN o.lineItems l ON l.quantity > :quantity"
                    + " WHERE o.id <> :id");
            q.setParameter("quantity", 0);
            q.setParameter("id", idOf("o3"));
            assertEquals(List.of("o1 li1", "o1 li2", "o2 li3", "o4 null"), toRows(q.getResultList()));
        }
    }

    @Test
    void leftJoinOnSelectingEntitiesWithEagerFetch() {
        try (EntityManager em = emf.createEntityManager()) {
            OpenJPAQuery<TOrder> q = OpenJPAPersistence.cast(em.createQuery(
                    "SELECT o FROM TOrder o LEFT JOIN o.lineItems l" + " ON l.quantity > 5", TOrder.class));
            q.getFetchPlan().addField(TOrder.class, "products");
            q.getFetchPlan().addField(TOrder.class, "lineItems");
            List<String> rows = new ArrayList<>();
            for (TOrder o : q.getResultList()) {
                rows.add(name(o.getId()) + " " + o.getProducts().size() + " "
                        + o.getLineItems().size());
            }
            rows.sort(null);
            assertEquals(List.of("o1 2 2", "o2 1 1", "o3 1 1", "o4 0 0"), rows);
        }
    }

    @Test
    void leftJoinOnInSubquery() {
        assertEquals(
                List.of("o2", "o4"),
                rows("SELECT o.id FROM TOrder o WHERE o.id IN"
                        + " (SELECT o2.id FROM TOrder o2 LEFT JOIN o2.lineItems l"
                        + " ON l.quantity > 5 WHERE l.id IS NULL)"));
    }

    @Test
    void leftJoinOnCount() {
        try (EntityManager em = emf.createEntityManager()) {
            List<String> rows = new ArrayList<>();
            for (Object[] row : em.createQuery(
                            "SELECT o.id, COUNT(l)"
                                    + " FROM TOrder o LEFT JOIN o.lineItems l ON l.quantity > 5"
                                    + " GROUP BY o.id",
                            Object[].class)
                    .getResultList()) {
                rows.add(name(row[0]) + " " + row[1]);
            }
            rows.sort(null);
            assertEquals(List.of("o1 1", "o2 0", "o3 1", "o4 0"), rows);
        }
    }

    @Test
    void leftJoinOnThenInnerJoinOnSameCollection() {
        assertEquals(
                List.of("o1", "o2"),
                rows("SELECT DISTINCT o.id FROM TOrder o"
                        + " LEFT JOIN o.lineItems l ON l.quantity > 5"
                        + " JOIN o.lineItems l2 ON l2.quantity = 1"));
    }

    @Test
    void innerJoinOn() {
        assertEquals(
                List.of("o1 li1", "o3 li4"),
                rows("SELECT o.id, l.id FROM TOrder o JOIN o.lineItems l" + " ON l.quantity > 5"));
    }

    @Test
    void criteriaLeftJoinOnMappedByCollection() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<TOrder> o = cq.from(TOrder.class);
            Join<TOrder, TLineItem> l = o.join("lineItems", JoinType.LEFT);
            l.on(cb.gt(l.get("quantity"), 5));
            cq.multiselect(o.get("id"), l.get("id"));
            assertEquals(
                    List.of("o1 li1", "o2 null", "o3 li4", "o4 null"),
                    toRows(em.createQuery(cq).getResultList()));
        }
    }

    @Test
    void criteriaLeftJoinOnJoinTableCollection() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<TOrder> o = cq.from(TOrder.class);
            Join<TOrder, TProduct> p = o.join("products", JoinType.LEFT);
            p.on(cb.like(p.get("name"), "Software%"));
            cq.multiselect(o.get("id"), p.get("id"));
            assertEquals(
                    List.of("o1 sw2", "o2 null", "o3 sw1", "o4 null"),
                    toRows(em.createQuery(cq).getResultList()));
        }
    }

    @Test
    void criteriaLeftJoinOnSingleValuedAssociation() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<TLineItem> l = cq.from(TLineItem.class);
            Join<TLineItem, TProduct> p = l.join("product", JoinType.LEFT);
            p.on(cb.equal(p.get("name"), "Hardware X"));
            cq.multiselect(l.get("id"), p.get("id"));
            assertEquals(
                    List.of("li1 null", "li2 hw", "li3 hw", "li4 null"),
                    toRows(em.createQuery(cq).getResultList()));
        }
    }

    @Test
    void criteriaLeftJoinTreatOn() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<TOrder> o = cq.from(TOrder.class);
            Join<TOrder, TSoftwareProduct> s =
                    cb.treat(o.<TOrder, TProduct>join("products", JoinType.LEFT), TSoftwareProduct.class);
            s.on(cb.gt(s.get("revisionNumber"), 1.0));
            cq.multiselect(o.get("id"), s.get("id"));
            assertEquals(
                    List.of("o1 sw2", "o2 null", "o3 null", "o4 null"),
                    toRows(em.createQuery(cq).getResultList()));
        }
    }

    @Test
    void criteriaLeftJoinOnEarlierJoin() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<TOrder> o = cq.from(TOrder.class);
            Join<TOrder, TLineItem> l = o.join("lineItems", JoinType.LEFT);
            Join<TOrder, TProduct> p = o.join("products", JoinType.LEFT);
            p.on(cb.and(cb.equal(p, l.get("product")), cb.gt(l.get("quantity"), 5)));
            cq.multiselect(o.get("id"), l.get("id"), p.get("id"));
            assertEquals(
                    List.of("o1 li1 sw2", "o1 li2 null", "o2 li3 null", "o3 li4 sw1", "o4 null null"),
                    toRows(em.createQuery(cq).getResultList()));
        }
    }

    private long idOf(String name) {
        for (Map.Entry<Long, String> e : _names.entrySet()) {
            if (e.getValue().equals(name)) {
                return e.getKey();
            }
        }
        throw new IllegalArgumentException(name);
    }

    protected List<String> rows(String jpql) {
        try (EntityManager em = emf.createEntityManager()) {
            return toRows(em.createQuery(jpql).getResultList());
        }
    }

    /**
     * Return the given result rows as sorted strings of the names of the ids.
     */
    protected List<String> toRows(List<?> results) {
        List<String> rows = new ArrayList<>();
        for (Object result : results) {
            Object[] row = result instanceof Object[] ? (Object[]) result : new Object[] {result};
            StringBuilder buf = new StringBuilder();
            for (int i = 0; i < row.length; i++) {
                if (i > 0) {
                    buf.append(' ');
                }
                buf.append(name(row[i]));
            }
            rows.add(buf.toString());
        }
        rows.sort(null);
        return rows;
    }

    private String name(Object id) {
        if (id == null) {
            return "null";
        }
        String name = _names.get(((Number) id).longValue());
        return name == null ? String.valueOf(id) : name;
    }
}
