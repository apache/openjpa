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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityNotFoundException;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.kernel.JDBCFetchConfiguration;
import org.apache.openjpa.jdbc.kernel.JDBCStore;
import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.jdbc.meta.MappingRepository;
import org.apache.openjpa.jdbc.sql.SQLFactoryImpl;
import org.apache.openjpa.jdbc.sql.Select;
import org.apache.openjpa.kernel.OpenJPAStateManager;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.persistence.FetchPlan;
import org.apache.openjpa.persistence.OpenJPAEntityManagerFactorySPI;
import org.apache.openjpa.persistence.OpenJPAEntityManagerSPI;
import org.apache.openjpa.persistence.relations.Customer.CreditRating;
import org.apache.openjpa.persistence.relations.Customer.CustomerKey;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Lazy relations load themselves, so no select of the primary row may be built for them.
 */
class TestLazyLoadSelects extends SQLListenerTestCase {

    private static final CustomerKey CUSTOMER_ID = new CustomerKey("DE", 1);

    private CountingSQLFactory factory;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp(
                CLEAR_TABLES,
                Customer.class,
                CustomerKey.class,
                Order.class,
                TblParent.class,
                TblChild.class,
                TblGrandChild.class,
                PrimarySelectRelation.class,
                "openjpa.jdbc.SQLFactory",
                CountingSQLFactory.class.getName());
        factory = (CountingSQLFactory) ((JDBCConfiguration) emf.getConfiguration()).getSQLFactoryInstance();

        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            em.getTransaction().begin();
            Customer customer = new Customer(CUSTOMER_ID, "customer", CreditRating.GOOD);
            em.persist(customer);
            em.persist(new Order(1, false, customer));
            em.persist(new Order(2, true, customer));

            TblParent parent = new TblParent();
            parent.setParentId(1);
            TblChild child = new TblChild();
            child.setChildId(1);
            child.setTblParent(parent);
            parent.addTblChild(child);
            TblGrandChild grandChild = new TblGrandChild();
            grandChild.setGrandChildId(1);
            grandChild.setTblChild(child);
            child.addTblGrandChild(grandChild);
            em.persist(parent);
            em.persist(new PrimarySelectRelation(1, parent));
            em.getTransaction().commit();
        }
    }

    @Test
    void lazyCollectionOfVersionedEntity() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            Customer customer = em.find(Customer.class, CUSTOMER_ID);
            resetCounts();

            assertEquals(2, customer.getOrders().size());
            assertOnlyExecutedSelects(1);
        }
    }

    @Test
    void lazyCollectionOfUnversionedEntity() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            TblParent parent = em.find(TblParent.class, 1);
            em.getFetchPlan().removeFetchGroup(FetchPlan.GROUP_DEFAULT);
            resetCounts();

            assertEquals(1, parent.getTblChildren().size());
            assertOnlyExecutedSelects(1);
        }
    }

    @Test
    void lazyToOne() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            TblGrandChild grandChild = em.find(TblGrandChild.class, 1);
            em.getFetchPlan().removeFetchGroup(FetchPlan.GROUP_DEFAULT);
            resetCounts();

            assertEquals(1, grandChild.getTblChild().getChildId());
            assertOnlyExecutedSelects(1);
        }
    }

    @Test
    void lazyCollectionOfDeletedRow() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            Customer customer = em.find(Customer.class, CUSTOMER_ID);
            try (OpenJPAEntityManagerSPI other = emf.createEntityManager()) {
                other.getTransaction().begin();
                other.remove(other.find(Customer.class, CUSTOMER_ID));
                other.getTransaction().commit();
            }
            resetCounts();

            // the load does not check that the row of the owner still exists
            assertTrue(customer.getOrders().isEmpty());
            assertOnlyExecutedSelects(1);
        }
    }

    @Test
    void lazyCollectionWithoutLoadedVersion() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            em.getFetchPlan().removeFetchGroup(FetchPlan.GROUP_DEFAULT);
            Customer customer = em.getReference(Customer.class, CUSTOMER_ID);
            Customer missing = em.getReference(Customer.class, new CustomerKey("DE", 2));

            assertEquals(2, customer.getOrders().size());
            assertEquals(1L, em.getVersion(customer));
            assertThrows(EntityNotFoundException.class, missing::getOrders);
        }
    }

    @Test
    void lazyBasicFieldLoadedWithCollection() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            Customer customer = em.find(Customer.class, CUSTOMER_ID);
            em.getFetchPlan().addField(Customer.class, "name").addField(Customer.class, "orders");
            em.find(Customer.class, CUSTOMER_ID);
            resetSQL();

            assertEquals("customer", customer.getName());
            assertEquals(2, customer.getOrders().size());
            assertEquals(0, getSQLCount());
        }
    }

    @Test
    void strategyThatNeedsThePrimarySelect() {
        try (OpenJPAEntityManagerSPI em = emf.createEntityManager()) {
            PrimarySelectRelation relation = em.find(PrimarySelectRelation.class, 1);
            resetCounts();

            assertEquals(1, relation.getParent().getParentId());
            assertEquals(2, getSQLCount(), () -> toString(sql));
        }
    }

    @Test
    void customFieldMappingIsAskedForThePrimarySelect() {
        try (OpenJPAEntityManagerFactorySPI custom = createEMF(
                        Customer.class,
                        CustomerKey.class,
                        Order.class,
                        "openjpa.jdbc.EagerFetchMode",
                        "none",
                        "openjpa.MetaDataRepository",
                        CustomMappingRepository.class.getName());
                OpenJPAEntityManagerSPI em = custom.createEntityManager()) {
            Customer customer = em.find(Customer.class, CUSTOMER_ID);
            CustomFieldMapping orders = assertInstanceOf(
                    CustomFieldMapping.class,
                    ((JDBCConfiguration) custom.getConfiguration())
                            .getMappingRepositoryInstance()
                            .getMapping(Customer.class, null, true)
                            .getFieldMapping("orders"));
            orders.selects = 0;

            assertEquals(2, customer.getOrders().size());
            assertEquals(1, orders.selects);
        }
    }

    private void resetCounts() {
        resetSQL();
        factory.selects = 0;
    }

    private void assertOnlyExecutedSelects(int expected) {
        assertEquals(expected, getSQLCount(), () -> toString(sql));
        assertEquals(expected, factory.selects, "built selects");
    }

    /**
     * Counts the selects that are built.
     */
    public static class CountingSQLFactory extends SQLFactoryImpl {

        private int selects;

        @Override
        public Select newSelect() {
            selects++;
            return super.newSelect();
        }
    }

    /**
     * Creates field mappings that override a method of the field strategy.
     */
    public static class CustomMappingRepository extends MappingRepository {

        private static final long serialVersionUID = 1L;

        @Override
        protected FieldMetaData newFieldMetaData(String name, Class<?> type, ClassMetaData owner) {
            return new CustomFieldMapping(name, type, (ClassMapping) owner);
        }
    }

    /**
     * Counts how often it is asked to take part in a select.
     */
    public static class CustomFieldMapping extends FieldMapping {

        private static final long serialVersionUID = 1L;

        private int selects;

        public CustomFieldMapping(String name, Class<?> type, ClassMapping owner) {
            super(name, type, owner);
        }

        @Override
        public int select(
                Select sel, OpenJPAStateManager sm, JDBCStore store, JDBCFetchConfiguration fetch, int eagerMode) {
            selects++;
            return super.select(sel, sm, store, fetch, eagerMode);
        }
    }
}
