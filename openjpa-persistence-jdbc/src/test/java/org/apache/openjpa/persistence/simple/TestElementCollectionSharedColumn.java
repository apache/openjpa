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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.apache.openjpa.persistence.simple.SharedColumnModel.CalendarDateMap;
import org.apache.openjpa.persistence.simple.SharedColumnModel.CalendarList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.CodeConverter;
import org.apache.openjpa.persistence.simple.SharedColumnModel.CodeList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.DateCalendarMap;
import org.apache.openjpa.persistence.simple.SharedColumnModel.DateList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.DateTimeList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.EnumList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.Holder;
import org.apache.openjpa.persistence.simple.SharedColumnModel.IntegerDate;
import org.apache.openjpa.persistence.simple.SharedColumnModel.IntegerDateList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.IntegerKeyMap;
import org.apache.openjpa.persistence.simple.SharedColumnModel.IntegerList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.IntegerValueMap;
import org.apache.openjpa.persistence.simple.SharedColumnModel.LocalDateList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.LongCalendar;
import org.apache.openjpa.persistence.simple.SharedColumnModel.LongCalendarList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.LongKeyMap;
import org.apache.openjpa.persistence.simple.SharedColumnModel.LongList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.LongValueMap;
import org.apache.openjpa.persistence.simple.SharedColumnModel.SqlDateList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.StringEnumList;
import org.apache.openjpa.persistence.simple.SharedColumnModel.TimestampList;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that the elements, keys and values of a collection table have the
 * declared type if another entity maps the same column with a different Java
 * type. The entities are mapped on first use, so every pair of entities is
 * tested in both orders with a new factory.
 */
class TestElementCollectionSharedColumn extends SingleEMFTestCase {

    private static final Calendar CALENDAR = new GregorianCalendar(2000, Calendar.FEBRUARY, 14);
    private static final Date DATE = CALENDAR.getTime();

    @Override
    @BeforeEach
    public void setUp() {
        // every test creates its own factory
    }

    @Test
    void dateAfterCalendar() {
        persist(new DateList(1, DATE), new CalendarList(2, CALENDAR));
        assertElements(DateList.class, 1, Date.class, DATE);
        assertElements(CalendarList.class, 2, Calendar.class, CALENDAR);
    }

    @Test
    void calendarAfterDate() {
        persist(new CalendarList(2, CALENDAR), new DateList(1, DATE));
        assertElements(CalendarList.class, 2, Calendar.class, CALENDAR);
        assertElements(DateList.class, 1, Date.class, DATE);
    }

    @Test
    void dateAfterSqlDate() {
        persist(new DateList(1, DATE), new SqlDateList(2, new java.sql.Date(DATE.getTime())));
        assertElements(DateList.class, 1, Date.class, DATE);
        assertElements(SqlDateList.class, 2, java.sql.Date.class, new java.sql.Date(DATE.getTime()));
    }

    @Test
    void sqlDateAfterCalendar() {
        persist(new SqlDateList(1, new java.sql.Date(DATE.getTime())), new CalendarList(2, CALENDAR));
        assertElements(SqlDateList.class, 1, java.sql.Date.class, new java.sql.Date(DATE.getTime()));
        assertElements(CalendarList.class, 2, Calendar.class, CALENDAR);
    }

    @Test
    void dateAfterLocalDate() {
        persist(new DateList(1, DATE), new LocalDateList(2, LocalDate.of(2000, 2, 14)));
        assertElements(DateList.class, 1, Date.class, DATE);
        assertElements(LocalDateList.class, 2, LocalDate.class, LocalDate.of(2000, 2, 14));
    }

    @Test
    void localDateAfterDate() {
        persist(new LocalDateList(2, LocalDate.of(2000, 2, 14)), new DateList(1, DATE));
        assertElements(LocalDateList.class, 2, LocalDate.class, LocalDate.of(2000, 2, 14));
        assertElements(DateList.class, 1, Date.class, DATE);
    }

    @Test
    void timestampAfterDate() {
        Timestamp timestamp = Timestamp.valueOf("2000-02-14 10:11:12");
        persist(new TimestampList(1, timestamp), new DateTimeList(2, new Date(timestamp.getTime())));
        assertElements(TimestampList.class, 1, Timestamp.class, timestamp);
        assertElements(DateTimeList.class, 2, Date.class, new Date(timestamp.getTime()));
    }

    @Test
    void integerAfterLong() {
        persist(new IntegerList(1, 42, null), new LongList(2, 43L, null));
        assertElements(IntegerList.class, 1, Integer.class, 42, null);
        assertElements(LongList.class, 2, Long.class, 43L, null);
    }

    @Test
    void longAfterInteger() {
        persist(new LongList(2, 43L, null), new IntegerList(1, 42, null));
        assertElements(LongList.class, 2, Long.class, 43L, null);
        assertElements(IntegerList.class, 1, Integer.class, 42, null);
    }

    @Test
    void convertedIntegerAfterLong() {
        persist(new CodeList(1, "C42"), new LongList(2, 43L));
        assertElements(CodeList.class, 1, String.class, "C42");
        assertElements(LongList.class, 2, Long.class, 43L);
    }

    @Test
    void longAfterConvertedInteger() {
        persist(new LongList(2, 43L), new CodeList(1, "C42"));
        assertElements(LongList.class, 2, Long.class, 43L);
        assertElements(CodeList.class, 1, String.class, "C42");
    }

    @Test
    void ordinalEnumAfterLong() {
        persist(new EnumList(1, MapKeyEnum.TWO), new LongList(2, 43L));
        assertElements(EnumList.class, 1, MapKeyEnum.class, MapKeyEnum.TWO);
        assertElements(LongList.class, 2, Long.class, 43L);
    }

    @Test
    void ordinalEnumAfterStringEnum() {
        persist(new EnumList(1, MapKeyEnum.TWO), new StringEnumList(2, MapKeyEnum.THREE));
        assertElements(EnumList.class, 1, MapKeyEnum.class, MapKeyEnum.TWO);
        assertElements(StringEnumList.class, 2, MapKeyEnum.class, MapKeyEnum.THREE);
    }

    @Test
    void stringEnumAfterOrdinalEnum() {
        persist(new StringEnumList(2, MapKeyEnum.THREE), new EnumList(1, MapKeyEnum.TWO));
        assertElements(StringEnumList.class, 2, MapKeyEnum.class, MapKeyEnum.THREE);
        assertElements(EnumList.class, 1, MapKeyEnum.class, MapKeyEnum.TWO);
    }

    @Test
    void embeddableAfterEmbeddable() {
        persist(
                new IntegerDateList(1, new IntegerDate(42, DATE)),
                new LongCalendarList(2, new LongCalendar(43L, CALENDAR)));
        assertIntegerDate();
        assertLongCalendar();
    }

    @Test
    void embeddableAfterEmbeddableReversed() {
        persist(
                new LongCalendarList(2, new LongCalendar(43L, CALENDAR)),
                new IntegerDateList(1, new IntegerDate(42, DATE)));
        assertLongCalendar();
        assertIntegerDate();
    }

    @Test
    void mapAfterMap() {
        persist(new DateCalendarMap(1, DATE, CALENDAR), new CalendarDateMap(2, CALENDAR, DATE));
        assertDateCalendarMap();
        assertCalendarDateMap();
    }

    @Test
    void mapAfterMapReversed() {
        persist(new CalendarDateMap(2, CALENDAR, DATE), new DateCalendarMap(1, DATE, CALENDAR));
        assertCalendarDateMap();
        assertDateCalendarMap();
    }

    @Test
    void mapKeyOfRelation() {
        persist(new IntegerKeyMap(1, 42), new LongKeyMap(2, 43L));
        assertKeys(IntegerKeyMap.class, 1, Integer.class, 42);
        assertKeys(LongKeyMap.class, 2, Long.class, 43L);
    }

    @Test
    void mapValueOfRelation() {
        persist(new IntegerValueMap(1, 42), new LongValueMap(2, 43L));
        assertElements(IntegerValueMap.class, 1, Integer.class, 42);
        assertElements(LongValueMap.class, 2, Long.class, 43L);
    }

    @Test
    void writeDateOnLocalDateColumn() {
        assertWrite(new DateList(1, DATE), new LocalDateList(2, LocalDate.of(2000, 2, 15)), new DateList(3, DATE));
    }

    @Test
    void writeLocalDateOnDateColumn() {
        assertWrite(
                new LocalDateList(1, LocalDate.of(2000, 2, 14)),
                new DateList(2, DATE),
                new LocalDateList(3, LocalDate.of(2000, 2, 14)));
    }

    @Test
    void writeCalendarOnSqlDateColumn() {
        assertWrite(
                new CalendarList(1, CALENDAR),
                new SqlDateList(2, new java.sql.Date(DATE.getTime())),
                new CalendarList(3, CALENDAR));
    }

    @Test
    void writeCalendarOnLocalDateColumn() {
        assertWrite(
                new CalendarList(1, CALENDAR),
                new LocalDateList(2, LocalDate.of(2000, 2, 15)),
                new CalendarList(3, CALENDAR));
    }

    @Test
    void writeDateOnTimestampColumn() {
        assertWrite(
                new DateTimeList(1, DATE),
                new TimestampList(2, new Timestamp(DATE.getTime())),
                new DateTimeList(3, DATE));
    }

    private void assertIntegerDate() {
        try (EntityManager em = emf.createEntityManager()) {
            IntegerDate value = (IntegerDate)
                    em.find(IntegerDateList.class, 1).elements().iterator().next();
            assertEquals(42, value.getNum());
            assertEquals(DATE, value.getVal());
        }
    }

    private void assertLongCalendar() {
        try (EntityManager em = emf.createEntityManager()) {
            LongCalendar value = (LongCalendar)
                    em.find(LongCalendarList.class, 2).elements().iterator().next();
            assertEquals(43L, value.getNum());
            assertEquals(DATE, value.getVal().getTime());
        }
    }

    private void assertDateCalendarMap() {
        assertKeys(DateCalendarMap.class, 1, Date.class, DATE);
        assertElements(DateCalendarMap.class, 1, Calendar.class, CALENDAR);
    }

    private void assertCalendarDateMap() {
        assertKeys(CalendarDateMap.class, 2, Calendar.class, CALENDAR);
        assertElements(CalendarDateMap.class, 2, Date.class, DATE);
    }

    /**
     * Map and persist the first entity before the second one.
     */
    private void persist(Holder first, Holder second) {
        _fresh = true;
        setUp(
                first.getClass(),
                second.getClass(),
                Holder.class,
                IntegerDate.class,
                LongCalendar.class,
                CodeConverter.class,
                DROP_TABLES);
        for (Holder holder : new Holder[] {first, second}) {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                em.persist(holder);
                em.getTransaction().commit();
            }
        }
    }

    /**
     * Remove the element of the first entity and persist the third one, which
     * is of the same class, after the second entity was mapped.
     */
    private void assertWrite(Holder first, Holder second, Holder third) {
        persist(first, second);
        Class<? extends Holder> entity = first.getClass();
        Object expected = third.elements().iterator().next();
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            Iterator<?> elements = em.find(entity, first.id).elements().iterator();
            elements.next();
            elements.remove();
            em.persist(third);
            em.getTransaction().commit();
        }
        try (EntityManager em = emf.createEntityManager()) {
            assertEquals(0, em.find(entity, first.id).elements().size());
            Collection<?> elements = em.find(entity, third.id).elements();
            assertEquals(1, elements.size());
            assertEquals(normalize(expected), normalize(elements.iterator().next()));
        }
    }

    /**
     * Load the elements or map values with find and with a query.
     */
    private void assertElements(Class<? extends Holder> entity, int id, Class<?> type, Object... expected) {
        try (EntityManager em = emf.createEntityManager()) {
            assertValues(type, expected, em.find(entity, id).elements());
        }
        assertQuery(entity, "value(e)", type, expected);
    }

    private void assertKeys(Class<? extends Holder> entity, int id, Class<?> type, Object... expected) {
        try (EntityManager em = emf.createEntityManager()) {
            assertValues(type, expected, em.find(entity, id).keys());
        }
        assertQuery(entity, "key(e)", type, expected);
    }

    private void assertQuery(Class<? extends Holder> entity, String select, Class<?> type, Object... expected) {
        try (EntityManager em = emf.createEntityManager()) {
            String selected = Map.class.isAssignableFrom(elementsType(entity)) ? select : "e";
            assertValues(
                    type,
                    expected,
                    em.createQuery("select " + selected + " from " + getAlias(entity) + " h join h.elements e")
                            .getResultList());
        }
    }

    private static Class<?> elementsType(Class<? extends Holder> entity) {
        try {
            return entity.getDeclaredField("elements").getType();
        } catch (NoSuchFieldException e) {
            throw new AssertionError(e);
        }
    }

    private static void assertValues(Class<?> type, Object[] expected, Collection<?> actual) {
        List<Object> values = new ArrayList<>(actual);
        assertEquals(expected.length, values.size());
        for (Object value : expected) {
            if (value == null) {
                assertEquals(1, values.stream().filter(v -> v == null).count());
            }
        }
        values.removeIf(v -> v == null);
        for (Object value : values) {
            assertInstanceOf(type, value);
            if (type == Date.class) {
                // not one of the java.sql types
                assertEquals(false, value instanceof java.sql.Date || value instanceof Timestamp);
            }
            assertEquals(normalize(expected[0]), normalize(value));
        }
    }

    private static Object normalize(Object value) {
        return value instanceof Calendar calendar ? calendar.getTime() : value;
    }
}
