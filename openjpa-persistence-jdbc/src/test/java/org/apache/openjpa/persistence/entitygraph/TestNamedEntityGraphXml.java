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
package org.apache.openjpa.persistence.entitygraph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Map;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.persistence.Subgraph;

import org.apache.openjpa.lib.meta.SourceTracker;
import org.apache.openjpa.meta.EntityGraphMetaData;
import org.apache.openjpa.meta.MetaDataModes;
import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.persistence.AnnotationPersistenceMetaDataParser;
import org.apache.openjpa.persistence.EntityGraphImpl;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Named entity graphs declared by the named-entity-graph element of orm.xml.
 */
class TestNamedEntityGraphXml extends SingleEMFTestCase {

    private static final Object[] PROPS = {
        "openjpa.MetaDataFactory",
        "Resources=org/apache/openjpa/persistence/entitygraph/named-entity-graph-orm.xml",
        XgEmployee.class,
        XgManager.class,
        XgDepartment.class
    };

    @BeforeEach
    public void setUp() {
        Object[] props = Arrays.copyOf(PROPS, PROPS.length + 1);
        props[PROPS.length] = CLEAR_TABLES;
        setUp(props);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            XgDepartment dept = new XgDepartment(1, "Sales");
            em.persist(dept);
            em.persist(new XgManager(1, "Boss", dept, "big"));
            em.getTransaction().commit();
        }
    }

    @Test
    void xmlGraphIsRegistered() {
        Map<String, EntityGraph<? extends XgEmployee>> graphs = emf.getNamedEntityGraphs(XgEmployee.class);
        assertTrue(graphs.containsKey("XgEmployee.xml"), "named graphs: " + graphs.keySet());
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> graph = em.getEntityGraph("XgEmployee.xml");
            assertTrue(graph.hasAttributeNode("name"));
            assertTrue(graph.hasAttributeNode("dept"));
            assertEquals(2, graph.getAttributeNodes().size());
        }
    }

    @Test
    void xmlGraphIsAdditiveToAnnotations() {
        Map<String, EntityGraph<? extends XgEmployee>> graphs = emf.getNamedEntityGraphs(XgEmployee.class);
        assertTrue(graphs.containsKey("XgEmployee.annotated"), "named graphs: " + graphs.keySet());
        assertTrue(graphs.get("XgEmployee.annotated").hasAttributeNode("name"));
    }

    @Test
    void xmlGraphOverridesAnnotationWithSameName() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> graph = em.getEntityGraph("XgEmployee.override");
            assertTrue(graph.hasAttributeNode("dept"));
            assertFalse(graph.hasAttributeNode("name"));
        }
    }

    @Test
    void xmlSubgraphTakesAttributeTargetType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> graph = em.getEntityGraph("XgEmployee.xml");
            Subgraph<?> dept = graph.getAttributeNode("dept").getSubgraphs().get(XgDepartment.class);
            assertNotNull(dept);
            assertTrue(dept.hasAttributeNode("title"));
        }
    }

    @Test
    void xmlSubclassSubgraphIsTreatedSubgraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraphImpl<?> graph = assertInstanceOf(EntityGraphImpl.class, em.getEntityGraph("XgEmployee.xml"));
            Subgraph<?> manager = graph.getTreatedSubgraphs().get(XgManager.class);
            assertNotNull(manager);
            assertTrue(manager.hasAttributeNode("bonus"));
        }
    }

    @Test
    void xmlGraphWithoutNameTakesEntityNameAndIncludesAllAttributes() {
        Map<String, EntityGraph<? extends XgDepartment>> graphs = emf.getNamedEntityGraphs(XgDepartment.class);
        EntityGraph<? extends XgDepartment> graph = graphs.get("XgDepartment");
        assertNotNull(graph, "named graphs: " + graphs.keySet());
        assertTrue(graph.hasAttributeNode("id"));
        assertTrue(graph.hasAttributeNode("title"));
    }

    @Test
    void xmlGraphLoadsAttributes() {
        try (EntityManager em = emf.createEntityManager()) {
            @SuppressWarnings("unchecked")
            EntityGraph<XgEmployee> graph = (EntityGraph<XgEmployee>) em.getEntityGraph("XgEmployee.xml");
            XgEmployee emp = em.find(graph, 1L);
            XgManager manager = assertInstanceOf(XgManager.class, emp);
            PersistenceUnitUtil util = emf.getPersistenceUnitUtil();
            assertTrue(util.isLoaded(manager, "dept"));
            assertTrue(util.isLoaded(manager.getDept(), "title"));
            assertTrue(util.isLoaded(manager, "bonus"));
        }
    }

    @Test
    void annotationsParsedAfterXmlKeepXmlGraph() {
        _fresh = true;
        try (OpenJPAEntityManagerFactorySPI xmlFirst = createEMF(PROPS)) {
            MetaDataRepository repos = resolveMetaData(xmlFirst);
            assertEquals(
                    SourceTracker.SRC_XML,
                    repos.getEntityGraphMetaData("XgEmployee.override").getSourceType());

            AnnotationPersistenceMetaDataParser parser =
                    new AnnotationPersistenceMetaDataParser(xmlFirst.getConfiguration());
            parser.setRepository(repos);
            parser.setMode(MetaDataModes.MODE_QUERY);
            parser.parse(XgEmployee.class);

            EntityGraphMetaData override = repos.getEntityGraphMetaData("XgEmployee.override");
            assertEquals(SourceTracker.SRC_XML, override.getSourceType());
            assertEquals("dept", override.getAttributeNodes().get(0).attributeName());
            assertEquals(
                    SourceTracker.SRC_ANNOTATIONS,
                    repos.getEntityGraphMetaData("XgEmployee.annotated").getSourceType());
        }
    }

    @Test
    void annotationScanOfFactoryKeepsXmlGraph() {
        _fresh = true;
        try (OpenJPAEntityManagerFactorySPI scanned = createEMF(PROPS)) {
            // leave only the graphs of the mapping file, so that the factory scans the annotations itself
            MetaDataRepository repos = resolveMetaData(scanned);
            for (EntityGraphMetaData egm : repos.getEntityGraphMetaDatas()) {
                if (egm.getSourceType() == SourceTracker.SRC_ANNOTATIONS) {
                    repos.removeEntityGraphMetaData(egm.getName());
                }
            }
            assertNotNull(repos.getEntityGraphMetaData("XgEmployee.override"));

            Map<String, EntityGraph<? extends XgEmployee>> graphs = scanned.getNamedEntityGraphs(XgEmployee.class);
            assertTrue(graphs.containsKey("XgEmployee.annotated"), "named graphs: " + graphs.keySet());
            assertTrue(graphs.get("XgEmployee.override").hasAttributeNode("dept"));
            assertFalse(graphs.get("XgEmployee.override").hasAttributeNode("name"));
        }
    }

    private static MetaDataRepository resolveMetaData(OpenJPAEntityManagerFactorySPI factory) {
        MetaDataRepository repos = factory.getConfiguration().getMetaDataRepositoryInstance();
        for (Class<?> cls : new Class<?>[] {XgEmployee.class, XgManager.class, XgDepartment.class}) {
            repos.getMetaData(cls, null, true);
        }
        return repos;
    }
}
