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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.MetaDataRepository;
import org.apache.openjpa.meta.SequenceMetaData;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.sequence.pkggen.PkgOwnGenEntity;
import org.apache.openjpa.persistence.sequence.pkggen.PkgSeqGenEntity;
import org.apache.openjpa.persistence.sequence.pkggen.PkgTableGenEntity;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Generator name defaulting of Jakarta Persistence 3.2: a
 * <code>@SequenceGenerator</code> or <code>@TableGenerator</code> without a
 * name on an entity or its id is named after the entity, a
 * <code>@GeneratedValue</code> without generator uses the generator named
 * after the entity, and an unnamed generator on a package is the recipe for
 * the default generator of the entities in the package. A generator that
 * declares the entity name as its name is only used with the compatibility
 * option <code>UseGeneratorNamedAfterEntity</code>.
 *
 * @see <a href="https://issues.apache.org/jira/browse/OPENJPA-3149">OPENJPA-3149</a>
 */
class TestGeneratorNameDefaulting extends SingleEMFTestCase {

    private static final Object[] TYPES = {
        UnnamedSeqGenEntity.class,
        UnnamedTableGenEntity.class,
        ClassUnnamedSeqGenEntity.class,
        ClassUnnamedTableGenEntity.class,
        EntityNamedSeqGenEntity.class,
        GeneratedIdBase.class,
        InheritedIdSeqGenEntity.class,
        CrossTargetEntity.class,
        CrossDeclarerEntity.class,
        PkgSeqGenEntity.class,
        PkgTableGenEntity.class,
        PkgOwnGenEntity.class,
    };

    @BeforeEach
    public void setUp() {
        setUp(withTypes(CLEAR_TABLES));
    }

    @Test
    void unnamedSequenceGeneratorIsNamedAfterTheEntity() {
        assertDefaultGenerator(
                emf,
                UnnamedSeqGenEntity.class,
                UnnamedSeqGenEntity.ENTITY,
                UnnamedSeqGenEntity::new,
                UnnamedSeqGenEntity::getId,
                UnnamedSeqGenEntity.INITIAL);
    }

    @Test
    void unnamedTableGeneratorIsNamedAfterTheEntity() {
        assertDefaultGenerator(
                emf,
                UnnamedTableGenEntity.class,
                UnnamedTableGenEntity.ENTITY,
                UnnamedTableGenEntity::new,
                UnnamedTableGenEntity::getId,
                UnnamedTableGenEntity.INITIAL);
    }

    @Test
    void unnamedClassSequenceGeneratorIsNamedAfterTheEntity() {
        assertDefaultGenerator(
                emf,
                ClassUnnamedSeqGenEntity.class,
                ClassUnnamedSeqGenEntity.ENTITY,
                ClassUnnamedSeqGenEntity::new,
                ClassUnnamedSeqGenEntity::getId,
                ClassUnnamedSeqGenEntity.INITIAL);
    }

    @Test
    void unnamedClassTableGeneratorIsNamedAfterTheEntity() {
        assertDefaultGenerator(
                emf,
                ClassUnnamedTableGenEntity.class,
                ClassUnnamedTableGenEntity.ENTITY,
                ClassUnnamedTableGenEntity::new,
                ClassUnnamedTableGenEntity::getId,
                ClassUnnamedTableGenEntity.INITIAL);
    }

    @Test
    void inheritedIdUsesTheUnnamedGeneratorOfTheEntity() {
        assertDefaultGenerator(
                emf,
                InheritedIdSeqGenEntity.class,
                InheritedIdSeqGenEntity.ENTITY,
                InheritedIdSeqGenEntity::new,
                InheritedIdSeqGenEntity::getId,
                InheritedIdSeqGenEntity.INITIAL);
    }

    @Test
    void unnamedPackageSequenceGeneratorIsTheDefault() {
        assertDefaultGenerator(
                emf,
                PkgSeqGenEntity.class,
                PkgSeqGenEntity.ENTITY,
                PkgSeqGenEntity::new,
                PkgSeqGenEntity::getId,
                PkgSeqGenEntity.INITIAL);
    }

    @Test
    void unnamedPackageTableGeneratorIsTheDefault() {
        assertDefaultGenerator(
                emf,
                PkgTableGenEntity.class,
                PkgTableGenEntity.ENTITY,
                PkgTableGenEntity::new,
                PkgTableGenEntity::getId,
                PkgTableGenEntity.INITIAL);
    }

    @Test
    void generatorOfTheEntityWinsOverThePackageGenerator() {
        assertDefaultGenerator(
                emf,
                PkgOwnGenEntity.class,
                PkgOwnGenEntity.ENTITY,
                PkgOwnGenEntity::new,
                PkgOwnGenEntity::getId,
                PkgOwnGenEntity.INITIAL);
    }

    @Test
    void generatorNamedAfterTheEntityIsNotUsedByDefault() {
        assertSystemSequence(EntityNamedSeqGenEntity.class);
        assertSystemSequence(CrossTargetEntity.class);
    }

    @Test
    void generatorNamedAfterTheEntityIsUsedWithCompatibilityOption() {
        try (OpenJPAEntityManagerFactorySPI other =
                createEMF(withTypes("openjpa.Compatibility", "UseGeneratorNamedAfterEntity=true"))) {
            assertDefaultGenerator(
                    other,
                    EntityNamedSeqGenEntity.class,
                    EntityNamedSeqGenEntity.ENTITY,
                    EntityNamedSeqGenEntity::new,
                    EntityNamedSeqGenEntity::getId,
                    EntityNamedSeqGenEntity.INITIAL);
            // declared on another entity
            assertDefaultGenerator(
                    other,
                    CrossTargetEntity.class,
                    CrossTargetEntity.ENTITY,
                    CrossTargetEntity::new,
                    CrossTargetEntity::getId,
                    CrossTargetEntity.INITIAL);
            // unnamed generators are used as without the option
            assertDefaultGenerator(
                    other,
                    UnnamedSeqGenEntity.class,
                    UnnamedSeqGenEntity.ENTITY,
                    UnnamedSeqGenEntity::new,
                    UnnamedSeqGenEntity::getId,
                    UnnamedSeqGenEntity.INITIAL);
        }
    }

    /**
     * The entity types of the test followed by the given properties.
     */
    private static Object[] withTypes(Object... props) {
        Object[] all = Arrays.copyOf(TYPES, TYPES.length + props.length);
        System.arraycopy(props, 0, all, TYPES.length, props.length);
        return all;
    }

    /**
     * Assert that the id of the given type is generated by the generator
     * named after the entity, which starts at the given initial value.
     */
    private static <T> void assertDefaultGenerator(
            OpenJPAEntityManagerFactorySPI factory,
            Class<T> type,
            String entityName,
            Supplier<T> creator,
            ToLongFunction<T> id,
            int initial) {
        MetaDataRepository repos = factory.getConfiguration().getMetaDataRepositoryInstance();
        ClassMetaData meta = repos.getMetaData(type, null, true);
        assertEquals(entityName, meta.getPrimaryKeyFields()[0].getValueSequenceName());
        assertEquals(
                entityName,
                meta.getPrimaryKeyFields()[0].getValueSequenceMetaData().getName());
        assertNotNull(repos.getSequenceMetaData(entityName, null, false));

        T entity = creator.get();
        try (EntityManager em = factory.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(entity);
            em.getTransaction().commit();
        }
        assertTrue(
                id.applyAsLong(entity) >= initial,
                "id " + id.applyAsLong(entity) + " is below the initial value " + initial + " of the generator "
                        + entityName);
    }

    /**
     * Assert that the id of the given type is generated by the system
     * sequence.
     */
    private void assertSystemSequence(Class<?> type) {
        MetaDataRepository repos = emf.getConfiguration().getMetaDataRepositoryInstance();
        ClassMetaData meta = repos.getMetaData(type, null, true);
        assertEquals(SequenceMetaData.NAME_SYSTEM, meta.getPrimaryKeyFields()[0].getValueSequenceName());
    }
}
