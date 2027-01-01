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
package org.apache.openjpa.jdbc.kernel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A transaction neither asks for nor changes the read-only state of a
 * connection that is not a replication connection (OPENJPA-3194). See
 * {@link TestReplicationConnection} for the ones that are.
 */
class TestReadOnlyCallsOnFlush extends SingleEMFTestCase {

    private ReadOnlyStateDecorator decorator;

    @BeforeEach
    @Override
    public void setUp() throws Exception {
        super.setUp(
                CLEAR_TABLES,
                ReplicatedEntity.class,
                "openjpa.jdbc.ConnectionDecorators",
                ReadOnlyStateDecorator.class.getName());
        decorator = (ReadOnlyStateDecorator)
                ((JDBCConfiguration) emf.getConfiguration()).getConnectionDecoratorInstances()[0];
    }

    @Test
    void readOnlyStateIsNotAsked() {
        assertFlushesWithoutCalls();
    }

    /**
     * A connection that is read-only for another reason is left as it is.
     */
    @Test
    void readOnlyConnectionIsNotMadeWritable() {
        decorator.reportReadOnly();
        assertFlushesWithoutCalls();
    }

    private void assertFlushesWithoutCalls() {
        try (EntityManager em = emf.createEntityManager()) {
            ReplicatedEntity e = new ReplicatedEntity("a");
            em.getTransaction().begin();
            em.persist(e);
            em.flush();
            e.setName("b");
            em.getTransaction().commit();

            em.clear();
            assertEquals("b", em.find(ReplicatedEntity.class, e.getId()).getName());
        }
        assertEquals(List.of(), decorator.getCalls());
    }
}
