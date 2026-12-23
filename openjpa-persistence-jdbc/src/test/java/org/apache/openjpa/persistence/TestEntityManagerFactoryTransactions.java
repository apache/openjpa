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
package org.apache.openjpa.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.RollbackException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TestEntityManagerFactoryTransactions {

    private EntityManagerFactory emf;

    @BeforeEach
    void before() {
        PersistenceConfiguration conf = new PersistenceConfiguration("test");
        conf.provider(PersistenceProviderImpl.class.getCanonicalName());
        conf.property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "drop-and-create");
        conf.managedClass(Country.class);

        emf = Persistence.createEntityManagerFactory(conf);
    }

    public void after() {
        if (emf.isOpen()) {
            emf.close();
        }
    }

    @Test
    void callInTransaction() {
        Country country = emf.callInTransaction(em -> {
            Country c = new Country(250l, "France");
            em.persist(c);
            return c;
        });
        try (EntityManager em = emf.createEntityManager()) {
            Country c1 = em.find(Country.class, 250l);
            assertNotNull(c1);
            assertEquals(country.getId(), c1.getId());
            assertEquals("France", c1.getName());
        }
    }

    @Test
    void runInTransaction() {
        Country a = new Country(36, "Australia");
        emf.runInTransaction(em -> em.persist(a));
        assertNotNull(emf.callInTransaction(em -> em.find(Country.class, 36)));
    }

    @Test
    void callInTransactionException() {
        Country b = new Country(44, "Bahamas");
        final IllegalStateException ise = new IllegalStateException("some-exception");
        Throwable t = assertThrows(
                IllegalStateException.class,
                () -> emf.callInTransaction(em -> {
                    em.persist(b);
                    throw ise;
                }));
        assertSame(ise, t);
        assertNull(emf.callInTransaction(em -> em.find(Country.class, 44)));
    }

    @Test
    void runInTransactionException() {
        Country b = new Country(44, "Bahamas");
        final IllegalStateException ise = new IllegalStateException("some-exception");
        Throwable t = assertThrows(
                IllegalStateException.class,
                () -> emf.runInTransaction(em -> {
                    em.persist(b);
                    throw ise;
                }));
        assertSame(ise, t);
        assertNull(emf.callInTransaction(em -> em.find(Country.class, 44)));
    }

    /**
     * OPENJPA-3126: an error thrown by the function also rolls the
     * transaction back and is rethrown unchanged.
     */
    @Test
    void callInTransactionError() {
        AssertionError thrown = new AssertionError("from work");
        AssertionError caught = assertThrows(
                AssertionError.class,
                () -> emf.callInTransaction(em -> {
                    em.persist(new Country(49, "Germany"));
                    em.flush();
                    throw thrown;
                }));
        assertSame(thrown, caught);
        assertNull(emf.callInTransaction(em -> em.find(Country.class, 49)));
    }

    /**
     * OPENJPA-3126: an error thrown by the function also rolls the
     * transaction back and is rethrown unchanged.
     */
    @Test
    void runInTransactionError() {
        AssertionError thrown = new AssertionError("from work");
        AssertionError caught = assertThrows(
                AssertionError.class,
                () -> emf.runInTransaction(em -> {
                    em.persist(new Country(49, "Germany"));
                    em.flush();
                    throw thrown;
                }));
        assertSame(thrown, caught);
        assertNull(emf.callInTransaction(em -> em.find(Country.class, 49)));
    }

    /**
     * OPENJPA-3126: callInTransaction returns the instance returned by the
     * function for an enhanced entity.
     */
    @Test
    void callInTransactionReturnsResultOfFunction() {
        Country created = new Country(41, "Switzerland");
        Country returned = emf.callInTransaction(em -> {
            em.persist(created);
            return created;
        });
        assertSame(created, returned);
    }

    /**
     * OPENJPA-3126: an exception thrown by the commit is rethrown as it is.
     */
    @Test
    void callInTransactionRethrowsExceptionOfCommit() {
        emf.runInTransaction(em -> em.persist(new Country(39, "Italy")));
        assertThrows(RollbackException.class, () -> emf.runInTransaction(em -> em.persist(new Country(39, "Italy"))));
    }

    /**
     * OPENJPA-3090: callInTransaction must return results that are not
     * entities, such as scalar values and collections.
     */
    @Test
    void callInTransactionNonEntityResult() {
        String name = emf.callInTransaction(em -> {
            em.persist(new Country(33, "France"));
            return "France";
        });
        assertEquals("France", name);

        Long count =
                emf.callInTransaction(em -> em.createQuery("select count(c) from Country c where c.id = 33", Long.class)
                        .getSingleResult());
        assertEquals(1L, count);

        List<Country> countries =
                emf.callInTransaction(em -> em.createQuery("select c from Country c where c.id = 33", Country.class)
                        .getResultList());
        assertEquals(1, countries.size());
        assertEquals("France", countries.get(0).getName());

        assertNull(emf.callInTransaction(em -> null));
    }
}
