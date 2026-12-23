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
package org.apache.openjpa.persistence.jpql.entityjoin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * With {@code JoinClassAsAttribute=true}, the Criteria {@code From.join(Class)}
 * joins the first attribute of the given type, as before 4.3.0.
 */
class TestEntityJoinCriteriaCompatibility extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                EJDepartment.class,
                EJSpecialDepartment.class,
                EJLocation.class,
                EJAddress.class,
                "openjpa.Compatibility",
                "JoinClassAsAttribute=true",
                DROP_TABLES);

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            EJLocation berlin = new EJLocation(1, "Berlin");
            em.persist(berlin);
            em.persist(new EJLocation(2, "Paris"));
            em.persist(new EJDepartment(1, 10, "Sales", berlin));
            em.getTransaction().commit();
        }
    }

    @Test
    void joinClassJoinsAttribute() {
        try (EntityManager em = emf.createEntityManager()) {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<String> q = cb.createQuery(String.class);
            Root<EJDepartment> d = q.from(EJDepartment.class);
            Join<EJDepartment, EJLocation> l = d.join(EJLocation.class);
            assertEquals("location", l.getAttribute().getName());
            q.select(l.get("name"));
            assertEquals(List.of("Berlin"), em.createQuery(q).getResultList());
        }
    }
}
