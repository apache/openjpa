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
package org.apache.openjpa.xmlstore.simple;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Simple XMLStore test case to get an EntityManager and perform some basic operations.
 */
class TestPersistence extends AbstractPersistenceTestCase {

    @BeforeEach
    void setUp() throws Exception {

        // delete previous DB
        Path dbDir = Paths.get("target/openjpa-xmlstore-db");
        if (dbDir.toFile().exists()) {
            Files.walk(dbDir).map(Path::toFile).forEach(File::delete);
        }
    }

    @Test
    void createEntityManager() {
        OpenJPAEntityManagerFactorySPI emf =
                createNamedOpenJPAEMF("xmlstore-simple", "META-INF/persistence.xml", Map.of());
        try {
            EntityManager em = emf.createEntityManager();

            EntityTransaction t = em.getTransaction();
            assertNotNull(t);
            t.begin();
            t.setRollbackOnly();
            t.rollback();

            // openjpa-facade test
            assertInstanceOf(OpenJPAEntityManager.class, em);
            OpenJPAEntityManager ojem = (OpenJPAEntityManager) em;
            ojem.getFetchPlan().setMaxFetchDepth(1);
            assertEquals(1, ojem.getFetchPlan().getMaxFetchDepth());
            em.close();
        } finally {
            closeEMF(emf);
        }
    }

    @Test
    void query() {
        OpenJPAEntityManagerFactorySPI emf = createNamedOpenJPAEMF(
                "xmlstore-simple", "META-INF/persistence.xml", getPropertiesMap(CLEAR_TABLES, AllFieldTypes.class));
        try {
            EntityManager em = emf.createEntityManager();
            em.getTransaction().begin();
            AllFieldTypes aft = new AllFieldTypes();
            aft.setStringField("foo");
            aft.setIntField(10);
            em.persist(aft);
            em.getTransaction().commit();
            em.close();

            em = emf.createEntityManager();
            em.getTransaction().begin();
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where x.stringField = 'foo'")
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where LEFT(x.stringField, 2) = 'fo'")
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where RIGHT(x.stringField, 2) = 'oo'")
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where REPLACE(x.stringField, 'o', 'oo') = 'foooo'")
                            .getResultList()
                            .size());
            assertEquals(
                    0,
                    em.createQuery("select x from AllFieldTypes x where x.stringField = 'bar'")
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where x.intField >= 10")
                            .getResultList()
                            .size());
            em.getTransaction().rollback();

            em.getTransaction().begin();
            aft = em.createQuery("SELECT x FROM AllFieldTypes AS x where x.stringField = 'foo'", AllFieldTypes.class)
                    .getSingleResult();
            aft.setStringField("34");
            aft.setIntField(34);
            Date dt = java.util.Date.from(LocalDate.of(1969, 7, 20)
                    .atStartOfDay()
                    .atZone(ZoneId.systemDefault())
                    .toInstant());
            aft.setDateField(dt);
            em.persist(aft);
            em.getTransaction().commit();
            em.close();

            em = emf.createEntityManager();
            em.getTransaction().begin();
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where CAST(x.stringField AS INTEGER) = x.intField")
                            .getResultList()
                            .size());
            assertEquals(
                    1,
                    em.createQuery("select x from AllFieldTypes x where CAST(x.intField AS STRING) = x.stringField")
                            .getResultList()
                            .size());
            assertEquals(
                    "1969-07-20T00:00:00",
                    em.createQuery("select CAST(x.dateField AS STRING) from AllFieldTypes x where x.stringField = '34'")
                            .getSingleResult());
            em.getTransaction().rollback();
            em.close();

        } finally {
            closeEMF(emf);
        }
    }

    /**
     * A store manager that does not support incremental flushing - the default
     * of <code>AbstractStoreManager</code>, which the XML store keeps - cannot
     * execute a bulk delete as a statement either, so the operation always
     * takes the in-memory path of the kernel query. The flush that follows an
     * in-memory bulk operation has to stay optional for such a store.
     *
     * @see <A HREF="https://issues.apache.org/jira/browse/OPENJPA-2951">OPENJPA-2951</A>
     */
    @Test
    void bulkDelete() {
        assertBulkDelete(Map.of());
    }

    /**
     * The same with the flush explicitly turned off.
     */
    @Test
    void bulkDeleteWithoutFlush() {
        assertBulkDelete(Map.of("openjpa.Compatibility", "FlushAfterInMemoryBulkOperation=false"));
    }

    private void assertBulkDelete(Map<String, String> props) {
        Map<String, Object> all = new HashMap<>(getPropertiesMap(CLEAR_TABLES, Place.class));
        all.putAll(props);
        OpenJPAEntityManagerFactorySPI emf = createNamedOpenJPAEMF("xmlstore-simple", "META-INF/persistence.xml", all);
        try {
            EntityManager em = emf.createEntityManager();
            em.getTransaction().begin();
            Place place = new Place();
            place.setLocation("Lexington");
            em.persist(place);
            em.getTransaction().commit();

            em.getTransaction().begin();
            assertEquals(1, em.createQuery("delete from Place p").executeUpdate());
            em.getTransaction().commit();
            em.close();

            em = emf.createEntityManager();
            assertNull(em.find(Place.class, "Lexington"));
            em.close();
        } finally {
            closeEMF(emf);
        }
    }

    @Test
    void newDeleteNew() {
        OpenJPAEntityManagerFactorySPI emf = createNamedOpenJPAEMF(
                "xmlstore-simple", "META-INF/persistence.xml", getPropertiesMap(CLEAR_TABLES, Place.class));
        try {
            EntityManager em = emf.createEntityManager();

            // create new
            Place place = new Place();
            place.setLocation("Lexington");
            assertFalse(em.contains(place));
            em.getTransaction().begin();
            em.persist(place);
            em.getTransaction().commit();
            assertTrue(em.contains(place));

            // find and verify
            place = em.find(Place.class, "Lexington");
            assertNotNull(place);
            assertEquals("Lexington", place.getLocation());

            // delete
            em.getTransaction().begin();
            em.remove(place);
            em.getTransaction().commit();
            assertFalse(em.contains(place));

            // recreate
            place = new Place();
            place.setLocation("Lexington");
            assertFalse(em.contains(place));
            em.getTransaction().begin();
            em.persist(place);
            em.getTransaction().commit();
            assertTrue(em.contains(place));

            // find and verify
            place = em.find(Place.class, "Lexington");
            assertNotNull(place);
            assertEquals("Lexington", place.getLocation());
            em.close();
        } finally {
            closeEMF(emf);
        }
    }
}
