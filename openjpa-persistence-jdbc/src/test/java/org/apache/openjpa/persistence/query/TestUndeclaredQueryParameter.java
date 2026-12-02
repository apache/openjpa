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
package org.apache.openjpa.persistence.query;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.kernel.Broker;
import org.apache.openjpa.kernel.Query;
import org.apache.openjpa.kernel.jpql.JPQLParser;
import org.apache.openjpa.persistence.JPAFacadeHelper;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openjpa.util.UserException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Executes a query with a parameter that the query does not declare and
 * checks that the error names that parameter.
 */
class TestUndeclaredQueryParameter extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        super.setUp(SimpleEntity.class, CLEAR_TABLES);
    }

    @Test
    void undeclaredNamedParameterIsReported() {
        try (EntityManager em = emf.createEntityManager()) {
            Broker broker = JPAFacadeHelper.toBroker(em);
            Query q = broker.newQuery(JPQLParser.LANG_JPQL,
                "select e from simple e where e.name = :name");
            Map<String, Object> params = Map.of("name", "XYZ", "extra", 1);

            UserException ex = assertThrows(UserException.class, () -> q.execute(params));
            String msg = ex.getMessage();
            assertTrue(msg.contains("\"extra\"") && msg.contains("not declared"), msg);
        }
    }
}
