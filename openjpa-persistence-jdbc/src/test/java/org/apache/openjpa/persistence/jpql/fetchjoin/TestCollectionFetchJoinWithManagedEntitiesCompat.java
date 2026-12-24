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
package org.apache.openjpa.persistence.jpql.fetchjoin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * <code>FetchJoinRootOnce=false</code> restores the result of a fetch
 * join over a loaded collection before 4.3.0: the root once per element
 * (OPENJPA-3175).
 */
class TestCollectionFetchJoinWithManagedEntitiesCompat extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                CLEAR_TABLES,
                FetchJoinDepartment.class,
                FetchJoinEmployee.class,
                "openjpa.Compatibility",
                "FetchJoinRootOnce=false");
    }

    @Test
    void testFetchJoinReturnsRootPerElementWithManagedEntities() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            FetchJoinDepartment department = new FetchJoinDepartment(1);
            em.persist(department);
            em.persist(new FetchJoinEmployee(11, "Frechette", department));
            em.persist(new FetchJoinEmployee(12, "McGowan", department));
            em.getTransaction().commit();
            List<FetchJoinDepartment> result =
                    em.createQuery("""
                SELECT d FROM FetchJoinDepartment d LEFT JOIN FETCH d.employeesByLastName
                WHERE d.id = 1""", FetchJoinDepartment.class).getResultList();
            assertEquals(List.of(department, department), result);
        }
    }
}
