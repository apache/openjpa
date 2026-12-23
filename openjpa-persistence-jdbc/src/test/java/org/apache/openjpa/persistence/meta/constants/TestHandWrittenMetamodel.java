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
package org.apache.openjpa.persistence.meta.constants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.metamodel.Metamodel;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Metamodel classes not written by the OpenJPA annotation processor.
 */
class TestHandWrittenMetamodel extends SingleEMFTestCase {
    @BeforeEach
    public void setUp() {
        setUp(MetamodelBook.class, MetamodelPart.class, MetamodelClashA.class, MetamodelClashB.class);
    }

    @Test
    void namedQueryAndEntityGraphFieldsArePopulated() {
        Metamodel mm = emf.getMetamodel();
        assertSame(mm.entity(MetamodelBook.class), MetamodelBook_.class_);
        assertEquals("title", MetamodelBook_.title.getName());
        assertEquals("MetamodelBook.all", MetamodelBook_.QUERY_METAMODEL_BOOK_ALL);
        assertEquals("MetamodelBook.all", MetamodelBook_._MetamodelBook_all_.getName());
        assertSame(
                emf.getNamedEntityGraphs(MetamodelBook.class).get("MetamodelBook.graph"),
                MetamodelBook_._MetamodelBook_graph);
    }

    @Test
    void queryFieldOfSameNameIsTheQueryOfItsClass() {
        emf.getMetamodel();
        assertEquals("MetamodelClash.find", MetamodelClashA_._MetamodelClash_find_.getName());
        assertEquals("MetamodelClash_find", MetamodelClashB_._MetamodelClash_find_.getName());
    }

    @Test
    void graphWithoutNameIsNamedAfterEntity() {
        emf.getMetamodel();
        EntityGraph<MetamodelClashA> graph = MetamodelClashA_._MetamodelClashA;
        assertNotNull(graph);
        assertEquals(MetamodelClashA_.GRAPH_METAMODEL_CLASH_A, graph.getName());
        assertSame(emf.getNamedEntityGraphs(MetamodelClashA.class).get("MetamodelClashA"), graph);
    }

    @Test
    void managedTypeOfEmbeddableIsEmbeddableType() {
        Metamodel mm = emf.getMetamodel();
        assertSame(mm.embeddable(MetamodelPart.class), MetamodelPart_.class_);
        assertEquals("label", MetamodelPart_.label.getName());
    }
}
