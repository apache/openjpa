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
package org.apache.openjpa.persistence.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.sql.Date;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.persistence.metamodel.Attribute;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.fetchgroups.FGManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TestPersistenceUnitUtil {

    private static EntityManagerFactory emf;

    private EntityManager em;

    @BeforeAll
    static void beforeAll() {
        PersistenceConfiguration conf = new PersistenceConfiguration("dynamicaly-created-pu");
        conf.property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "drop-and-create");
        Stream.of(
                        EagerEntity.class,
                        LazyEmbed.class,
                        LazyEntity.class,
                        EagerEmbed.class,
                        RelEntity.class,
                        EagerEmbedRel.class,
                        MapEntity.class,
                        MapKeyEmbed.class,
                        MapValEntity.class,
                        OneToEntity.class,
                        ToManyLazy.class,
                        ToManyEager.class)
                .forEach(conf::managedClass);

        emf = Persistence.createEntityManagerFactory(conf);
    }

    /*
     * Verifies an entity and its persistent attributes are in the proper load
     * state.
     */
    @Test
    void isLoadedEager() {
        verifyIsLoadedEagerState(true);
    }

    /*
     * Verifies an entity and its persistent attributes are in the proper not loaded
     * state.
     */
    @Test
    void notLoadedLazy() {
        verifyIsLoadedLazyState(false);
    }

    /*
     * Verifies an entity and its persistent attributes are in the proper
     * loaded state.
     */
    @Test
    void isLoadedLazy() {
        verifyIsLoadedLazyState(true);
    }

    /*
     * Verifies an entity and its persistent attributes are in the proper
     * NOT_LOADED state.
     */
    @Test
    void notLoadedEager() {
        verifyIsLoadedEagerState(false);
    }

    /**
     * Verifies the use of PersistenceUnitUtil with multiple PU's.
     */
    @Test
    void multiplePUs() {
        OpenJPAEntityManagerFactorySPI emf1 =
                (OpenJPAEntityManagerFactorySPI) OpenJPAPersistence.createEntityManagerFactory(
                        "PUtil1", "org/apache/openjpa/persistence/util/persistence.xml");
        assertNotNull(emf1);

        OpenJPAEntityManagerFactorySPI emf2 =
                (OpenJPAEntityManagerFactorySPI) OpenJPAPersistence.createEntityManagerFactory(
                        "PUtil2", "org/apache/openjpa/persistence/util/persistence.xml");

        assertNotNull(emf2);
        assertNotSame(emf, emf1);
        assertNotSame(emf1, emf2);

        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        PersistenceUnitUtil puu1 = emf1.getPersistenceUnitUtil();
        PersistenceUnitUtil puu2 = emf2.getPersistenceUnitUtil();

        assertNotSame(puu, puu1);
        assertNotSame(puu, puu2);
        assertNotSame(puu1, puu2);

        EntityManager em = emf.createEntityManager();
        EntityManager em1 = emf1.createEntityManager();
        EntityManager em2 = emf2.createEntityManager();

        verifyPULoadState(em, puu, puu1, puu2);
        verifyPULoadState(em1, puu1, puu, puu2);
        verifyPULoadState(em2, puu2, puu, puu1);

        em.close();
        em1.close();
        em2.close();

        if (emf1 != null) {
            emf1.close();
        }
        if (emf2 != null) {
            emf2.close();
        }
    }

    /*
     * Verifies that an entity and attributes are considered loaded if they
     * are assigned by the application.
     */
    @Test
    void isApplicationLoaded() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        assertSame(emf, puu);

        Eager ee = createEagerEntity();

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();
        em.clear();

        ee = em.getReference(EagerEntity.class, ee.getId());
        assertNotNull(ee);
        assertEagerLoadState(puu, ee, false);

        ee.setName("AppEagerName");
        EagerEmbed emb = createEagerEmbed();
        ee.setEagerEmbed(emb);
        // Assert fields are loaded via application loading
        assertEagerLoadState(puu, ee, true);
        // Vfy the set values are applied to the entity
        assertEquals("AppEagerName", ee.getName());
        assertEquals(emb, ee.getEagerEmbed());
    }

    @Test
    void pCMapEager() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();

        MapValEntity mve = new MapValEntity();
        mve.setIntVal(10);
        MapKeyEmbed mke = new MapKeyEmbed();
        mke.setFirstName("Jane");
        mke.setLastName("Doe");

        MapEntity me = new MapEntity();

        assertFalse(puu.isLoaded(me));
        assertFalse(puu.isLoaded(me, "mapValEntity"));
        assertFalse(puu.isLoaded(me, "mapEntities"));

        assertFalse(puu.isLoaded(mve));

        // Create a circular ref
        me.setMapValEntity(mve);
        mve.setMapEntity(me);

        HashMap<MapKeyEmbed, MapValEntity> hm = new HashMap<>();

        hm.put(mke, mve);
        me.setMapEntities(hm);

        em.getTransaction().begin();
        em.persist(me);
        em.getTransaction().commit();

        assertTrue(puu.isLoaded(me));
        assertTrue(puu.isLoaded(me, "mapValEntity"));
        assertTrue(puu.isLoaded(me, "mapEntities"));

        assertTrue(puu.isLoaded(mve));
    }

    /*
     * Verify load state is not loaded for null relationships or relationships
     * set to null.
     */
    @Test
    void setNullLazyRelationship() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();

        try {
            OneToEntity ote = new OneToEntity();
            assertFalse(puu.isLoaded(ote, "toManyLazy"));
            em.getTransaction().begin();
            em.persist(ote);
            em.getTransaction().commit();
            em.clear();
            ote = em.find(OneToEntity.class, ote.getId());
            // Field is lazy and not immediately loaded by the application
            assertFalse(puu.isLoaded(ote, "toManyLazy"));
            // Force load the lazy field
            ote.getToManyLazy();
            assertTrue(puu.isLoaded(ote, "toManyLazy"));

            OneToEntity ote2 = new OneToEntity();
            em.getTransaction().begin();
            em.persist(ote2);
            em.getTransaction().commit();
            // Field gets set to loaded upon commit
            assertTrue(puu.isLoaded(ote2, "toManyLazy"));
            em.clear();
            ote2 = em.find(OneToEntity.class, ote2.getId());

            // Field is lazy and not immediately loaded by the application
            assertFalse(puu.isLoaded(ote2, "toManyLazy"));

            // Load by application
            List<ToManyLazy> tmes = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                tmes.add(new ToManyLazy("ToMany" + i));
            }
            em.getTransaction().begin();
            ote2.setToManyLazy(tmes);
            // App loaded before commit
            assertTrue(puu.isLoaded(ote2, "toManyLazy"));
            em.getTransaction().commit();
            // Still loaded after commit
            assertTrue(puu.isLoaded(ote2, "toManyLazy"));

            // Set to null - still loaded per spec.
            em.getTransaction().begin();
            ote2.setToManyLazy(null);
            // Considered loaded before commit
            assertTrue(puu.isLoaded(ote2, "toManyLazy"));
            em.getTransaction().commit();
            // Loaded after commit
            assertTrue(puu.isLoaded(ote2, "toManyLazy"));
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void setNullEagerRelationship() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();

        try {
            OneToEntity ote = new OneToEntity();
            assertFalse(puu.isLoaded(ote, "toManyEager"));
            em.getTransaction().begin();
            em.persist(ote);
            em.getTransaction().commit();
            em.clear();
            ote = em.find(OneToEntity.class, ote.getId());
            // Field is eager and is immediately loaded by the application
            assertTrue(puu.isLoaded(ote, "toManyEager"));

            OneToEntity ote2 = new OneToEntity();
            em.getTransaction().begin();
            em.persist(ote2);
            // Field is null by default, but after persist, it is treated as loaded.
            assertTrue(puu.isLoaded(ote2, "toManyEager"));
            em.getTransaction().commit();
            // Field gets set to loaded upon commit
            assertTrue(puu.isLoaded(ote2, "toManyEager"));
            em.clear();
            ote2 = em.find(OneToEntity.class, ote2.getId());

            // Field is eager and is immediately loaded by the application
            assertTrue(puu.isLoaded(ote2, "toManyEager"));

            // Load by application
            List<ToManyEager> tmes = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                tmes.add(new ToManyEager("ToMany" + i));
            }
            em.getTransaction().begin();
            ote2.setToManyEager(tmes);
            // App loaded before commit
            assertTrue(puu.isLoaded(ote2, "toManyEager"));
            em.getTransaction().commit();
            // Still loaded after commit
            assertTrue(puu.isLoaded(ote2, "toManyEager"));

            // Set to null - still loaded per spec.
            em.getTransaction().begin();
            ote2.setToManyEager(null);
            // Entity is considered loaded before commit
            assertTrue(puu.isLoaded(ote2));
            // Attribute is considered loaded before commit
            assertTrue(puu.isLoaded(ote2, "toManyEager"));
            em.getTransaction().commit();
            // Loaded after commit
            assertTrue(puu.isLoaded(ote2, "toManyEager"));
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }

    @Test
    void basicTypeNotLoaded() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EntityManager em = emf.createEntityManager();
        Eager ee = createEagerEntity();
        int id = ee.getId();

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();
        em.clear();
        // name is not eagerly loaded, only eagerEmbed is eagerly loaded
        OpenJPAEntityManager kem = OpenJPAPersistence.cast(em);
        kem.getFetchPlan().resetFetchGroups().removeFetchGroup("default").addField(EagerEntity.class, "eagerEmbed");
        ee = em.find(EagerEntity.class, id);
        assertTrue(puu.isLoaded(ee));
    }

    @Test
    void loadingLazyAttributeByName() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();

        LazyEntity e = emf.callInTransaction(em -> {
            LazyEntity le = createLazyEntity();
            em.persist(le);
            return le;
        });

        assertFalse(puu.isLoaded(e));

        e = em.find(LazyEntity.class, e.getId());

        assertTrue(puu.isLoaded(e));
        assertTrue(puu.isLoaded(e, "id"));
        assertFalse(puu.isLoaded(e, "name"));
        assertFalse(puu.isLoaded(e, "relEntities"));

        puu.load(e, "name");
        puu.load(e, "relEntities");

        assertTrue(puu.isLoaded(e, "name"));
        assertTrue(puu.isLoaded(e, "relEntities"));
        assertEquals("LazyEntity", e.getName());
        assertEquals(1, e.getRelEntities().size());
        assertEquals("My ent", e.getRelEntities().get(0).getName());
    }

    @Test
    void loadingLazyAttribute() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();

        LazyEntity e = emf.callInTransaction(em -> {
            LazyEntity le = createLazyEntity();
            em.persist(le);
            return le;
        });

        assertFalse(puu.isLoaded(e));

        e = em.find(LazyEntity.class, e.getId());

        Attribute<? super LazyEntity, ?> attr =
                em.getMetamodel().entity(LazyEntity.class).getAttribute("name");

        assertTrue(puu.isLoaded(e));
        assertTrue(puu.isLoaded(e, "id"));
        assertFalse(puu.isLoaded(e, attr));

        puu.load(e, attr);

        assertTrue(puu.isLoaded(e, "name"));
    }

    @Test
    void loadingUnmanagedEntity() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        LazyEntity e = emf.callInTransaction(em -> {
            LazyEntity le = createLazyEntity();
            em.persist(le);
            return le;
        });
        LazyEntity ue = new LazyEntity();
        ue.setId(e.getId());

        PersistenceException ex = assertThrows(PersistenceException.class, () -> puu.load(ue));
        assertTrue(ex.getMessage().contains("not persistent"));
    }

    @Test
    void loadingEntity() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        LazyEntity e = emf.callInTransaction(em -> {
            LazyEntity le = createLazyEntity();
            em.persist(le);
            return le;
        });

        LazyEntity det = em.getReference(LazyEntity.class, e.getId());

        assertFalse(puu.isLoaded(det));
        puu.load(det);
        assertTrue(puu.isLoaded(det));
    }

    @Test
    void unmanagedEntity() {
        Eager ee = createEagerEntity();
        assertNull(emf.getPersistenceUnitUtil().getVersion(ee));
    }

    @Test
    void versionedEntity() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity e = emf.callInTransaction(em -> {
            EagerEntity ee = createEagerEntity();
            em.persist(ee);
            assertNull(puu.getVersion(ee));
            return ee;
        });
        e = em.find(EagerEntity.class, e.getId());
        int v1 = (int) puu.getVersion(e);
        assertEquals(1, v1);
        em.getTransaction().begin();
        e.setName("Changed name");
        e = em.merge(e);
        em.getTransaction().commit();

        assertEquals(2, (int) puu.getVersion(e));
    }

    @Test
    void unversionedEntity() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        LazyEntity e = emf.callInTransaction(em -> {
            LazyEntity le = createLazyEntity();
            em.persist(le);
            assertNull(puu.getVersion(le));
            return le;
        });
        e = em.find(LazyEntity.class, e.getId());
        assertNull(puu.getVersion(e));
    }

    @Test
    void getNonManagedEntityClass() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();
        try {
            puu.getClass(ee);
            fail("Should have thrown PersistenceException");
        } catch (PersistenceException ex) {
            assertTrue(ex.getMessage().contains("not persistent"));
        }
    }

    @Test
    void getManagedEntityClass() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        Eager e = emf.callInTransaction(em -> {
            Eager e_ = createEagerEntity();
            em.persist(e_);
            return e_;
        });

        e = (Eager) em.createQuery("SELECT a FROM EagerEntity AS a WHERE a.id = :id")
                .setParameter("id", e.getId())
                .getSingleResult();

        Class<?> clazz = puu.getClass(e);
        assertEquals(EagerEntity.class, clazz);
    }

    @Test
    void getIdentifierManaged() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();
        int expectedId = ee.getId();

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();

        Object id = puu.getIdentifier(ee);
        assertNotNull(id);
        assertEquals(expectedId, id);
    }

    @Test
    void getIdentifierNonEntity() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        // Pass a non-entity object - should throw IllegalArgumentException
                        puu.getIdentifier("not an entity"));
    }

    @Test
    void isInstanceManaged() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();

        EagerEntity found = em.find(EagerEntity.class, ee.getId());
        assertTrue(puu.isInstance(found, EagerEntity.class));
    }

    @Test
    void isInstanceNonManaged() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();
        // Not associated with an open persistence context
        assertThrows(PersistenceException.class, () -> puu.isInstance(ee, EagerEntity.class));
    }

    /*
     * Verifies that an object which is not an entity of the persistence unit is
     * rejected with an IllegalArgumentException.
     */
    @Test
    void nonEntityArguments() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        Object notAnEntity = new Object();
        assertThrows(IllegalArgumentException.class, () -> puu.getClass(notAnEntity));
        assertThrows(IllegalArgumentException.class, () -> puu.getClass(null));
        assertThrows(IllegalArgumentException.class, () -> puu.isInstance(notAnEntity, EagerEntity.class));
        assertThrows(IllegalArgumentException.class, () -> puu.getVersion(notAnEntity));
        assertThrows(IllegalArgumentException.class, () -> puu.load(notAnEntity));
        assertThrows(IllegalArgumentException.class, () -> puu.load(notAnEntity, "name"));

        // an embeddable is not an entity
        EagerEmbed embed = new EagerEmbed();
        assertThrows(IllegalArgumentException.class, () -> puu.getClass(embed));
        assertThrows(IllegalArgumentException.class, () -> puu.isInstance(embed, EagerEmbed.class));
        assertThrows(IllegalArgumentException.class, () -> puu.getVersion(embed));
        assertThrows(IllegalArgumentException.class, () -> puu.load(embed));
        assertThrows(IllegalArgumentException.class, () -> puu.load(embed, "startDate"));

        // an entity of a class that is not listed in the persistence unit
        FGManager other = new FGManager();
        assertThrows(IllegalArgumentException.class, () -> puu.getVersion(other));
        assertThrows(IllegalArgumentException.class, () -> puu.getClass(other));
        assertThrows(IllegalArgumentException.class, () -> puu.load(other));
    }

    /*
     * Verifies that isInstance rejects a class which is not an entity class of the
     * persistence unit with an IllegalArgumentException.
     */
    @Test
    void isInstanceNonEntityClass() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();
        em.getTransaction().begin();
        try {
            em.persist(ee);
            assertTrue(puu.isInstance(ee, EagerEntity.class));
            assertFalse(puu.isInstance(ee, LazyEntity.class));
            assertThrows(IllegalArgumentException.class, () -> puu.isInstance(ee, null));
            assertThrows(IllegalArgumentException.class, () -> puu.isInstance(ee, Object.class));
            assertThrows(IllegalArgumentException.class, () -> puu.isInstance(ee, String.class));
            assertThrows(IllegalArgumentException.class, () -> puu.isInstance(ee, EagerEmbed.class));
        } finally {
            em.getTransaction().rollback();
        }
    }

    /*
     * Verifies that load(Object) loads a related entity reached through an eager
     * relation which is no longer loaded, so that isLoaded returns true afterwards.
     */
    @Test
    void loadEvictedEagerRelation() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        OneToEntity ote = new OneToEntity();
        List<ToManyEager> tmes = new ArrayList<>();
        tmes.add(new ToManyEager("ToMany0"));
        ote.setToManyEager(tmes);
        emf.runInTransaction(em1 -> em1.persist(ote));

        try (EntityManager em2 = emf.createEntityManager()) {
            OneToEntity managed = em2.find(OneToEntity.class, ote.getId());
            assertTrue(puu.isLoaded(managed));
            ToManyEager child = managed.getToManyEager().iterator().next();
            ((OpenJPAEntityManager) em2).evict(child);
            assertFalse(puu.isLoaded(managed));

            puu.load(managed);
            assertTrue(puu.isLoaded(managed));
            assertTrue(puu.isLoaded(child, "name"));
        }
    }

    /*
     * Verifies that a detached entity is rejected with a PersistenceException where
     * an open persistence context is required, and that its version is returned.
     */
    @Test
    void detachedEntity() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();
        emf.runInTransaction(em -> em.persist(ee));

        EagerEntity detached;
        try (EntityManager em2 = emf.createEntityManager()) {
            detached = em2.find(EagerEntity.class, ee.getId());
        }
        assertEquals(1, ((Number) puu.getVersion(detached)).intValue());
        assertThrows(PersistenceException.class, () -> puu.getClass(detached));
        assertThrows(PersistenceException.class, () -> puu.isInstance(detached, EagerEntity.class));
        assertThrows(PersistenceException.class, () -> puu.load(detached));
        assertThrows(PersistenceException.class, () -> puu.load(detached, "name"));
    }

    /*
     * Verifies that loading a managed entity does not discard changes that were
     * not flushed yet.
     */
    @Test
    void loadKeepsUnflushedChanges() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();
        emf.runInTransaction(em -> em.persist(ee));

        try (EntityManager em2 = emf.createEntityManager()) {
            em2.getTransaction().begin();
            try {
                EagerEntity managed = em2.find(EagerEntity.class, ee.getId());
                managed.setName("changed");
                puu.load(managed);
                assertEquals("changed", managed.getName());
                assertTrue(puu.isLoaded(managed));
            } finally {
                em2.getTransaction().rollback();
            }
        }
    }

    @Test
    void loadAndIsLoaded() {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        EagerEntity ee = createEagerEntity();

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();
        em.clear();

        EagerEntity found = em.find(EagerEntity.class, ee.getId());
        puu.load(found, "name");
        assertTrue(puu.isLoaded(found, "name"));
    }

    private void verifyIsLoadedEagerState(boolean loaded) {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        assertSame(emf, puu);

        Eager ee = createEagerEntity();

        assertFalse(puu.isLoaded(ee));
        assertFalse(puu.isLoaded(ee, "id"));

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();
        em.clear();

        if (loaded) {
            ee = em.find(EagerEntity.class, ee.getId());
        } else {
            ee = em.getReference(EagerEntity.class, ee.getId());
        }

        assertEquals(loaded, puu.isLoaded(ee));
        assertEquals(loaded, puu.isLoaded(ee, "id"));
        assertEquals(loaded, puu.isLoaded(ee, "name"));
        assertEquals(loaded, puu.isLoaded(ee, "eagerEmbed"));
        assertFalse(puu.isLoaded(ee, "transField"));
    }

    private void verifyIsLoadedLazyState(boolean loaded) {
        PersistenceUnitUtil puu = emf.getPersistenceUnitUtil();
        assertSame(emf, puu);
        LazyEntity le = createLazyEntity();

        // Vfy LoadState is false for the unmanaged entity
        assertFalse(puu.isLoaded(le));
        assertFalse(puu.isLoaded(le, "id"));

        em.getTransaction().begin();
        em.persist(le);
        em.getTransaction().commit();
        em.clear();

        // Use find or getReference based upon expected state
        if (loaded) {
            le = em.find(LazyEntity.class, le.getId());
        } else {
            le = em.getReference(LazyEntity.class, le.getId());
        }

        assertEquals(loaded, puu.isLoaded(le));
        assertEquals(loaded, puu.isLoaded(le, "id"));

        // Name is lazy fetch so it should not be loaded
        assertFalse(puu.isLoaded(le, "name"));
        assertEquals(loaded, puu.isLoaded(le, "lazyEmbed"));
        assertFalse(puu.isLoaded(le, "transField"));

        em.close();
    }

    private void verifyPULoadState(EntityManager em, PersistenceUnitUtil... puu) {
        Eager ee = createEagerEntity();
        assertFalse(puu[0].isLoaded(ee));
        assertFalse(puu[0].isLoaded(ee, "id"));
        assertFalse(puu[1].isLoaded(ee));
        assertFalse(puu[1].isLoaded(ee, "id"));
        assertFalse(puu[2].isLoaded(ee));
        assertFalse(puu[2].isLoaded(ee, "id"));

        em.getTransaction().begin();
        em.persist(ee);
        em.getTransaction().commit();

        assertTrue(puu[0].isLoaded(ee));
        assertTrue(puu[0].isLoaded(ee, "id"));
        assertFalse(puu[1].isLoaded(ee));
        assertFalse(puu[1].isLoaded(ee, "id"));
        assertFalse(puu[2].isLoaded(ee));
        assertFalse(puu[2].isLoaded(ee, "id"));
    }

    private EagerEntity createEagerEntity() {
        EagerEntity ee = new EagerEntity();
        ee.setId(new Random().nextInt());
        ee.setName("EagerEntity");
        EagerEmbed emb = createEagerEmbed();
        ee.setEagerEmbed(emb);
        return ee;
    }

    private EagerEmbed createEagerEmbed() {
        EagerEmbed emb = new EagerEmbed();
        emb.setEndDate(new Date(System.currentTimeMillis()));
        emb.setStartDate(new Date(System.currentTimeMillis()));
        return emb;
    }

    private LazyEntity createLazyEntity() {
        LazyEntity le = new LazyEntity();
        le.setId(new Random().nextInt());
        le.setName("LazyEntity");
        LazyEmbed emb = new LazyEmbed();
        emb.setEndDate(new Date(System.currentTimeMillis()));
        emb.setStartDate(new Date(System.currentTimeMillis()));
        le.setLazyEmbed(emb);
        RelEntity re = new RelEntity();
        re.setName("My ent");
        ArrayList<RelEntity> rel = new ArrayList<>();
        rel.add(re);
        le.setRelEntities(rel);
        return le;
    }

    private void assertEagerLoadState(PersistenceUnitUtil pu, Object ent, boolean state) {
        assertEquals(state, pu.isLoaded(ent));
        assertEquals(state, pu.isLoaded(ent, "id"));
        assertEquals(state, pu.isLoaded(ent, "name"));
        assertEquals(state, pu.isLoaded(ent, "eagerEmbed"));
        assertFalse(pu.isLoaded(ent, "transField"));
    }

    @AfterAll
    static void afterAll() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }

    @BeforeEach
    void beforeEach() {
        em = emf.createEntityManager();
    }

    @AfterEach
    void afterEach() {
        if (em != null && em.isOpen()) {
            em.close();
        }
    }
}
