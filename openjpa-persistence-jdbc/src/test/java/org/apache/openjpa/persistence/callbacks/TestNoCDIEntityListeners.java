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
package org.apache.openjpa.persistence.callbacks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.common.utils.BufferedLogFactory;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TestNoCDIEntityListeners extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, "openjpa.EntityListenerFactory", "cdi");
        CDIBean.reset();
    }

    @Override
    protected String getPersistenceUnitName() {
        return "cdi-listener-pu";
    }

    @Test
    void testWithoutCDIInjection() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CDIListenedEntity entity = new CDIListenedEntity();
            assertNull(entity.getId());

            em.persist(entity);
            assertEquals(0, CDIBean.getCount());
            assertNull(entity.getValue());
            em.getTransaction().commit();

            UUID id = entity.getId();
            assertNotNull(id);
        }
    }

    @Test
    void testCDIStrictMode() {
        BufferedLogFactory logs = new BufferedLogFactory();
        try (OpenJPAEntityManagerFactorySPI statelessEmf =
                        createEMF("openjpa.CDISupport", "cdi(strict=true)", "openjpa.Log", logs);
                EntityManager em = statelessEmf.createEntityManager()) {
            em.getTransaction().begin();
            CDIListenedEntity e = new CDIListenedEntity();
            em.persist(e);
            assertEquals(0, CDIBean.getCount());
            em.getTransaction().commit();
        }
        assertTrue(
                logs.getBuffer().stream()
                        .anyMatch(m -> m.contains("has CDI injection(s), but CDI support is not available.")),
                "No warning for the strict CDI requirement in" + logs.getBuffer());
    }
}
