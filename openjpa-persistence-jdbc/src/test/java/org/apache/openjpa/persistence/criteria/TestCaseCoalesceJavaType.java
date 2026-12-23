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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Date;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The Java type of the Case, SimpleCase and Coalesce builders is the most
 * specific common superclass of their result operands, or the type given by
 * the numeric promotion rules for numeric operands, and follows the operands
 * as they are added (OPENJPA-3162).
 */
class TestCaseCoalesceJavaType extends SingleEMFTestCase {
    private CriteriaBuilder cb;

    @BeforeEach
    public void setUp() {
        super.setUp(CLEAR_TABLES, CompUser.class, Address.class, NumericOperands.class, TemporalHolder.class);
        cb = emf.getCriteriaBuilder();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(new CompUser("Alice", "c1", null, 30));
            em.persist(new CompUser("Bob", null, null, 40));
            em.getTransaction().commit();
        }
    }

    @Test
    void stringOperands() {
        CriteriaQuery<String> q = cb.createQuery(String.class);
        Root<CompUser> u = q.from(CompUser.class);
        Expression<String> name = u.get(CompUser_.name);
        Expression<String> computer = u.get(CompUser_.computerName);

        CriteriaBuilder.Case<String> c = cb.<String>selectCase();
        assertEquals(Object.class, c.getJavaType());
        c.when(cb.isNull(computer), "none");
        assertEquals(String.class, c.getJavaType());
        c.otherwise(computer);
        assertEquals(String.class, c.getJavaType());

        CriteriaBuilder.SimpleCase<String, String> sc = cb.<String, String>selectCase(name);
        assertEquals(Object.class, sc.getJavaType());
        sc.when("Alice", "x").otherwise(name);
        assertEquals(String.class, sc.getJavaType());

        CriteriaBuilder.Coalesce<String> co = cb.<String>coalesce();
        assertEquals(Object.class, co.getJavaType());
        co.value(computer).value("z");
        assertEquals(String.class, co.getJavaType());

        try (EntityManager em = emf.createEntityManager()) {
            q.orderBy(cb.asc(name));
            assertEquals(List.of("c1", "none"), em.createQuery(q.select(c)).getResultList());
            assertEquals(List.of("x", "Bob"), em.createQuery(q.select(sc)).getResultList());
            assertEquals(List.of("c1", "z"), em.createQuery(q.select(co)).getResultList());
        }
    }

    @Test
    void numericOperands() {
        CriteriaQuery<Object> q = cb.createQuery();
        Root<NumericOperands> n = q.from(NumericOperands.class);
        Expression<Integer> intA = n.get("intA");
        Expression<Short> shortA = n.get("shortA");
        Expression<Long> longA = n.get("longA");
        Expression<BigDecimal> decA = n.get("decA");
        Expression<Double> doubleA = n.get("doubleA");

        CriteriaBuilder.Case<Number> c = cb.<Number>selectCase().when(cb.gt(intA, 0), intA);
        assertEquals(int.class, c.getJavaType());
        c.when(cb.gt(longA, 0), longA);
        assertEquals(Long.class, c.getJavaType());
        c.otherwise(decA);
        assertEquals(BigDecimal.class, c.getJavaType());

        assertEquals(
                short.class,
                cb.<Short>selectCase()
                        .when(cb.gt(intA, 0), shortA)
                        .otherwise((short) 1)
                        .getJavaType());
        assertEquals(
                Integer.class,
                cb.<Number>selectCase()
                        .when(cb.gt(intA, 0), shortA)
                        .otherwise(intA)
                        .getJavaType());
        assertEquals(
                Double.class,
                cb.<Integer, Number>selectCase(intA)
                        .when(1, decA)
                        .otherwise(doubleA)
                        .getJavaType());
        assertEquals(Long.class, cb.<Number>coalesce().value(intA).value(2L).getJavaType());
        assertEquals(Double.class, cb.coalesce(decA, 1.5d).getJavaType());
    }

    @Test
    void primitiveOperandKeepsItsType() {
        CriteriaQuery<AgeHolder> q = cb.createQuery(AgeHolder.class);
        Root<CompUser> u = q.from(CompUser.class);
        Expression<Integer> age = u.get(CompUser_.age);
        Expression<Integer> co = cb.coalesce(age, 0);
        assertEquals(int.class, co.getJavaType());
        assertEquals(
                int.class,
                cb.<Integer>selectCase().when(cb.gt(age, 35), 1).otherwise(age).getJavaType());

        q.select(cb.construct(AgeHolder.class, co)).orderBy(cb.asc(age));
        try (EntityManager em = emf.createEntityManager()) {
            List<AgeHolder> result = em.createQuery(q).getResultList();
            assertEquals(2, result.size());
            assertEquals(30, result.get(0).age);
            assertEquals(40, result.get(1).age);
        }
    }

    @Test
    void otherOperands() {
        CriteriaQuery<Object> q = cb.createQuery();
        Root<TemporalHolder> t = q.from(TemporalHolder.class);
        Expression<Date> due = t.get("dueUtilDate");
        Expression<Timestamp> stamp = t.get("due");

        assertEquals(Date.class, cb.<Date>coalesce().value(stamp).value(due).getJavaType());
        assertEquals(
                Timestamp.class,
                cb.<Date>coalesce().value(stamp).value((Date) null).getJavaType());
        assertEquals(
                Object.class,
                cb.<Object>selectCase()
                        .when(cb.isNull(stamp), "none")
                        .otherwise(stamp)
                        .getJavaType());
    }

    public static class AgeHolder {
        final int age;

        public AgeHolder(int age) {
            this.age = age;
        }
    }
}
