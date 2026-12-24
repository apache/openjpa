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
package org.apache.openjpa.persistence.annotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.apache.openjpa.persistence.OpenJPAEntityManager;
import org.apache.openjpa.persistence.annotations.common.apps.annotApp.ddtype.CallbackStorage;
import org.apache.openjpa.persistence.annotations.common.apps.annotApp.ddtype.LifeCycleDDEntity;
import org.apache.openjpa.persistence.annotations.common.apps.annotApp.ddtype.LifeCycleDDEntity2;
import org.apache.openjpa.persistence.test.AllowFailure;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@AllowFailure(message = "excluded")
public class TestDDCallbackMethods extends AnnotationTestCase {

    public TestDDCallbackMethods() {
        super("ddcactusapp");
    }

    @BeforeEach
    void setUp() {
        deleteAll(LifeCycleDDEntity.class);
        deleteAll(LifeCycleDDEntity2.class);
        CallbackStorage.clearStore();
    }

    @Test
    void dDPrpPop() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity lcd = new LifeCycleDDEntity("afam", "okeke");

        em.persist(lcd);
        CallbackStorage store = CallbackStorage.getInstance();

        assertNotNull(store.getClist());
        assertEquals(2, store.getClist().size());
        assertEquals("def-prepersist", store.getClist().get(0));
        assertEquals("def-postpersist", store.getClist().get(1));

        endTx(em);
        endEm(em);
    }

    @Test
    void dDPrrPor() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity lcd = new LifeCycleDDEntity("john", "rash");

        em.persist(lcd);
        int id = lcd.getId();

        lcd = em.find(LifeCycleDDEntity.class, id);

        assertNotNull(lcd);
        CallbackStorage store = CallbackStorage.getInstance();
        CallbackStorage.clearStore();

        em.remove(lcd);

        assertNotNull(store.getClist());
        assertEquals(2, store.getClist().size());
        assertEquals("def-preremove", store.getClist().get(0));
        assertEquals("def-postremove", store.getClist().get(1));

        endTx(em);
        endEm(em);
    }

    @Test
    void dDPouPru() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity lcd = new LifeCycleDDEntity("Don", "Shiddle");

        em.persist(lcd);
        int id = lcd.getId();

        CallbackStorage.clearStore();

        String query = "Update LifeCycleDDEntity e SET e.name = 'Joseph' " + "WHERE e.id = :id";

        int result = em.createQuery(query).setParameter("id", id).executeUpdate();

        List store = CallbackStorage.getInstance().getClist();

        assertNotNull(result);
        assertEquals(1, result);
        assertNotNull(store);
        assertEquals(2, store.size());
        assertEquals("def-preupdate", store.get(0));
        assertEquals("def-postupdate", store.get(1));

        endTx(em);
        endEm(em);
    }

    @Test
    void dDPol() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity lcd = new LifeCycleDDEntity("Julie", "Jolie");

        em.persist(lcd);
        int id = lcd.getId();

        CallbackStorage.clearStore();

        endTx(em);

        startTx(em);
        CallbackStorage.clearStore();

        assertTrue(CallbackStorage.getInstance().getClist().isEmpty());

        lcd = em.find(LifeCycleDDEntity.class, id);
        em.refresh(lcd);

        assertNotNull(lcd);
        assertNotNull(CallbackStorage.getInstance().getClist());
        assertEquals(2, CallbackStorage.getInstance().getClist().size());
        assertEquals("def-postload", CallbackStorage.getInstance().getClist().get(0));
        assertEquals("def-postload", CallbackStorage.getInstance().getClist().get(1));

        endTx(em);
        endEm(em);
    }

    /**  DEFAULT LISTENER DD TESTING **/
    @Test
    void defaultPrePostPersistListener() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity2 lc = new LifeCycleDDEntity2("Bill", "Clinton");

        CallbackStorage store = CallbackStorage.getInstance();
        CallbackStorage.clearStore();

        em.persist(lc);

        assertEquals(4, store.getClist().size());
        assertEquals("def-prepersist", store.getClist().get(0));
        assertEquals("verifyprp", store.getClist().get(1));
        assertEquals("def-postpersist", store.getClist().get(2));
        assertEquals("verifypop", store.getClist().get(3));

        endTx(em);
        endEm(em);
    }

    // FIX-ME Default-Entity-listener Impl. is over firing
    @Test
    void defaultPrePostUpdateListener() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity2 emp = new LifeCycleDDEntity2("lincoln", "Abraham");

        em.persist(emp);

        int id = emp.getId();

        CallbackStorage.clearStore();

        String query = "Update LifeCycleDDEntity2 e SET e.name = 'Joseph' " + "WHERE e.id = :id";

        int result = em.createQuery(query).setParameter("id", id).executeUpdate();

        List store = CallbackStorage.getInstance().getClist();

        assertNotNull(result);
        assertEquals(1, result);
        assertNotNull(store);
        assertEquals(2, store.size());
        assertEquals("def-preupdate", store.get(0));
        assertEquals("def-postupdate", store.get(1));
        //		assertEquals("def-postupdate", store.get(2));
        //		assertEquals("def-postupdate", store.get(3));

        endTx(em);
        endEm(em);
    }

    // FIX-ME Default-Entity-listener Impl. is over firing
    @Test
    void defaultPostLoadListener() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity2 emp = new LifeCycleDDEntity2("Thomas", "Jefferson");

        em.persist(emp);
        int id = emp.getId();
        CallbackStorage.clearStore();

        endTx(em);

        startTx(em);
        CallbackStorage.clearStore();

        assertTrue(CallbackStorage.isEmpty(), "not empty...");

        emp = em.find(LifeCycleDDEntity2.class, id);
        em.refresh(emp);

        assertNotNull(emp);
        assertNotNull(CallbackStorage.getInstance().getClist());
        assertEquals(2, CallbackStorage.getInstance().getClist().size());
        assertEquals("def-postload", CallbackStorage.getInstance().getClist().get(0));
        assertEquals("def-postload", CallbackStorage.getInstance().getClist().get(1));

        endTx(em);
        endEm(em);
    }

    @Test
    void subClassOverrideSuperCallbacksInh() {
        OpenJPAEntityManager em = (OpenJPAEntityManager) currentEntityManager();
        startTx(em);

        LifeCycleDDEntity2 emp = new LifeCycleDDEntity2("Thomas", "Jefferson");

        em.persist(emp);

        assertNotNull(emp);
        assertNotNull(CallbackStorage.getInstance().getClist());
        assertEquals(4, CallbackStorage.getInstance().getClist().size());
        assertEquals("def-prepersist", CallbackStorage.getInstance().getClist().get(0));
        assertEquals("verifyprp", CallbackStorage.getInstance().getClist().get(1));
        assertEquals("def-postpersist", CallbackStorage.getInstance().getClist().get(2));
        assertEquals("verifypop", CallbackStorage.getInstance().getClist().get(3));

        endTx(em);
        endEm(em);
    }
}
