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
package org.apache.openjpa.persistence.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openwebbeans.junit5.Cdi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for CDI AttributeConverter support.
 */
@Cdi(disableDiscovery = true, classes = CDISpy.class)
class TestCDIAttributeConverter extends SingleEMFTestCase {

    @Inject
    private CDISpy spy;

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, "openjpa.CDISupport", "cdi(mode=converters)", CDIConvertEntity.class);
    }

    @Test
    void testCDIInjection() {
        assertNotNull(spy);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CDIConvertEntity e = new CDIConvertEntity(1, "something", "666");
            em.persist(e);
            em.getTransaction().commit();
            em.clear();

            em.getTransaction().begin();
            CDIConvertEntity f = em.find(CDIConvertEntity.class, 1);
            assertNotNull(f);
            em.getTransaction().commit();
            assertEquals(4, spy.getCount());
        }
    }
}
