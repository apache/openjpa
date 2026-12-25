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

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.MapKeyTemporal;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

/**
 * Entities that map the same columns of a collection table with different Java
 * types.
 */
public final class SharedColumnModel {

    private SharedColumnModel() {}

    @MappedSuperclass
    public abstract static class Holder {
        @Id
        int id;

        abstract Collection<?> elements();

        Collection<?> keys() {
            throw new UnsupportedOperationException();
        }
    }

    @Entity(name = "SharedColDateList")
    public static class DateList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_DATES", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Temporal(TemporalType.DATE)
        @Column(name = "VAL")
        List<Date> elements = new ArrayList<>();

        protected DateList() {}

        DateList(int id, Date... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColCalendarList")
    public static class CalendarList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_DATES", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Temporal(TemporalType.DATE)
        @Column(name = "VAL")
        List<Calendar> elements = new ArrayList<>();

        protected CalendarList() {}

        CalendarList(int id, Calendar... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColSqlDateList")
    public static class SqlDateList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_DATES", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Column(name = "VAL")
        List<java.sql.Date> elements = new ArrayList<>();

        protected SqlDateList() {}

        SqlDateList(int id, java.sql.Date... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColLocalDateList")
    public static class LocalDateList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_DATES", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Column(name = "VAL")
        List<LocalDate> elements = new ArrayList<>();

        protected LocalDateList() {}

        LocalDateList(int id, LocalDate... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColTimestampList")
    public static class TimestampList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_TIMESTAMPS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Column(name = "VAL")
        List<Timestamp> elements = new ArrayList<>();

        protected TimestampList() {}

        TimestampList(int id, Timestamp... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColDateTimeList")
    public static class DateTimeList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_TIMESTAMPS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Temporal(TemporalType.TIMESTAMP)
        @Column(name = "VAL")
        List<Date> elements = new ArrayList<>();

        protected DateTimeList() {}

        DateTimeList(int id, Date... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColIntegerList")
    public static class IntegerList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_NUMBERS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Column(name = "VAL")
        List<Integer> elements = new ArrayList<>();

        protected IntegerList() {}

        IntegerList(int id, Integer... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColLongList")
    public static class LongList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_NUMBERS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Column(name = "VAL")
        List<Long> elements = new ArrayList<>();

        protected LongList() {}

        LongList(int id, Long... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColEnumList")
    public static class EnumList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_NUMBERS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Column(name = "VAL")
        List<MapKeyEnum> elements = new ArrayList<>();

        protected EnumList() {}

        EnumList(int id, MapKeyEnum... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColStringEnumList")
    public static class StringEnumList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_NUMBERS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Enumerated(EnumType.STRING)
        @Column(name = "VAL")
        List<MapKeyEnum> elements = new ArrayList<>();

        protected StringEnumList() {}

        StringEnumList(int id, MapKeyEnum... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColCodeList")
    public static class CodeList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_NUMBERS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @Convert(converter = CodeConverter.class)
        @Column(name = "VAL")
        List<String> elements = new ArrayList<>();

        protected CodeList() {}

        CodeList(int id, String... elements) {
            this.id = id;
            this.elements.addAll(Arrays.asList(elements));
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Converter
    public static class CodeConverter implements AttributeConverter<String, Integer> {
        @Override
        public Integer convertToDatabaseColumn(String code) {
            return code == null ? null : Integer.valueOf(code.substring(1));
        }

        @Override
        public String convertToEntityAttribute(Integer value) {
            return value == null ? null : "C" + value;
        }
    }

    @Embeddable
    public static class IntegerDate {
        @Column(name = "NUM")
        Integer num;

        @Temporal(TemporalType.DATE)
        @Column(name = "VAL")
        Date val;

        protected IntegerDate() {}

        IntegerDate(Integer num, Date val) {
            this.num = num;
            this.val = val;
        }

        Integer getNum() {
            return num;
        }

        Date getVal() {
            return val;
        }
    }

    @Embeddable
    public static class LongCalendar {
        @Column(name = "NUM")
        Long num;

        @Temporal(TemporalType.DATE)
        @Column(name = "VAL")
        Calendar val;

        protected LongCalendar() {}

        LongCalendar(Long num, Calendar val) {
            this.num = num;
            this.val = val;
        }

        Long getNum() {
            return num;
        }

        Calendar getVal() {
            return val;
        }
    }

    @Entity(name = "SharedColIntegerDateList")
    public static class IntegerDateList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_EMBEDS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        List<IntegerDate> elements = new ArrayList<>();

        protected IntegerDateList() {}

        IntegerDateList(int id, IntegerDate element) {
            this.id = id;
            this.elements.add(element);
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColLongCalendarList")
    public static class LongCalendarList extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_EMBEDS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        List<LongCalendar> elements = new ArrayList<>();

        protected LongCalendarList() {}

        LongCalendarList(int id, LongCalendar element) {
            this.id = id;
            this.elements.add(element);
        }

        @Override
        Collection<?> elements() {
            return elements;
        }
    }

    @Entity(name = "SharedColDateCalendarMap")
    public static class DateCalendarMap extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_DATE_MAP", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @MapKeyTemporal(TemporalType.DATE)
        @MapKeyColumn(name = "MKEY")
        @Temporal(TemporalType.DATE)
        @Column(name = "VAL")
        Map<Date, Calendar> elements = new HashMap<>();

        protected DateCalendarMap() {}

        DateCalendarMap(int id, Date key, Calendar value) {
            this.id = id;
            this.elements.put(key, value);
        }

        @Override
        Collection<?> elements() {
            return elements.values();
        }

        @Override
        Collection<?> keys() {
            return elements.keySet();
        }
    }

    @Entity(name = "SharedColCalendarDateMap")
    public static class CalendarDateMap extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_DATE_MAP", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @MapKeyTemporal(TemporalType.DATE)
        @MapKeyColumn(name = "MKEY")
        @Temporal(TemporalType.DATE)
        @Column(name = "VAL")
        Map<Calendar, Date> elements = new HashMap<>();

        protected CalendarDateMap() {}

        CalendarDateMap(int id, Calendar key, Date value) {
            this.id = id;
            this.elements.put(key, value);
        }

        @Override
        Collection<?> elements() {
            return elements.values();
        }

        @Override
        Collection<?> keys() {
            return elements.keySet();
        }
    }

    @Entity(name = "SharedColIntegerKeyMap")
    public static class IntegerKeyMap extends Holder {
        @ManyToMany
        @JoinTable(
                name = "SHARED_COL_KEYS",
                joinColumns = @JoinColumn(name = "OWNER_ID"),
                inverseJoinColumns = @JoinColumn(name = "OTHER_ID"))
        @MapKeyColumn(name = "MKEY")
        Map<Integer, IntegerKeyMap> elements = new HashMap<>();

        protected IntegerKeyMap() {}

        IntegerKeyMap(int id, Integer key) {
            this.id = id;
            this.elements.put(key, this);
        }

        @Override
        Collection<?> elements() {
            return elements.values();
        }

        @Override
        Collection<?> keys() {
            return elements.keySet();
        }
    }

    @Entity(name = "SharedColLongKeyMap")
    public static class LongKeyMap extends Holder {
        @ManyToMany
        @JoinTable(
                name = "SHARED_COL_KEYS",
                joinColumns = @JoinColumn(name = "OWNER_ID"),
                inverseJoinColumns = @JoinColumn(name = "OTHER_ID"))
        @MapKeyColumn(name = "MKEY")
        Map<Long, LongKeyMap> elements = new HashMap<>();

        protected LongKeyMap() {}

        LongKeyMap(int id, Long key) {
            this.id = id;
            this.elements.put(key, this);
        }

        @Override
        Collection<?> elements() {
            return elements.values();
        }

        @Override
        Collection<?> keys() {
            return elements.keySet();
        }
    }

    @Entity(name = "SharedColIntegerValueMap")
    public static class IntegerValueMap extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_VALS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @MapKeyJoinColumn(name = "OTHER_ID")
        @Column(name = "VAL")
        Map<IntegerValueMap, Integer> elements = new HashMap<>();

        protected IntegerValueMap() {}

        IntegerValueMap(int id, Integer value) {
            this.id = id;
            this.elements.put(this, value);
        }

        @Override
        Collection<?> elements() {
            return elements.values();
        }
    }

    @Entity(name = "SharedColLongValueMap")
    public static class LongValueMap extends Holder {
        @ElementCollection
        @CollectionTable(name = "SHARED_COL_VALS", joinColumns = @JoinColumn(name = "OWNER_ID"))
        @MapKeyJoinColumn(name = "OTHER_ID")
        @Column(name = "VAL")
        Map<LongValueMap, Long> elements = new HashMap<>();

        protected LongValueMap() {}

        LongValueMap(int id, Long value) {
            this.id = id;
            this.elements.put(this, value);
        }

        @Override
        Collection<?> elements() {
            return elements.values();
        }
    }
}
