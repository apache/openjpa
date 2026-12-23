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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openwebbeans.junit5.Cdi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An auto-apply converter with CDI injections converts the elements of
 * element collections and the keys and values of maps through the injected
 * instance (OPENJPA-3153).
 */
@Cdi(disableDiscovery = true, classes = CDISpy.class)
class TestCDIAutoApplyConverterContainers extends SingleEMFTestCase {

    @Inject
    private CDISpy spy;

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                "openjpa.CDISupport",
                "cdi(mode=converters)",
                CDIAutoApplyEntity.class,
                CDIAutoApplyStringConverter.class);
        spy.reset();
    }

    @Test
    void elementsKeysAndValuesAreConvertedByInjectedConverter() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CDIAutoApplyEntity e = new CDIAutoApplyEntity(1, "n");
            e.getTags().add("t");
            e.getAttrs().put("k", "v");
            em.persist(e);
            em.getTransaction().commit();
        }
        assertTrue(spy.getCount() >= 4, "converter calls " + spy.getCount());
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    "CDI_t", em.createNativeQuery("SELECT TAG FROM CDI_AA_TAGS").getSingleResult());
            assertEquals(List.of("CDI_k", "CDI_v"), List.of((Object[])
                    em.createNativeQuery("SELECT ATTR_KEY, ATTR_VALUE FROM CDI_AA_ATTRS")
                            .getSingleResult()));

            CDIAutoApplyEntity found = em.find(CDIAutoApplyEntity.class, 1);
            assertEquals("n", found.getName());
            assertEquals(List.of("t"), found.getTags());
            assertEquals(Map.of("k", "v"), found.getAttrs());
        }
    }
}
