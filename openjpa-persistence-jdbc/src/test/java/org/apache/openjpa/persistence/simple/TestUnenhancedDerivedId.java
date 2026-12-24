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
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;
import java.util.Locale;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.ForeignKey;
import org.apache.openjpa.persistence.JPAFacadeHelper;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests derived identity (@IdClass, @EmbeddedId, @MapsId) with RUNTIME
 * ENHANCEMENT (unenhanced entities). Mirrors the TCK tests:
 * - core/derivedid/ex1a (DIDTest) — @IdClass + @Id @ManyToOne
 * - core/derivedid/ex1b (DIDTest) — @EmbeddedId + @MapsId
 * - core/derivedid/ex2b (DIDTest) — @EmbeddedId with non-@Embeddable IdClass field
 * - core/derivedid/ex3a (DIDTest) — @IdClass + @Id @ManyToOne, composite parent PK
 * - core/annotations/mapsid (persistMX1Test1) — same as ex1b pattern
 *
 * All entities use Unenhanced* prefix to skip build-time enhancement.
 */
class TestUnenhancedDerivedId extends SingleEMFTestCase {

    @BeforeEach
    public void setUp() {
        setUp(
                DROP_TABLES,
                UnenhancedDID1Employee.class,
                UnenhancedDID1Dependent.class,
                UnenhancedDID1DependentId.class,
                UnenhancedDID1bEmployee.class,
                UnenhancedDID1bDependent.class,
                UnenhancedDID1bDependentId.class,
                UnenhancedDID2aEmployeeId.class,
                UnenhancedDID2aEmployee.class,
                UnenhancedDID2aDependent.class,
                UnenhancedDID2aDependentId.class,
                UnenhancedDID3EmployeeId.class,
                UnenhancedDID3Employee.class,
                UnenhancedDID3Dependent.class,
                UnenhancedDID3DependentId.class,
                "openjpa.RuntimeUnenhancedClasses",
                "supported",
                "openjpa.DynamicEnhancementAgent",
                "false");
    }

    /**
     * ex1a: @IdClass with @Id @ManyToOne, simple parent PK (long).
     * Mirrors TCK core/derivedid/ex1a/Client.DIDTest.
     */
    @Test
    void ex1aIdClassWithIdManyToOne() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        try {
            final UnenhancedDID1Employee employee1 = new UnenhancedDID1Employee(1L, "Duke");
            final UnenhancedDID1Employee employee2 = new UnenhancedDID1Employee(2L, "foo");

            final UnenhancedDID1Dependent dep1 = new UnenhancedDID1Dependent("Obama", employee1);
            final UnenhancedDID1Dependent dep2 = new UnenhancedDID1Dependent("Michelle", employee1);
            final UnenhancedDID1Dependent dep3 = new UnenhancedDID1Dependent("John", employee2);

            em.persist(dep1);
            em.persist(dep2);
            em.persist(dep3);
            em.persist(employee1);
            em.persist(employee2);
            em.flush();

            // Find with composite IdClass key
            UnenhancedDID1Dependent newDependent =
                    em.find(UnenhancedDID1Dependent.class, new UnenhancedDID1DependentId("Obama", 1L));
            assertNotNull(newDependent, "Should find dependent by IdClass key");
            em.refresh(newDependent);

            // Query
            List depList = em.createQuery(
                            "Select d from UnenhancedDID1Dependent d where d.name='Obama' and d.emp.name='Duke'")
                    .getResultList();
            assertTrue(depList.size() > 0, "Query should return results");

            newDependent = (UnenhancedDID1Dependent) depList.get(0);
            assertSame(dep1, newDependent, "Should be same managed instance");

            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            fail("ex1a test failed with exception: " + e.getMessage());
        } finally {
            em.close();
        }
    }

    /**
     * ex1b: @EmbeddedId + @MapsId, simple parent PK (long).
     * Mirrors TCK core/derivedid/ex1b/Client.DIDTest.
     */
    @Test
    void ex1bEmbeddedIdWithMapsId() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        try {
            final UnenhancedDID1bEmployee employee1 = new UnenhancedDID1bEmployee(1L, "Duke");
            final UnenhancedDID1bEmployee employee2 = new UnenhancedDID1bEmployee(2L, "foo");

            final UnenhancedDID1bDependentId depId1 = new UnenhancedDID1bDependentId("Obama", 1L);
            final UnenhancedDID1bDependentId depId2 = new UnenhancedDID1bDependentId("Michelle", 1L);
            final UnenhancedDID1bDependentId depId3 = new UnenhancedDID1bDependentId("John", 2L);

            final UnenhancedDID1bDependent dep1 = new UnenhancedDID1bDependent(depId1, employee1);
            final UnenhancedDID1bDependent dep2 = new UnenhancedDID1bDependent(depId2, employee1);
            final UnenhancedDID1bDependent dep3 = new UnenhancedDID1bDependent(depId3, employee2);

            em.persist(dep1);
            em.persist(dep2);
            em.persist(dep3);
            em.persist(employee1);
            em.persist(employee2);
            em.flush();

            // Find with EmbeddedId key
            UnenhancedDID1bDependent newDependent = em.find(UnenhancedDID1bDependent.class, depId1);
            assertNotNull(newDependent, "Should find dependent by EmbeddedId key");
            em.refresh(newDependent);

            // Query
            List depList = em.createQuery(
                            "Select d from UnenhancedDID1bDependent d where d.id.name='Obama' and d.emp.name='Duke'")
                    .getResultList();
            assertTrue(depList.size() > 0, "Query should return results");

            newDependent = (UnenhancedDID1bDependent) depList.get(0);
            assertSame(dep1, newDependent, "Should be same managed instance");

            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            fail("ex1b test failed with exception: " + e.getMessage());
        } finally {
            em.close();
        }
    }

    /**
     * ex3a: @IdClass with @Id @ManyToOne, composite parent PK (@EmbeddedId).
     * Mirrors TCK core/derivedid/ex3a/Client.DIDTest.
     */
    @Test
    void ex3aIdClassWithCompositeParentPK() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        try {
            final UnenhancedDID3EmployeeId eId1 = new UnenhancedDID3EmployeeId("Java", "Duke");
            final UnenhancedDID3EmployeeId eId2 = new UnenhancedDID3EmployeeId("C", "foo");

            final UnenhancedDID3Employee employee1 = new UnenhancedDID3Employee(eId1);
            final UnenhancedDID3Employee employee2 = new UnenhancedDID3Employee(eId2);

            final UnenhancedDID3DependentId depId1 = new UnenhancedDID3DependentId("Obama", eId1);
            final UnenhancedDID3DependentId depId2 = new UnenhancedDID3DependentId("Michelle", eId1);
            final UnenhancedDID3DependentId depId3 = new UnenhancedDID3DependentId("John", eId2);

            final UnenhancedDID3Dependent dep1 = new UnenhancedDID3Dependent(depId1, employee1);
            final UnenhancedDID3Dependent dep2 = new UnenhancedDID3Dependent(depId2, employee1);
            final UnenhancedDID3Dependent dep3 = new UnenhancedDID3Dependent(depId3, employee2);

            em.persist(dep1);
            em.persist(dep2);
            em.persist(dep3);
            em.persist(employee1);
            em.persist(employee2);
            em.flush();

            // Find
            UnenhancedDID3Dependent newDependent = em.find(UnenhancedDID3Dependent.class, depId1);
            assertNotNull(newDependent, "Should find dependent by IdClass key");
            em.refresh(newDependent);

            // Query
            List depList = em.createQuery(
                            "Select d from UnenhancedDID3Dependent d where d.name2='Obama' and d.emp.empId.firstName='Java'")
                    .getResultList();
            assertTrue(depList.size() > 0, "Query should return results");

            newDependent = (UnenhancedDID3Dependent) depList.get(0);
            assertSame(dep1, newDependent, "Should be same managed instance");

            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            fail("ex3a test failed with exception: " + e.getMessage());
        } finally {
            em.close();
        }
    }

    /**
     * ex2a: @IdClass with @Id @ManyToOne, composite parent @IdClass.
     * Mirrors TCK core/derivedid/ex2a/Client.DIDTest.
     */
    @Test
    void ex2aIdClassWithCompositeParentIdClass() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        try {
            final UnenhancedDID2aEmployee employee1 = new UnenhancedDID2aEmployee("John", "Duke");
            final UnenhancedDID2aEmployee employee2 = new UnenhancedDID2aEmployee("foo", "bar");

            final UnenhancedDID2aDependent dep1 = new UnenhancedDID2aDependent("Obama", employee1);
            final UnenhancedDID2aDependent dep2 = new UnenhancedDID2aDependent("Michelle", employee1);
            final UnenhancedDID2aDependent dep3 = new UnenhancedDID2aDependent("John", employee2);

            em.persist(dep1);
            em.persist(dep2);
            em.persist(dep3);
            em.persist(employee1);
            em.persist(employee2);
            em.flush();

            // Find with composite IdClass key
            UnenhancedDID2aDependentId depId =
                    new UnenhancedDID2aDependentId("Obama", new UnenhancedDID2aEmployeeId("John", "Duke"));
            UnenhancedDID2aDependent newDependent = em.find(UnenhancedDID2aDependent.class, depId);
            assertNotNull(newDependent, "Should find dependent by IdClass key");
            em.refresh(newDependent);

            // Query
            List depList = em.createQuery("Select d from UnenhancedDID2aDependent d where d.name='Obama'"
                            + " and d.emp.firstName='John'")
                    .getResultList();
            assertTrue(depList.size() > 0, "Query should return results");

            newDependent = (UnenhancedDID2aDependent) depList.get(0);
            assertSame(dep1, newDependent, "Should be same managed instance");

            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            fail("ex2a test failed with exception: " + e.getMessage());
        } finally {
            em.close();
        }
    }

    /**
     * mapsid: @MapsId ManyToOne — same pattern as ex1b.
     * Mirrors TCK core/annotations/mapsid/Client.persistMX1Test1.
     */
    @Test
    void mapsIdPersistMX1() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        try {
            final UnenhancedDID1bEmployee employee1 = new UnenhancedDID1bEmployee(1L, "Duke");
            final UnenhancedDID1bEmployee employee2 = new UnenhancedDID1bEmployee(2L, "foo");

            final UnenhancedDID1bDependent dep1 =
                    new UnenhancedDID1bDependent(new UnenhancedDID1bDependentId("Obama", 1L), employee1);
            final UnenhancedDID1bDependent dep2 =
                    new UnenhancedDID1bDependent(new UnenhancedDID1bDependentId("Michelle", 1L), employee1);
            final UnenhancedDID1bDependent dep3 =
                    new UnenhancedDID1bDependent(new UnenhancedDID1bDependentId("John", 2L), employee2);

            em.persist(dep1);
            em.persist(dep2);
            em.persist(dep3);
            em.persist(employee1);
            em.persist(employee2);
            em.flush();

            // Find
            UnenhancedDID1bDependent newDependent =
                    em.find(UnenhancedDID1bDependent.class, new UnenhancedDID1bDependentId("Obama", 1L));
            assertNotNull(newDependent, "Should find dependent");
            em.refresh(newDependent);

            // Query
            List depList = em.createQuery(
                            "Select d from UnenhancedDID1bDependent d where d.id.name='Obama' and d.emp.name='Duke'")
                    .getResultList();

            UnenhancedDID1bDependent resultDep = null;
            if (depList.size() > 0) {
                resultDep = (UnenhancedDID1bDependent) depList.get(0);
            }

            assertSame(dep1, resultDep, "Should be same managed instance");

            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            fail("mapsid test failed with exception: " + e.getMessage());
        } finally {
            em.close();
        }
    }

    /**
     * Verify that @MapsId FK column uses JPA default FK naming convention
     * (relationship field name + "_" + referenced PK column name) rather than
     * the embedded ID field name.
     *
     * For @MapsId("empPK") on @ManyToOne DID1bEmployee emp, the FK column
     * should be "EMP_ID" (from field "emp" + "_" + PK column "ID"),
     * not "empPK" (the embedded ID field name).
     */
    @Test
    void mapsIdFKColumnNaming() {
        ClassMapping mapping = (ClassMapping) JPAFacadeHelper.getMetaData(emf, UnenhancedDID1bDependent.class);
        assertNotNull(mapping, "Should have mapping for UnenhancedDID1bDependent");

        FieldMapping empField = mapping.getFieldMapping("emp");
        assertNotNull(empField, "Should have 'emp' field mapping");

        ForeignKey fk = empField.getForeignKey();
        assertNotNull(fk, "Should have FK on 'emp' field");

        Column[] fkCols = fk.getColumns();
        assertNotNull(fkCols, "FK should have columns");
        assertEquals(1, fkCols.length, "FK should have 1 column");

        String fkColName = fkCols[0].getIdentifier().getName().toUpperCase(Locale.ROOT);
        assertEquals(
                "EMP_ID",
                fkColName,
                "@MapsId FK column should use default FK naming convention "
                        + "(field_name + '_' + referenced PK column name)");
    }
}
