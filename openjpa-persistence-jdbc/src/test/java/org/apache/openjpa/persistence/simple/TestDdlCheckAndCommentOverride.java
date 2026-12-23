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
package org.apache.openjpa.persistence.simple;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that the check constraints and comments of a column are not applied
 * to a column that an attribute override gives another name.
 */
class TestDdlCheckAndCommentOverride extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                CheckCommentAmount.class,
                CheckCommentHolder.class,
                CheckCommentBase.class,
                CheckCommentOverride.class,
                CheckCommentInherit.class);
    }

    private Column[] getColumns(Class<?> cls) {
        ClassMapping mapping = (ClassMapping)
                emf.getConfiguration().getMetaDataRepositoryInstance().getMetaData(cls, null, true);
        return mapping.getTable().getColumns();
    }

    @Test
    void overriddenColumnsHaveNoCheckOrComment() {
        for (Column col : getColumns(CheckCommentHolder.class)) {
            assertEquals(
                    0, col.getCheckConstraints().length, col.getIdentifier().getName());
            assertNull(col.getComment(), col.getIdentifier().getName());
        }
        for (Column col : getColumns(CheckCommentOverride.class)) {
            assertEquals(
                    0, col.getCheckConstraints().length, col.getIdentifier().getName());
        }
        int checks = 0;
        for (Column col : getColumns(CheckCommentInherit.class)) {
            checks += col.getCheckConstraints().length;
        }
        assertEquals(1, checks);
    }

    @Test
    void overriddenColumnsAcceptValues() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CheckCommentHolder holder = new CheckCommentHolder();
            holder.setId(1);
            holder.getFirst().setAmount(-1);
            holder.getSecond().setAmount(-2);
            em.persist(holder);
            CheckCommentOverride override = new CheckCommentOverride();
            override.setId(1);
            override.setAmount(-3);
            em.persist(override);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            CheckCommentHolder holder = em.find(CheckCommentHolder.class, 1L);
            assertNotNull(holder);
            assertEquals(-1, holder.getFirst().getAmount());
            assertEquals(-2, holder.getSecond().getAmount());
            assertEquals(-3, em.find(CheckCommentOverride.class, 1L).getAmount());
        }
    }

    @Test
    void inheritedCheckIsEnforced() {
        assumeTrue(getDBDictionary().supportsCheckConstraints);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            CheckCommentInherit e = new CheckCommentInherit();
            e.setId(1);
            e.setAmount(-1);
            em.persist(e);
            assertThrows(PersistenceException.class, () -> em.getTransaction().commit());
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }
}
