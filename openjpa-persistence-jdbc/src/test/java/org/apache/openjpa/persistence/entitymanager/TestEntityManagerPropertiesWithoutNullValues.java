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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.TreeMap;

import javax.sql.DataSource;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.simple.AllFieldTypes;
import org.apache.openjpa.persistence.test.AbstractPersistenceTestCase;
import org.junit.jupiter.api.Test;

/**
 * The Jakarta Persistence TCK reads the class of every value of
 * {@link EntityManager#getProperties()}. Without a connection user name and
 * password, as with a container data source, those two properties have no
 * value and must not be in the map.
 */
public class TestEntityManagerPropertiesWithoutNullValues extends AbstractPersistenceTestCase {

    private static final String USER = "openjpa.ConnectionUserName";
    private static final String PASSWORD = "openjpa.ConnectionPassword";

    @Test
    public void propertiesHaveNoNullValuesWithoutConnectionUser() {
        try (OpenJPAEntityManagerFactorySPI configured = createEMF(AllFieldTypes.class)) {
            // like a container, pass a data source that brings its own credentials
            DataSource dataSource = (DataSource) ((JDBCConfiguration) configured.getConfiguration())
                .getConnectionFactory();
            String user = System.clearProperty(USER);
            String password = System.clearProperty(PASSWORD);
            try (EntityManagerFactory emf = createEMF(AllFieldTypes.class,
                    "openjpa.ConnectionFactory", dataSource);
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
