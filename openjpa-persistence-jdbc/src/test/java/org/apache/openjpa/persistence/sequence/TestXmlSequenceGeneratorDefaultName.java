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
package org.apache.openjpa.persistence.sequence;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.meta.SequenceMetaData;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A <code>sequence-generator</code> in a mapping file may leave out the
 * optional <code>sequence-name</code>. The generator then gets a default
 * sequence name, the same as <code>@SequenceGenerator</code> without
 * <code>sequenceName</code>.
 *
 * @see <a href="https://issues.apache.org/jira/browse/OPENJPA-3140">OPENJPA-3140</a>
 */
class TestXmlSequenceGeneratorDefaultName extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                "openjpa.MetaDataFactory",
                "Resources=org/apache/openjpa/persistence/sequence/default-sequence-name-orm.xml",
                XmlSeqGenEntity.class,
                CLEAR_TABLES);
    }

    @Test
    void generatorWithoutSequenceNameUsesGeneratorName() {
        MetaDataRepository repos = emf.getConfiguration().getMetaDataRepositoryInstance();
        // resolving the entity parses the mapping file that declares the generator
        repos.getMetaData(XmlSeqGenEntity.class, null, true);
        SequenceMetaData meta = repos.getSequenceMetaData(XmlSeqGenEntity.GENERATOR, null, true);
        assertNotNull(meta);
        assertTrue(
                XmlSeqGenEntity.GENERATOR.equalsIgnoreCase(meta.getSequence()),
                "unexpected sequence name " + meta.getSequence());
        assertTrue(meta.isDefaultSequence());
    }

    @Test
    void generatorWithoutSequenceNameYieldsIdentifiers() {
        Set<Long> ids = new HashSet<>();
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            for (int i = 0; i < 3; i++) {
                XmlSeqGenEntity e = new XmlSeqGenEntity();
                e.setName("e" + i);
                em.persist(e);
                assertNotEquals(0, e.getId());
                ids.add(e.getId());
            }
            em.getTransaction().commit();
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            em.close();
        }
        assertEquals(3, ids.size(), "generated identifiers are not unique: " + ids);
    }
}
