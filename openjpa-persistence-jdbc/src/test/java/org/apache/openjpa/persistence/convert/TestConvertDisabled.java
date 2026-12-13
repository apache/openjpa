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

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * An auto-apply converter must not be applied to an attribute that is
 * annotated <code>@Convert(disableConversion = true)</code>, whether the
 * annotation is on the field, on the class with an attributeName or on an
 * embedded field for an attribute of the embeddable (OPENJPA-3151).
 */
class TestConvertDisabled extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(DROP_TABLES, ConvertDisabledEntity.class, ConvertAddress.class,
            AutoApplyStringConverter.class);
    }

    @Test
    void disabledConversionKeepsAutoApplyConverterOff() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        em.persist(new ConvertDisabledEntity(1, "abc",
            new ConvertAddress("main", "town", 1)));
        em.getTransaction().commit();
        em.clear();
        emf.getCache().evictAll();

        Object[] row = (Object[]) em.createNativeQuery(
            "SELECT COOKED, PLAIN, CLASSPLAIN, STREET, CITY FROM CONV_DISABLED "
            + "WHERE ID = 1").getSingleResult();
        // the auto-apply converter itself is in effect
        assertEquals("AA_abc", row[0]);
        assertEquals("abc", row[1]);
        assertEquals("abc", row[2]);
        assertEquals("main", row[3]);
        assertEquals("AA_town", row[4]);

        ConvertDisabledEntity found = em.find(ConvertDisabledEntity.class, 1L);
        assertEquals("abc", found.getCooked());
        assertEquals("abc", found.getPlain());
        assertEquals("abc", found.getClassPlain());
        assertEquals("main", found.getAddress().getStreet());
        assertEquals("town", found.getAddress().getCity());
        em.close();
    }
}
