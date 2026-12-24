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
package org.apache.openjpa.persistence.fetchgroups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.metamodel.Attribute;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TestEntityManagerFactoryLoading {

    private static final int MANAGERS_COUNT = 3;

    private static final int EMPLOYEES_PER_MANAGER = 5;

    private static final int EMPLOYEES_COUNT = MANAGERS_COUNT * EMPLOYEES_PER_MANAGER;

    private EntityManagerFactory emf;

    private Map<Integer, FGManager> managers = new HashMap<>();

    private Set<FGEmployee> employees = new HashSet<FGEmployee>();

    @BeforeEach
    void beforeEach() {
        PersistenceConfiguration conf = new PersistenceConfiguration("dynamicaly-created-pu");
        conf.property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "drop-and-create");
        conf.managedClass(FGManager.class);
        conf.managedClass(FGDepartment.class);
        conf.managedClass(FGEmployee.class);
        conf.managedClass(FGAddress.class);

        emf = Persistence.createEntityManagerFactory(conf);
        emf.runInTransaction(this::loadTestData);
    }

    @AfterEach
    void afterEach() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }

    @Test
    void loadingLazyAttributeByName() {
        assertNotNull(emf);
        EntityManager em = null;
        try {
            em = emf.createEntityManager();

            FGManager manager = em.find(FGManager.class, 1);

            assertFalse(emf.getPersistenceUnitUtil().isLoaded(manager, "employees"));

            emf.getPersistenceUnitUtil().load(manager, "employees");

            assertTrue(emf.getPersistenceUnitUtil().isLoaded(manager, "employees"));

            assertEquals(EMPLOYEES_PER_MANAGER, manager.getEmployees().size());
        } finally {
            if (em != null && em.isOpen()) {
                em.close();
            }
        }
    }

    @Test
    void loadingLazyAttribute() {
        assertNotNull(emf);
        EntityManager em = null;
        try {
            em = emf.createEntityManager();

            FGManager manager = em.find(FGManager.class, 1);
            Attribute<? super FGManager, ?> attribute =
                    em.getMetamodel().entity(FGManager.class).getCollection("employees");

            assertFalse(emf.getPersistenceUnitUtil().isLoaded(manager, attribute));

            emf.getPersistenceUnitUtil().load(manager, attribute);

            assertTrue(emf.getPersistenceUnitUtil().isLoaded(manager, attribute));

            assertEquals(EMPLOYEES_PER_MANAGER, manager.getEmployees().size());
        } finally {
            if (em != null && em.isOpen()) {
                em.close();
            }
        }
    }

    @Test
    void loadingUnmanagedEntity() {
        FGManager manager = new FGManager();
        manager.setId(1);

        PersistenceException ex = assertThrows(
                PersistenceException.class, () -> emf.getPersistenceUnitUtil().load(manager));
        assertTrue(ex.getMessage().contains("not persistent"));
    }

    @Test
    void loadingEntity() {
        try (EntityManager em = emf.createEntityManager()) {
            FGManager manager = em.getReference(FGManager.class, 1);
            assertFalse(emf.getPersistenceUnitUtil().isLoaded(manager));
            emf.getPersistenceUnitUtil().load(manager);
            assertTrue(emf.getPersistenceUnitUtil().isLoaded(manager));

            // loading a managed entity must not discard changes of its state
            manager.setFirstName("Changed name");
            emf.getPersistenceUnitUtil().load(manager);
            assertEquals("Changed name", manager.getFirstName());
        }
    }

    private void loadTestData(EntityManager em) {

        managers.clear();
        employees.clear();

        int empIdIndex = 1;

        // Create Managers
        for (int i = 0; i < MANAGERS_COUNT; i++) {
            int id = empIdIndex++;

            FGAddress addr = createAddress(id);
            em.persist(addr);

            FGDepartment dept = createDepartment(id);
            em.persist(dept);

            FGManager mgr = new FGManager();
            mgr.setId(id);
            mgr.setFirstName("First-" + id);
            mgr.setLastName("Last-" + id);
            mgr.setMData("MData-" + id);
            mgr.setRating("Rating-" + id);
            mgr.setDescription("Manager-" + id);
            mgr.setAddress(addr);
            mgr.setDept(dept);

            em.persist(mgr);

            managers.put(mgr.getId(), mgr);
        }

        // Create Employees
        for (int i = 0; i < EMPLOYEES_COUNT; i++) {
            int id = empIdIndex++;
            int mgrId = (id % MANAGERS_COUNT) + 1;

            FGAddress addr = createAddress(id);
            em.persist(addr);

            FGDepartment dept = createDepartment(id);
            em.persist(dept);

            FGEmployee emp = new FGEmployee();
            emp.setId(id);
            emp.setFirstName("First-" + id);
            emp.setLastName("Last-" + id);
            emp.setRating("Rating-" + id);
            emp.setDescription("Employee-" + id);
            emp.setAddress(addr);
            emp.setDept(dept);
            emp.setManager(managers.get(mgrId));

            em.persist(emp);

            employees.add(emp);
        }
    }

    private FGAddress createAddress(int id) {
        FGAddress addr = new FGAddress();
        addr.setId(id);
        addr.setStreet("Street-" + id);
        addr.setCity("City-" + id);
        addr.setState("State-" + id);
        addr.setZip(id);

        return addr;
    }

    private FGDepartment createDepartment(int id) {
        FGDepartment dept = new FGDepartment();
        dept.setId(id);
        dept.setName("Department-" + id);

        return dept;
    }
}
