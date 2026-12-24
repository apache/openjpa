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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.metamodel.EntityType;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests JPA 3.2 StaticMetamodel constants: EntityType class_
 * and QUERY_ string constants for named queries.
 */
class TestMetamodelConstants extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(CLEAR_TABLES, MetamodelConstantsEntity.class);
    }

    @Test
    void queryConstantsExist() {
        assertEquals(
                "MetamodelConstantsEntity.findAll",
                MetamodelConstantsEntity_.QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_ALL);
        assertEquals(
                "MetamodelConstantsEntity.findByName",
                MetamodelConstantsEntity_.QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_BY_NAME);
        assertEquals(
                "MetamodelConstantsEntity.findNative",
                MetamodelConstantsEntity_.QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_NATIVE);
    }

    @Test
    void resultSetMappingConstantExists() {
        assertEquals(
                "MetamodelConstantsEntity.resultMapping",
                MetamodelConstantsEntity_.MAPPING_METAMODEL_CONSTANTS_ENTITY_RESULT_MAPPING);
    }

    @Test
    void queryConstantsArePublicStaticFinal() throws Exception {
        Field f = MetamodelConstantsEntity_.class.getDeclaredField("QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_ALL");
        int mod = f.getModifiers();
        assertTrue(Modifier.isPublic(mod), "Should be public");
        assertTrue(Modifier.isStatic(mod), "Should be static");
        assertTrue(Modifier.isFinal(mod), "Should be final");
        assertEquals(String.class, f.getType());
    }

    @Test
    void graphConstantNamesGraphOfField() {
        emf.getMetamodel();
        EntityGraph<?> graph = emf.getNamedEntityGraphs(MetamodelConstantsEntity.class)
                .get(MetamodelConstantsEntity_.GRAPH_METAMODEL_CONSTANTS_ENTITY_WITH_NAME);
        assertNotNull(graph);
        assertSame(graph, MetamodelConstantsEntity_._MetamodelConstantsEntity_withName);
    }

    @Test
    void namedReferenceFieldsArePopulated() {
        emf.getMetamodel();
        assertEquals(
                "MetamodelConstantsEntity.findAll",
                MetamodelConstantsEntity_._MetamodelConstantsEntity_findAll_.getName());
        assertEquals(
                "MetamodelConstantsEntity.findByName",
                MetamodelConstantsEntity_._MetamodelConstantsEntity_findByName_.getName());
        assertEquals(
                MetamodelConstantsEntity.class,
                MetamodelConstantsEntity_._MetamodelConstantsEntity_findNative_.getResultType());
        EntityGraph<MetamodelConstantsEntity> graph = MetamodelConstantsEntity_._MetamodelConstantsEntity_withName;
        assertNotNull(graph);
        assertEquals("MetamodelConstantsEntity.withName", graph.getName());
        assertSame(
                emf.getNamedEntityGraphs(MetamodelConstantsEntity.class).get("MetamodelConstantsEntity.withName"),
                graph);
    }

    @Test
    void entityTypeFieldExists() throws Exception {
        Field f = MetamodelConstantsEntity_.class.getDeclaredField("class_");
        int mod = f.getModifiers();
        assertTrue(Modifier.isPublic(mod), "Should be public");
        assertTrue(Modifier.isStatic(mod), "Should be static");
        assertTrue(Modifier.isVolatile(mod), "Should be volatile");
        assertEquals(EntityType.class, f.getType());
    }

    @Test
    void entityTypeFieldIsPopulated() {
        EntityType<MetamodelConstantsEntity> type = emf.getMetamodel().entity(MetamodelConstantsEntity.class);
        assertSame(type, MetamodelConstantsEntity_.class_);
        assertSame(type.getAttribute("name"), MetamodelConstantsEntity_.name);
        assertEquals(
                "MetamodelConstantsEntity.findAll",
                MetamodelConstantsEntity_.QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_ALL);
    }

    @Test
    void queryConstantsUsableWithCreateNamedQuery() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        MetamodelConstantsEntity e = new MetamodelConstantsEntity();
        e.setId(1);
        e.setName("test");
        em.persist(e);
        em.getTransaction().commit();
        em.close();

        em = emf.createEntityManager();
        TypedQuery<MetamodelConstantsEntity> q = em.createNamedQuery(
                MetamodelConstantsEntity_.QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_ALL, MetamodelConstantsEntity.class);
        assertEquals(1, q.getResultList().size());

        q = em.createNamedQuery(
                MetamodelConstantsEntity_.QUERY_METAMODEL_CONSTANTS_ENTITY_FIND_BY_NAME,
                MetamodelConstantsEntity.class);
        q.setParameter("name", "test");
        assertEquals(1, q.getResultList().size());
        em.close();
    }
}
