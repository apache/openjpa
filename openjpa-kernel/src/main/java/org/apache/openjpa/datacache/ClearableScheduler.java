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

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.Map;
import java.util.Map.Entry;
import java.util.StringTokenizer;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.Clearable;
import org.apache.openjpa.lib.util.J2DoPrivHelper;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.StringUtil;
import org.apache.openjpa.util.UserException;

/**
 * Cron-style clearable eviction. Understands schedules based on cron format:
 * <li><code>minute hour mday month wday</code></li>
 * <li><code>+minute</code></li>
 * For example:
 * <code>15,30 6,19 2,10 1 2 </code>
 * Would run at 15 and 30 past the 6AM and 7PM, on the 2nd and 10th
 * of January when its a Monday. Months are 1 (January) to 12, days of the week are 1 (Sunday) to 7.
 * <code>+90</code> would run every 90 minutes, counted from the time the clearable is scheduled.
 *
 */
public class ClearableScheduler implements Runnable {

    private static final Localizer _loc = Localizer.forPackage(ClearableScheduler.class);

    private Map<Clearable, Schedule> _clearables = new ConcurrentHashMap<>();
    private boolean _stop = false;
    private int _interval = 1;
    private Log _log;
    private Thread _thread;

    public ClearableScheduler(OpenJPAConfiguration conf) {
        _log = conf.getLogFactory().getLog(OpenJPAConfiguration.LOG_DATACACHE);
    }

    /**
     * The interval time in minutes between scheduler checks. Defaults to 1.
     */
    public int getInterval() {
        return _interval;
    }

    /**
     * The interval time in minutes between scheduler checks. Defaults to 1.
     */
    public void setInterval(int interval) {
        _interval = interval;
    }

    /**
     * Stop the associated thread if there and stop the current runnable. A waiting thread is woken up and ends
     * without another eviction.
     */
    public synchronized void stop() {
        _stop = true;
        notifyAll();
    }

    /**
     * Schedule the given Clearable for clear to be called. Starts the scheduling thread
     * if not started.
     */
    public synchronized void scheduleEviction(Clearable clearable, String times) {
        if (times == null) {
            return;
        }

        Schedule schedule = new Schedule(times);
        _clearables.put(clearable, schedule);
        _stop = false;
        if (_thread == null) {
            _thread = J2DoPrivHelper.newDeamonThread(
                    this, _loc.get("scheduler-name").getMessage());
            _thread.start();
            if (_log.isTraceEnabled()) {
                _log.trace(_loc.get("scheduler-start", _thread.getName()));
            }
        }
    }

    /**
     * Remove the given Clearable from scheduling.
     */
    public synchronized void removeFromSchedule(Clearable clearable) {
        _clearables.remove(clearable);
        if (_clearables.size() == 0) {
            stop();
        }
    }

    @Override
    public void run() {
        if (_log.isTraceEnabled()) {
            _log.trace(_loc.get("scheduler-interval", _interval + ""));
        }

        Date lastRun = new Date();
        while (awaitNextRun()) {
            Date now = new Date();
            evictScheduled(lastRun, now);
            lastRun = now;
        }
        _log.info(_loc.get("scheduler-stop"));
    }

    /**
     * Wait for the interval to pass.
     *
     * @return false if the scheduler was stopped. The thread is released under the same lock, so that
     * {@link #scheduleEviction} either keeps this thread running or starts a new one.
     */
    private synchronized boolean awaitNextRun() {
        long end = System.nanoTime() + TimeUnit.MINUTES.toNanos(_interval);
        try {
            long remaining = end - System.nanoTime();
            while (!_stop && remaining > 0) {
                TimeUnit.NANOSECONDS.timedWait(this, remaining);
                remaining = end - System.nanoTime();
            }
        } catch (InterruptedException e) {
            _log.warn(_loc.get("scheduler-fail"), e);
            Thread.currentThread().interrupt();
            _stop = true;
        }
        if (_stop) {
            _thread = null; // be sure to deref the thread so it can restart
            return false;
        }
        return true;
    }

    /**
     * Evict all clearables with a scheduled time from <code>lastRun</code> (inclusive) to <code>now</code>
     * (exclusive). A clearable is evicted once, even if several of its scheduled times are in that range.
     */
    void evictScheduled(Date lastRun, Date now) {
        for (Entry<Clearable, Schedule> entry : _clearables.entrySet()) {
            if (!entry.getValue().matches(lastRun, now)) {
                continue;
            }
            Clearable clearable = entry.getKey();
            if (_log.isTraceEnabled()) {
                DateFormat fom = new SimpleDateFormat("E HH:mm:ss");
                _log.trace(_loc.get("scheduler-clear", clearable, fom.format(now)));
            }
            try {
                evict(clearable);
            } catch (RuntimeException e) {
                // keep the schedule of the other clearables running
                _log.warn(_loc.get("scheduler-clear-fail", clearable), e);
            }
        }
    }

    protected void evict(Clearable cache) {
        cache.clear();
    }

    /**
     * Simple class which represents the given time schedule.
     */
    private static class Schedule {

        private static final long MINUTE_IN_MS = TimeUnit.MINUTES.toMillis(1);
        private static final int[] WILDCARD = new int[0];

        private final int[] month;
        private final int[] dayOfMonth;
        private final int[] dayOfWeek;
        private final int[] hour;
        private final int[] min;

        /** Minutes between two evictions, or 0 for a cron style schedule. */
        private final int interval;
        /** The minute, counted from the epoch, that the interval starts at. */
        private final long startMinute;

        public Schedule(String date) {
            try {
                if (date.startsWith("+")) {
                    interval = Integer.parseInt(date.substring(1).trim());
                    if (interval < 1) {
                        throw new UserException(_loc.get("bad-interval", date));
                    }
                    startMinute = Math.floorDiv(System.currentTimeMillis(), MINUTE_IN_MS);
                    min = WILDCARD;
                    hour = WILDCARD;
                    dayOfMonth = WILDCARD;
                    month = WILDCARD;
                    dayOfWeek = WILDCARD;
                } else {
                    StringTokenizer token = new StringTokenizer(date, " \t");
                    if (token.countTokens() != 5) {
                        throw new UserException(_loc.get("bad-count", date));
                    }
                    interval = 0;
                    startMinute = 0;
                    min = parse(token.nextToken(), 0, 59);
                    hour = parse(token.nextToken(), 0, 23);
                    dayOfMonth = parse(token.nextToken(), 1, 31);
                    month = parse(token.nextToken(), 1, 12);
                    dayOfWeek = parse(token.nextToken(), 1, 7);
                }
            } catch (RuntimeException e) {
                throw new UserException(_loc.get("bad-schedule", date), e).setFatal(true);
            }
        }

        private static int[] parse(String token, int min, int max) {
            if ("*".equals(token.trim())) {
                return WILDCARD;
            }
            String[] tokens = StringUtil.split(token, ",", 0);
            int[] times = new int[tokens.length];
            for (int i = 0; i < tokens.length; i++) {
                try {
                    times[i] = Integer.parseInt(tokens[i]);
                } catch (NumberFormatException e) {
                    throw new UserException(_loc.get("not-number", token)).setFatal(true);
                }
                if (times[i] < min || times[i] > max) {
                    throw new UserException(_loc.get("not-range", token, String.valueOf(min), String.valueOf(max)))
                            .setFatal(true);
                }
            }
            return times;
        }

        /**
         * Whether a scheduled minute starts from <code>last</code> (inclusive) to <code>now</code> (exclusive).
         */
        boolean matches(Date last, Date now) {
            long minute = Math.floorDiv(last.getTime() + MINUTE_IN_MS - 1, MINUTE_IN_MS);
            for (; minute * MINUTE_IN_MS < now.getTime(); minute++) {
                if (matches(minute)) {
                    return true;
                }
            }
            return false;
        }

        private boolean matches(long epochMinute) {
            if (interval > 0) {
                return Math.floorMod(epochMinute - startMinute, interval) == 0;
            }
            ZonedDateTime time =
                    Instant.ofEpochMilli(epochMinute * MINUTE_IN_MS).atZone(ZoneId.systemDefault());
            return matches(min, time.getMinute())
                    && matches(hour, time.getHour())
                    && matches(dayOfMonth, time.getDayOfMonth())
                    && matches(month, time.getMonthValue())
                    // 1 is Sunday, as in java.util.Calendar
                    && matches(dayOfWeek, time.getDayOfWeek().getValue() % 7 + 1);
        }

        private static boolean matches(int[] scheduled, int value) {
            if (scheduled == WILDCARD) {
                return true;
            }
            for (int candidate : scheduled) {
                if (candidate == value) {
                    return true;
                }
            }
            return false;
        }
    }
}
