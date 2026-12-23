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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.Year;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.jdbc.sql.H2Dictionary;
import org.apache.openjpa.jdbc.sql.MariaDBDictionary;
import org.apache.openjpa.jdbc.sql.MySQLDictionary;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test for JPA-2.2 java.time.* functionality
 */
class TestJava8TimeTypes extends SingleEMFTestCase {
    private static final String VAL_LOCAL_DATE = "2019-01-01";
    private static final String VAL_LOCAL_TIME = "04:57:15";
    private static final String VAL_LOCAL_DATETIME = "2019-01-01T01:00:00";
    private static final int GAP_MINUTES = 2;

    private final Java8TimeTypes entity1 = new Java8TimeTypes();
    private final Java8TimeTypes entity2 = new Java8TimeTypes();

    @BeforeEach
    public void setUp() {
        setUp(
                CLEAR_TABLES, Java8TimeTypes.class
                // , "openjpa.Log", "SQL=TRACE,Tests=TRACE"
                );

        EntityManager em = emf.createEntityManager();
        em.getTransaction().begin();

        entity1.setId(1);
        entity1.setOldDateField(new Date());
        entity1.setLocalTimeField(LocalTime.parse(VAL_LOCAL_TIME));
        entity1.setLocalDateField(LocalDate.parse(VAL_LOCAL_DATE));
        entity1.setLocalDateTimeField(LocalDateTime.parse(VAL_LOCAL_DATETIME));
        entity1.setOffsetTimeField(entity1.getLocalTimeField().atOffset(ZoneOffset.ofHours(-9)));
        entity1.setOffsetDateTimeField(entity1.getLocalDateTimeField().atOffset(ZoneOffset.ofHours(-9)));
        entity1.setInstantField(Instant.parse("2019-01-01T10:00:00Z"));
        entity1.setYearField(Year.of(2019));

        em.persist(entity1);

        // Second entity is created to pass testGetCurrentLocalTime test
        entity2.setId(2);
        entity2.setOldDateField(new Date());
        final LocalTime lt = LocalTime.now().minusMinutes(GAP_MINUTES);
        System.err.println(lt);
        entity2.setLocalTimeField(
                lt.isAfter(LocalTime.now()) // we are ~ at 00:01:00 and subtructing 2 minutes
                                || LocalTime.now()
                                        .plusMinutes(GAP_MINUTES)
                                        .isBefore(
                                                LocalTime
                                                        .now()) // we are ~ at 23:59:59 and can pass midnight while test
                        // is running
                        ? LocalTime.of(0, 0, 0)
                        : lt);
        entity2.setLocalDateField(LocalDate.parse(VAL_LOCAL_DATE));
        entity2.setLocalDateTimeField(LocalDateTime.parse(VAL_LOCAL_DATETIME));
        entity2.setOffsetTimeField(entity2.getLocalTimeField().atOffset(ZoneOffset.ofHours(-9)));
        entity2.setOffsetDateTimeField(entity2.getLocalDateTimeField().atOffset(ZoneOffset.ofHours(-9)));
        entity2.setInstantField(Instant.parse("2020-06-15T14:30:00Z"));
        entity2.setYearField(Year.of(2020));

        em.persist(entity2);
        em.getTransaction().commit();
        em.close();
    }

    @Test
    void readJava8Types() {

        // now read it back.
        EntityManager em = emf.createEntityManager();
        Java8TimeTypes eRead = em.find(Java8TimeTypes.class, 1);

        assertEquals(LocalTime.parse(VAL_LOCAL_TIME), eRead.getLocalTimeField());
        assertEquals(LocalDate.parse(VAL_LOCAL_DATE), eRead.getLocalDateField());
        assertEquals(LocalDateTime.parse(VAL_LOCAL_DATETIME), eRead.getLocalDateTimeField());

        // Many databases do not support WITH TIMEZONE syntax.
        // Thus we can only portably ensure tha the same instant is used at least.
        assertEquals(Instant.from(entity1.getOffsetDateTimeField()), Instant.from(eRead.getOffsetDateTimeField()));

        assertEquals(
                entity1.getOffsetTimeField()
                        .withOffsetSameInstant(eRead.getOffsetTimeField().getOffset()),
                eRead.getOffsetTimeField());
        em.close();
    }

    // we've got reports from various functions not properly working with Java8 Dates.
    @Test
    void readLocalDate() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalDate> qry =
                em.createQuery("select t.localDateField from Java8TimeTypes AS t", LocalDate.class);
        final List<LocalDate> date = qry.getResultList();
        assertEquals(2, date.size());
        em.close();
    }

    // max function
    @Test
    void maxLocalDate() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalDate> qry =
                em.createQuery("select max(t.localDateField) from Java8TimeTypes AS t", LocalDate.class);
        final LocalDate max = qry.getSingleResult();
        assertEquals(LocalDate.parse(VAL_LOCAL_DATE), max);
        em.close();
    }

    @Test
    void maxLocalDateTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalDateTime> qry =
                em.createQuery("select max(t.localDateTimeField) from Java8TimeTypes AS t", LocalDateTime.class);
        final LocalDateTime max = qry.getSingleResult();
        assertEquals(LocalDateTime.parse(VAL_LOCAL_DATETIME), max);
        em.close();
    }

    @Test
    void maxLocalTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalTime> qry =
                em.createQuery("select max(t.localTimeField) from Java8TimeTypes AS t", LocalTime.class);
        final LocalTime max = qry.getSingleResult().withNano(0);
        final LocalTime etalon = (entity1.getLocalTimeField().compareTo(entity2.getLocalTimeField()) > 0
                        ? entity1.getLocalTimeField()
                        : entity2.getLocalTimeField())
                .withNano(0);
        assertEquals(etalon, max.truncatedTo(ChronoUnit.SECONDS));
        em.close();
    }

    @Test
    void maxOffsetTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<OffsetTime> qry =
                em.createQuery("select max(t.offsetTimeField) from Java8TimeTypes AS t", OffsetTime.class);
        final OffsetTime max = qry.getSingleResult();

        //  ---from DBDictionary
        // adjust to the default timezone right now.
        // This is an ugly hack and cries for troubles in case the daylight saving changes...
        // Which is also the reason why we cannot cache the offset.
        // According to the Oracle docs the JDBC driver always assumes 'local time' ...
        final ZoneOffset zoneOffset = OffsetDateTime.now().getOffset();
        final OffsetTime offset1 = entity1.getOffsetTimeField().withOffsetSameInstant(zoneOffset);
        final OffsetTime offset2 = entity2.getOffsetTimeField().withOffsetSameInstant(zoneOffset);
        final OffsetTime etalon = (offset1.compareTo(offset2) > 0) ? offset1 : offset2;
        assertEquals(etalon.withNano(0), max);
        em.close();
    }

    @Test
    void maxOffsetDateTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<OffsetDateTime> qry =
                em.createQuery("select max(t.offsetDateTimeField) from Java8TimeTypes AS t", OffsetDateTime.class);
        final OffsetDateTime max = qry.getSingleResult();
        assertEquals(Instant.from(entity1.getOffsetDateTimeField()), Instant.from(max));
        em.close();
    }

    // min function
    @Test
    void minLocalDate() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalDate> qry =
                em.createQuery("select min(t.localDateField) from Java8TimeTypes AS t", LocalDate.class);
        final LocalDate min = qry.getSingleResult();
        assertEquals(LocalDate.parse(VAL_LOCAL_DATE), min);
    }

    @Test
    void minLocalDateTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalDateTime> qry =
                em.createQuery("select min(t.localDateTimeField) from Java8TimeTypes AS t", LocalDateTime.class);
        final LocalDateTime min = qry.getSingleResult();
        assertEquals(LocalDateTime.parse(VAL_LOCAL_DATETIME), min);
        em.close();
    }

    @Test
    void minLocalTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<LocalTime> qry =
                em.createQuery("select min(t.localTimeField) from Java8TimeTypes AS t", LocalTime.class);
        final LocalTime min = qry.getSingleResult();
        final LocalTime etalon = entity1.getLocalTimeField().compareTo(entity2.getLocalTimeField()) < 0
                ? entity1.getLocalTimeField()
                : entity2.getLocalTimeField();
        assertEquals(etalon.withNano(0), min.withNano(0));
        em.close();
    }

    @Test
    void minOffsetTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<OffsetTime> qry =
                em.createQuery("select min(t.offsetTimeField) from Java8TimeTypes AS t", OffsetTime.class);
        final OffsetTime min = qry.getSingleResult();

        //  ---from DBDictionary
        // adjust to the default timezone right now.
        // This is an ugly hack and cries for troubles in case the daylight saving changes...
        // Which is also the reason why we cannot cache the offset.
        // According to the Oracle docs the JDBC driver always assumes 'local time' ...
        final ZoneOffset zoneOffset = OffsetDateTime.now().getOffset();
        final OffsetTime offset1 = entity1.getOffsetTimeField().withOffsetSameInstant(zoneOffset);
        final OffsetTime offset2 = entity2.getOffsetTimeField().withOffsetSameInstant(zoneOffset);
        final OffsetTime etalon = (offset1.compareTo(offset2) < 0) ? offset1 : offset2;
        assertEquals(etalon.withNano(0), min);
        em.close();
    }

    @Test
    void minOffsetDateTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<OffsetDateTime> qry =
                em.createQuery("select min(t.offsetDateTimeField) from Java8TimeTypes AS t", OffsetDateTime.class);
        final OffsetDateTime min = qry.getSingleResult();
        assertEquals(Instant.from(entity1.getOffsetDateTimeField()), Instant.from(min));
        em.close();
    }

    @Test
    void currentDateLocalDate() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Java8TimeTypes> qry = em.createQuery(
                "select j from Java8TimeTypes AS j where j.localDateField < CURRENT_DATE", Java8TimeTypes.class);
        final List<Java8TimeTypes> times = qry.getResultList();
        assertNotNull(times);
        assertFalse(times.isEmpty());
        em.close();
    }

    @Test
    void currentDateLocalDateTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Java8TimeTypes> qry = em.createQuery(
                "select j from Java8TimeTypes AS j where j.localDateTimeField < CURRENT_TIMESTAMP",
                Java8TimeTypes.class);
        final List<Java8TimeTypes> times = qry.getResultList();
        assertNotNull(times);
        assertFalse(times.isEmpty());
        em.close();
    }

    @Test
    void getCurrentLocalDate() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Java8TimeTypes> qry = em.createQuery(
                "select j from Java8TimeTypes AS j where j.localDateField < LOCAL DATE", Java8TimeTypes.class);
        final List<Java8TimeTypes> times = qry.getResultList();
        assertNotNull(times);
        assertFalse(times.isEmpty());
        em.close();
    }

    /**
     * CURRENT_DATE and LOCAL DATE are the date of the database server without a time of day,
     * so they equal a date stored for today.
     */
    @Test
    void currentDateEqualsDateOfToday() {
        try (EntityManager em = emf.createEntityManager()) {
            final String today = "select LOCAL DATE from Java8TimeTypes AS j where j.id = 1";
            final LocalDate before = em.createQuery(today, LocalDate.class).getSingleResult();
            em.getTransaction().begin();
            Java8TimeTypes entity3 = new Java8TimeTypes();
            entity3.setId(3);
            entity3.setLocalDateField(before);
            em.persist(entity3);
            em.getTransaction().commit();

            final List<Integer> current = em.createQuery(
                            "select j.id from Java8TimeTypes AS j where j.localDateField = CURRENT_DATE", Integer.class)
                    .getResultList();
            final List<Integer> local = em.createQuery(
                            "select j.id from Java8TimeTypes AS j where j.localDateField = LOCAL DATE", Integer.class)
                    .getResultList();
            if (!before.equals(em.createQuery(today, LocalDate.class).getSingleResult())) {
                // the database passed midnight while the test was running
                return;
            }
            assertEquals(List.of(3), current);
            assertEquals(List.of(3), local);
        }
    }

    @Test
    void getCurrentLocalDateTime() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Java8TimeTypes> qry = em.createQuery(
                "select j from Java8TimeTypes AS j where j.localDateTimeField < LOCAL DATETIME", Java8TimeTypes.class);
        final List<Java8TimeTypes> times = qry.getResultList();
        assertNotNull(times);
        assertFalse(times.isEmpty());
        em.close();
    }

    @Test
    void getCurrentLocalTime() {
        // LOCAL TIME is the time of the database server, which may run in another
        // time zone than this JVM, so the expected rows are computed from it
        try (EntityManager em = emf.createEntityManager()) {
            final String now = "select LOCAL TIME from Java8TimeTypes AS j where j.id = 1";
            final LocalTime before = em.createQuery(now, LocalTime.class).getSingleResult();
            final List<Integer> ids = em.createQuery(
                            "select j.id from Java8TimeTypes AS j where j.localTimeField <= LOCAL TIME", Integer.class)
                    .getResultList();
            final LocalTime after = em.createQuery(now, LocalTime.class).getSingleResult();
            if (after.isBefore(before)) {
                // the database passed midnight while the test was running
                return;
            }
            for (Java8TimeTypes entity : List.of(entity1, entity2)) {
                if (!entity.getLocalTimeField().isAfter(before)) {
                    assertTrue(ids.contains(entity.getId()), entity.getLocalTimeField() + " <= " + before);
                }
                if (entity.getLocalTimeField().isAfter(after)) {
                    assertFalse(ids.contains(entity.getId()), entity.getLocalTimeField() + " > " + after);
                }
            }
        }
    }

    @Test
    void extractSecondKeepsFractionFromColumns() {
        DBDictionary dict = getDbDictionary(emf);
        if (!(dict instanceof H2Dictionary || dict instanceof MySQLDictionary || dict instanceof MariaDBDictionary)) {
            // the default column types of other databases may drop the fraction of a second
            return;
        }
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            Java8TimeTypes entity3 = new Java8TimeTypes();
            entity3.setId(3);
            entity3.setLocalDateTimeField(LocalDateTime.of(2019, 1, 1, 1, 0, 23, 500_000_000));
            entity3.setLocalTimeField(LocalTime.of(4, 57, 42, 750_000_000));
            em.persist(entity3);
            em.getTransaction().commit();
            em.clear();

            Object[] row = (Object[]) em.createQuery("select EXTRACT(SECOND FROM t.localDateTimeField), "
                            + "EXTRACT(SECOND FROM t.localTimeField) from Java8TimeTypes AS t where t.id = 3")
                    .getSingleResult();
            assertEquals(23.5f, (float) row[0]);
            assertEquals(42.75f, (float) row[1]);

            List<Integer> ids = em.createQuery(
                            "select t.id from Java8TimeTypes AS t "
                                    + "where EXTRACT(SECOND FROM t.localDateTimeField) > 23 "
                                    + "and EXTRACT(SECOND FROM t.localTimeField) = 42.75",
                            Integer.class)
                    .getResultList();
            assertEquals(List.of(3), ids);

            List<Object[]> ordered = em.createQuery(
                            "select t.id, EXTRACT(SECOND FROM t.localDateTimeField) AS s "
                                    + "from Java8TimeTypes AS t order by s desc",
                            Object[].class)
                    .getResultList();
            assertEquals(3, ordered.get(0)[0]);
            assertEquals(23.5f, (float) ordered.get(0)[1]);
        }
    }

    @Test
    void readInstant() {
        EntityManager em = emf.createEntityManager();
        Java8TimeTypes eRead = em.find(Java8TimeTypes.class, 1);
        assertEquals(Instant.parse("2019-01-01T10:00:00Z"), eRead.getInstantField());
        em.close();
    }

    @Test
    void readYear() {
        EntityManager em = emf.createEntityManager();
        Java8TimeTypes eRead = em.find(Java8TimeTypes.class, 1);
        assertEquals(Year.of(2019), eRead.getYearField());
        em.close();
    }

    @Test
    void selectInstant() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Instant> qry =
                em.createQuery("select t.instantField from Java8TimeTypes AS t order by t.id", Instant.class);
        final List<Instant> results = qry.getResultList();
        assertEquals(2, results.size());
        assertEquals(Instant.parse("2019-01-01T10:00:00Z"), results.get(0));
        em.close();
    }

    @Test
    void selectYear() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Year> qry =
                em.createQuery("select t.yearField from Java8TimeTypes AS t order by t.id", Year.class);
        final List<Year> results = qry.getResultList();
        assertEquals(2, results.size());
        assertEquals(Year.of(2019), results.get(0));
        em.close();
    }

    @Test
    void maxInstant() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Instant> qry =
                em.createQuery("select max(t.instantField) from Java8TimeTypes AS t", Instant.class);
        final Instant max = qry.getSingleResult();
        assertEquals(Instant.parse("2020-06-15T14:30:00Z"), max);
        em.close();
    }

    @Test
    void minYear() {
        EntityManager em = emf.createEntityManager();
        final TypedQuery<Year> qry = em.createQuery("select min(t.yearField) from Java8TimeTypes AS t", Year.class);
        final Year min = qry.getSingleResult();
        assertEquals(Year.of(2019), min);
        em.close();
    }
}
