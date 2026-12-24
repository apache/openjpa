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
package org.apache.openjpa.persistence.entitymanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import javax.sql.DataSource;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.simple.AllFieldTypes;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * The Jakarta Persistence TCK reads the class of every value of
 * {@link EntityManager#getProperties()}. Without a connection user name and
 * password, as with a container data source, those two properties have no
 * value and must not be in the map. jdbc.SynchronizeMappings, whose default
 * "false" is an alias of the internal value null, must be in the map as "false".
 */
public class TestEntityManagerPropertiesWithoutNullValues extends AbstractPersistenceTestCase {

    private static final String USER = "openjpa.ConnectionUserName";
    private static final String PASSWORD = "openjpa.ConnectionPassword";
    private static final String SYNCHRONIZE_MAPPINGS = "openjpa.jdbc.SynchronizeMappings";

    @Test
    public void propertiesHaveNoNullValuesWithoutConnectionUser() {
        try (OpenJPAEntityManagerFactorySPI configured = createEMF(AllFieldTypes.class)) {
            // like a container, pass a data source that brings its own credentials
            DataSource dataSource =
                    (DataSource) ((JDBCConfiguration) configured.getConfiguration()).getConnectionFactory();
            String user = System.clearProperty(USER);
            String password = System.clearProperty(PASSWORD);
            try (EntityManagerFactory emf = createEMF(AllFieldTypes.class, "openjpa.ConnectionFactory", dataSource);
                    EntityManager em = emf.createEntityManager()) {
                Map<String, Object> props = em.getProperties();
                assertTrue(props.containsKey("openjpa.Multithreaded"), "properties: " + props.keySet());
                assertEquals(Map.of(), nullValuedEntries(props));
                assertEquals(Map.of(), nullValuedEntries(emf.getProperties()));
            } finally {
                restore(USER, user);
                restore(PASSWORD, password);
            }
        }
    }

    /**
     * The unit does not set jdbc.SynchronizeMappings, whose default "false" is
     * an alias of the internal value null.
     */
    @Test
    public void propertiesHaveNoNullValuesWithoutSynchronizeMappings() {
        try (EntityManagerFactory emf = createNamedEMF("empty-pu", AllFieldTypes.class)) {
            assertSynchronizeMappingsFalse(emf);
        }
    }

    @Test
    public void propertiesHaveNoNullValuesWithSynchronizeMappingsFalse() {
        try (EntityManagerFactory emf =
                createNamedEMF("empty-pu", AllFieldTypes.class, SYNCHRONIZE_MAPPINGS, "false")) {
            assertSynchronizeMappingsFalse(emf);
        }
    }

    /**
     * With a data source object, which cannot be cached in the properties of
     * the configuration, getProperties() fills them with the defaults. The
     * default "false" of jdbc.SynchronizeMappings must not then count as set
     * when an EntityManager is created with its own data source name.
     */
    @Test
    public void perEntityManagerDataSourceNameAfterGetProperties() {
        try (OpenJPAEntityManagerFactorySPI configured = createNamedEMF("empty-pu", AllFieldTypes.class)) {
            DataSource dataSource =
                    (DataSource) ((JDBCConfiguration) configured.getConfiguration()).getConnectionFactory();
            try (EntityManagerFactory emf =
                    createNamedEMF("empty-pu", AllFieldTypes.class, "openjpa.ConnectionFactory", dataSource)) {
                assertEquals("false", emf.getProperties().get(SYNCHRONIZE_MAPPINGS));
                assertCreatesEntityManagersWithDataSourceName(emf);
            }
        }
    }

    @Test
    public void perEntityManagerDataSourceNameWithSynchronizeMappingsFalse() {
        try (EntityManagerFactory emf =
                createNamedEMF("empty-pu", AllFieldTypes.class, SYNCHRONIZE_MAPPINGS, "false")) {
            assertCreatesEntityManagersWithDataSourceName(emf);
        }
    }

    @Test
    public void perEntityManagerDataSourceNameWithSynchronizeMappingsRejected() {
        try (EntityManagerFactory emf =
                createNamedEMF("empty-pu", AllFieldTypes.class, SYNCHRONIZE_MAPPINGS, "buildSchema")) {
            ArgumentException e = assertThrows(
                    ArgumentException.class,
                    () -> emf.createEntityManager(Map.of("openjpa.ConnectionFactoryName", "jdbc/mocked")));
            assertTrue(e.getMessage().contains(SYNCHRONIZE_MAPPINGS), e.getMessage());
        }
    }

    private static void assertCreatesEntityManagersWithDataSourceName(EntityManagerFactory emf) {
        for (String name : List.of("openjpa.ConnectionFactoryName", "jakarta.persistence.jtaDataSource")) {
            try (EntityManager em = emf.createEntityManager(Map.of(name, "jdbc/mocked"))) {
                assertTrue(em.isOpen(), name);
            }
        }
    }

    private static void assertSynchronizeMappingsFalse(EntityManagerFactory emf) {
        try (EntityManager em = emf.createEntityManager()) {
            Map<String, Object> props = em.getProperties();
            assertEquals(Map.of(), nullValuedEntries(props));
            assertEquals("false", props.get(SYNCHRONIZE_MAPPINGS));
        }
        Map<String, Object> props = emf.getProperties();
        assertEquals(Map.of(), nullValuedEntries(props));
        assertEquals("false", props.get(SYNCHRONIZE_MAPPINGS));
    }

    private static Map<String, Object> nullValuedEntries(Map<String, Object> props) {
        Map<String, Object> nulls = new TreeMap<>();
        props.forEach((key, value) -> {
            if (value == null) {
                nulls.put(key, "null");
            }
        });
        return nulls;
    }

    private static void restore(String key, String value) {
        if (value != null) {
            System.setProperty(key, value);
        }
    }
}
