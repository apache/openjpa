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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.Temporal;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.LocalDateField;
import jakarta.persistence.criteria.LocalDateTimeField;
import jakarta.persistence.criteria.LocalTimeField;
import jakarta.persistence.criteria.TemporalField;

import org.apache.openjpa.kernel.exps.DateTimeExtractField;
import org.apache.openjpa.kernel.exps.DateTimeExtractPart;
import org.junit.jupiter.api.Test;

/**
 * Tests that EXTRACT resolves each temporal field constant of the specification to its
 * kernel equivalent, rather than deriving it from the constant's textual representation.
 */
class TestExtractTemporalField {

    private final CriteriaBuilderImpl cb = new CriteriaBuilderImpl();

    @Test
    void localDateFields() {
        assertExtracts(DateTimeExtractField.YEAR, LocalDateField.YEAR, LocalDate.class);
        assertExtracts(DateTimeExtractField.QUARTER, LocalDateField.QUARTER, LocalDate.class);
        assertExtracts(DateTimeExtractField.MONTH, LocalDateField.MONTH, LocalDate.class);
        assertExtracts(DateTimeExtractField.WEEK, LocalDateField.WEEK, LocalDate.class);
        assertExtracts(DateTimeExtractField.DAY, LocalDateField.DAY, LocalDate.class);
    }

    @Test
    void localTimeFields() {
        assertExtracts(DateTimeExtractField.HOUR, LocalTimeField.HOUR, LocalTime.class);
        assertExtracts(DateTimeExtractField.MINUTE, LocalTimeField.MINUTE, LocalTime.class);
        assertExtracts(DateTimeExtractField.SECOND, LocalTimeField.SECOND, LocalTime.class);
    }

    @Test
    void localDateTimeFields() {
        assertExtracts(DateTimeExtractField.YEAR, LocalDateTimeField.YEAR, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.QUARTER, LocalDateTimeField.QUARTER, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.MONTH, LocalDateTimeField.MONTH, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.WEEK, LocalDateTimeField.WEEK, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.DAY, LocalDateTimeField.DAY, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.HOUR, LocalDateTimeField.HOUR, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.MINUTE, LocalDateTimeField.MINUTE, LocalDateTime.class);
        assertExtracts(DateTimeExtractField.SECOND, LocalDateTimeField.SECOND, LocalDateTime.class);
    }

    /**
     * DATE and TIME are extracted as a part of the datetime rather than as a number.
     */
    @Test
    void localDateTimeParts() {
        Expression<LocalDate> date = extract(LocalDateTimeField.DATE, LocalDateTime.class);
        assertSame(DateTimeExtractPart.DATE, ((Expressions.ExtractPart<LocalDate>) date).getPart());
        assertEquals(LocalDate.class, date.getJavaType());

        Expression<LocalTime> time = extract(LocalDateTimeField.TIME, LocalDateTime.class);
        assertSame(DateTimeExtractPart.TIME, ((Expressions.ExtractPart<LocalTime>) time).getPart());
        assertEquals(LocalTime.class, time.getJavaType());
    }

    @Test
    void unsupportedFieldIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> extract(new TemporalField<Integer, LocalDate>() {}, LocalDate.class));
    }

    private <N, T extends Temporal> void assertExtracts(
            DateTimeExtractField expected, TemporalField<N, T> field, Class<T> temporalType) {
        Expression<N> e = extract(field, temporalType);
        assertSame(expected, ((Expressions.ExtractField<N>) e).getField(), field.toString());
        assertEquals(
                expected == DateTimeExtractField.SECOND ? Double.class : Integer.class,
                e.getJavaType(),
                field.toString());
    }

    private <N, T extends Temporal> Expression<N> extract(TemporalField<N, T> field, Class<T> temporalType) {
        return cb.extract(field, new Expressions.Constant<>(temporalType, null));
    }
}
