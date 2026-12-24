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
package org.apache.openjpa.persistence.enhance.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.persistence.JPAFacadeHelper;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * With {@code @MapsId("empPK")} on a {@code @ManyToOne}, the {@code empPK}
 * attribute of the {@code @EmbeddedId} is mapped by the join column of the
 * relationship, which defaults to {@code EMP_ID} (spec 2.4.1.3 Example 1,
 * case (b)), and not by a column named after the attribute.
 */
class TestMapsIdJoinColumn extends SQLListenerTestCase {

    @BeforeEach
    public void setUp() {
        // the dependents come before their parent, so that they are mapped first
        setUp(
                DROP_TABLES,
                MapsIdJoinColEmployee.class,
                MapsIdJoinColDependent.class,
                MapsIdJoinColDependentId.class,
                MapsIdJoinColAide.class,
                MapsIdJoinColCar.class,
                MapsIdJoinColBoss.class,
                MapsIdJoinColBossDepId.class,
                MapsIdJoinColCompDependent.class,
                MapsIdJoinColCompDependentId.class,
                MapsIdJoinColCompEmployee.class,
                MapsIdJoinColCompEmployeeId.class);
    }

    @Test
    void idAttributeIsMappedByDefaultJoinColumn() {
        Table table = getMapping(MapsIdJoinColDependent.class).getTable();
        assertEquals(Set.of("EMP_ID", "NAME"), names(table.getColumns()));
        assertEquals(Set.of("EMP_ID", "NAME"), names(table.getPrimaryKey().getColumns()));
        assertEquals(
                Set.of("EMP_ID"),
                names(getMapping(MapsIdJoinColDependent.class)
                        .getFieldMapping("emp")
                        .getColumns()));
    }

    @Test
    void persistFindAndQueryThroughJoinColumn() {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapsIdJoinColEmployee emp = new MapsIdJoinColEmployee(7, "Duke");
            em.persist(emp);
            em.persist(new MapsIdJoinColDependent(new MapsIdJoinColDependentId("Obama", 7), emp));
            em.persist(new MapsIdJoinColDependent(new MapsIdJoinColDependentId("Michelle", 7), emp));
            resetSQL();
            em.getTransaction().commit();
        }
        List<String> inserts = sql.stream()
                .map(s -> s.toUpperCase(Locale.ROOT))
                .filter(s -> s.startsWith("INSERT INTO MIJC_DEP"))
                .toList();
        // one statement if the dictionary batches the inserts, as on Oracle and DB2;
        // the queries below check that both rows are stored
        assertFalse(inserts.isEmpty(), sql.toString());
        for (String insert : inserts) {
            assertTrue(insert.contains("EMP_ID"), insert);
            assertFalse(insert.contains("EMPPK"), insert);
        }

        try (EntityManager em = emf.createEntityManager()) {
            MapsIdJoinColDependent dep =
                    em.find(MapsIdJoinColDependent.class, new MapsIdJoinColDependentId("Obama", 7));
            assertNotNull(dep);
            assertEquals(7, dep.getId().getEmpPK());
            assertEquals("Duke", dep.getEmp().getEmpName());

            List<MapsIdJoinColDependent> byIdAttribute = em.createQuery("""
                SELECT d FROM MapsIdJoinColDependent d WHERE d.id.empPK = :emp ORDER BY d.id.name
                """, MapsIdJoinColDependent.class)
                    .setParameter("emp", 7L)
                    .getResultList();
            assertEquals(
                    List.of("Michelle", "Obama"),
                    byIdAttribute.stream().map(d -> d.getId().getName()).toList());

            List<MapsIdJoinColDependent> byRelation =
                    em.createQuery("""
                SELECT d FROM MapsIdJoinColDependent d WHERE d.emp.empName = 'Duke'
                """, MapsIdJoinColDependent.class).getResultList();
            assertEquals(2, byRelation.size());
        }
    }

    @Test
    void parentWithInverseRelationshipsToTwoDependents() {
        for (Class<?> dependent : List.of(MapsIdJoinColAide.class, MapsIdJoinColCar.class)) {
            ClassMapping mapping = getMapping(dependent);
            assertEquals(
                    Set.of("BOSS_BOSS_NO", "NAME"), names(mapping.getTable().getColumns()), dependent.getName());
            assertEquals(
                    Set.of("BOSS_BOSS_NO", "NAME"),
                    names(mapping.getTable().getPrimaryKey().getColumns()),
                    dependent.getName());
            assertEquals(
                    Set.of("BOSS_BOSS_NO"),
                    names(mapping.getFieldMapping("boss").getColumns()),
                    dependent.getName());
        }

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapsIdJoinColBoss boss = new MapsIdJoinColBoss(3, "Duke");
            em.persist(boss);
            em.persist(new MapsIdJoinColAide(new MapsIdJoinColBossDepId("Ann", 3), boss));
            em.persist(new MapsIdJoinColAide(new MapsIdJoinColBossDepId("Bob", 3), boss));
            em.persist(new MapsIdJoinColCar(new MapsIdJoinColBossDepId("Beetle", 3), boss));
            em.getTransaction().commit();
        }

        try (EntityManager em = emf.createEntityManager()) {
            MapsIdJoinColBoss boss = em.find(MapsIdJoinColBoss.class, 3L);
            assertNotNull(boss);
            assertEquals(
                    Set.of("Ann", "Bob"),
                    boss.getAides().stream().map(a -> a.getId().getName()).collect(Collectors.toSet()));
            assertNotNull(boss.getCar());
            assertEquals("Beetle", boss.getCar().getId().getName());

            MapsIdJoinColCar car = em.find(MapsIdJoinColCar.class, new MapsIdJoinColBossDepId("Beetle", 3));
            assertNotNull(car);
            assertEquals("Duke", car.getBoss().getBossName());

            List<MapsIdJoinColAide> aides = em.createQuery("""
                SELECT a FROM MapsIdJoinColAide a WHERE a.id.bossKey = :boss ORDER BY a.id.name
                """, MapsIdJoinColAide.class)
                    .setParameter("boss", 3L)
                    .getResultList();
            assertEquals(
                    List.of("Ann", "Bob"),
                    aides.stream().map(a -> a.getId().getName()).toList());
        }
    }

    @Test
    void compositeParentIdIsMappedByDefaultJoinColumns() {
        ClassMapping mapping = getMapping(MapsIdJoinColCompDependent.class);
        assertEquals(
                Set.of("EMP_FN", "EMP_LASTNAME", "NAME"),
                names(mapping.getTable().getColumns()));
        assertEquals(
                Set.of("EMP_FN", "EMP_LASTNAME", "NAME"),
                names(mapping.getTable().getPrimaryKey().getColumns()));
        assertEquals(
                Set.of("EMP_FN", "EMP_LASTNAME"),
                names(mapping.getFieldMapping("emp").getColumns()));

        MapsIdJoinColCompEmployeeId empId = new MapsIdJoinColCompEmployeeId("James", "Gosling");
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            MapsIdJoinColCompEmployee emp = new MapsIdJoinColCompEmployee(empId, "Duke");
            em.persist(emp);
            em.persist(new MapsIdJoinColCompDependent(new MapsIdJoinColCompDependentId("Kid", empId), emp));
            em.getTransaction().commit();
        }

        try (EntityManager em = emf.createEntityManager()) {
            MapsIdJoinColCompDependent dep =
                    em.find(MapsIdJoinColCompDependent.class, new MapsIdJoinColCompDependentId("Kid", empId));
            assertNotNull(dep);
            assertEquals("Duke", dep.getEmp().getEmpName());

            List<MapsIdJoinColCompDependent> byIdAttribute =
                    em.createQuery("""
                SELECT d FROM MapsIdJoinColCompDependent d WHERE d.id.empPK.lastName = 'Gosling'
                """, MapsIdJoinColCompDependent.class).getResultList();
            assertEquals(1, byIdAttribute.size());
        }
    }

    @Test
    void compatibilityOptionKeepsColumnNamedAfterIdAttribute() {
        try (EntityManagerFactory legacy = createEMF(
                DROP_TABLES,
                MapsIdJoinColLegacyEmployee.class,
                MapsIdJoinColLegacyDependent.class,
                MapsIdJoinColDependentId.class,
                "openjpa.Compatibility",
                "MapsIdColumnsNamedAfterIdAttribute=true")) {
            ClassMapping mapping =
                    (ClassMapping) JPAFacadeHelper.getMetaData(legacy, MapsIdJoinColLegacyDependent.class);
            Table table = mapping.getTable();
            assertEquals(Set.of("EMPPK", "NAME"), names(table.getColumns()));
            assertEquals(Set.of("EMPPK", "NAME"), names(table.getPrimaryKey().getColumns()));

            try (EntityManager em = legacy.createEntityManager()) {
                em.getTransaction().begin();
                MapsIdJoinColLegacyEmployee emp = new MapsIdJoinColLegacyEmployee(8, "Duke");
                em.persist(emp);
                em.persist(new MapsIdJoinColLegacyDependent(new MapsIdJoinColDependentId("John", 8), emp));
                em.getTransaction().commit();
            }
            try (EntityManager em = legacy.createEntityManager()) {
                MapsIdJoinColLegacyDependent dep =
                        em.find(MapsIdJoinColLegacyDependent.class, new MapsIdJoinColDependentId("John", 8));
                assertNotNull(dep);
                assertEquals("Duke", dep.getEmp().getEmpName());
            }
        }
    }

    private static Set<String> names(Column[] columns) {
        Set<String> names = new TreeSet<>();
        Arrays.stream(columns)
                .map(c -> c.getIdentifier().getName().toUpperCase(Locale.ROOT))
                .forEach(names::add);
        return names;
    }
}
