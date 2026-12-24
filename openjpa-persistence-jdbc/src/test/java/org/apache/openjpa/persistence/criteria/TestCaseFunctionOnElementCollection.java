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
package org.apache.openjpa.persistence.criteria;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.MapJoin;
import jakarta.persistence.criteria.Root;

import org.apache.openjpa.persistence.embed.Item1;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests LOWER and UPPER of the elements of an element collection of strings
 * and of the keys and values of an element collection map of strings, whose
 * columns are on the collection table and not on the field itself.
 */
class TestCaseFunctionOnElementCollection extends CriteriaTest {

    @Override
    protected Class<?>[] getDomainClasses() {
        Class<?>[] classes = Arrays.copyOf(CLASSES, CLASSES.length + 1);
        classes[CLASSES.length] = Item1.class;
        return classes;
    }

    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        deleteData();
        createData();
    }

    @AfterEach
    public void tearDown() throws Exception {
        deleteData();
        super.tearDown();
    }

    private void createData() {
        em.getTransaction().begin();
        Person p1 = new Person("Albert");
        p1.setNickNames(new HashSet<>(Set.of("Einstein", "Al")));
        Person p2 = new Person("Isaac");
        p2.setNickNames(new HashSet<>(Set.of("Newton")));
        em.persist(p1);
        em.persist(p2);
        Item1 item = new Item1();
        item.setId(1);
        item.addImage("Front", "front.png");
        item.addImage("Back", "back.png");
        em.persist(item);
        em.getTransaction().commit();
        em.clear();
    }

    private void deleteData() {
        em.getTransaction().begin();
        for (Person p : em.createQuery("select p from Person p", Person.class).getResultList()) {
            em.remove(p);
        }
        for (Item1 i : em.createQuery("select i from Item1 i", Item1.class).getResultList()) {
            em.remove(i);
        }
        em.getTransaction().commit();
        em.clear();
    }

    @Test
    void lowerOfJoinedElementInCriteria() {
        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<Person> p = cq.from(Person.class);
        Join<Person, String> n = p.join("nickNames");
        cq.select(p.get("name")).where(cb.like(cb.lower(n), cb.literal("%stein%")));

        assertEquals(List.of("Albert"), em.createQuery(cq).getResultList());
    }

    @Test
    void upperOfJoinedElementInCriteria() {
        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<Person> p = cq.from(Person.class);
        Join<Person, String> n = p.join("nickNames");
        cq.select(p.get("name")).where(cb.equal(cb.upper(n), "NEWTON"));

        assertEquals(List.of("Isaac"), em.createQuery(cq).getResultList());
    }

    @Test
    void lowerOfElementCollectionPathInCriteria() {
        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<Person> p = cq.from(Person.class);
        cq.select(p.get("name")).where(cb.equal(cb.lower(p.get("nickNames")), "einstein"));

        assertEquals(List.of("Albert"), em.createQuery(cq).getResultList());
    }

    @Test
    void upperOfElementCollectionPathInCriteria() {
        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<Person> p = cq.from(Person.class);
        cq.select(p.get("name")).where(cb.equal(cb.upper(p.get("nickNames")), "NEWTON"));

        assertEquals(List.of("Isaac"), em.createQuery(cq).getResultList());
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "select p.name from Person p join p.nickNames n where lower(n) like '%stein%' | Albert",
                "select p.name from Person p join p.nickNames n where upper(n) = 'NEWTON' | Isaac",
                "select lower(n) from Person p join p.nickNames n where p.name = 'Isaac' | newton",
                "select upper(VALUE(m)) from Item1 i join i.images m where lower(KEY(m)) = 'front' | FRONT.PNG",
                "select lower(KEY(m)) from Item1 i join i.images m where upper(VALUE(m)) = 'BACK.PNG' | back",
                "select upper(m) from Item1 i join i.images m where lower(m) like 'back%' | BACK.PNG"
            })
    void lowerAndUpperOfElementInJPQL(String jpql, String expected) {
        assertEquals(List.of(expected), em.createQuery(jpql, String.class).getResultList());
    }

    @Test
    void lowerOfMapKeyAndUpperOfMapValueInCriteria() {
        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<Item1> i = cq.from(Item1.class);
        MapJoin<Item1, String, String> m = i.joinMap("images");
        cq.select(cb.upper(m.value())).where(cb.equal(cb.lower(m.key()), "front"));

        assertEquals(List.of("FRONT.PNG"), em.createQuery(cq).getResultList());
    }

    @Test
    void upperOfMapKeyAndLowerOfMapValueInCriteria() {
        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<Item1> i = cq.from(Item1.class);
        MapJoin<Item1, String, String> m = i.joinMap("images");
        cq.select(cb.upper(m.key())).where(cb.like(cb.lower(m.value()), "back%"));

        assertEquals(List.of("BACK"), em.createQuery(cq).getResultList());
    }
}
