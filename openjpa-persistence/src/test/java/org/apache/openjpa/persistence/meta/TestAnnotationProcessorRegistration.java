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
package org.apache.openjpa.persistence.meta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;

import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks that the metamodel annotation processor is registered as a service in
 * openjpa-persistence, so that javac finds it without a -processor option, and that
 * it only generates sources when -Aopenjpa.metamodel=true is given.
 */
class TestAnnotationProcessorRegistration {
    private static final String ENTITY_SOURCE = "package sample;\n"
            + "@jakarta.persistence.Entity\n"
            + "public class Item {\n"
            + "    @jakarta.persistence.Id\n"
            + "    private long id;\n"
            + "    private String name;\n"
            + "}\n";

    @TempDir
    Path tmp;

    @Test
    void processorIsRegisteredAsService() {
        boolean found = ServiceLoader.load(Processor.class, AnnotationProcessor6.class.getClassLoader()).stream()
                .anyMatch(p -> p.type() == AnnotationProcessor6.class);
        assertTrue(found, "AnnotationProcessor6 is not registered in META-INF/services");
    }

    @Test
    void metamodelIsGeneratedWhenEnabled() throws IOException {
        List<Diagnostic<? extends JavaFileObject>> diagnostics = compile("-Aopenjpa.metamodel=true");
        assertNoProblems(diagnostics);
        assertTrue(Files.exists(tmp.resolve("generated/sample/Item_.java")), "metamodel class was not generated");
    }

    @Test
    void nothingIsGeneratedByDefault() throws IOException {
        List<Diagnostic<? extends JavaFileObject>> diagnostics = compile();
        assertNoProblems(diagnostics);
        assertEquals(0, diagnostics.size(), "unexpected compiler messages: " + diagnostics);
        assertFalse(
                Files.exists(tmp.resolve("generated/sample/Item_.java")),
                "metamodel class was generated without -Aopenjpa.metamodel=true");
        assertTrue(Files.exists(tmp.resolve("classes/sample/Item.class")));
    }

    @Test
    void annotationsAreNotClaimedByDefault() {
        ProcessingEnvironment env = (ProcessingEnvironment) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] {ProcessingEnvironment.class},
                (proxy, method, args) -> "getOptions".equals(method.getName()) ? Collections.emptyMap() : null);
        RoundEnvironment round = (RoundEnvironment) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {RoundEnvironment.class}, (proxy, method, args) -> {
                    throw new AssertionError("round environment used by an inactive processor");
                });
        AnnotationProcessor6 processor = new AnnotationProcessor6();
        processor.init(env);
        assertFalse(processor.process(Collections.emptySet(), round));
    }

    /**
     * Compiles the sample entity with the test class path as processor path and
     * without a -processor option, so the processors are found through the
     * service registration.
     */
    private List<Diagnostic<? extends JavaFileObject>> compile(String... extraOptions) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        Path src = tmp.resolve("src/sample/Item.java");
        Path classes = tmp.resolve("classes");
        Path generated = tmp.resolve("generated");
        Files.createDirectories(src.getParent());
        Files.createDirectories(classes);
        Files.createDirectories(generated);
        Files.write(src, ENTITY_SOURCE.getBytes(StandardCharsets.UTF_8));

        String classpath = System.getProperty("java.class.path");
        List<String> options = new ArrayList<>();
        options.add("-classpath");
        options.add(classpath);
        options.add("-processorpath");
        options.add(classpath);
        options.add("-d");
        options.add(classes.toString());
        options.add("-s");
        options.add(generated.toString());
        Collections.addAll(options, extraOptions);

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fm = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = fm.getJavaFileObjects(new File(src.toString()));
            boolean ok = compiler.getTask(null, fm, diagnostics, options, null, units)
                    .call();
            assertTrue(ok, "compilation failed: " + diagnostics.getDiagnostics());
        }
        return diagnostics.getDiagnostics();
    }

    private static void assertNoProblems(List<Diagnostic<? extends JavaFileObject>> diagnostics) {
        for (Diagnostic<? extends JavaFileObject> d : diagnostics) {
            assertFalse(
                    d.getKind() == Diagnostic.Kind.ERROR
                            || d.getKind() == Diagnostic.Kind.WARNING
                            || d.getKind() == Diagnostic.Kind.MANDATORY_WARNING,
                    "unexpected compiler message: " + d);
        }
    }
}
