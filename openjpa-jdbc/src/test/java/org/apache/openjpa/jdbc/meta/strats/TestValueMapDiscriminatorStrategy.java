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
package org.apache.openjpa.jdbc.meta.strats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.Discriminator;
import org.apache.openjpa.jdbc.meta.MappingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Lookup of the class of a discriminator value, with and without threads that build the value map again.
 */
class TestValueMapDiscriminatorStrategy {

    private static final int THREADS = 8;
    private static final int LOOKUPS = 2_000;
    private static final long TIMEOUT_SECONDS = 30;

    private MappingRepository repository;
    private BaseMapping base;
    private ValueMapDiscriminatorStrategy strategy;

    static class Base {}

    static class First extends Base {}

    static class Second extends Base {}

    static class Late extends Base {}

    /**
     * A mapping whose subclasses are set by the test. It counts how often they are read to build the value map.
     */
    private static class BaseMapping extends ClassMapping {

        private static final long serialVersionUID = 1L;

        private volatile ClassMapping[] subclasses = new ClassMapping[0];
        private volatile Runnable onRead = () -> {};
        private int reads;

        BaseMapping(MappingRepository repository) {
            super(Base.class, repository);
        }

        @Override
        public ClassMapping[] getJoinablePCSubclassMappings() {
            reads++;
            onRead.run();
            return subclasses;
        }
    }

    private static class SubclassMapping extends ClassMapping {

        private static final long serialVersionUID = 1L;

        SubclassMapping(Class<?> type, MappingRepository repository, Object value) {
            super(type, repository);
            getDiscriminator().setValue(value);
        }
    }

    @BeforeEach
    void setUp() {
        JDBCConfiguration conf = new JDBCConfigurationImpl(false, false);
        conf.setDBDictionary("derby");
        repository = new MappingRepository();
        repository.setConfiguration(conf);
        base = new BaseMapping(repository);
        base.getDiscriminator().setValue("base");
        base.subclasses = new ClassMapping[] {
            new SubclassMapping(First.class, repository, 1), new SubclassMapping(Second.class, repository, "second")
        };
        strategy = new ValueMapDiscriminatorStrategy();
        strategy.setDiscriminator(base.getDiscriminator());
    }

    @Test
    void knownValuesBuildTheMapOnce() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(Base.class, strategy.getClass("base", null));
            assertEquals(First.class, strategy.getClass(1, null));
            assertEquals(Second.class, strategy.getClass("second", null));
        }
        assertEquals(1, base.reads);
    }

    @Test
    void nullValue() throws Exception {
        base.getDiscriminator().setValue(Discriminator.NULL);
        assertEquals(Base.class, strategy.getClass(null, null));
        assertEquals(Base.class, strategy.getClass(null, null));
        assertEquals(First.class, strategy.getClass(1, null));
        assertEquals(1, base.reads);
    }

    @Test
    void unknownValueFailsEachTime() throws Exception {
        assertEquals(Base.class, strategy.getClass("base", null));
        for (int i = 0; i < 3; i++) {
            assertUnknown("missing");
            assertUnknown(null);
        }
        // each of them looks for new subclasses
        assertEquals(7, base.reads);
        assertEquals(Base.class, strategy.getClass("base", null));
    }

    @Test
    void unknownValueAsFirstLookupBuildsTheMapOnce() {
        assertUnknown("missing");
        assertEquals(1, base.reads);
    }

    @Test
    void subclassRegisteredAfterFirstLookup() throws Exception {
        assertEquals(Second.class, strategy.getClass("second", null));
        assertUnknown("late");

        registerLate();

        assertEquals(Late.class, strategy.getClass("late", null));
        assertEquals(Base.class, strategy.getClass("base", null));
        assertEquals(First.class, strategy.getClass(1, null));
        assertEquals(Second.class, strategy.getClass("second", null));
    }

    /**
     * One thread is stopped while it builds the map again; the others must still find the known values.
     */
    @Test
    void knownValueIsFoundDuringRebuild() throws Exception {
        assertEquals(First.class, strategy.getClass(1, null));
        registerLate();
        CountDownLatch rebuilding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        base.onRead = () -> {
            rebuilding.countDown();
            await(release);
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Class<?>> late = pool.submit(() -> strategy.getClass("late", null));
            await(rebuilding);
            Future<Class<?>> known = pool.submit(() -> strategy.getClass(1, null));
            assertEquals(First.class, known.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            release.countDown();
            assertEquals(Late.class, late.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void lookupsWhileTheMapIsRebuilt() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                boolean rebuild = i % 4 == 0;
                results.add(pool.submit(() -> {
                    await(start);
                    for (int j = 0; j < LOOKUPS; j++) {
                        assertEquals(Base.class, strategy.getClass("base", null));
                        assertEquals(First.class, strategy.getClass(1, null));
                        assertEquals(Second.class, strategy.getClass("second", null));
                        if (rebuild) {
                            assertThrows(ClassNotFoundException.class, () -> strategy.getClass("missing", null));
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            registerLate();
            assertEquals(Late.class, strategy.getClass("late", null));
            for (Future<?> result : results) {
                result.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * The mapping repository can be written to a file, and its strategies with it.
     */
    @Test
    void serialization() throws Exception {
        assertEquals(First.class, strategy.getClass(1, null));
        // the discriminator leads to the whole repository, which is not the subject here
        strategy.disc = null;

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(strategy);
        }
        ValueMapDiscriminatorStrategy copy;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            copy = (ValueMapDiscriminatorStrategy) in.readObject();
        }

        assertEquals(First.class, copy.getClass(1, null));
        copy.setDiscriminator(base.getDiscriminator());
        registerLate();
        assertEquals(Late.class, copy.getClass("late", null));
        assertEquals(Second.class, copy.getClass("second", null));
    }

    private void registerLate() {
        base.subclasses = new ClassMapping[] {
            base.subclasses[0], base.subclasses[1], new SubclassMapping(Late.class, repository, "late")
        };
    }

    private void assertUnknown(Object value) {
        ClassNotFoundException e = assertThrows(ClassNotFoundException.class, () -> strategy.getClass(value, null));
        assertEquals(
                "Could not map discriminator value \"" + value + "\" to any known subclasses of the requested class \""
                        + Base.class.getName() + "\" (known discriminator values: [1, base, second]).",
                e.getMessage());
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
