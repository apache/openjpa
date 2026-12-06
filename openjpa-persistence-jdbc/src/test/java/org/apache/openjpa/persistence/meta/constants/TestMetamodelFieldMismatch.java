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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Reports a canonical metamodel field that does not match a persistent attribute.
 */
class TestMetamodelFieldMismatch extends SingleEMFTestCase {
    @BeforeEach
    public void setUp() {
        setUp(MetamodelMismatch.class);
    }

    @Test
    void unknownAttributeIsReported() {
        RuntimeException e = assertThrows(RuntimeException.class, () -> emf.getMetamodel());
        assertTrue(e.getMessage().contains("\"unknown\""), e.getMessage());
        assertTrue(e.getMessage().contains("SingularAttribute<"), e.getMessage());
        assertTrue(e.getMessage().contains(",?>"), e.getMessage());
        assertFalse(e.getMessage().contains("java.lang.Long"), e.getMessage());
        assertTrue(e.getCause() instanceof IllegalArgumentException, String.valueOf(e.getCause()));
        assertSame(MetamodelMismatch.class, MetamodelMismatch_.class_.getJavaType());
    }
}
