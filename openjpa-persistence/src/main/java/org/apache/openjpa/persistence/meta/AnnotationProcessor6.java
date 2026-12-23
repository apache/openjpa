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

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.function.Supplier;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.NamedEntityGraph;
import jakarta.persistence.NamedEntityGraphs;
import jakarta.persistence.NamedNativeQueries;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.SqlResultSetMapping;
import jakarta.persistence.SqlResultSetMappings;
import jakarta.persistence.metamodel.StaticMetamodel;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedOptions;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.MirroredTypeException;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.meta.MetaDataFactory;
import org.apache.openjpa.persistence.PersistenceMetaDataFactory;
import org.apache.openjpa.persistence.PersistentCollection;
import org.apache.openjpa.persistence.util.SourceCode;

/**
 * Annotation processing tool generates source code for a meta-model class given
 * the annotated source code of persistent entity.
 * <p>
 * This tool is invoked during compilation for JDK6 compiler if
 * <UL>
 * <LI>OpenJPA and JPA libraries are available in the compiler classpath
 * and <LI>Annotation Processor option <code>-Aopenjpa.metamodel=true</code> is specified.
 * </UL>
 * <br>
 * <B>Usage</B><br>
 * <code>$ javac -classpath path/to/openjpa-all.jar -Aopenjpa.metamodel=true mypackage/MyEntity.java</code><br>
 * will generate source code for canonical meta-model class <code>mypackage.MyEntity_.java</code>.
 * The source code is generated relative to the directory specified in <code>-s</code> option
 * of <code>javac</code> compiler and defaulted to the current directory.
 * <p>
 * The Annotation Processor also recognizes the following options (none of them are mandatory):<br>
 * <TABLE border="1">
 * <TR><TD>-Aopenjpa.log={log level}<TD>The logging level. Default is <code>WARN</code>. Permissible values are
 *     <code>TRACE</code>, <code>INFO</code>, <code>WARN</code> or <code> ERROR</code>.
 * <TR><TD>-Aopenjpa.source={n}          <TD>Java source version of the generated code. Default is <code>6</code>.
 * <TR><TD>-Aopenjpa.naming={class name} <TD>fully-qualified name of a class implementing
 * <code>org.apache.openjpa.meta.MetaDataFactory</code> that determines
 * the name of a meta-class given the name of the original persistent Java entity class. Defaults to
 * <code>org.apache.openjpa.persistence.PersistenceMetaDataFactory</code> which appends a underscore character
 * (<code>_</code>) to the original Java class name.
 * <TR><TD>-Aopenjpa.header={url}        <TD>
 * A url whose content will appear as comment header to the generated file(s). Recognizes special value
 * <code>ASL</code> for Apache Source License header as comment. By default adds a OpenJPA proprietary
 * text.
 * </TABLE>
 * <br>
 *
 * @author Pinaki Poddar
 *
 * @since 2.0.0
 *
 */
@SupportedAnnotationTypes({
    "jakarta.persistence.Entity",
    "jakarta.persistence.Embeddable",
    "jakarta.persistence.MappedSuperclass"
})
@SupportedOptions({
    "openjpa.log",
    "openjpa.source",
    "openjpa.naming",
    "openjpa.header",
    "openjpa.metamodel",
    "openjpa.addGeneratedAnnotation"
})
public class AnnotationProcessor6 extends AbstractProcessor {
    private SourceAnnotationHandler handler;
    private MetaDataFactory factory;
    private int generatedSourceVersion = 6;
    private CompileTimeLogger logger;
    private List<String> header = new ArrayList<>();
    private boolean active;
    private static Localizer _loc = Localizer.forPackage(AnnotationProcessor6.class);
    private SourceVersion supportedSourceVersion;
    private String addGeneratedOption;
    private Class<?> generatedAnnotation;
    private Date generationDate;

    /**
     * Category of members as per JPA 2.0 type system.
     *
     */
    private enum TypeCategory {
        ATTRIBUTE("jakarta.persistence.metamodel.SingularAttribute"),
        COLLECTION("jakarta.persistence.metamodel.CollectionAttribute"),
        SET("jakarta.persistence.metamodel.SetAttribute"),
        LIST("jakarta.persistence.metamodel.ListAttribute"),
        MAP("jakarta.persistence.metamodel.MapAttribute");

        private String type;

        private TypeCategory(String type) {
            this.type = type;
        }

        public String getMetaModelType() {
            return type;
        }
    }

    /**
     * Enumerates available java.util.* collection classes to categorize them
     * into corresponding JPA meta-model member type.
     */
    private static List<String> CLASSNAMES_LIST = Arrays.asList(new String[] {
        "java.util.List", "java.util.AbstractList",
        "java.util.AbstractSequentialList", "java.util.ArrayList",
        "java.util.Stack", "java.util.Vector"
    });

    private static List<String> CLASSNAMES_SET = Arrays.asList(new String[] {
        "java.util.Set", "java.util.AbstractSet", "java.util.EnumSet",
        "java.util.HashSet", "java.util.LinkedList", "java.util.LinkedHashSet",
        "java.util.SortedSet", "java.util.TreeSet"
    });
    private static List<String> CLASSNAMES_MAP = Arrays.asList(new String[] {
        "java.util.Map",
        "java.util.AbstractMap",
        "java.util.EnumMap",
        "java.util.HashMap",
        "java.util.Hashtable",
        "java.util.IdentityHashMap",
        "java.util.LinkedHashMap",
        "java.util.Properties",
        "java.util.SortedMap",
        "java.util.TreeMap"
    });
    private static List<String> CLASSNAMES_COLLECTION = Arrays.asList(new String[] {
        "java.util.Collection", "java.util.AbstractCollection",
        "java.util.AbstractQueue", "java.util.Queue",
        "java.util.PriorityQueue"
    });

    /**
     * Gets the fully-qualified name of member class in JPA 2.0 type system,
     * given the fully-qualified name of a Java class.
     *
     */
    private TypeCategory toMetaModelTypeCategory(TypeMirror mirror, String name, boolean persistentCollection) {
        if (mirror.getKind() == TypeKind.ARRAY && persistentCollection) {
            return TypeCategory.LIST;
        }
        if (CLASSNAMES_COLLECTION.contains(name)) {
            return TypeCategory.COLLECTION;
        }
        if (CLASSNAMES_LIST.contains(name)) {
            return TypeCategory.LIST;
        }
        if (CLASSNAMES_SET.contains(name)) {
            return TypeCategory.SET;
        }
        if (CLASSNAMES_MAP.contains(name)) {
            return TypeCategory.MAP;
        }
        return TypeCategory.ATTRIBUTE;
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        if (supportedSourceVersion != null) {
            return supportedSourceVersion;
        }
        return SourceVersion.latestSupported();
    }

    /**
     * Initialization.
     */
    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        active = "true".equalsIgnoreCase(getOptionValue("openjpa.metamodel"));
        if (!active) {
            return;
        }

        final String supported = getOptionValue("openjpa.processor.supportedversion");
        if (supported != null) {
            supportedSourceVersion = SourceVersion.valueOf(supported);
        } else { // default to ensure we don't log a false warning for every compilation, see OPENJPA-2300
            supportedSourceVersion = SourceVersion.latestSupported();
        }

        processingEnv
                .getMessager()
                .printMessage(Diagnostic.Kind.NOTE, _loc.get("mmg-tool-banner").toString());
        logger = new CompileTimeLogger(processingEnv, getOptionValue("openjpa.log"));
        setSourceVersion();
        setNamingPolicy();
        setHeader();
        handler = new SourceAnnotationHandler(processingEnv, logger);
        setAddGeneratedAnnotation();
        this.generationDate = new Date();
    }

    /**
     * The entry point for java compiler.
     * Does not claim the annotations unless metamodel generation is enabled, so that
     * other processors still get them when this one is only found on the processor path.
     */
    @Override
    public boolean process(Set<? extends TypeElement> annos, RoundEnvironment roundEnv) {
        if (!active) {
            return false;
        }
        if (!roundEnv.processingOver()) {
            Set<? extends Element> elements = roundEnv.getRootElements();
            for (Element e : elements) {
                if (e instanceof TypeElement) {
                    process((TypeElement) e);
                }
            }
        }
        return true;
    }

    /**
     * Generate meta-model source code for the given type.
     *
     * @return true if code is generated for the given element. false otherwise.
     */
    private boolean process(TypeElement e) {
        if (!handler.isAnnotatedAsEntity(e)) {
            return false;
        }

        Elements eUtils = processingEnv.getElementUtils();
        String originalClass = eUtils.getBinaryName((TypeElement) e).toString();
        String originalSimpleClass = e.getSimpleName().toString();
        String metaClass = factory.getMetaModelClassName(originalClass);

        SourceCode source = new SourceCode(metaClass);
        comment(source);
        annotate(source, originalClass);
        TypeElement supCls = handler.getPersistentSupertype(e);
        if (supCls != null) {
            String superName = factory.getMetaModelClassName(supCls.toString());
            source.getTopLevelClass().setSuper(superName);
        }
        try {
            PrintWriter writer = createSourceFile(originalClass, metaClass, e);
            SourceCode.Class modelClass = source.getTopLevelClass();
            Set<? extends Element> members = handler.getPersistentMembers(e);
            List<String> attributeNames = new ArrayList<>();

            for (Element m : members) {
                boolean isPersistentCollection = m.getAnnotation(PersistentCollection.class) != null;

                TypeMirror decl = handler.getDeclaredType(m);
                String fieldName = handler.getPersistentMemberName(m);
                String fieldType = handler.getDeclaredTypeName(decl, true, isPersistentCollection);
                TypeCategory typeCategory = toMetaModelTypeCategory(decl, fieldType, isPersistentCollection);
                String metaModelType = typeCategory.getMetaModelType();
                SourceCode.Field modelField = null;
                switch (typeCategory) {
                    case ATTRIBUTE:
                        modelField = modelClass.addField(fieldName, metaModelType);
                        modelField.addParameter(originalSimpleClass).addParameter(fieldType);
                        break;
                    case COLLECTION:
                    case LIST:
                    case SET:
                        TypeMirror param = handler.getTypeParameter(m, decl, 0, true);
                        String elementType = handler.getDeclaredTypeName(param);
                        modelField = modelClass.addField(fieldName, metaModelType);
                        modelField.addParameter(originalSimpleClass).addParameter(elementType);
                        break;
                    case MAP:
                        TypeMirror key = handler.getTypeParameter(m, decl, 0, false);
                        TypeMirror value = handler.getTypeParameter(m, decl, 1, true);
                        String keyType = handler.getDeclaredTypeName(key);
                        String valueType = handler.getDeclaredTypeName(value);
                        modelField = modelClass.addField(fieldName, metaModelType);
                        modelField
                                .addParameter(originalSimpleClass)
                                .addParameter(keyType)
                                .addParameter(valueType);
                        break;
                }
                modelField.makePublic().makeStatic().makeVolatile();
                attributeNames.add(fieldName);
            }

            // JPA 3.2: managed type constant
            addManagedTypeConstant(e, modelClass, originalSimpleClass);

            // JPA 3.2: String constants and TypedQueryReference fields for named queries
            addNamedQueryConstants(e, modelClass, originalSimpleClass);

            // JPA 3.2: String constants and EntityGraph fields for named entity graphs
            addNamedEntityGraphConstants(e, modelClass, originalSimpleClass);

            // JPA 3.2: String constants for result set mappings
            addResultSetMappingConstants(e, modelClass);

            // JPA 3.2: String constants for attribute names, added last so that attribute
            // fields and query, graph and mapping constants keep their names if one is the same
            for (String attributeName : attributeNames) {
                addStringConstant(modelClass, toConstantName(attributeName), attributeName);
            }

            source.write(writer);
            writer.flush();
            writer.close();
            return true;
        } catch (Exception e1) {
            logger.error(_loc.get("mmg-process-error", e.getQualifiedName()), e1);
            return false;
        }
    }

    private void addManagedTypeConstant(TypeElement e, SourceCode.Class modelClass, String originalSimpleClass) {
        String typeClass;
        if (e.getAnnotation(Entity.class) != null) {
            typeClass = "jakarta.persistence.metamodel.EntityType";
        } else if (e.getAnnotation(MappedSuperclass.class) != null) {
            typeClass = "jakarta.persistence.metamodel.MappedSuperclassType";
        } else if (e.getAnnotation(Embeddable.class) != null) {
            typeClass = "jakarta.persistence.metamodel.EmbeddableType";
        } else {
            return;
        }
        SourceCode.Field classField = modelClass.addField("class_", typeClass);
        classField.addParameter(originalSimpleClass);
        classField.makePublic().makeStatic().makeVolatile();
    }

    private void addNamedQueryConstants(TypeElement e, SourceCode.Class modelClass, String originalSimpleClass) {
        NamedQuery nq = e.getAnnotation(NamedQuery.class);
        if (nq != null) {
            addQuery(e, modelClass, originalSimpleClass, nq.name(), nq::resultClass);
        }
        NamedQueries nqs = e.getAnnotation(NamedQueries.class);
        if (nqs != null) {
            for (NamedQuery q : nqs.value()) {
                addQuery(e, modelClass, originalSimpleClass, q.name(), q::resultClass);
            }
        }
        NamedNativeQuery nnq = e.getAnnotation(NamedNativeQuery.class);
        if (nnq != null) {
            addQuery(e, modelClass, originalSimpleClass, nnq.name(), nnq::resultClass);
        }
        NamedNativeQueries nnqs = e.getAnnotation(NamedNativeQueries.class);
        if (nnqs != null) {
            for (NamedNativeQuery q : nnqs.value()) {
                addQuery(e, modelClass, originalSimpleClass, q.name(), q::resultClass);
            }
        }
    }

    /**
     * Adds the QUERY_ constant and the TypedQueryReference field of a named query. The type
     * argument of the field is the result class of the query, or Object if it declares none.
     */
    private void addQuery(
            TypeElement e,
            SourceCode.Class modelClass,
            String originalSimpleClass,
            String queryName,
            Supplier<Class<?>> resultClass) {
        addStringConstant(modelClass, "QUERY_" + toConstantName(queryName), queryName);

        String resultType = "java.lang.Object";
        TypeMirror mirror = getTypeMirror(resultClass);
        if (mirror != null && mirror.getKind() != TypeKind.VOID) {
            if (processingEnv.getTypeUtils().isSameType(mirror, e.asType())) {
                resultType = originalSimpleClass;
            } else {
                resultType = handler.getDeclaredTypeName(mirror);
            }
        }
        addReferenceField(
                modelClass,
                MetamodelImpl.toQueryReferenceFieldName(queryName),
                "jakarta.persistence.TypedQueryReference",
                resultType,
                queryName);
    }

    /**
     * Gets the type of a Class valued annotation member, which is not loadable at compile time.
     */
    private static TypeMirror getTypeMirror(Supplier<Class<?>> member) {
        try {
            member.get();
            return null;
        } catch (MirroredTypeException ex) {
            return ex.getTypeMirror();
        }
    }

    private void addNamedEntityGraphConstants(TypeElement e, SourceCode.Class modelClass, String originalSimpleClass) {
        NamedEntityGraph neg = e.getAnnotation(NamedEntityGraph.class);
        if (neg != null) {
            addEntityGraph(e, modelClass, originalSimpleClass, neg);
        }
        NamedEntityGraphs negs = e.getAnnotation(NamedEntityGraphs.class);
        if (negs != null) {
            for (NamedEntityGraph g : negs.value()) {
                addEntityGraph(e, modelClass, originalSimpleClass, g);
            }
        }
    }

    /**
     * Adds the GRAPH_ constant and the EntityGraph field of a named entity graph. A graph
     * without a name is named after the entity.
     */
    private void addEntityGraph(
            TypeElement e, SourceCode.Class modelClass, String originalSimpleClass, NamedEntityGraph graph) {
        String graphName = graph.name();
        if (graphName.isEmpty()) {
            Entity entity = e.getAnnotation(Entity.class);
            graphName = entity != null && !entity.name().isEmpty() ? entity.name() : originalSimpleClass;
        }
        addStringConstant(modelClass, "GRAPH_" + toConstantName(graphName), graphName);
        addReferenceField(
                modelClass,
                MetamodelImpl.toEntityGraphFieldName(graphName),
                "jakarta.persistence.EntityGraph",
                originalSimpleClass,
                graphName);
    }

    /**
     * Adds a static volatile field of the given parameterized type, skipping one whose name is
     * already taken.
     */
    private void addReferenceField(
            SourceCode.Class modelClass, String fieldName, String type, String typeArgument, String value) {
        SourceCode.Field f;
        try {
            f = modelClass.addField(fieldName, type);
        } catch (IllegalArgumentException ex) {
            logger.warn(_loc.get("mmg-duplicate-constant", fieldName, value));
            return;
        }
        f.addParameter(typeArgument);
        f.makePublic().makeStatic().makeVolatile();
    }

    private void addResultSetMappingConstants(TypeElement e, SourceCode.Class modelClass) {
        SqlResultSetMapping srm = e.getAnnotation(SqlResultSetMapping.class);
        if (srm != null) {
            addMappingConstant(modelClass, srm.name());
        }
        SqlResultSetMappings srms = e.getAnnotation(SqlResultSetMappings.class);
        if (srms != null) {
            for (SqlResultSetMapping m : srms.value()) {
                addMappingConstant(modelClass, m.name());
            }
        }
    }

    private void addMappingConstant(SourceCode.Class modelClass, String mappingName) {
        addStringConstant(modelClass, "MAPPING_" + toConstantName(mappingName), mappingName);
    }

    /**
     * Adds a String constant, skipping one whose name is already taken.
     */
    private void addStringConstant(SourceCode.Class modelClass, String constName, String value) {
        SourceCode.Field f;
        try {
            f = modelClass.addField(constName, "java.lang.String");
        } catch (IllegalArgumentException e) {
            logger.warn(_loc.get("mmg-duplicate-constant", constName, value));
            return;
        }
        f.setInitialValue(toStringLiteral(value));
        f.makePublic().makeStatic().makeFinal();
    }

    private static String toStringLiteral(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c < ' ') {
                sb.append(String.format("\\%03o", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    /**
     * Derives an attribute constant or the suffix of a QUERY_, GRAPH_ or MAPPING_ constant from the
     * given name as defined in section 5.1.1 of the JPA specification: lowercase characters
     * are turned into uppercase, with an underscore inserted where one is followed by an
     * uppercase character, and any other character that is not a letter or digit becomes
     * an underscore.
     */
    private static String toConstantName(String name) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(Character.toUpperCase(c));
                if (Character.isLowerCase(c) && i + 1 < name.length() && Character.isUpperCase(name.charAt(i + 1))) {
                    sb.append('_');
                }
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    private void annotate(SourceCode source, String originalClass) {
        SourceCode.Class cls = source.getTopLevelClass();
        cls.addAnnotation(StaticMetamodel.class.getName()).addArgument("value", originalClass + ".class", false);

        switch (this.addGeneratedOption) {
            case "false":
                return;

            case "force":
                cls.addAnnotation(javax.annotation.processing.Generated.class.getName())
                        .addArgument("value", this.getClass().getName())
                        .addArgument("date", this.generationDate.toString());
                break;

            case "auto":
            // fall through
            default:
                // only add the annotation if it is on the classpath for Java 6+.
                if (generatedAnnotation != null && generatedSourceVersion >= 6) {
                    cls.addAnnotation(generatedAnnotation.getName())
                            .addArgument("value", this.getClass().getName())
                            .addArgument("date", this.generationDate.toString());
                }
                break;
        }
    }

    private void comment(SourceCode source) {
        if (header.size() != 0) {
            source.addComment(false, header.toArray(new String[header.size()]));
        }
        String defaultHeader = _loc.get("mmg-tool-sign").getMessage();
        source.addComment(false, defaultHeader);
    }

    /**
     * Parse annotation processor option <code>-Aopenjpa.source=n</code> to detect
     * the source version for the generated classes.
     * n must be a integer. Default or wrong specification returns 6.
     */
    private void setSourceVersion() {
        String version = getOptionValue("openjpa.source");
        if (version != null) {
            try {
                generatedSourceVersion = Integer.parseInt(version);
            } catch (NumberFormatException e) {
                logger.warn(_loc.get("mmg-bad-source", version, 6));
                generatedSourceVersion = 6;
            }
        } else {
            generatedSourceVersion = 6;
        }
    }

    private void setNamingPolicy() {
        String policy = getOptionValue("openjpa.naming");
        if (policy != null) {
            try {
                factory = (MetaDataFactory) Class.forName(policy).newInstance();
            } catch (Throwable e) {
                logger.warn(_loc.get("mmg-bad-naming", policy, e));
                factory = new PersistenceMetaDataFactory();
            }
        } else {
            factory = new PersistenceMetaDataFactory();
        }
    }

    private void setHeader() {
        String headerOption = getOptionValue("openjpa.header");
        if (headerOption == null) {
            return;
        }
        if ("ASL".equalsIgnoreCase(headerOption)) {
            header.add(_loc.get("mmg-asl-header").getMessage());
        } else {
            try {
                URL url = new URL(headerOption);
                InputStream is = url.openStream();
                Scanner s = new Scanner(is);
                while (s.hasNextLine()) {
                    header.add(s.nextLine());
                }
            } catch (Throwable t) {

            }
        }
    }

    private void setAddGeneratedAnnotation() {
        this.addGeneratedOption = getOptionValue("openjpa.addGeneratedAnnotation");

        if (this.addGeneratedOption == null) {
            this.addGeneratedOption = "auto";
        }

        // JPA 3.2: prefer javax.annotation.processing.Generated (JDK 9+),
        // fall back to jakarta.annotation.Generated
        try {
            this.generatedAnnotation = Class.forName("javax.annotation.processing.Generated", false, null);
        } catch (ClassNotFoundException e) {
            try {
                this.generatedAnnotation = Class.forName("jakarta.annotation.Generated", false, null);
            } catch (ClassNotFoundException generatedNotFoundEx) {
                logger.trace(_loc.get("mmg-annotation-not-found"));
            }
        }
    }

    /**
     * Creates a file where source code of the given metaClass will be written.
     *
     */
    private PrintWriter createSourceFile(String originalClass, String metaClass, TypeElement e) throws IOException {
        JavaFileObject javaFile = processingEnv.getFiler().createSourceFile(metaClass, e);
        logger.info(_loc.get("mmg-process", javaFile.toUri().normalize()));
        return new PrintWriter(javaFile.openWriter());
    }

    /**
     * Get the value for the given keys, whoever matches first, in the current available options.
     */
    private String getOptionValue(String... keys) {
        Map<String, String> options = processingEnv.getOptions();
        for (String key : keys) {
            if (options.containsKey(key)) {
                return options.get(key);
            }
        }
        return null;
    }
}
