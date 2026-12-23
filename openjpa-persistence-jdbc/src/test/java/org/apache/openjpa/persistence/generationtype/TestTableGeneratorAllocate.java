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
package org.apache.openjpa.persistence.generationtype;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.apache.openjpa.persistence.Generator;
import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Values handed out by a table sequence after {@link Generator#allocate(int)}
 * must not repeat values that the sequence table already handed out.
 */
class TestTableGeneratorAllocate extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(Dog.class, CLEAR_TABLES);
    }

    /**
     * The first allocation of a factory must start at the current value of
     * the sequence table, not at 1.
     */
    @Test
    void allocateOnFreshFactoryDoesNotReuseValues() {
        Set<Long> used = new HashSet<>();
        try (OpenJPAEntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            for (int i = 0; i < 25; i++) {
                Dog dog = new Dog();
                dog.setName("dog" + i);
                em.persist(dog);
            }
            em.getTransaction().commit();
            for (Object o : em.createQuery("select d.id from Dog d").getResultList()) {
                used.add(((Number) o).longValue());
            }
        }

        try (OpenJPAEntityManagerFactorySPI emf2 = createEMF(Dog.class, FRESH_EMF);
                OpenJPAEntityManager em2 = emf2.createEntityManager()) {
            Generator gen = em2.getIdGenerator(Dog.class);
            gen.allocate(100);
            for (int i = 0; i < 30; i++) {
                long value = ((Number) gen.next()).longValue();
                assertTrue(used.add(value), "value " + value + " was handed out twice");
            }
        }
    }

    /**
     * An allocation that cannot extend the block a factory already holds,
     * because another factory took the values in between, must not hand out
     * the values of the other factory.
     */
    @Test
    void allocateAfterNextDoesNotReuseValuesOfOtherFactory() {
        try (OpenJPAEntityManagerFactorySPI emf2 = createEMF(Dog.class, FRESH_EMF);
                OpenJPAEntityManager em1 = emf.createEntityManager();
                OpenJPAEntityManager em2 = emf2.createEntityManager()) {
            Set<Long> used = new HashSet<>();
            Generator gen1 = em1.getIdGenerator(Dog.class);
            Generator gen2 = em2.getIdGenerator(Dog.class);

            // each factory takes a block of its own
            assertTrue(used.add(((Number) gen1.next()).longValue()));
            assertTrue(used.add(((Number) gen2.next()).longValue()));

            gen1.allocate(50);
            for (int i = 0; i < 50; i++) {
                long value = ((Number) gen1.next()).longValue();
                assertTrue(used.add(value), "value " + value + " was handed out twice");
            }
            for (int i = 0; i < 9; i++) {
                long value = ((Number) gen2.next()).longValue();
                assertTrue(used.add(value), "value " + value + " was handed out twice");
            }
        }
    }
}
