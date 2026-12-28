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
package org.apache.openjpa.datacache;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.lib.log.NoneLogFactory;
import org.apache.openjpa.lib.util.Clearable;
import org.apache.openjpa.util.UserException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks the schedules with fixed times, so that the test neither waits nor depends on the time it runs at.
 */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class TestClearableScheduler {

    /** A Monday. */
    private static final LocalDateTime START = LocalDateTime.of(2026, 6, 15, 10, 20, 30);

    private final RecordingScheduler scheduler = new RecordingScheduler();

    @AfterEach
    void stopScheduler() {
        scheduler.stop();
    }

    @Test
    void listedMinutes() {
        CountingClearable cache = schedule("21,22 * * * *");

        run(START, START.plusMinutes(1));
        assertEquals(1, cache.count);
        run(START.plusMinutes(1), START.plusMinutes(2));
        assertEquals(2, cache.count);
        run(START.plusMinutes(2), START.plusMinutes(3));
        assertEquals(2, cache.count);
    }

    @Test
    void everyMinute() {
        CountingClearable cache = schedule("+1");
        runEveryMinute(START, 60);
        assertEquals(60, cache.count);
    }

    @Test
    void everyFifteenMinutes() {
        CountingClearable cache = schedule("+15");
        runEveryMinute(START, 60);
        assertEquals(4, cache.count);
    }

    @Test
    void startOfRangeIsInclusiveAndEndIsExclusive() {
        CountingClearable cache = schedule("21 * * * *");
        LocalDateTime scheduled = START.withMinute(21).withSecond(0);

        run(scheduled.minusMinutes(1), scheduled);
        assertEquals(0, cache.count);
        run(scheduled, scheduled.plusMinutes(1));
        assertEquals(1, cache.count);
    }

    @Test
    void lateRunEvictsOnce() {
        CountingClearable cache = schedule("21,22 * * * *");
        run(START, START.plusMinutes(3));
        assertEquals(1, cache.count);
    }

    @Test
    void changeOfHour() {
        CountingClearable cache = schedule("0 * * * *");
        run(START.withMinute(59), START.withMinute(59).plusMinutes(1));
        assertEquals(1, cache.count);
    }

    @Test
    void changeOfDay() {
        CountingClearable cache = schedule("0 0 * * *");
        LocalDateTime beforeMidnight = START.withHour(23).withMinute(59);

        run(beforeMidnight.minusHours(1), beforeMidnight.minusHours(1).plusMinutes(1));
        assertEquals(0, cache.count);
        run(beforeMidnight, beforeMidnight.plusMinutes(1));
        assertEquals(1, cache.count);
    }

    @Test
    void hourAndDayOfWeek() {
        // 1 is Sunday, 2 is Monday
        CountingClearable monday = schedule("21 10 * * 2");
        CountingClearable tuesday = schedule("21 10 * * 3");
        CountingClearable otherHour = schedule("21 11 * * 2");

        run(START, START.plusMinutes(1));
        assertEquals(1, monday.count);
        assertEquals(0, tuesday.count);
        assertEquals(0, otherHour.count);
    }

    @Test
    void month() {
        CountingClearable may = schedule("21 10 * 5 *");
        CountingClearable june = schedule("21 10 * 6 *");
        CountingClearable july = schedule("21 10 * 7 *");

        run(START, START.plusMinutes(1));
        assertEquals(0, may.count);
        assertEquals(1, june.count);
        assertEquals(0, july.count);
    }

    @Test
    void lastDayOfTheYear() {
        CountingClearable cache = schedule("59 23 31 12 *");
        LocalDateTime lastMinute = LocalDateTime.of(2026, 12, 31, 23, 59);

        run(lastMinute.minusDays(1), lastMinute.minusDays(1).plusMinutes(1));
        assertEquals(0, cache.count);
        run(lastMinute, lastMinute.plusMinutes(1));
        assertEquals(1, cache.count);
    }

    @Test
    void sundayAndSaturday() {
        CountingClearable sunday = schedule("21 10 * * 1");
        CountingClearable saturday = schedule("21 10 * * 7");

        run(START.minusDays(1), START.minusDays(1).plusMinutes(1));
        assertEquals(1, sunday.count);
        assertEquals(0, saturday.count);
        run(START.minusDays(2), START.minusDays(2).plusMinutes(1));
        assertEquals(1, sunday.count);
        assertEquals(1, saturday.count);
    }

    @Test
    void lateRunAfterChangeOfHour() {
        CountingClearable cache = schedule("58 10 * * *");
        run(START.withMinute(57), START.withMinute(57).plusMinutes(5));
        assertEquals(1, cache.count);
    }

    @Test
    void lateRunAfterChangeOfDay() {
        CountingClearable cache = schedule("58 23 15 6 *");
        LocalDateTime beforeMidnight = START.withHour(23).withMinute(57);
        run(beforeMidnight, beforeMidnight.plusMinutes(5));
        assertEquals(1, cache.count);
    }

    @ParameterizedTest
    @CsvSource({"+7, 60", "+45, 8", "+60, 6", "+90, 4", "+120, 3"})
    void intervals(String times, int evictions) {
        CountingClearable cache = schedule(times);
        int interval = Integer.parseInt(times.substring(1));
        runEveryMinute(START, interval * evictions);
        assertEquals(evictions, cache.count);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "+0",
                "+-5",
                "+x",
                "* * * *",
                "60 * * * *",
                "* 24 * * *",
                "* * 0 * *",
                "* * 32 * *",
                "* * * 0 *",
                "* * * 13 *",
                "* * * * 0",
                "* * * * 8",
                "x * * * *"
            })
    void invalidSchedules(String times) {
        CountingClearable cache = new CountingClearable();
        assertThrows(UserException.class, () -> scheduler.scheduleEviction(cache, times));
    }

    @Test
    void removedClearableIsNotEvicted() {
        CountingClearable removed = schedule("+1");
        CountingClearable kept = schedule("+1");
        scheduler.removeFromSchedule(removed);

        run(START, START.plusMinutes(1));
        assertEquals(0, removed.count);
        assertEquals(1, kept.count);
    }

    @Test
    void failingClearableDoesNotStopTheOthers() {
        Clearable failing = () -> {
            throw new IllegalStateException("expected by the test");
        };
        CountingClearable first = schedule("+1");
        scheduler.scheduleEviction(failing, "+1");
        CountingClearable second = schedule("+1");

        runEveryMinute(START, 2);
        assertEquals(2, first.count);
        assertEquals(2, second.count);
    }

    @Test
    void stopEndsTheThreadAndSchedulingStartsANewOne() throws Exception {
        schedule("+1");
        Thread first = scheduler.nextThread();
        assertTrue(first.isDaemon());
        scheduler.stop();
        first.join(TimeUnit.SECONDS.toMillis(30));
        assertFalse(first.isAlive());

        schedule("+1");
        Thread second = scheduler.nextThread();
        assertNotSame(first, second);
        assertTrue(second.isAlive());
    }

    @Test
    void removingTheLastClearableEndsTheThread() throws Exception {
        CountingClearable cache = schedule("+1");
        Thread thread = scheduler.nextThread();
        scheduler.removeFromSchedule(cache);
        thread.join(TimeUnit.SECONDS.toMillis(30));
        assertFalse(thread.isAlive());
    }

    private CountingClearable schedule(String times) {
        CountingClearable clearable = new CountingClearable();
        scheduler.scheduleEviction(clearable, times);
        return clearable;
    }

    private void runEveryMinute(LocalDateTime start, int minutes) {
        for (int i = 0; i < minutes; i++) {
            run(start.plusMinutes(i), start.plusMinutes(i + 1));
        }
    }

    private void run(LocalDateTime lastRun, LocalDateTime now) {
        scheduler.evictScheduled(toDate(lastRun), toDate(now));
    }

    private static Date toDate(LocalDateTime time) {
        return Date.from(time.atZone(ZoneId.systemDefault()).toInstant());
    }

    /** The scheduler only needs the log factory; a real configuration needs a broker factory on the classpath. */
    private static OpenJPAConfiguration configuration() {
        return (OpenJPAConfiguration) Proxy.newProxyInstance(
                TestClearableScheduler.class.getClassLoader(),
                new Class<?>[] {OpenJPAConfiguration.class},
                (proxy, method, args) -> {
                    if ("getLogFactory".equals(method.getName())) {
                        return new NoneLogFactory();
                    }
                    throw new UnsupportedOperationException(method.toString());
                });
    }

    private static class CountingClearable implements Clearable {
        int count;

        @Override
        public void clear() {
            count++;
        }
    }

    /** Records the threads that the scheduler starts. */
    private static class RecordingScheduler extends ClearableScheduler {
        private final BlockingQueue<Thread> threads = new LinkedBlockingQueue<>();

        RecordingScheduler() {
            super(configuration());
        }

        @Override
        public void run() {
            threads.add(Thread.currentThread());
            super.run();
        }

        Thread nextThread() throws InterruptedException {
            Thread thread = threads.poll(30, TimeUnit.SECONDS);
            assertTrue(thread != null, "no scheduler thread was started");
            return thread;
        }
    }
}
