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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openjpa.util.OpenJPAException;
import org.apache.openwebbeans.junit5.Cdi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Explicit converters of element collections and of map keys and values are
 * created, cached and invoked like the converter of a field (OPENJPA-3153).
 */
@Cdi(
        disableDiscovery = true,
        classes = {CDISpy.class, CDIDependentBean.class})
class TestCDIConverterContainers extends SingleEMFTestCase {

    @Inject
    private CDISpy spy;

    @BeforeEach
    public void setUp() {
        setUp(DROP_TABLES, "openjpa.CDISupport", "cdi(mode=converters)", CDIConvertContainerEntity.class);
        spy.reset();
        CDICachedPrefixConverter.CREATED.set(0);
        CDIDependentPrefixConverter.CREATED.set(0);
        CDIDependentBean.DESTROYED.set(0);
    }

    @Test
    void cacheableConverterIsCreatedOnce() {
        CDIConvertContainerEntity e = new CDIConvertContainerEntity(1);
        e.getTags().addAll(List.of("a", "b", "c"));
        e.getAttrs().putAll(Map.of("k1", "v1", "k2", "v2"));
        persist(e);
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    List.of("DB_a", "DB_b", "DB_c"),
                    em.createNativeQuery("SELECT TAG FROM CDI_CC_TAGS ORDER BY TAG")
                            .getResultList());
            assertEquals(List.of("DB_k1", "DB_v1"), List.of((Object[])
                    em.createNativeQuery("SELECT ATTR_KEY, ATTR_VALUE FROM CDI_CC_ATTRS WHERE ATTR_KEY = 'DB_k1'")
                            .getSingleResult()));

            CDIConvertContainerEntity found = em.find(CDIConvertContainerEntity.class, 1);
            assertEquals(3, found.getTags().size());
            assertTrue(found.getTags().containsAll(List.of("a", "b", "c")));
            assertEquals(Map.of("k1", "v1", "k2", "v2"), found.getAttrs());
        }
        // 7 values written and read
        assertTrue(spy.getCount() >= 14, "converter calls " + spy.getCount());
        assertEquals(1, CDICachedPrefixConverter.CREATED.get());
    }

    @Test
    void notCacheableConverterIsDisposedAfterUse() {
        CDIConvertContainerEntity e = new CDIConvertContainerEntity(2);
        e.getNotes().addAll(List.of("x", "y"));
        persist(e);
        emf.getCache().evictAll();

        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(
                    List.of("DEP_x", "DEP_y"),
                    em.createNativeQuery("SELECT NOTE FROM CDI_CC_NOTES ORDER BY NOTE")
                            .getResultList());
            CDIConvertContainerEntity found = em.find(CDIConvertContainerEntity.class, 2);
            assertTrue(found.getNotes().containsAll(List.of("x", "y")));
        }
        assertTrue(
                CDIDependentPrefixConverter.CREATED.get() >= 4,
                "converters created " + CDIDependentPrefixConverter.CREATED.get());
        assertEquals(CDIDependentPrefixConverter.CREATED.get(), CDIDependentBean.DESTROYED.get());
    }

    @Test
    void converterExceptionIsWrappedAsForAField() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CDIConvertContainerEntity e = new CDIConvertContainerEntity(3);
            e.getCodes().add(-1);
            em.persist(e);
            PersistenceException pe = assertThrows(PersistenceException.class, em::flush);
            assertTrue(hasConverterError(pe), pe.toString());
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }

    private static boolean hasConverterError(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c.getMessage() != null && c.getMessage().contains("error invoking the converter")) {
                return true;
            }
            if (c instanceof OpenJPAException oe) {
                for (Throwable nested : oe.getNestedThrowables()) {
                    if (hasConverterError(nested)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void persist(CDIConvertContainerEntity e) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(e);
            em.getTransaction().commit();
        }
    }
}
