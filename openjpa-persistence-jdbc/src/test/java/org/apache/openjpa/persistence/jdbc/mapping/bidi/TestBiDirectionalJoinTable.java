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
package org.apache.openjpa.persistence.jdbc.mapping.bidi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.OracleDictionary;
import org.apache.openjpa.persistence.test.SQLListenerTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests basic persistence operations on bi-directional mapping that uses a
 * JoinTable.
 *
 * Originally reported as an error which shows that
 * a) rows in join table get repeated insert as bi-directional mapping is
 *    essentially modeled as two uni-directional mapping
 * b) update/delete fails with OptimisticExecption because of repeated operation
 *    on the join table row
 *
 * Further details available at
 * <A HREF="https://issues.apache.org/jira/browse/OPENJPA-692">OPENJPA-692</A>
 * and <A HREF="http://n2.nabble.com/bidirectional-one-to-many-relationship-with
 * -join-table-tc678479.html">Nabble posts</A>
 *
 * @author Pinaki Poddar
 *
 */
class TestBiDirectionalJoinTable extends SQLListenerTestCase {
    private static long SSN = 123456789;
    private static String[] PHONES = {"+1-23-456", "+2-34-567", "+3-45-678"};
    private static int ADDRESS_COUNT = PHONES.length;
    private static String[] CITIS = {"Berlin", "Paris", "Rome"};
    private static int[] ZIPS = {123456, 234567, 345678};

    @BeforeEach
    public void setUp() {
        super.setUp(CLEAR_TABLES, Person.class, Address.class);
        createData(SSN);
        sql.clear();
    }

    @Test
    void persist() {
        EntityManager em = emf.createEntityManager();
        Person person = em.find(Person.class, SSN);
        assertNotNull(person);

        assertEquals(ADDRESS_COUNT, person.getAddresses().size());
    }

    @Test
    void query() {
        EntityManager em = emf.createEntityManager();
        String jpql = "select distinct a.city from Person as p, in(p.addresses) a";
        Query query = em.createQuery(jpql);
        assertEquals(ADDRESS_COUNT, query.getResultList().size());
    }

    @Test
    void update() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        Person person = em.find(Person.class, SSN);
        Address newAddress = new Address();
        newAddress.setPhone("+4-56-789");
        newAddress.setCity("San Francisco");
        person.addAddress(newAddress);
        person.setName("Frank");
        em.merge(person);
        em.getTransaction().commit();

        em = emf.createEntityManager();
        Person updated = em.find(Person.class, SSN);
        assertEquals("Frank", updated.getName());
        assertEquals(ADDRESS_COUNT + 1, updated.getAddresses().size());
    }

    @Test
    void remove() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        Person person = em.find(Person.class, SSN);
        em.remove(person);
        em.getTransaction().commit();

        assertEquals(0, count(Person.class));
        assertEquals(0, count(Address.class));
        assertSQL("DELETE FROM .*J_PERSON_ADDRESSES .*");
    }

    @Test
    void singleDelete() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        String jpql = "delete from Person p where p.ssn=:ssn";
        em.createQuery(jpql).setParameter("ssn", SSN).executeUpdate();
        em.getTransaction().commit();

        assertEquals(0, count(Person.class));
        // JPA 3.2 spec section 4.10: bulk DELETE does not cascade
        assertEquals(ADDRESS_COUNT, count(Address.class));
        // but the rows of the join table pointing at the deleted person are
        // removed by the primary keys the criteria were evaluated into
        assertSQL("DELETE FROM .*J_PERSON_ADDRESSES WHERE .*IN \\(.*");
        assertSQL("DELETE FROM .*J_PERSON WHERE .*IN \\(.*");
    }

    @Test
    void bulkDelete() {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();
        String jpql = "delete from Person p";
        em.createQuery(jpql).executeUpdate();
        em.getTransaction().commit();

        assertEquals(0, count(Person.class));
        // JPA 3.2 spec section 4.10: bulk DELETE does not cascade
        assertEquals(ADDRESS_COUNT, count(Address.class));
        // the delete carries no criteria, so every row of the join table
        // belongs to a deleted person and it is emptied outright
        assertNotSQL("SELECT DISTINCT .*FROM .*J_PERSON.*");
        assertSQL("DELETE( t[0-9]+)? FROM .*J_PERSON_ADDRESSES( t[0-9]+)?");
        assertSQL("DELETE( t[0-9]+)? FROM .*J_PERSON( t[0-9]+)?");
    }

    @Test
    void breakingRelationCausesDeleteFromJoinTable() {
        EntityManager em = emf.createEntityManager();
        Person person = em.find(Person.class, SSN);
        em.getTransaction().begin();
        Set<Address> addresses = person.getAddresses();
        assertFalse(addresses.isEmpty());
        Address address = addresses.iterator().next();
        addresses.remove(address);
        address.setPerson(null);
        em.getTransaction().commit();

        assertSQL("DELETE FROM .*J_PERSON_ADDRESSES .*");
    }

    /**
     * Create a Person with given SSN and fixed number of addresses.
     *
     * @param ssn
     */
    void createData(long ssn) {
        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        sql.clear();
        Person person = new Person();
        person.setSsn(SSN);
        person.setName("Pinaki");
        for (int i = 0; i < PHONES.length; i++) {
            Address address = new Address();
            address.setPhone(PHONES[i]);
            address.setCity(CITIS[i]);
            address.setZip(ZIPS[i]);
            person.addAddress(address);
        }
        em.persist(person);
        em.getTransaction().commit();
        DBDictionary dict = getDbDictionary(emf);
        int size = sql.size();
        if (dict instanceof OracleDictionary) {
            // Oracle uses prepared statements with multiple inserts or deletes, so the number
            // of SQL statements is either 3 or 4, depending on the order of execution
            assertTrue(size == 3 || size == 4, "Should be 3 or 4");
        } else {
            int expected = 1 + 2 * ADDRESS_COUNT;
            assertEquals(expected, size);
        }
    }
}
