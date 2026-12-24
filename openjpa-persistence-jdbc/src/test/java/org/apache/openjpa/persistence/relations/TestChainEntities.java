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
package org.apache.openjpa.persistence.relations;

import java.util.logging.Logger;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.DynamicEnhancementTest;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@DynamicEnhancementTest
class TestChainEntities extends SingleEMFTestCase {
    private static final Logger logger = Logger.getLogger(TestChainEntities.class.getCanonicalName());

    /*
     * Set this magical number to 3 or less to avoid the error.
     */
    private static final int MAGICAL_NUMBER = 50;

    long aid;

    @BeforeEach
    public void setUp() {
        setUp(DROP_TABLES, ChainEntityA.class, ChainEntityB.class, ChainEntityC.class);
        // Create A
        ChainEntityA a = new ChainEntityA();
        a.setName("TEST_A");
        // Persist A
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        em.persist(a);
        aid = a.getId();
        em.getTransaction().commit();
        em.close();
    }

    @Test
    void chainEntities() {
        chainUpdate();
    }

    protected void chainUpdate() {
        // Get A
        ChainEntityA a = getA();
        // Create B
        ChainEntityB b = new ChainEntityB();
        b.setName("Test_B_");
        ChainEntityC c;
        /*
         * Create and add C to B. Increasing the number of iterations (number of
         * ChainEntityC) increases the probability to get the unique key
         * constraint violation error.
         */
        for (int i = 1; i <= MAGICAL_NUMBER; i++) {
            c = new ChainEntityC();
            c.setName("Test_C_" + i);
            b.addChainEntityC(c);
        }
        a.addChildEntityB(b);
        // dump (a);  // debug
        // Merge A
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        a = em.merge(a);
        /*
         * workaround: Uncommenting following line is a workaround. If we
         * retrive Ids of ChainEntityC objects after merge but before commit we
         * don't get the error.
         */
        // dump (a);
        em.getTransaction().commit();
        em.close();
        // dump (getA ());  // debug
    }

    /**
     * Get created ChainEntityA using aid field.
     *
     * @return
     */
    protected ChainEntityA getA() {
        EntityManager em = emf.createEntityManager();
        ChainEntityA a = em.find(ChainEntityA.class, aid);
        em.close();
        return a;
    }

    /**
     * Print the object graph of given ChainEntityA to the log
     *
     * @param testA
     */
    protected void dump(ChainEntityA testA) {
        logger.info("-------");
        logger.info(testA.getName() + "[" + testA.getId() + "]");
        for (ChainEntityB testB : testA.getChildren()) {
            logger.info(testB.getName() + "[" + testB.getId() + "]");
            for (ChainEntityC testC : testB.getChainEntityCSet()) {
                logger.info(testC.getName() + "[" + testC.getId() + "]");
            }
        }
        logger.info("-------");
    }
}
