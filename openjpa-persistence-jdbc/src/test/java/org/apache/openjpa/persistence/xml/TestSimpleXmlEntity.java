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
package org.apache.openjpa.persistence.xml;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.apache.openjpa.DynamicEnhancementTest;
import org.apache.openjpa.persistence.ArgumentException;
import org.apache.openjpa.persistence.test.SingleEMTestCase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/*
 * All tests share one factory. A new one compares every table of this large persistence unit with the database, which
 * takes about ten seconds on Derby when the other tests have created their tables before.
 */
@DynamicEnhancementTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TestSimpleXmlEntity extends SingleEMTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                CLEAR_TABLES,
                "openjpa.jdbc.DBDictionary",
                "(dateFractionDigits=6)",
                org.apache.openjpa.persistence.embed.attrOverrides.AnnoOverEmbed.class);
    }

    /**
     * Deletes the data, but keeps the factory open for the next test.
     */
    @Override
    @AfterEach
    public void tearDown() {
        closeEM(em);
        em = null;
        clear(emf);
    }

    @AfterAll
    void closeFactory() {
        closeEMF(emf);
    }

    @Override
    protected String getPersistenceUnitName() {
        return "xml-persistence-unit";
    }

    @Test
    void id() {
        em.getTransaction().begin();
        SimpleXmlEntity e = new SimpleXmlEntity();
        em.persist(e);
        em.flush();
        assertNotNull(e.getId());
        try {
            Integer.parseInt(e.getId());
            fail("uuid-based id should not be an integer; was " + e.getId());
        } catch (NumberFormatException nfe) {
            // expected
        }
        em.getTransaction().rollback();
    }

    @Test
    void namedQueryInXmlNamedEntity() {
        em.createNamedQuery("SimpleXml.findAll").getResultList();
    }

    @Test
    void namedQueryInXmlUsingShortClassName() {
        try {
            em.createNamedQuery("SimpleXmlEntity.findAll").getResultList();
            fail("should not be able to execute query using short class name "
                    + "for entity that has an entity name specified");
        } catch (ArgumentException ae) {
            assertMarkerInErrorMessage(ae, "The name \"SimpleXmlEntity\" is not a recognized entity");
        }
    }

    @Test
    void namedEntityInDynamicQuery() {
        em.createQuery("select o from SimpleXml o").getResultList();
    }

    @Test
    void shortClassNameInDynamicQuery() {
        try {
            em.createQuery("select o from SimpleXmlEntity o").getResultList();
            fail("should not be able to execute query using short class name "
                    + "for entity that has an entity name specified");
        } catch (ArgumentException ae) {
            assertMarkerInErrorMessage(ae, "The name \"SimpleXmlEntity\" is not a recognized entity");
        }
    }

    /**
     * Asserts that the given marker string appears in the error message.
     * Not a kosher way to verify -- but ...
     */
    void assertMarkerInErrorMessage(Exception ex, String marker) {
        String message = ex.getMessage();
        assertTrue(message.indexOf(marker) != -1, "Can not find [" + marker + "] in the message [" + message + "]");
    }
}
