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
package org.apache.openjpa.persistence.jdbc;

import static org.apache.openjpa.persistence.jdbc.MappingTag.ASSOC_OVERRIDE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ASSOC_OVERRIDES;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ATTR_OVERRIDE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ATTR_OVERRIDES;
import static org.apache.openjpa.persistence.jdbc.MappingTag.CLASS_CRIT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.COLLECTION_TABLE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.COLUMN_RESULT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.CONTAINER_TABLE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.DATASTORE_ID_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.DISCRIM_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.DISCRIM_STRAT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.DISCRIM_VAL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.EAGER_FETCH_MODE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_CLASS_CRIT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_EMBEDDED_MAPPING;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_FK;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_INDEX;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_JOIN_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_JOIN_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_NONPOLY;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ELEM_STRAT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.EMBEDDED_MAPPING;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ENTITY_RESULT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ENUMERATED;
import static org.apache.openjpa.persistence.jdbc.MappingTag.FIELD_RESULT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.FK;
import static org.apache.openjpa.persistence.jdbc.MappingTag.INDEX;
import static org.apache.openjpa.persistence.jdbc.MappingTag.INHERITANCE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.JOIN_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.JOIN_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.JOIN_TABLE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_CLASS_CRIT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_EMBEDDED_MAPPING;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_FK;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_INDEX;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_JOIN_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_JOIN_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_NONPOLY;
import static org.apache.openjpa.persistence.jdbc.MappingTag.KEY_STRAT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAPPING_OVERRIDE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAPPING_OVERRIDES;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAP_KEY_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAP_KEY_ENUMERATED;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAP_KEY_JOIN_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAP_KEY_JOIN_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.MAP_KEY_TEMPORAL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.NONPOLY;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ORDER_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.ORDER_COLUMN;
import static org.apache.openjpa.persistence.jdbc.MappingTag.PK_JOIN_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.PK_JOIN_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.SECONDARY_TABLE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.SECONDARY_TABLES;
import static org.apache.openjpa.persistence.jdbc.MappingTag.SQL_RESULT_SET_MAPPING;
import static org.apache.openjpa.persistence.jdbc.MappingTag.SQL_RESULT_SET_MAPPINGS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.STRAT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.SUBCLASS_FETCH_MODE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.TABLE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.TABLE_GEN;
import static org.apache.openjpa.persistence.jdbc.MappingTag.TABLE_GENS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.TEMPORAL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.UNIQUE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.VERSION_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.VERSION_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.VERSION_STRAT;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_EMBEDDED_MAPPING;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_JOIN_COL;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_JOIN_COLS;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_MAPPING_OVERRIDE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_MAPPING_OVERRIDES;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_SECONDARY_TABLE;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_SECONDARY_TABLES;
import static org.apache.openjpa.persistence.jdbc.MappingTag.X_TABLE;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Modifier;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.persistence.AssociationOverride;
import jakarta.persistence.AssociationOverrides;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ColumnResult;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.ConstructorResult;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.EntityResult;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FieldResult;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Inheritance;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.JoinTable;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.MapKeyJoinColumns;
import jakarta.persistence.MapKeyTemporal;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.PrimaryKeyJoinColumns;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.SecondaryTables;
import jakarta.persistence.SqlResultSetMapping;
import jakarta.persistence.SqlResultSetMappings;
import jakarta.persistence.Table;
import jakarta.persistence.TableGenerator;
import jakarta.persistence.TableGenerators;
import jakarta.persistence.Temporal;
import jakarta.persistence.UniqueConstraint;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.identifier.DBIdentifier.DBIdentifierType;
import org.apache.openjpa.jdbc.identifier.QualifiedDBIdentifier;
import org.apache.openjpa.jdbc.kernel.EagerFetchModes;
import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.ClassMappingInfo;
import org.apache.openjpa.jdbc.meta.Discriminator;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.jdbc.meta.FieldMappingInfo;
import org.apache.openjpa.jdbc.meta.MappingInfo;
import org.apache.openjpa.jdbc.meta.MappingRepository;
import org.apache.openjpa.jdbc.meta.QueryResultMapping;
import org.apache.openjpa.jdbc.meta.QueryResultMapping.PCResult;
import org.apache.openjpa.jdbc.meta.SequenceMapping;
import org.apache.openjpa.jdbc.meta.ValueMapping;
import org.apache.openjpa.jdbc.meta.ValueMappingInfo;
import org.apache.openjpa.jdbc.meta.strats.EnumValueHandler;
import org.apache.openjpa.jdbc.meta.strats.FlatClassStrategy;
import org.apache.openjpa.jdbc.meta.strats.FullClassStrategy;
import org.apache.openjpa.jdbc.meta.strats.VerticalClassStrategy;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Schemas;
import org.apache.openjpa.jdbc.schema.Unique;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.meta.SourceTracker;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.StringUtil;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.meta.JavaTypes;
import org.apache.openjpa.meta.MetaDataContext;
import org.apache.openjpa.meta.QueryMetaData;
import org.apache.openjpa.persistence.AnnotationPersistenceMetaDataParser;
import org.apache.openjpa.persistence.MixedLockLevelsHelper;
import org.apache.openjpa.util.InternalException;
import org.apache.openjpa.util.MetaDataException;
import org.apache.openjpa.util.UnsupportedException;
import org.apache.openjpa.util.UserException;

/**
 * Persistence annotation mapping parser.
 *
 * @author Pinaki Poddar
 * @author Steve Kim
 * @author Abe White
 */
public class AnnotationPersistenceMappingParser extends AnnotationPersistenceMetaDataParser {

    protected static final int TRUE = 1;
    protected static final int FALSE = 2;

    private static final Localizer _loc = Localizer.forPackage(AnnotationPersistenceMappingParser.class);

    private static final Map<Class<?>, MappingTag> _tags = new HashMap<>();

    private final DBDictionary _dict;

    // unnamed package-level table generators, the recipe for the default
    // generator of the entities in the package
    private final Map<Package, TableGenerator> _pkgTableGens = new HashMap<>();

    static {
        _tags.put(AssociationOverride.class, ASSOC_OVERRIDE);
        _tags.put(AssociationOverrides.class, ASSOC_OVERRIDES);
        _tags.put(AttributeOverride.class, ATTR_OVERRIDE);
        _tags.put(AttributeOverrides.class, ATTR_OVERRIDES);
        _tags.put(jakarta.persistence.Column.class, COL);
        _tags.put(ColumnResult.class, COLUMN_RESULT);
        _tags.put(DiscriminatorColumn.class, DISCRIM_COL);
        _tags.put(DiscriminatorValue.class, DISCRIM_VAL);
        _tags.put(ElementColumn.class, ELEM_COL);
        _tags.put(ElementColumns.class, ELEM_COLS);
        _tags.put(ElementEmbeddedMapping.class, ELEM_EMBEDDED_MAPPING);
        _tags.put(ElementStrategy.class, ELEM_STRAT);
        _tags.put(EntityResult.class, ENTITY_RESULT);
        _tags.put(Enumerated.class, ENUMERATED);
        _tags.put(FieldResult.class, FIELD_RESULT);
        _tags.put(Inheritance.class, INHERITANCE);
        _tags.put(JoinColumn.class, JOIN_COL);
        _tags.put(JoinColumns.class, JOIN_COLS);
        _tags.put(JoinTable.class, JOIN_TABLE);
        _tags.put(KeyColumn.class, KEY_COL);
        _tags.put(KeyColumns.class, KEY_COLS);
        _tags.put(KeyClassCriteria.class, KEY_CLASS_CRIT);
        _tags.put(KeyEmbeddedMapping.class, KEY_EMBEDDED_MAPPING);
        _tags.put(KeyForeignKey.class, KEY_FK);
        _tags.put(KeyIndex.class, KEY_INDEX);
        _tags.put(KeyJoinColumn.class, KEY_JOIN_COL);
        _tags.put(KeyJoinColumns.class, KEY_JOIN_COLS);
        _tags.put(KeyNonpolymorphic.class, KEY_NONPOLY);
        _tags.put(KeyStrategy.class, KEY_STRAT);
        _tags.put(MapKeyColumn.class, MAP_KEY_COL);
        _tags.put(MapKeyEnumerated.class, MAP_KEY_ENUMERATED);
        _tags.put(MapKeyJoinColumn.class, MAP_KEY_JOIN_COL);
        _tags.put(MapKeyJoinColumns.class, MAP_KEY_JOIN_COLS);
        _tags.put(MapKeyTemporal.class, MAP_KEY_TEMPORAL);
        _tags.put(PrimaryKeyJoinColumn.class, PK_JOIN_COL);
        _tags.put(PrimaryKeyJoinColumns.class, PK_JOIN_COLS);
        _tags.put(SecondaryTable.class, SECONDARY_TABLE);
        _tags.put(SecondaryTables.class, SECONDARY_TABLES);
        _tags.put(SqlResultSetMapping.class, SQL_RESULT_SET_MAPPING);
        _tags.put(SqlResultSetMappings.class, SQL_RESULT_SET_MAPPINGS);
        _tags.put(Table.class, TABLE);
        _tags.put(Temporal.class, TEMPORAL);
        _tags.put(TableGenerator.class, TABLE_GEN);
        _tags.put(TableGenerators.class, TABLE_GENS);
        _tags.put(ClassCriteria.class, CLASS_CRIT);
        _tags.put(Columns.class, COLS);
        _tags.put(ContainerTable.class, CONTAINER_TABLE);
        _tags.put(CollectionTable.class, COLLECTION_TABLE);
        _tags.put(DataStoreIdColumn.class, DATASTORE_ID_COL);
        _tags.put(DiscriminatorStrategy.class, DISCRIM_STRAT);
        _tags.put(EagerFetchMode.class, EAGER_FETCH_MODE);
        _tags.put(ElementClassCriteria.class, ELEM_CLASS_CRIT);
        _tags.put(ElementForeignKey.class, ELEM_FK);
        _tags.put(ElementIndex.class, ELEM_INDEX);
        _tags.put(ElementJoinColumn.class, ELEM_JOIN_COL);
        _tags.put(ElementJoinColumns.class, ELEM_JOIN_COLS);
        _tags.put(ElementNonpolymorphic.class, ELEM_NONPOLY);
        _tags.put(EmbeddedMapping.class, EMBEDDED_MAPPING);
        _tags.put(ForeignKey.class, FK);
        _tags.put(Index.class, INDEX);
        _tags.put(MappingOverride.class, MAPPING_OVERRIDE);
        _tags.put(MappingOverrides.class, MAPPING_OVERRIDES);
        _tags.put(Nonpolymorphic.class, NONPOLY);
        _tags.put(OrderColumn.class, ORDER_COL);
        _tags.put(jakarta.persistence.OrderColumn.class, ORDER_COLUMN);
        _tags.put(Strategy.class, STRAT);
        _tags.put(SubclassFetchMode.class, SUBCLASS_FETCH_MODE);
        _tags.put(Unique.class, UNIQUE);
        _tags.put(VersionColumn.class, VERSION_COL);
        _tags.put(VersionColumns.class, VERSION_COLS);
        _tags.put(VersionStrategy.class, VERSION_STRAT);
        _tags.put(XEmbeddedMapping.class, X_EMBEDDED_MAPPING);
        _tags.put(XJoinColumn.class, X_JOIN_COL);
        _tags.put(XJoinColumns.class, X_JOIN_COLS);
        _tags.put(XMappingOverride.class, X_MAPPING_OVERRIDE);
        _tags.put(XMappingOverrides.class, X_MAPPING_OVERRIDES);
        _tags.put(XSecondaryTable.class, X_SECONDARY_TABLE);
        _tags.put(XSecondaryTables.class, X_SECONDARY_TABLES);
        _tags.put(XTable.class, X_TABLE);
    }

    public AnnotationPersistenceMappingParser(JDBCConfiguration conf) {
        super(conf);
        _dict = conf.getDBDictionaryInstance();
    }

    @Override
    public void clear() {
        super.clear();
        _pkgTableGens.clear();
    }

    @Override
    protected boolean addPackageGenerator(Package pkg, String name, GenerationType strategy) {
        TableGenerator gen = (pkg == null || strategy != GenerationType.TABLE) ? null : _pkgTableGens.get(pkg);
        if (gen == null) {
            return super.addPackageGenerator(pkg, name, strategy);
        }
        parseTableGenerator(pkg, gen, name);
        return true;
    }

    @Override
    protected void parsePackageMappingAnnotations(Package pkg) {
        MappingTag tag;
        for (Annotation anno : pkg.getDeclaredAnnotations()) {
            tag = _tags.get(anno.annotationType());
            if (tag == null) {
                handleUnknownPackageMappingAnnotation(pkg, anno);
                continue;
            }

            switch (tag) {
                case TABLE_GEN:
                    parseTableGenerator(pkg, (TableGenerator) anno);
                    break;
                case TABLE_GENS:
                    for (TableGenerator tg : ((TableGenerators) anno).value()) {
                        parseTableGenerator(pkg, tg);
                    }
                    break;
                default:
                    throw new UnsupportedException(_loc.get("unsupported", pkg, anno.toString()));
            }
        }
    }

    /**
     * Allow subclasses to handle unknown annotations.
     */
    protected boolean handleUnknownPackageMappingAnnotation(Package pkg, Annotation anno) {
        return false;
    }

    /**
     * Parse @TableGenerator.
     */
    private void parseTableGenerator(AnnotatedElement el, TableGenerator gen) {
        String name = gen.name();
        if (StringUtil.isEmpty(name)) {
            if (el instanceof Package pkg) {
                // the recipe for the default generator of the package
                _pkgTableGens.put(pkg, gen);
                return;
            }
            name = nameUnnamedGenerator();
        }
        parseTableGenerator(el, gen, name);
    }

    /**
     * Parse @TableGenerator under the given generator name.
     */
    private void parseTableGenerator(AnnotatedElement el, TableGenerator gen, String name) {
        Log log = getLog();
        if (log.isTraceEnabled()) {
            log.trace(_loc.get("parse-gen", name));
        }

        SequenceMapping meta = (SequenceMapping) getRepository().getCachedSequenceMetaData(name);
        if (meta != null) {
            if (log.isWarnEnabled()) {
                log.warn(_loc.get("dup-gen", name, el));
            }
            return;
        }

        meta = (SequenceMapping) getRepository().addSequenceMetaData(name);
        meta.setSequencePlugin(SequenceMapping.IMPL_VALUE_TABLE);
        meta.setTableIdentifier(toTableIdentifier(gen.schema(), gen.table()));
        meta.setPrimaryKeyColumnIdentifier(_dict.normalize(DBIdentifier.newColumn(gen.pkColumnName(), delimit())));
        meta.setSequenceColumnIdentifier(_dict.normalize(DBIdentifier.newColumn(gen.valueColumnName(), delimit())));
        meta.setPrimaryKeyValue(gen.pkColumnValue());
        meta.setInitialValue(gen.initialValue());
        meta.setAllocate(gen.allocationSize());
        meta.setSource(getSourceFile(), (el instanceof Class) ? el : null, SourceTracker.SRC_ANNOTATIONS);

        switch (gen.uniqueConstraints().length) {
            case 0:
                break; // nothing to do
            case 1:
                meta.setUniqueColumnsIdentifier(DBIdentifier.toArray(
                        gen.uniqueConstraints()[0].columnNames(), DBIdentifierType.COLUMN, delimit()));
                meta.setUniqueConstraintIdentifier(
                        _dict.normalize(DBIdentifier.newConstraint(gen.uniqueConstraints()[0].name(), delimit())));
                if (!StringUtil.isEmpty(gen.uniqueConstraints()[0].options())) {
                    meta.setUniqueConstraintOptions(gen.uniqueConstraints()[0].options());
                }
                break;
            default:
                log.warn(_loc.get("unique-many-on-seq-unsupported", el, name));
        }
        for (jakarta.persistence.Index index : gen.indexes()) {
            meta.addIndex(createIndex(meta, index));
        }
        if (!StringUtil.isEmpty(gen.options())) {
            meta.setOptions(gen.options());
        }
    }

    @Override
    protected void parseClassMappingAnnotations(ClassMetaData meta) {
        ClassMapping cm = (ClassMapping) meta;
        Class<?> cls = cm.getDescribedType();

        MappingTag tag;
        for (Annotation anno : cls.getDeclaredAnnotations()) {
            tag = _tags.get(anno.annotationType());
            if (tag == null) {
                handleUnknownClassMappingAnnotation(cm, anno);
                continue;
            }

            switch (tag) {
                case ASSOC_OVERRIDE:
                    parseAssociationOverrides(cm, (AssociationOverride) anno);
                    break;
                case ASSOC_OVERRIDES:
                    parseAssociationOverrides(cm, ((AssociationOverrides) anno).value());
                    break;
                case ATTR_OVERRIDE:
                    parseAttributeOverrides(cm, (AttributeOverride) anno);
                    break;
                case ATTR_OVERRIDES:
                    parseAttributeOverrides(cm, ((AttributeOverrides) anno).value());
                    break;
                case DISCRIM_COL:
                    parseDiscriminatorColumn(cm, (DiscriminatorColumn) anno);
                    break;
                case DISCRIM_VAL:
                    cm.getDiscriminator().getMappingInfo().setValue(((DiscriminatorValue) anno).value());
                    if (Modifier.isAbstract(cm.getDescribedType().getModifiers()) && getLog().isInfoEnabled()) {
                        getLog().info(_loc.get(
                                "discriminator-on-abstract-class",
                                cm.getDescribedType().getName()));
                    }
                    break;
                case INHERITANCE:
                    parseInheritance(cm, (Inheritance) anno);
                    break;
                case PK_JOIN_COL:
                    parsePrimaryKeyJoinColumns(cm, null, (PrimaryKeyJoinColumn) anno);
                    break;
                case PK_JOIN_COLS:
                    PrimaryKeyJoinColumns pkJoins = (PrimaryKeyJoinColumns) anno;
                    parsePrimaryKeyJoinColumns(cm, pkJoins.foreignKey(), pkJoins.value());
                    break;
                case SECONDARY_TABLE:
                    parseSecondaryTables(cm, (SecondaryTable) anno);
                    break;
                case SECONDARY_TABLES:
                    parseSecondaryTables(cm, ((SecondaryTables) anno).value());
                    break;
                case SQL_RESULT_SET_MAPPING:
                    parseSQLResultSetMappings(cm, (SqlResultSetMapping) anno);
                    break;
                case SQL_RESULT_SET_MAPPINGS:
                    parseSQLResultSetMappings(cm, ((SqlResultSetMappings) anno).value());
                    break;
                case TABLE:
                    parseTable(cm, (Table) anno);
                    break;
                case TABLE_GEN:
                    parseTableGenerator(cls, (TableGenerator) anno);
                    break;
                case TABLE_GENS:
                    for (TableGenerator tg : ((TableGenerators) anno).value()) {
                        parseTableGenerator(cls, tg);
                    }
                    break;
                case DATASTORE_ID_COL:
                    parseDataStoreIdColumn(cm, (DataStoreIdColumn) anno);
                    break;
                case DISCRIM_STRAT:
                    cm.getDiscriminator().getMappingInfo().setStrategy(((DiscriminatorStrategy) anno).value());
                    break;
                case FK:
                    parseForeignKey(cm.getMappingInfo(), (ForeignKey) anno);
                    break;
                case MAPPING_OVERRIDE:
                    parseMappingOverrides(cm, (MappingOverride) anno);
                    break;
                case MAPPING_OVERRIDES:
                    parseMappingOverrides(cm, ((MappingOverrides) anno).value());
                    break;
                case STRAT:
                    cm.getMappingInfo().setStrategy(((Strategy) anno).value());
                    break;
                case SUBCLASS_FETCH_MODE:
                    cm.setSubclassFetchMode(toEagerFetchModeConstant(((SubclassFetchMode) anno).value()));
                    break;
                case VERSION_COL:
                    parseVersionColumns(cm, (VersionColumn) anno);
                    break;
                case VERSION_COLS:
                    parseVersionColumns(cm, ((VersionColumns) anno).value());
                    break;
                case VERSION_STRAT:
                    cm.getVersion().getMappingInfo().setStrategy(((VersionStrategy) anno).value());
                    break;
                case X_MAPPING_OVERRIDE:
                    parseMappingOverrides(cm, (XMappingOverride) anno);
                    break;
                case X_MAPPING_OVERRIDES:
                    parseMappingOverrides(cm, ((XMappingOverrides) anno).value());
                    break;
                case X_TABLE:
                case X_SECONDARY_TABLE:
                case X_SECONDARY_TABLES:
                // no break; not supported yet
                default:
                    throw new UnsupportedException(_loc.get("unsupported", cm, anno));
            }
        }
    }

    /**
     * Allow subclasses to handle unknown annotations.
     */
    protected boolean handleUnknownClassMappingAnnotation(ClassMapping cls, Annotation anno) {
        return false;
    }

    /**
     * Parse @AssociationOverride(s).
     */
    private void parseAssociationOverrides(ClassMapping cm, AssociationOverride... assocs) {
        FieldMapping sup;
        JoinColumn[] scols;
        int unique;
        List<Column> jcols;
        JoinTable joinTbl;
        for (AssociationOverride assoc : assocs) {
            if (StringUtil.isEmpty(assoc.name())) {
                throw new MetaDataException(_loc.get("no-override-name", cm));
            }
            sup = (FieldMapping) cm.getDefinedSuperclassField(assoc.name());
            if (sup == null) {
                sup = (FieldMapping) cm.addDefinedSuperclassField(assoc.name(), Object.class, Object.class);
            }
            scols = assoc.joinColumns();
            joinTbl = assoc.joinTable();
            if ((scols == null || scols.length == 0) && joinTbl == null) {
                // continue;
                throw new MetaDataException(_loc.get("embed-override-name", sup, assoc.name()));
            }

            if (scols != null && scols.length > 0) {
                jcols = new ArrayList<>(scols.length);
                unique = 0;
                for (JoinColumn scol : scols) {
                    unique |= (scol.unique()) ? TRUE : FALSE;
                    jcols.add(newColumn(scol));
                }
                setColumns(sup, sup.getValueInfo(), jcols, unique);
                parseJpaForeignKey(sup.getValueInfo(), assoc.foreignKey(), scols);
            } else if (joinTbl != null) {
                parseJoinTable(sup, joinTbl);
            }
        }
    }

    /**
     * Parse @AttributeOverride(s).
     */
    private void parseAttributeOverrides(ClassMapping cm, AttributeOverride... attrs) {
        FieldMapping sup;
        for (AttributeOverride attr : attrs) {
            if (StringUtil.isEmpty(attr.name())) {
                throw new MetaDataException(_loc.get("no-override-name", cm));
            }

            // First check if this is the entity's own declared field.
            // @AttributeOverride on an entity class can override column
            // mappings for its own fields (not just inherited ones).
            FieldMapping ownField = cm.getDeclaredFieldMapping(attr.name());
            if (ownField != null) {
                if (attr.column() != null) {
                    parseColumns(ownField, attr.column());
                }
                continue;
            }

            sup = (FieldMapping) cm.getDefinedSuperclassField(attr.name());
            if (sup == null) {
                sup = (FieldMapping) cm.addDefinedSuperclassField(attr.name(), Object.class, Object.class);
            }
            if (attr.column() != null) {
                parseColumns(sup, attr.column());
            }
        }
    }

    /**
     * Parse inheritance @PrimaryKeyJoinColumn(s) and the foreign key of
     * the enclosing @PrimaryKeyJoinColumns, if any.
     */
    private void parsePrimaryKeyJoinColumns(
            ClassMapping cm, jakarta.persistence.ForeignKey fk, PrimaryKeyJoinColumn... joins) {
        List<Column> cols = new ArrayList<>(joins.length);
        for (PrimaryKeyJoinColumn join : joins) {
            cols.add(newColumn(join));
        }
        cm.getMappingInfo().setColumns(cols);
        parseJpaForeignKey(cm.getMappingInfo(), fk, joins);
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(PrimaryKeyJoinColumn join) {
        Column col = new Column();
        col.setFlag(Column.FLAG_PK_JOIN, true);
        if (!StringUtil.isEmpty(join.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(join.name(), delimit())));
        }
        if (!StringUtil.isEmpty(join.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(join.columnDefinition()));
        }
        if (!StringUtil.isEmpty(join.referencedColumnName())) {
            setTargetIdentifier(col, join.referencedColumnName());
        }
        if (!StringUtil.isEmpty(join.options())) {
            col.setOptions(join.options());
        }
        return col;
    }

    /**
     * Parse @SecondaryTable(s).
     */
    private void parseSecondaryTables(ClassMapping cm, SecondaryTable... tables) {
        ClassMappingInfo info = cm.getMappingInfo();

        List<Column> joins = null;
        for (SecondaryTable table : tables) {
            DBIdentifier sName = _dict.normalize(DBIdentifier.newTable(table.name(), delimit()));
            if (DBIdentifier.isEmpty(sName)) {
                throw new MetaDataException(_loc.get("second-name", cm));
            }
            if (!StringUtil.isEmpty(table.schema())) {
                DBIdentifier sSchema = _dict.normalize(DBIdentifier.newSchema(table.schema(), delimit()));
                sName = _dict.normalize(QualifiedDBIdentifier.newPath(sSchema, sName));
            }
            if (table.pkJoinColumns().length > 0) {
                joins = new ArrayList<>(table.pkJoinColumns().length);
                for (PrimaryKeyJoinColumn join : table.pkJoinColumns()) {
                    joins.add(newColumn(join));
                }
                info.setSecondaryTableJoinColumns(sName, joins);
            } else {
                info.addSecondaryTable(sName);
            }
            // Parse @ForeignKey on @SecondaryTable
            jakarta.persistence.ForeignKey jpaFk = table.foreignKey();
            if (jpaFk != null && jpaFk.value() == ConstraintMode.CONSTRAINT) {
                info.setSecondaryTableForeignKey(sName, newForeignKey(jpaFk));
            }
            if (!StringUtil.isEmpty(table.options())) {
                info.setSecondaryTableOptions(sName, table.options());
            }
            if (!StringUtil.isEmpty(table.comment())) {
                info.setSecondaryTableComment(sName, table.comment());
            }
            for (CheckConstraint check : table.check()) {
                info.addSecondaryTableCheckConstraint(sName, newCheckConstraint(check));
            }
            addUniqueConstraints(sName.getName(), cm, info, table.uniqueConstraints());
            addIndices(sName.getName(), cm, info, table.indexes());
        }
    }

    /**
     * Set class table.
     */
    private void parseTable(ClassMapping cm, Table table) {
        if (cm.isAbstract()) {
            throw new UserException(_loc.get("table-not-allowed", cm));
        }
        DBIdentifier tName = toTableIdentifier(table.schema(), table.name());
        if (!DBIdentifier.isNull(tName)) {
            cm.getMappingInfo().setTableIdentifier(tName);
        }
        if (!StringUtil.isEmpty(table.options())) {
            cm.getMappingInfo().setTableOptions(table.options());
        }
        if (!StringUtil.isEmpty(table.comment())) {
            cm.getMappingInfo().setTableComment(table.comment());
        }
        for (CheckConstraint check : table.check()) {
            cm.getMappingInfo().addTableCheckConstraint(newCheckConstraint(check));
        }
        addUniqueConstraints(tName.getName(), cm, cm.getMappingInfo(), table.uniqueConstraints());
        addIndices(tName.getName(), cm, cm.getMappingInfo(), table.indexes());
    }

    Unique createUniqueConstraint(MetaDataContext ctx, UniqueConstraint anno) {
        String[] columnNames = anno.columnNames();
        if (columnNames == null || columnNames.length == 0) {
            throw new UserException(_loc.get("unique-no-column", ctx));
        }
        DBIdentifier[] sColNames = DBIdentifier.toArray(columnNames, DBIdentifierType.COLUMN, delimit());
        Unique uniqueConstraint = new Unique();
        for (DBIdentifier sColName : sColNames) {
            if (DBIdentifier.isEmpty(sColName)) {
                throw new UserException(_loc.get("unique-empty-column", Arrays.toString(sColNames), ctx));
            }
            Column column = new Column();
            column.setIdentifier(sColName);
            uniqueConstraint.addColumn(column);
        }
        if (!StringUtil.isEmpty(anno.name())) {
            uniqueConstraint.setIdentifier(_dict.normalize(DBIdentifier.newConstraint(anno.name(), delimit())));
        }
        if (!StringUtil.isEmpty(anno.options())) {
            uniqueConstraint.setOptions(anno.options());
        }
        return uniqueConstraint;
    }

    void addUniqueConstraints(
            String table, MetaDataContext ctx, MappingInfo info, UniqueConstraint... uniqueConstraints) {
        for (UniqueConstraint anno : uniqueConstraints) {
            Unique unique = createUniqueConstraint(ctx, anno);
            unique.setTableIdentifier(_dict.normalize(DBIdentifier.newTable(table, delimit())));
            if (info instanceof ClassMappingInfo) {
                ((ClassMappingInfo) info).addUnique(_dict.normalize(DBIdentifier.newTable(table)), unique);
            } else if (info instanceof FieldMappingInfo) {
                ((FieldMappingInfo) info).addJoinTableUnique(unique);
            } else {
                throw new InternalException();
            }
        }
    }

    org.apache.openjpa.jdbc.schema.Index createIndex(MetaDataContext ctx, jakarta.persistence.Index anno) {
        org.apache.openjpa.jdbc.schema.Index idx =
                createIndex(_dict, delimit(), ctx, anno.name(), anno.columnList(), anno.unique());
        if (!StringUtil.isEmpty(anno.options())) {
            idx.setOptions(anno.options());
        }
        return idx;
    }

    /**
     * Create an index from the name, column list and uniqueness of a
     * <code>jakarta.persistence.Index</code> or its mapping file equivalent.
     */
    static org.apache.openjpa.jdbc.schema.Index createIndex(
            DBDictionary dict, boolean delimit, MetaDataContext ctx, String name, String columnNames, boolean unique) {
        if (StringUtil.isEmpty(columnNames)) {
            throw new UserException(_loc.get("index-no-column", ctx));
        }

        // Parse optional ASC/DESC sort direction from column names
        // per JPA spec: columnList = "col1 ASC, col2 DESC"
        String[] rawCols = columnNames.split(",");
        boolean[] descending = new boolean[rawCols.length];
        for (int i = 0; i < rawCols.length; i++) {
            String col = rawCols[i].trim();
            int space = col.indexOf(' ');
            if (space > 0) {
                String dir = col.substring(space + 1).trim().toUpperCase(Locale.ROOT);
                descending[i] = "DESC".equals(dir);
                col = col.substring(0, space);
            }
            rawCols[i] = col;
        }
        DBIdentifier[] sColNames = DBIdentifier.toArray(rawCols, DBIdentifierType.COLUMN, delimit);
        org.apache.openjpa.jdbc.schema.Index indx = new org.apache.openjpa.jdbc.schema.Index();
        for (int i = 0; i < sColNames.length; i++) {
            if (DBIdentifier.isEmpty(sColNames[i])) {
                throw new UserException(_loc.get("index-empty-column", Arrays.toString(sColNames), ctx));
            }
            Column column = new Column();
            column.setIdentifier(sColNames[i]);
            indx.addColumn(column);
            if (descending[i]) {
                indx.setColumnSortDirection(sColNames[i], true);
            }
        }
        indx.setUnique(unique);
        if (!StringUtil.isEmpty(name)) {
            indx.setIdentifier(dict.normalize(DBIdentifier.newConstraint(name, delimit)));
        }
        return indx;
    }

    void addIndices(String table, MetaDataContext ctx, MappingInfo info, jakarta.persistence.Index... indices) {
        for (jakarta.persistence.Index anno : indices) {
            org.apache.openjpa.jdbc.schema.Index idx = createIndex(ctx, anno);
            idx.setTableIdentifier(_dict.normalize(DBIdentifier.newTable(table, delimit())));
            if (info instanceof ClassMappingInfo classInfo) {
                classInfo.addIndex(_dict.normalize(DBIdentifier.newTable(table)), idx);
            } else if (info instanceof FieldMappingInfo fieldInfo) {
                fieldInfo.addJoinTableIndex(idx);
            } else {
                throw new InternalException();
            }
        }
    }

    /**
     * Form a qualified table name from a schema and table name.
     */
    private DBIdentifier toTableIdentifier(String schema, String table) {
        if (StringUtil.isEmpty(table)) {
            return DBIdentifier.NULL;
        }
        DBIdentifier tName = _dict.normalize(DBIdentifier.newTable(table, delimit()));
        DBIdentifier sName = _dict.normalize(DBIdentifier.newSchema(schema, delimit()));
        if (DBIdentifier.isEmpty(tName) || DBIdentifier.isEmpty(sName)) {
            return tName;
        }
        return _dict.normalize(QualifiedDBIdentifier.newPath(sName, tName));
    }

    /**
     * Parses the given annotation to create and cache a
     * {@link SQLResultSetMappingMetaData}.
     */
    private void parseSQLResultSetMappings(ClassMapping cm, SqlResultSetMapping... annos) {
        MappingRepository repos = (MappingRepository) getRepository();
        Log log = getLog();
        for (SqlResultSetMapping anno : annos) {
            if (log.isTraceEnabled()) {
                log.trace(_loc.get("parse-sqlrsmapping", anno.name()));
            }

            QueryResultMapping result = repos.getCachedQueryResultMapping(null, anno.name());
            if (result != null) {
                if (log.isWarnEnabled()) {
                    log.warn(_loc.get("dup-sqlrsmapping", anno.name(), cm));
                }
                continue;
            }

            result = repos.addQueryResultMapping(null, anno.name());
            result.setSource(getSourceFile(), cm.getDescribedType(), SourceTracker.SRC_ANNOTATIONS);

            for (EntityResult entity : anno.entities()) {
                QueryResultMapping.PCResult entityResult = result.addPCResult(entity.entityClass());
                entityResult.setLockLevel(MixedLockLevelsHelper.toLockLevel(entity.lockMode()));
                if (!StringUtil.isEmpty(entity.discriminatorColumn())) {
                    entityResult.addMapping(PCResult.DISCRIMINATOR, entity.discriminatorColumn());
                }

                for (FieldResult field : entity.fields()) {
                    DBIdentifier sColName = _dict.normalize(DBIdentifier.newColumn(field.column(), delimit()));
                    entityResult.addMapping(field.name(), sColName.getName());
                }
            }
            for (ConstructorResult constructorResult : anno.classes()) {
                QueryResultMapping.ConstructorResultInfo crInfo =
                        result.addConstructorResult(constructorResult.targetClass());
                for (ColumnResult col : constructorResult.columns()) {
                    crInfo.addColumn(col.name(), col.type());
                }
            }
            for (ColumnResult column : anno.columns()) {
                DBIdentifier sName = _dict.normalize(DBIdentifier.newColumn(column.name(), delimit()));
                result.addColumnResult(sName.getName(), toColumnResultType(column));
            }
        }
    }

    /**
     * Override to handle JPA 3.2 inline result set mapping members
     * (entities, classes, columns) on @NamedNativeQuery.
     */
    @Override
    protected void parseNamedNativeQueries(java.lang.reflect.AnnotatedElement el, NamedNativeQuery... queries) {
        super.parseNamedNativeQueries(el, queries);

        MappingRepository repos = (MappingRepository) getRepository();
        for (NamedNativeQuery query : queries) {
            EntityResult[] entities = query.entities();
            ConstructorResult[] classes = query.classes();
            ColumnResult[] columns = query.columns();

            if (entities.length == 0 && classes.length == 0 && columns.length == 0) {
                continue;
            }

            // create an implicit result set mapping named after the query
            String mappingName = query.name();
            QueryResultMapping result = repos.getCachedQueryResultMapping(null, mappingName);
            if (result != null) {
                continue;
            }

            result = repos.addQueryResultMapping(null, mappingName);
            result.setSource(
                    getSourceFile(), (el instanceof Class) ? (Class<?>) el : null, SourceTracker.SRC_ANNOTATIONS);

            for (EntityResult entity : entities) {
                QueryResultMapping.PCResult entityResult = result.addPCResult(entity.entityClass());
                entityResult.setLockLevel(MixedLockLevelsHelper.toLockLevel(entity.lockMode()));
                if (!StringUtil.isEmpty(entity.discriminatorColumn())) {
                    entityResult.addMapping(QueryResultMapping.PCResult.DISCRIMINATOR, entity.discriminatorColumn());
                }
                for (FieldResult field : entity.fields()) {
                    DBIdentifier sColName = _dict.normalize(DBIdentifier.newColumn(field.column(), delimit()));
                    entityResult.addMapping(field.name(), sColName.getName());
                }
            }
            for (ColumnResult column : columns) {
                DBIdentifier sName = _dict.normalize(DBIdentifier.newColumn(column.name(), delimit()));
                result.addColumnResult(sName.getName(), toColumnResultType(column));
            }

            // set the mapping name on the query metadata
            QueryMetaData meta = repos.searchQueryMetaDataByName(query.name());
            if (meta != null && StringUtil.isEmpty(meta.getResultSetMappingName())) {
                meta.setResultSetMappingName(mappingName);
            }
        }
    }

    /**
     * Return the Java type of the given scalar column result, or null if the
     * default JDBC type mapping of the column is used.
     */
    private static Class<?> toColumnResultType(ColumnResult column) {
        return (column.type() == void.class) ? null : column.type();
    }

    /**
     * Parse @DiscriminatorColumn.
     */
    private void parseDiscriminatorColumn(ClassMapping cm, DiscriminatorColumn dcol) {
        Column col = new Column();
        if (!StringUtil.isEmpty(dcol.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(dcol.name(), delimit())));
        }
        if (!StringUtil.isEmpty(dcol.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(dcol.columnDefinition()));
        }
        if (!StringUtil.isEmpty(dcol.options())) {
            col.setOptions(dcol.options());
        }
        Discriminator discrim = cm.getDiscriminator();
        switch (dcol.discriminatorType()) {
            case CHAR:
                col.setJavaType(JavaTypes.CHAR);
                discrim.setJavaType(JavaTypes.CHAR);
                break;
            case INTEGER:
                col.setJavaType(JavaTypes.INT);
                if (dcol.length() != 31) {
                    col.setSize(dcol.length());
                }
                discrim.setJavaType(JavaTypes.INT);
                break;
            default:
                col.setJavaType(JavaTypes.STRING);
                col.setSize(dcol.length());
                discrim.setJavaType(JavaTypes.STRING);
        }
        cm.getDiscriminator().getMappingInfo().setColumns(List.of(col));
    }

    /**
     * Parse @Inheritance.
     */
    private void parseInheritance(ClassMapping cm, Inheritance inherit) {
        ClassMappingInfo info = cm.getMappingInfo();
        switch (inherit.strategy()) {
            case SINGLE_TABLE:
                info.setHierarchyStrategy(FlatClassStrategy.ALIAS);
                break;
            case JOINED:
                info.setHierarchyStrategy(VerticalClassStrategy.ALIAS);
                break;
            case TABLE_PER_CLASS:
                info.setHierarchyStrategy(FullClassStrategy.ALIAS);
                break;
            default:
                throw new InternalException();
        }
    }

    /**
     * Parse class-level @MappingOverride(s).
     */
    private void parseMappingOverrides(ClassMapping cm, MappingOverride... overs) {
        FieldMapping sup;
        for (MappingOverride over : overs) {
            if (StringUtil.isEmpty(over.name())) {
                throw new MetaDataException(_loc.get("no-override-name", cm));
            }
            sup = (FieldMapping) cm.getDefinedSuperclassField(over.name());
            if (sup == null) {
                sup = (FieldMapping) cm.addDefinedSuperclassField(over.name(), Object.class, Object.class);
            }
            populate(sup, over);
        }
    }

    /**
     * Populate the given field from override data.
     */
    private void populate(FieldMapping fm, MappingOverride over) {
        if (over.containerTable().specified()) {
            parseContainerTable(fm, over.containerTable());
        }
        parseColumns(fm, over.columns());
        parseXJoinColumns(fm, fm.getValueInfo(), true, over.joinColumns());
        parseElementJoinColumns(fm, over.elementJoinColumns());
    }

    /**
     * Parse datastore identity information in @DataStoreIdColumn.
     */
    private void parseDataStoreIdColumn(ClassMapping cm, DataStoreIdColumn id) {
        Column col = new Column();
        if (!StringUtil.isEmpty(id.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(id.name(), delimit())));
        }
        if (!StringUtil.isEmpty(id.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(id.columnDefinition()));
        }
        if (id.precision() != 0) {
            col.setSize(id.precision());
        }
        col.setFlag(Column.FLAG_UNINSERTABLE, !id.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !id.updatable());
        cm.getMappingInfo().setColumns(List.of(col));
    }

    /**
     * Parse the given foreign key.
     */
    private void parseForeignKey(MappingInfo info, ForeignKey fk) {
        if (!fk.implicit()) {
            parseForeignKey(info, fk.name(), fk.enabled(), fk.deferred(), fk.deleteAction(), fk.updateAction());
        } else {
            info.setImplicitRelation(true);
            assertDefault(fk);
        }
    }

    /**
     * Set foreign key data on the given mapping info.
     */
    protected void parseForeignKey(
            MappingInfo info,
            String name,
            boolean enabled,
            boolean deferred,
            ForeignKeyAction deleteAction,
            ForeignKeyAction updateAction) {
        if (!enabled) {
            info.setCanForeignKey(false);
            return;
        }

        org.apache.openjpa.jdbc.schema.ForeignKey fk = new org.apache.openjpa.jdbc.schema.ForeignKey();
        if (!StringUtil.isEmpty(name)) {
            fk.setIdentifier(_dict.normalize(DBIdentifier.newForeignKey(name, delimit())));
        }
        fk.setDeferred(deferred);
        fk.setDeleteAction(toForeignKeyAction(deleteAction));
        fk.setUpdateAction(toForeignKeyAction(updateAction));
        info.setForeignKey(fk);
    }

    /**
     * Parse a JPA standard {@link jakarta.persistence.ForeignKey} annotation
     * and apply it to the given mapping info.
     */
    private void parseJpaForeignKey(MappingInfo info, jakarta.persistence.ForeignKey jpaFk) {
        if (jpaFk == null) {
            return;
        }
        ConstraintMode mode = jpaFk.value();
        if (mode == ConstraintMode.NO_CONSTRAINT) {
            // also drop the foreign key of a join column it overrides
            info.setForeignKey(null);
            info.setCanForeignKey(false);
            return;
        }
        if (mode == ConstraintMode.PROVIDER_DEFAULT) {
            return;
        }
        // ConstraintMode.CONSTRAINT — create a named physical FK
        info.setForeignKey(newForeignKey(jpaFk));
    }

    /**
     * Apply the given JPA standard foreign key of an annotation that groups
     * join columns, or if it is absent or the provider default, the first
     * foreign key of the join columns that is not the provider default.
     *
     * @param jpaFk the foreign key of the grouping annotation, or null
     * @param joins @JoinColumn, @PrimaryKeyJoinColumn or @MapKeyJoinColumn
     * annotations
     */
    private void parseJpaForeignKey(MappingInfo info, jakarta.persistence.ForeignKey jpaFk, Annotation... joins) {
        if (jpaFk == null || jpaFk.value() == ConstraintMode.PROVIDER_DEFAULT) {
            jpaFk = null;
            for (Annotation join : joins) {
                jakarta.persistence.ForeignKey joinFk;
                if (join instanceof JoinColumn jc) {
                    joinFk = jc.foreignKey();
                } else if (join instanceof PrimaryKeyJoinColumn pkjc) {
                    joinFk = pkjc.foreignKey();
                } else if (join instanceof MapKeyJoinColumn mkjc) {
                    joinFk = mkjc.foreignKey();
                } else {
                    throw new InternalException();
                }
                if (joinFk.value() != ConstraintMode.PROVIDER_DEFAULT) {
                    jpaFk = joinFk;
                    break;
                }
            }
        }
        parseJpaForeignKey(info, jpaFk);
    }

    /**
     * Create a schema foreign key with the name and definition of the given
     * JPA standard foreign key.
     */
    private org.apache.openjpa.jdbc.schema.ForeignKey newForeignKey(jakarta.persistence.ForeignKey jpaFk) {
        org.apache.openjpa.jdbc.schema.ForeignKey fk = new org.apache.openjpa.jdbc.schema.ForeignKey();
        if (!StringUtil.isEmpty(jpaFk.name())) {
            fk.setIdentifier(_dict.normalize(DBIdentifier.newForeignKey(jpaFk.name(), delimit())));
        }
        if (!StringUtil.isEmpty(jpaFk.foreignKeyDefinition())) {
            fk.setDefinition(jpaFk.foreignKeyDefinition());
        }
        if (!StringUtil.isEmpty(jpaFk.options())) {
            fk.setOptions(jpaFk.options());
        }
        return fk;
    }

    void assertDefault(ForeignKey fk) {
        boolean isDefault = StringUtil.isEmpty(fk.name())
                && fk.enabled()
                && !fk.deferred()
                && fk.deleteAction() == ForeignKeyAction.RESTRICT
                && fk.updateAction() == ForeignKeyAction.RESTRICT
                && fk.columnNames().length == 0
                && fk.specified();
        if (!isDefault) {
            throw new UserException(
                    _loc.get("implicit-non-default-fk", _cls, getSourceFile()).getMessage());
        }
    }

    /**
     * Convert our FK action enum to an internal OpenJPA action.
     */
    private int toForeignKeyAction(ForeignKeyAction action) {
        switch (action) {
            case RESTRICT:
                return org.apache.openjpa.jdbc.schema.ForeignKey.ACTION_RESTRICT;
            case CASCADE:
                return org.apache.openjpa.jdbc.schema.ForeignKey.ACTION_CASCADE;
            case NULL:
                return org.apache.openjpa.jdbc.schema.ForeignKey.ACTION_NULL;
            case DEFAULT:
                return org.apache.openjpa.jdbc.schema.ForeignKey.ACTION_DEFAULT;
            default:
                throw new InternalException();
        }
    }

    /**
     * Parse the given index.
     */
    private void parseIndex(MappingInfo info, Index idx) {
        parseIndex(info, idx.name(), idx.enabled(), idx.unique(), idx.columnNames());
    }

    /**
     * Set index data on the given mapping info.
     */
    protected void parseIndex(MappingInfo info, String name, boolean enabled, boolean unique) {
        parseIndex(info, name, enabled, unique, null);
    }

    /**
     * Set index data on the given mapping info, including optional explicit column names.
     */
    protected void parseIndex(MappingInfo info, String name, boolean enabled, boolean unique, String[] columnNames) {
        if (!enabled) {
            info.setCanIndex(false);
            return;
        }

        org.apache.openjpa.jdbc.schema.Index idx = new org.apache.openjpa.jdbc.schema.Index();
        if (!StringUtil.isEmpty(name)) {
            idx.setIdentifier(_dict.normalize(DBIdentifier.newConstraint(name, delimit())));
        }
        idx.setUnique(unique);

        if (columnNames != null) {
            for (String columnName : columnNames) {
                Column column = new Column();
                column.setIdentifier(_dict.normalize(DBIdentifier.newColumn(columnName, delimit())));
                idx.addColumn(column);
            }
        }

        info.setIndex(idx);
    }

    /**
     * Set unique data on the given mapping info.
     */
    private void parseUnique(FieldMapping fm, org.apache.openjpa.persistence.jdbc.Unique anno) {
        ValueMappingInfo info = fm.getValueInfo();
        if (!anno.enabled()) {
            info.setCanUnique(false);
            return;
        }

        org.apache.openjpa.jdbc.schema.Unique unq = new org.apache.openjpa.jdbc.schema.Unique();
        if (!StringUtil.isEmpty(anno.name())) {
            unq.setIdentifier(_dict.normalize(DBIdentifier.newIndex(anno.name(), delimit())));
        }
        unq.setDeferred(anno.deferred());
        info.setUnique(unq);
    }

    /**
     * Parse @VersionColumn(s).
     */
    private void parseVersionColumns(ClassMapping cm, VersionColumn... vcols) {
        if (vcols.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(vcols.length);
        for (VersionColumn vcol : vcols) {
            cols.add(newColumn(vcol, delimit()));
        }
        cm.getVersion().getMappingInfo().setColumns(cols);
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(VersionColumn anno, boolean delimit) {
        return newColumn(
                _dict,
                anno.name(),
                anno.nullable(),
                anno.insertable(),
                anno.updatable(),
                anno.columnDefinition(),
                anno.length(),
                anno.precision(),
                anno.scale(),
                anno.table(),
                delimit);
    }

    static Column newColumn(
            DBDictionary dict,
            String name,
            boolean nullable,
            boolean insertable,
            boolean updatable,
            String columnDefinition,
            int length,
            int precision,
            int scale,
            String table,
            boolean delimit) {
        Column col = new Column();
        col.setTableIdentifier(dict.normalize(DBIdentifier.newTable(table, delimit)));
        if (!StringUtil.isEmpty(name)) {
            col.setIdentifier(dict.normalize(DBIdentifier.newColumn(name, delimit)));
        }
        if (precision != 0) {
            col.setSize(precision);
        } else if (length != 255) {
            col.setSize(length);
        }
        col.setNotNull(!nullable);
        col.setDecimalDigits(scale);
        if (!StringUtil.isEmpty(columnDefinition)) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(columnDefinition));
            col.setType(Schemas.getJDBCType(col.getTypeIdentifier().getName()));
            col.setJavaType(
                    JavaTypes.getTypeCode(Schemas.getJavaType(col.getType(), col.getSize(), col.getDecimalDigits())));
        }
        col.setFlag(Column.FLAG_UNINSERTABLE, !insertable);
        col.setFlag(Column.FLAG_UNUPDATABLE, !updatable);

        return col;
    }

    /**
     * Parse class-level @XMappingOverride(s).
     */
    private void parseMappingOverrides(ClassMapping cm, XMappingOverride... overs) {
        FieldMapping sup;
        for (XMappingOverride over : overs) {
            if (StringUtil.isEmpty(over.name())) {
                throw new MetaDataException(_loc.get("no-override-name", cm));
            }
            sup = (FieldMapping) cm.getDefinedSuperclassField(over.name());
            if (sup == null) {
                sup = (FieldMapping) cm.addDefinedSuperclassField(over.name(), Object.class, Object.class);
            }
            populate(sup, over);
        }
    }

    /**
     * Populate the given field from override data.
     */
    private void populate(FieldMapping fm, XMappingOverride over) {
        if (over.containerTable().specified()) {
            parseContainerTable(fm, over.containerTable());
        }
        parseColumns(fm, over.columns());
        parseXJoinColumns(fm, fm.getValueInfo(), true, over.joinColumns());
        parseElementColumns(fm, over.elementColumns());
        parseElementJoinColumns(fm, over.elementJoinColumns());
        parseKeyColumns(fm, over.keyColumns());
        parseKeyJoinColumns(fm, over.keyJoinColumns());
    }

    /**
     * Parse @ElementColumn(s).
     */
    private void parseElementColumns(FieldMapping fm, ElementColumn... pcols) {
        if (pcols.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(pcols.length);
        int unique = 0;
        for (ElementColumn pcol : pcols) {
            cols.add(newColumn(pcol, delimit()));
            unique |= (pcol.unique()) ? TRUE : FALSE;
        }
        setColumns(fm, fm.getElementMapping().getValueInfo(), cols, unique);
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(ElementColumn anno, boolean delimit) {
        Column col = new Column();
        if (!StringUtil.isEmpty(anno.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(anno.name(), delimit)));
        }
        if (!StringUtil.isEmpty(anno.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(anno.columnDefinition()));
        }
        if (anno.precision() != 0) {
            col.setSize(anno.precision());
        } else if (anno.length() != 255) {
            col.setSize(anno.length());
        }
        col.setNotNull(!anno.nullable());
        col.setDecimalDigits(anno.scale());
        col.setFlag(Column.FLAG_UNINSERTABLE, !anno.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !anno.updatable());
        return col;
    }

    /**
     * Parse @KeyJoinColumn(s).
     */
    private void parseKeyJoinColumns(FieldMapping fm, KeyJoinColumn... joins) {
        if (joins.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(joins.length);
        int unique = 0;
        for (KeyJoinColumn join : joins) {
            cols.add(newColumn(join, delimit()));
            unique |= (join.unique()) ? TRUE : FALSE;
        }
        setColumns(fm, fm.getKeyMapping().getValueInfo(), cols, unique);
    }

    /**
     *  Create a new schema column with information from the given annotation.
     */
    private Column newColumn(KeyJoinColumn join, boolean delimit) {
        Column col = new Column();
        if (!StringUtil.isEmpty(join.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(join.name(), delimit)));
        }
        if (!StringUtil.isEmpty(join.columnDefinition())) {
            col.setIdentifier(DBIdentifier.newColumnDefinition(join.columnDefinition()));
        }
        if (!StringUtil.isEmpty(join.referencedColumnName())) {
            col.setTargetIdentifier(_dict.normalize(DBIdentifier.newColumn(join.referencedColumnName(), delimit)));
        }
        if (!StringUtil.isEmpty(join.referencedAttributeName())) {
            col.setTargetField(join.referencedAttributeName());
        }
        col.setNotNull(!join.nullable());
        col.setFlag(Column.FLAG_UNINSERTABLE, !join.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !join.updatable());
        return col;
    }

    /**
     * Translate the fetch mode enum value to the internal OpenJPA constant.
     */
    private static int toEagerFetchModeConstant(FetchMode mode) {
        switch (mode) {
            case NONE:
                return EagerFetchModes.EAGER_NONE;
            case JOIN:
                return EagerFetchModes.EAGER_JOIN;
            case PARALLEL:
                return EagerFetchModes.EAGER_PARALLEL;
            default:
                throw new InternalException();
        }
    }

    @Override
    protected void parseLobMapping(FieldMetaData fmd) {
        Column col = new Column();
        int typeCode = fmd.isElementCollection() ? fmd.getElement().getDeclaredTypeCode() : fmd.getDeclaredTypeCode();
        Class<?> type = fmd.isElementCollection() ? fmd.getElement().getDeclaredType() : fmd.getDeclaredType();

        if (typeCode == JavaTypes.STRING || type == char[].class || type == Character[].class) {
            col.setType(Types.CLOB);
        } else {
            col.setType(Types.BLOB);
        }
        if (fmd.isElementCollection()) {
            ((FieldMapping) fmd).getElementMapping().getValueInfo().setColumns(List.of(col));
        } else {
            ((FieldMapping) fmd).getValueInfo().setColumns(List.of(col));
        }
    }

    @Override
    protected void parseMemberMappingAnnotations(FieldMetaData fmd) {
        FieldMapping fm = (FieldMapping) fmd;
        AnnotatedElement el = (AnnotatedElement)
                getRepository().getMetaDataFactory().getDefaults().getBackingMember(fmd);

        MappingTag tag;
        for (Annotation anno : el.getDeclaredAnnotations()) {
            tag = _tags.get(anno.annotationType());
            if (tag == null) {
                handleUnknownMemberMappingAnnotation(fm, anno);
                continue;
            }

            switch (tag) {
                case ASSOC_OVERRIDE:
                    parseAssociationOverrides(fm, (AssociationOverride) anno);
                    break;
                case ASSOC_OVERRIDES:
                    parseAssociationOverrides(fm, ((AssociationOverrides) anno).value());
                    break;
                case ATTR_OVERRIDE:
                    parseAttributeOverrides(fm, (AttributeOverride) anno);
                    break;
                case ATTR_OVERRIDES:
                    parseAttributeOverrides(fm, ((AttributeOverrides) anno).value());
                    break;
                case COL:
                    parseColumns(fm, (jakarta.persistence.Column) anno);
                    break;
                case COLS:
                    parseColumns(fm, ((Columns) anno).value());
                    break;
                case ENUMERATED:
                    parseEnumerated(fm, (Enumerated) anno);
                    break;
                case JOIN_COL:
                    parseJoinColumns(fm, fm.getValueInfo(), true, (JoinColumn) anno);
                    break;
                case JOIN_COLS:
                    JoinColumns joins = (JoinColumns) anno;
                    parseJoinColumns(fm, fm.getValueInfo(), true, joins.value());
                    parseJpaForeignKey(fm.getValueInfo(), joins.foreignKey());
                    break;
                case JOIN_TABLE:
                    parseJoinTable(fm, (JoinTable) anno);
                    break;
                case KEY_CLASS_CRIT:
                    fm.getKeyMapping().getValueInfo().setUseClassCriteria(((KeyClassCriteria) anno).value());
                    break;
                case KEY_COL:
                    parseKeyColumns(fm, (KeyColumn) anno);
                    break;
                case KEY_COLS:
                    parseKeyColumns(fm, ((KeyColumns) anno).value());
                    break;
                case KEY_EMBEDDED_MAPPING:
                    KeyEmbeddedMapping kembed = (KeyEmbeddedMapping) anno;
                    parseEmbeddedMapping(
                            fm.getKeyMapping(),
                            _dict.normalize(DBIdentifier.newColumn(kembed.nullIndicatorColumnName(), delimit())),
                            DBIdentifier.newConstant(kembed.nullIndicatorAttributeName()),
                            kembed.overrides());
                    break;
                case KEY_FK:
                    KeyForeignKey kfk = (KeyForeignKey) anno;
                    parseForeignKey(
                            fm.getKeyMapping().getValueInfo(),
                            kfk.name(),
                            kfk.enabled(),
                            kfk.deferred(),
                            kfk.deleteAction(),
                            kfk.updateAction());
                    break;
                case KEY_INDEX:
                    KeyIndex kidx = (KeyIndex) anno;
                    parseIndex(fm.getKeyMapping().getValueInfo(), kidx.name(), kidx.enabled(), kidx.unique());
                    break;
                case KEY_JOIN_COL:
                    parseKeyJoinColumns(fm, (KeyJoinColumn) anno);
                    break;
                case KEY_JOIN_COLS:
                    parseKeyJoinColumns(fm, ((KeyJoinColumns) anno).value());
                    break;
                case KEY_NONPOLY:
                    fm.getKeyMapping().setPolymorphic(toPolymorphicConstant(((KeyNonpolymorphic) anno).value()));
                    break;
                case KEY_STRAT:
                    fm.getKeyMapping().getValueInfo().setStrategy(((KeyStrategy) anno).value());
                    break;
                case MAP_KEY_COL:
                    parseMapKeyColumn(fm, (MapKeyColumn) anno);
                    break;
                case MAP_KEY_ENUMERATED:
                    parseMapKeyEnumerated(fm, (MapKeyEnumerated) anno);
                    break;
                case MAP_KEY_JOIN_COL:
                    parseMapKeyJoinColumns(fm, null, (MapKeyJoinColumn) anno);
                    break;
                case MAP_KEY_JOIN_COLS:
                    MapKeyJoinColumns keyJoins = (MapKeyJoinColumns) anno;
                    parseMapKeyJoinColumns(fm, keyJoins.foreignKey(), keyJoins.value());
                    break;
                case PK_JOIN_COL:
                    parsePrimaryKeyJoinColumns(fm, null, (PrimaryKeyJoinColumn) anno);
                    break;
                case PK_JOIN_COLS:
                    PrimaryKeyJoinColumns pkJoins = (PrimaryKeyJoinColumns) anno;
                    parsePrimaryKeyJoinColumns(fm, pkJoins.foreignKey(), pkJoins.value());
                    break;
                case TABLE_GEN:
                    parseTableGenerator(el, (TableGenerator) anno);
                    break;
                case TABLE_GENS:
                    for (TableGenerator tg : ((TableGenerators) anno).value()) {
                        parseTableGenerator(el, tg);
                    }
                    break;
                case TEMPORAL:
                    parseTemporal(fm, (Temporal) anno);
                    break;
                case MAP_KEY_TEMPORAL:
                    parseMapKeyTemporal(fm, (MapKeyTemporal) anno);
                    break;
                case CLASS_CRIT:
                    fm.getValueInfo().setUseClassCriteria(((ClassCriteria) anno).value());
                    break;
                case CONTAINER_TABLE:
                    parseContainerTable(fm, (ContainerTable) anno);
                    break;
                case COLLECTION_TABLE:
                    parseCollectionTable(fm, (CollectionTable) anno);
                    break;
                case EAGER_FETCH_MODE:
                    fm.setEagerFetchMode(toEagerFetchModeConstant(((EagerFetchMode) anno).value()));
                    break;
                case ELEM_CLASS_CRIT:
                    fm.getElementMapping().getValueInfo().setUseClassCriteria(((ElementClassCriteria) anno).value());
                    break;
                case ELEM_COL:
                    parseElementColumns(fm, (ElementColumn) anno);
                    break;
                case ELEM_COLS:
                    parseElementColumns(fm, ((ElementColumns) anno).value());
                    break;
                case ELEM_EMBEDDED_MAPPING:
                    ElementEmbeddedMapping ee = (ElementEmbeddedMapping) anno;
                    parseEmbeddedMapping(
                            fm.getElementMapping(),
                            DBIdentifier.newConstant(ee.nullIndicatorAttributeName()),
                            _dict.normalize(DBIdentifier.newColumn(ee.nullIndicatorColumnName(), delimit())),
                            ee.overrides());
                    break;
                case ELEM_FK:
                    ElementForeignKey efk = (ElementForeignKey) anno;
                    parseForeignKey(
                            fm.getElementMapping().getValueInfo(),
                            efk.name(),
                            efk.enabled(),
                            efk.deferred(),
                            efk.deleteAction(),
                            efk.updateAction());
                    break;
                case ELEM_INDEX:
                    ElementIndex eidx = (ElementIndex) anno;
                    parseIndex(fm.getElementMapping().getValueInfo(), eidx.name(), eidx.enabled(), eidx.unique());
                    break;
                case ELEM_JOIN_COL:
                    parseElementJoinColumns(fm, (ElementJoinColumn) anno);
                    break;
                case ELEM_JOIN_COLS:
                    parseElementJoinColumns(fm, ((ElementJoinColumns) anno).value());
                    break;
                case ELEM_NONPOLY:
                    fm.getElementMapping()
                            .setPolymorphic(toPolymorphicConstant(((ElementNonpolymorphic) anno).value()));
                    break;
                case ELEM_STRAT:
                    fm.getElementMapping().getValueInfo().setStrategy(((ElementStrategy) anno).value());
                    break;
                case EMBEDDED_MAPPING:
                    parseEmbeddedMapping(fm, (EmbeddedMapping) anno);
                    break;
                case FK:
                    parseForeignKey(fm.getValueInfo(), (ForeignKey) anno);
                    break;
                case INDEX:
                    parseIndex(fm.getValueInfo(), (Index) anno);
                    break;
                case NONPOLY:
                    fm.setPolymorphic(toPolymorphicConstant(((Nonpolymorphic) anno).value()));
                    break;
                case ORDER_COLUMN:
                    parseJakartaOrderColumn(fm, (jakarta.persistence.OrderColumn) anno);
                    break;
                case ORDER_COL:
                    parseOrderColumn(fm, (OrderColumn) anno);
                    break;
                case STRAT:
                    fm.getMappingInfo().setStrategy(((Strategy) anno).value());
                    break;
                case UNIQUE:
                    parseUnique(fm, (org.apache.openjpa.persistence.jdbc.Unique) anno);
                    break;
                case X_EMBEDDED_MAPPING:
                    XEmbeddedMapping embed = (XEmbeddedMapping) anno;
                    parseEmbeddedMapping(
                            fm,
                            _dict.normalize(DBIdentifier.newColumn(embed.nullIndicatorColumnName(), delimit())),
                            DBIdentifier.newConstant(embed.nullIndicatorAttributeName()),
                            embed.overrides());
                    break;
                case X_JOIN_COL:
                    parseXJoinColumns(fm, fm.getValueInfo(), true, (XJoinColumn) anno);
                    break;
                case X_JOIN_COLS:
                    parseXJoinColumns(fm, fm.getValueInfo(), true, ((XJoinColumns) anno).value());
                    break;
                default:
                    throw new UnsupportedException(_loc.get("unsupported", fm, anno.toString()));
            }
        }
    }

    /**
     * Allow subclasses to handle unknown annotations.
     */
    protected boolean handleUnknownMemberMappingAnnotation(FieldMapping fm, Annotation anno) {
        return false;
    }

    /**
     * Return the {@link ValueMapping} <code>POLY_*</code> constant for
     * the given enum value.
     */
    protected static int toPolymorphicConstant(NonpolymorphicType val) {
        switch (val) {
            case EXACT:
                return ValueMapping.POLY_FALSE;
            case JOINABLE:
                return ValueMapping.POLY_JOINABLE;
            case FALSE:
                return ValueMapping.POLY_TRUE;
            default:
                throw new InternalException();
        }
    }

    /**
     * Parse given @AssociationOverride annotations on an embedded mapping.
     */
    private void parseAssociationOverrides(FieldMapping fm, AssociationOverride... assocs) {

        FieldMapping efm;
        JoinColumn[] ecols;
        int unique;
        List<Column> jcols;
        JoinTable joinTbl;
        for (AssociationOverride assoc : assocs) {
            efm = getEmbeddedFieldMapping(fm, assoc.name());
            if (efm == null) {
                throw new MetaDataException(_loc.get("embed-override-name", fm, assoc.name()));
            }
            ecols = assoc.joinColumns();
            joinTbl = assoc.joinTable();
            if ((ecols == null || ecols.length == 0) && joinTbl == null) {
                throw new MetaDataException(_loc.get("embed-override-name", fm, assoc.name()));
            }
            if (ecols != null && ecols.length > 0) {
                unique = 0;
                jcols = new ArrayList<>(ecols.length);
                for (JoinColumn ecol : ecols) {
                    unique |= (ecol.unique()) ? TRUE : FALSE;
                    jcols.add(newColumn(ecol));
                }
                setColumns(efm, efm.getValueInfo(), jcols, unique);
                parseJpaForeignKey(efm.getValueInfo(), assoc.foreignKey(), ecols);
            } else if (joinTbl != null) {
                parseJoinTable(efm, joinTbl);
            }
        }
    }

    /**
     * Parse given @AttributeOverride annotations on an embedded mapping.
     */
    private void parseAttributeOverrides(FieldMapping fm, AttributeOverride... attrs) {
        for (AttributeOverride attr : attrs) {
            String attrName = attr.name();
            FieldMapping efm = getEmbeddedFieldMapping(fm, attrName);
            if (attr.column() != null) {
                parseColumns(efm, attr.column());
            }
        }
    }

    public static FieldMapping getEmbeddedFieldMapping(FieldMapping fm, String attrName) {
        return getEmbeddedFieldMapping(fm, attrName, true);
    }

    public static FieldMapping getEmbeddedFieldMapping(FieldMapping fm, String attrName, boolean mustExist) {
        ClassMapping embed = null;
        boolean isKey = false;
        boolean isValue = false;
        if (attrName != null && attrName.startsWith("key.")) {
            isKey = true;
        } else if (attrName != null && attrName.startsWith("value.")) {
            isValue = true;
        }
        if (isKey || isValue) {
            attrName = attrName.substring(attrName.indexOf('.') + 1);
        }

        int typeCode = fm.getValue().getDeclaredTypeCode();
        switch (typeCode) {
            case JavaTypes.COLLECTION: // a collection of embeddables
                if (isKey || isValue) {
                    throw new MetaDataException(_loc.get("embed-override-name", fm, attrName));
                }
                embed = fm.getElementMapping().getEmbeddedMapping();
                break;
            case JavaTypes.MAP: // a map
                if (isKey) {
                    embed = getEmbeddedMapping(fm.getKeyMapping(), mustExist);
                } else {
                    // Per JPA spec, unqualified attribute override names
                    // (and "value." prefixed names) refer to the map value
                    embed = getEmbeddedMapping(fm.getElementMapping(), mustExist);
                }
                break;
            default: // an embeddable
                if (isKey || isValue) {
                    throw new MetaDataException(_loc.get("embed-override-name", fm, attrName));
                }
                embed = getEmbeddedMapping(fm.getValueMapping(), mustExist);
                break;
        }

        if (embed == null) {
            if (mustExist) {
                throw new MetaDataException(_loc.get("not-embedded", fm));
            }
            return null;
        }
        return getAttributeOverrideField(attrName, fm, embed);
    }

    public static Class<?> getEmbeddedClassType(FieldMapping fm, String attrName) {
        ValueMapping embed = null;
        boolean isKey = false;
        boolean isValue = false;
        if (attrName != null && attrName.startsWith("key.")) {
            isKey = true;
        } else if (attrName != null && attrName.startsWith("value.")) {
            isValue = true;
        }
        if (isKey || isValue) {
            attrName = attrName.substring(attrName.indexOf('.') + 1);
        }

        int typeCode = fm.getValue().getDeclaredTypeCode();
        switch (typeCode) {
            case JavaTypes.COLLECTION: // a collection of embeddables
                if (isKey || isValue) {
                    throw new MetaDataException(_loc.get("embed-override-name", fm, attrName));
                }
                embed = fm.getElementMapping();
                break;
            case JavaTypes.MAP: // a map
                if (isKey) {
                    embed = fm.getKeyMapping();
                } else {
                    // Per JPA spec, unqualified attribute override names
                    // (and "value." prefixed names) refer to the map value
                    embed = fm.getElementMapping();
                }
                break;
            default: // an embeddable
                if (isKey || isValue) {
                    throw new MetaDataException(_loc.get("embed-override-name", fm, attrName));
                }
                embed = fm.getValueMapping();
                break;
        }

        if (embed == null) {
            throw new MetaDataException(_loc.get("not-embedded", fm));
        }
        return embed.getDeclaredType();
    }

    public static ClassMapping getEmbeddedMapping(ValueMapping val, boolean createNew) {
        ClassMapping embed = val.getEmbeddedMapping();
        if (embed != null || !createNew) {
            return embed;
        }

        val.addEmbeddedMetaData();
        return val.getEmbeddedMapping();
    }

    public static ClassMapping getEmbeddedMapping(ValueMapping val) {
        return getEmbeddedMapping(val, true);
    }

    public static FieldMapping getAttributeOverrideField(String attrName, FieldMapping fm, ClassMapping embed) {
        FieldMapping efm;
        int idxOfDot = attrName.indexOf('.');
        if (idxOfDot == -1) {
            efm = embed.getFieldMapping(attrName);
            if (efm == null) {
                throw new MetaDataException(_loc.get("embed-override-name", fm, attrName));
            }
            return efm;
        }
        String attrName1 = attrName.substring(0, idxOfDot);
        String attrName2 = attrName.substring(idxOfDot + 1);
        efm = embed.getFieldMapping(attrName1);
        if (efm == null) {
            throw new MetaDataException(_loc.get("embed-override-name", fm, attrName1));
        }
        ClassMapping embed1 = getEmbeddedMapping(efm.getValueMapping());
        return getAttributeOverrideField(attrName2, efm, embed1);
    }

    /**
     * Parse @Enumerated. If the enum type has @EnumeratedValue, that takes
     * precedence over the @Enumerated strategy.
     */
    private void parseEnumerated(FieldMapping fm, Enumerated anno) {
        // an auto-apply converter never applies to an enumerated attribute
        fm.setAutoApplyConverterExcluded(true);
        String strat = EnumValueHandler.strategy(enumeratedType(fm), anno.value() == EnumType.ORDINAL);
        if (fm.isElementCollection()) {
            fm.getElementMapping().getValueInfo().setStrategy(strat);
        } else {
            fm.getValueInfo().setStrategy(strat);
        }
    }

    /**
     * Parse @MapKeyEnumerated.
     */
    private void parseMapKeyEnumerated(FieldMapping fm, MapKeyEnumerated anno) {
        // an auto-apply converter never applies to enumerated map keys
        fm.setAutoApplyKeyConverterExcluded(true);
        String strat =
                EnumValueHandler.strategy(fm.getKeyMapping().getDeclaredType(), anno.value() == EnumType.ORDINAL);
        fm.getKeyMapping().getValueInfo().setStrategy(strat);
    }

    /**
     * Return the enum type an @Enumerated declaration applies to: the element
     * type for a container valued field, the field type itself otherwise.
     */
    static Class<?> enumeratedType(FieldMapping fm) {
        Class<?> type = fm.isElementCollection() ? fm.getElement().getDeclaredType() : fm.getDeclaredType();
        if (type != null && !type.isEnum() && fm.getElement() != null) {
            Class<?> elem = fm.getElement().getDeclaredType();
            if (elem != null && elem.isEnum()) {
                type = elem;
            }
        }
        return type;
    }

    /**
     * Parse @Temporal.
     */
    private void parseTemporal(FieldMapping fm, Temporal anno) {
        // an auto-apply converter never applies to a temporal attribute
        fm.setAutoApplyConverterExcluded(true);
        List<Column> cols = fm.getValueInfo().getColumns();
        if (!cols.isEmpty() && cols.size() != 1) {
            throw new MetaDataException(_loc.get("num-cols-mismatch", fm, String.valueOf(cols.size()), "1"));
        }
        if (cols.isEmpty()) {
            cols = List.of(new Column());
            if (fm.isElementCollection()) {
                if (!fm.getElementMapping().getValueInfo().getColumns().isEmpty()) {
                    cols = fm.getElementMapping().getValueInfo().getColumns();
                } else {
                    fm.getElementMapping().getValueInfo().setColumns(cols);
                }
            } else {
                fm.getValueInfo().setColumns(cols);
            }
        }

        Column col = cols.get(0);
        switch (anno.value()) {
            case DATE:
                col.setType(Types.DATE);
                break;
            case TIME:
                col.setType(Types.TIME);
                break;
            case TIMESTAMP:
                col.setType(Types.TIMESTAMP);
                break;
        }
    }

    /**
     * Parse @Temporal.
     */
    private void parseMapKeyTemporal(FieldMapping fm, MapKeyTemporal anno) {
        // an auto-apply converter never applies to temporal map keys
        fm.setAutoApplyKeyConverterExcluded(true);
        List<Column> cols = fm.getKeyMapping().getValueInfo().getColumns();
        if (!cols.isEmpty() && cols.size() != 1) {
            throw new MetaDataException(_loc.get("num-cols-mismatch", fm, String.valueOf(cols.size()), "1"));
        }
        if (cols.isEmpty()) {
            cols = List.of(new Column());
            fm.getKeyMapping().getValueInfo().setColumns(cols);
        }

        Column col = cols.get(0);
        switch (anno.value()) {
            case DATE:
                col.setType(Types.DATE);
                break;
            case TIME:
                col.setType(Types.TIME);
                break;
            case TIMESTAMP:
                col.setType(Types.TIMESTAMP);
                break;
        }
    }

    /**
     * Parse @Column(s).
     */
    protected void parseColumns(FieldMapping fm, jakarta.persistence.Column... pcols) {
        if (pcols.length == 0) {
            return;
        }

        // might already have some column information from mapping annotation
        List<Column> cols = fm.getValueInfo().getColumns();
        if (!cols.isEmpty() && cols.size() != pcols.length) {
            throw new MetaDataException(
                    _loc.get("num-cols-mismatch", fm, String.valueOf(cols.size()), String.valueOf(pcols.length)));
        }

        // cache the JAXB XmlRootElement class if it is present so we do not
        // have a hard-wired dependency on JAXB here
        Class<?> xmlRootElementClass = null;
        try {
            xmlRootElementClass = Class.forName("jakarta.xml.bind.annotation.XmlRootElement");
        } catch (Exception e) {
        }

        int unique = 0;
        DBIdentifier sSecondary = DBIdentifier.NULL;
        for (int i = 0; i < pcols.length; i++) {
            if (cols.size() > i) {
                setupColumn(cols.get(i), pcols[i], delimit());
            } else {
                if (cols.isEmpty()) {
                    cols = new ArrayList<>(pcols.length);
                }
                cols.add(newColumn(pcols[i], delimit()));
            }
            if (xmlRootElementClass != null
                    && StringUtil.isEmpty(pcols[i].columnDefinition())
                    && fm.getDeclaredType().isAnnotationPresent(xmlRootElementClass)) {
                DBDictionary dict = ((MappingRepository) getRepository()).getDBDictionary();
                if (dict.supportsXMLColumn) {
                    // column maps to xml type
                    cols.get(i).setTypeIdentifier(DBIdentifier.newColumnDefinition(dict.xmlTypeName));
                }
            }

            unique |= (pcols[i].unique()) ? TRUE : FALSE;
            DBIdentifier sSecTable = _dict.normalize(DBIdentifier.newTable(pcols[i].table(), delimit()));
            sSecondary = trackSecondaryTable(fm, sSecondary, sSecTable, i);
        }

        if (fm.isElementCollection()) {
            setColumns(fm, fm.getElementMapping().getValueInfo(), cols, unique);
        } else {
            setColumns(fm, fm.getValueInfo(), cols, unique);
        }
        if (!DBIdentifier.isNull(sSecondary)) {
            fm.getMappingInfo().setTableIdentifier(sSecondary);
        }
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(jakarta.persistence.Column anno, boolean delimit) {
        Column col = new Column();
        setupColumn(col, anno, delimit);
        return col;
    }

    /**
     * Setup the given column with information from the given annotation.
     */
    private void setupColumn(Column col, jakarta.persistence.Column anno, boolean delimit) {
        if (!StringUtil.isEmpty(anno.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(anno.name(), delimit)));
        }
        if (!StringUtil.isEmpty(anno.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(anno.columnDefinition()));
        }
        if (anno.precision() != 0) {
            col.setSize(anno.precision());
        } else if (anno.length() != 255) {
            col.setSize(anno.length());
        }
        col.setNotNull(!anno.nullable());
        col.setDecimalDigits(anno.scale());
        if (anno.secondPrecision() != -1) {
            col.setSecondPrecision(anno.secondPrecision());
        }
        if (!StringUtil.isEmpty(anno.options())) {
            col.setOptions(anno.options());
        }
        if (!StringUtil.isEmpty(anno.comment())) {
            col.setComment(anno.comment());
        }
        for (CheckConstraint check : anno.check()) {
            col.addCheckConstraint(newCheckConstraint(check));
        }
        col.setFlag(Column.FLAG_UNINSERTABLE, !anno.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !anno.updatable());
    }

    /**
     * Create a schema check constraint from the given annotation.
     */
    private org.apache.openjpa.jdbc.schema.CheckConstraint newCheckConstraint(CheckConstraint anno) {
        return newCheckConstraint(_dict, delimit(), anno.name(), anno.constraint(), anno.options());
    }

    /**
     * Create a schema check constraint with the given name, constraint and
     * options; an empty name or options are not set.
     */
    static org.apache.openjpa.jdbc.schema.CheckConstraint newCheckConstraint(
            DBDictionary dict, boolean delimit, String name, String constraint, String options) {
        DBIdentifier id = DBIdentifier.NULL;
        if (!StringUtil.isEmpty(name)) {
            id = dict.normalize(DBIdentifier.newConstraint(name, delimit));
        }
        return new org.apache.openjpa.jdbc.schema.CheckConstraint(
                id, constraint, StringUtil.isEmpty(options) ? null : options);
    }

    /**
     * Set the given columns as the columns for <code>fm</code>.
     *
     * @param unique bitwise combination of TRUE and FALSE for the
     * unique attribute of each column
     */
    protected void setColumns(FieldMapping fm, MappingInfo info, List<Column> cols, int unique) {
        info.setColumns(cols);
        if (unique == TRUE) {
            info.setUnique(new org.apache.openjpa.jdbc.schema.Unique());
        }

        // ### EJB3
        Log log = getLog();
        if (log.isWarnEnabled() && unique == (TRUE | FALSE)) {
            log.warn(_loc.get("inconsist-col-attrs", fm));
        }
    }

    /**
     * Helper to track the secondary table for a set of columns.
     *
     * @param secondary secondary table for last column
     * @param colSecondary secondary table for current column
     * @return secondary table for field
     */
    private DBIdentifier trackSecondaryTable(
            FieldMapping fm, DBIdentifier secondary, DBIdentifier colSecondary, int col) {
        if (DBIdentifier.isEmpty(colSecondary)) {
            colSecondary = DBIdentifier.NULL;
        }
        if (col == 0) {
            return colSecondary;
        }
        if (!DBIdentifier.equalsIgnoreCase(secondary, colSecondary)) {
            throw new MetaDataException(_loc.get("second-inconsist", fm));
        }
        return secondary;
    }

    /**
     * Parse @JoinTable.
     */
    private void parseJoinTable(FieldMapping fm, JoinTable join) {
        FieldMappingInfo info = fm.getMappingInfo();
        DBIdentifier joinTbl = toTableIdentifier(join.schema(), join.name());
        info.setTableIdentifier(joinTbl);
        if (!StringUtil.isEmpty(join.options())) {
            info.setTableOptions(join.options());
        }
        if (!StringUtil.isEmpty(join.comment())) {
            info.setTableComment(join.comment());
        }
        for (CheckConstraint check : join.check()) {
            info.addTableCheckConstraint(newCheckConstraint(check));
        }
        parseJoinColumns(fm, info, false, join.joinColumns());
        parseJoinColumns(fm, fm.getElementMapping().getValueInfo(), false, join.inverseJoinColumns());
        addUniqueConstraints(info.getTableIdentifier().getName(), fm, info, join.uniqueConstraints());
        // Parse JPA @ForeignKey annotations on join table
        parseJpaForeignKey(info, join.foreignKey());
        parseJpaForeignKey(fm.getElementMapping().getValueInfo(), join.inverseForeignKey());
        // Parse @Index annotations on join table
        addIndices(joinTbl.getName(), fm, info, join.indexes());
    }

    /**
     * Parse given @JoinColumn annotations.
     */
    private void parseJoinColumns(FieldMapping fm, MappingInfo info, boolean secondaryAllowed, JoinColumn... joins) {
        if (joins.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(joins.length);
        int unique = 0;
        DBIdentifier sSecondary = DBIdentifier.NULL;

        for (int i = 0; i < joins.length; i++) {
            Column col = newColumn(joins[i]);
            cols.add(col);
            unique |= (joins[i].unique()) ? TRUE : FALSE;
            DBIdentifier sTable = DBIdentifier.NULL;
            if (info instanceof FieldMappingInfo && secondaryAllowed) {
                sTable = ((FieldMappingInfo) info).getTableIdentifier();
            }
            if (sTable.isNull()) {
                sTable = _dict.normalize(DBIdentifier.newTable(joins[i].table(), delimit()));
            }
            sSecondary = trackSecondaryTable(fm, sSecondary, sTable, i);
            if (!secondaryAllowed && !DBIdentifier.isNull(sSecondary)) {
                throw new MetaDataException(_loc.get("bad-second", fm));
            }
        }

        setColumns(fm, info, cols, unique);
        parseJpaForeignKey(info, null, joins);
        if (!DBIdentifier.isNull(sSecondary)) {
            fm.getMappingInfo().setTableIdentifier(sSecondary);
        }
        String mappedByIdValue = fm.getMappedByIdValue();
        if (mappedByIdValue != null) {
            FieldMapping[] pks = fm.getDefiningMapping().getPrimaryKeyFieldMappings();
            pks[0].setMapsIdCols(true);
            if (mappedByIdValue.isEmpty()) {
                pks[0].getValueInfo().setMapsIdColumns(cols);
            } else {
                ClassMapping embeddedMeta = (ClassMapping) pks[0].getValue().getEmbeddedMetaData();
                if (embeddedMeta != null) {
                    FieldMapping fmd = embeddedMeta.getFieldMapping(mappedByIdValue);
                    if (fmd != null) {
                        fmd.getValueInfo().setMapsIdColumns(cols);
                        // Mark as explicit so resolveMeta() won't demote
                        // this field to MANAGE_NONE when its type (a
                        // plain @IdClass POJO) has no PC metadata.
                        fmd.setExplicit(true);
                    }
                }
            }
        }
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(JoinColumn join) {
        Column col = new Column();
        if (!StringUtil.isEmpty(join.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(join.name(), delimit())));
        }
        if (!StringUtil.isEmpty(join.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(join.columnDefinition()));
        }
        String refColumnName = join.referencedColumnName();
        if (!StringUtil.isEmpty(refColumnName)) {
            setTargetIdentifier(col, refColumnName);
        }
        col.setNotNull(!join.nullable());
        col.setFlag(Column.FLAG_UNINSERTABLE, !join.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !join.updatable());
        if (!StringUtil.isEmpty(join.options())) {
            col.setOptions(join.options());
        }
        if (!StringUtil.isEmpty(join.comment())) {
            col.setComment(join.comment());
        }
        for (CheckConstraint check : join.check()) {
            col.addCheckConstraint(newCheckConstraint(check));
        }
        return col;
    }

    /**
     * Sets reference column name of the given column taking into account
     * that the given reference name that begins with a single quote represents
     * special meaning of a constant join column and hence not to be delimited.
     * @param col
     * @param refColumnName
     * @see <a href="http://issues.apache.org/jira/browse/OPENJPA-1979">OPENJPA-1979</a>
     */
    private static final char SINGLE_QUOTE = '\'';

    protected void setTargetIdentifier(Column col, String refColumnName) {
        if (refColumnName.charAt(0) == SINGLE_QUOTE) {
            col.setTargetIdentifier(DBIdentifier.newConstant(refColumnName));
        } else {
            col.setTargetIdentifier(_dict.normalize(DBIdentifier.newColumn(refColumnName, delimit())));
        }
    }

    /**
     * Parse @KeyColumn(s).
     */
    private void parseKeyColumns(FieldMapping fm, KeyColumn... pcols) {
        if (pcols.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(pcols.length);
        int unique = 0;
        for (KeyColumn pcol : pcols) {
            cols.add(newColumn(pcol, delimit()));
            unique |= (pcol.unique()) ? TRUE : FALSE;
        }
        setColumns(fm, fm.getKeyMapping().getValueInfo(), cols, unique);
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(KeyColumn anno, boolean delimit) {
        Column col = new Column();
        if (!StringUtil.isEmpty(anno.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(anno.name(), delimit)));
        }
        if (!StringUtil.isEmpty(anno.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(anno.columnDefinition()));
        }
        if (anno.precision() != 0) {
            col.setSize(anno.precision());
        } else if (anno.length() != 255) {
            col.setSize(anno.length());
        }
        col.setNotNull(!anno.nullable());
        col.setDecimalDigits(anno.scale());
        col.setFlag(Column.FLAG_UNINSERTABLE, !anno.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !anno.updatable());
        return col;
    }

    /**
     * Parse given @PrimaryKeyJoinColumn annotations and the foreign key of
     * the enclosing @PrimaryKeyJoinColumns, if any.
     */
    private void parsePrimaryKeyJoinColumns(
            FieldMapping fm, jakarta.persistence.ForeignKey fk, PrimaryKeyJoinColumn... joins) {
        List<Column> cols = new ArrayList<>(joins.length);
        for (PrimaryKeyJoinColumn join : joins) {
            cols.add(newColumn(join));
        }
        setColumns(fm, fm.getValueInfo(), cols, 0);
        parseJpaForeignKey(fm.getValueInfo(), fk, joins);
    }

    /**
     * Parse given @XJoinColumn annotations.
     */
    protected void parseXJoinColumns(
            FieldMapping fm, MappingInfo info, boolean secondaryAllowed, XJoinColumn... joins) {
        if (joins.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(joins.length);
        int unique = 0;
        DBIdentifier sSecondary = DBIdentifier.NULL;
        for (int i = 0; i < joins.length; i++) {
            cols.add(newColumn(joins[i], delimit()));
            unique |= (joins[i].unique()) ? TRUE : FALSE;
            sSecondary = trackSecondaryTable(
                    fm, sSecondary, _dict.normalize(DBIdentifier.newTable(joins[i].table(), delimit())), i);
            if (!secondaryAllowed && !DBIdentifier.isNull(sSecondary)) {
                throw new MetaDataException(_loc.get("bad-second", fm));
            }
        }

        setColumns(fm, info, cols, unique);
        if (!DBIdentifier.isNull(sSecondary)) {
            fm.getMappingInfo().setTableIdentifier(sSecondary);
        }
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(XJoinColumn join, boolean delimit) {
        Column col = new Column();
        if (!StringUtil.isEmpty(join.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(join.name(), delimit)));
        }
        if (!StringUtil.isEmpty(join.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(join.columnDefinition()));
        }
        if (!StringUtil.isEmpty(join.referencedColumnName())) {
            setTargetIdentifier(col, join.referencedColumnName());
        }
        if (!StringUtil.isEmpty(join.referencedAttributeName())) {
            col.setTargetField(join.referencedAttributeName());
        }
        col.setNotNull(!join.nullable());
        col.setFlag(Column.FLAG_UNINSERTABLE, !join.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !join.updatable());
        return col;
    }

    /**
     * Parse embedded info for the given mapping.
     */
    private void parseEmbeddedMapping(FieldMapping fm, EmbeddedMapping anno) {
        ClassMapping embed = fm.getEmbeddedMapping();
        if (embed == null) {
            throw new MetaDataException(_loc.get("not-embedded", fm));
        }

        FieldMapping efm;
        for (MappingOverride over : anno.overrides()) {
            efm = embed.getFieldMapping(over.name());
            if (efm == null) {
                throw new MetaDataException(_loc.get("embed-override-name", fm, over.name()));
            }
            populate(efm, over);
        }

        DBIdentifier nullInd = DBIdentifier.NULL;
        if (!StringUtil.isEmpty(anno.nullIndicatorAttributeName())) {
            nullInd = DBIdentifier.newConstant(anno.nullIndicatorAttributeName());
        } else if (!StringUtil.isEmpty(anno.nullIndicatorColumnName())) {
            nullInd = _dict.normalize(DBIdentifier.newColumn(anno.nullIndicatorColumnName(), delimit()));
        }
        if (DBIdentifier.isNull(nullInd)) {
            return;
        }

        ValueMappingInfo info = fm.getValueInfo();
        populateNullIndicator(nullInd, info);
    }

    /**
     * Parse embedded info for the given mapping.
     */
    private void parseEmbeddedMapping(
            ValueMapping vm,
            DBIdentifier nullIndicatorAttribute,
            DBIdentifier nullIndicatorColumn,
            XMappingOverride[] overrides) {
        ClassMapping embed = vm.getEmbeddedMapping();
        if (embed == null) {
            throw new MetaDataException(_loc.get("not-embedded", vm));
        }

        FieldMapping efm;
        for (XMappingOverride over : overrides) {
            efm = embed.getFieldMapping(over.name());
            if (efm == null) {
                throw new MetaDataException(_loc.get("embed-override-name", vm, over.name()));
            }
            populate(efm, over);
        }

        DBIdentifier nullInd = DBIdentifier.NULL;
        if (!DBIdentifier.isEmpty(nullIndicatorAttribute)) {
            nullInd = nullIndicatorAttribute;
        } else if (!DBIdentifier.isEmpty(nullIndicatorColumn)) {
            nullInd = nullIndicatorColumn;
        }
        if (DBIdentifier.isNull(nullInd)) {
            return;
        }

        ValueMappingInfo info = vm.getValueInfo();
        populateNullIndicator(nullInd, info);
    }

    private void populateNullIndicator(DBIdentifier nullInd, ValueMappingInfo info) {
        if ("false".equals(nullInd.getName())) {
            info.setCanIndicateNull(false);
        } else {
            Column col = new Column();
            if (!"true".equals(nullInd.getName())) {
                col.setIdentifier(nullInd);
            }
            info.setColumns(List.of(col));
        }
    }

    /**
     * Parse @ContainerTable.
     */
    protected void parseContainerTable(FieldMapping fm, ContainerTable ctbl) {
        DBIdentifier tblName = toTableIdentifier(ctbl.schema(), ctbl.name());
        fm.getMappingInfo().setTableIdentifier(tblName);
        parseXJoinColumns(fm, fm.getMappingInfo(), false, ctbl.joinColumns());
        if (ctbl.joinForeignKey().specified()) {
            parseForeignKey(fm.getMappingInfo(), ctbl.joinForeignKey());
        }
        if (ctbl.joinIndex().specified()) {
            parseIndex(fm.getMappingInfo(), ctbl.joinIndex());
        }
    }

    /**
     * Parse @CollectionTable.
     */
    protected void parseCollectionTable(FieldMapping fm, CollectionTable ctbl) {
        FieldMappingInfo info = fm.getMappingInfo();
        DBIdentifier tblName = toTableIdentifier(ctbl.schema(), ctbl.name());
        info.setTableIdentifier(tblName);
        if (!StringUtil.isEmpty(ctbl.options())) {
            info.setTableOptions(ctbl.options());
        }
        // ctbl.catalog()
        parseJoinColumns(fm, fm.getMappingInfo(), false, ctbl.joinColumns());
        parseJpaForeignKey(info, ctbl.foreignKey());
        addUniqueConstraints(
                info.getTableIdentifier().getName(), fm.getDefiningMetaData(), info, ctbl.uniqueConstraints());
        addIndices(info.getTableIdentifier().getName(), fm, info, ctbl.indexes());
    }

    /**
     * Parse @org.apache.openjpa.persistence.jdbc.OrderColumn.
     */
    private void parseOrderColumn(FieldMapping fm, OrderColumn order) {
        if (!order.enabled()) {
            fm.getMappingInfo().setCanOrderColumn(false);
            return;
        }

        Column col = new Column();
        if (!StringUtil.isEmpty(order.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(order.name(), delimit())));
        }
        if (!StringUtil.isEmpty(order.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(order.columnDefinition()));
        }
        if (order.precision() != 0) {
            col.setSize(order.precision());
        }
        col.setFlag(Column.FLAG_UNINSERTABLE, !order.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !order.updatable());
        fm.getMappingInfo().setOrderColumn(col);
    }

    /**
     * Parse @jakarta.persistence.OrderColumn
     */
    private void parseJakartaOrderColumn(FieldMapping fm, jakarta.persistence.OrderColumn order) {

        Column col = new Column();
        if (!StringUtil.isEmpty(order.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(order.name(), delimit())));
        }
        if (!StringUtil.isEmpty(order.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(order.columnDefinition()));
        }
        col.setNotNull(!order.nullable());
        col.setFlag(Column.FLAG_UNINSERTABLE, !order.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !order.updatable());
        if (!StringUtil.isEmpty(order.options())) {
            col.setOptions(order.options());
        }

        fm.getMappingInfo().setOrderColumn(col);
    }

    /**
     * Parse @ElementJoinColumn(s).
     */
    protected void parseElementJoinColumns(FieldMapping fm, ElementJoinColumn... joins) {
        if (joins.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(joins.length);
        int unique = 0;
        for (ElementJoinColumn join : joins) {
            cols.add(newColumn(join, delimit()));
            unique |= (join.unique()) ? TRUE : FALSE;
        }
        setColumns(fm, fm.getElementMapping().getValueInfo(), cols, unique);
    }

    /**
     * Create a new schema column with information from the given annotation.
     */
    private Column newColumn(ElementJoinColumn join, boolean delimit) {
        Column col = new Column();
        if (!StringUtil.isEmpty(join.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(join.name(), delimit)));
        }
        if (!StringUtil.isEmpty(join.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(join.columnDefinition()));
        }
        if (!StringUtil.isEmpty(join.referencedColumnName())) {
            setTargetIdentifier(col, join.referencedColumnName());
        }
        if (!StringUtil.isEmpty(join.referencedAttributeName())) {
            col.setTargetField(join.referencedAttributeName());
        }
        col.setNotNull(!join.nullable());
        col.setFlag(Column.FLAG_UNINSERTABLE, !join.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !join.updatable());
        return col;
    }

    /**
     * Parse @MapKeyColumn.
     */
    protected void parseMapKeyColumn(FieldMapping fm, MapKeyColumn anno) {
        int unique = 0;
        FieldMappingInfo info = fm.getMappingInfo();
        if (anno.table() != null && anno.table().length() > 0) {
            info.setTableIdentifier(_dict.normalize(DBIdentifier.newTable(anno.table(), delimit())));
        }
        Column col = new Column();
        setupMapKeyColumn(fm, col, anno);
        unique |= (anno.unique()) ? TRUE : FALSE;
        setMapKeyColumn(fm, fm.getKeyMapping().getValueInfo(), col, unique);
    }

    /**
     * Setup the given column with information from the given annotation.
     */
    private void setupMapKeyColumn(FieldMapping fm, Column col, MapKeyColumn anno) {
        if (!StringUtil.isEmpty(anno.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(anno.name(), delimit())));
        } else {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(fm.getName() + "_" + "KEY", delimit())));
        }
        if (!StringUtil.isEmpty(anno.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(anno.columnDefinition()));
        }
        if (anno.precision() != 0) {
            col.setSize(anno.precision());
        } else if (anno.length() != 255) {
            col.setSize(anno.length());
        }
        col.setNotNull(!anno.nullable());
        col.setDecimalDigits(anno.scale());
        col.setFlag(Column.FLAG_UNINSERTABLE, !anno.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !anno.updatable());
        if (!StringUtil.isEmpty(anno.options())) {
            col.setOptions(anno.options());
        }
    }

    /**
     * Set the given map key column as the map key column for <code>fm</code>.
     *
     * @param unique bitwise combination of TRUE and FALSE for the
     * unique attribute of the column
     */
    protected void setMapKeyColumn(FieldMapping fm, MappingInfo info, Column col, int unique) {
        List<Column> cols = new ArrayList<>();
        cols.add(col);
        info.setColumns(cols);
        if (unique == TRUE) {
            info.setUnique(new org.apache.openjpa.jdbc.schema.Unique());
        }
    }

    /**
     * Parse @MapKeyJoinColumn(s) and the foreign key of the enclosing
     * @MapKeyJoinColumns, if any.
     */
    private void parseMapKeyJoinColumns(FieldMapping fm, jakarta.persistence.ForeignKey fk, MapKeyJoinColumn... joins) {
        if (joins.length == 0) {
            return;
        }

        List<Column> cols = new ArrayList<>(joins.length);
        int unique = 0;
        for (MapKeyJoinColumn join : joins) {
            cols.add(newColumn(join));
            unique |= (join.unique()) ? TRUE : FALSE;
        }
        setColumns(fm, fm.getKeyMapping().getValueInfo(), cols, unique);
        parseJpaForeignKey(fm.getKeyMapping().getValueInfo(), fk, joins);
    }

    /**
     *  Create a new schema column with information from the given annotation.
     */
    private Column newColumn(MapKeyJoinColumn join) {
        Column col = new Column();
        if (!StringUtil.isEmpty(join.name())) {
            col.setIdentifier(_dict.normalize(DBIdentifier.newColumn(join.name(), delimit())));
        }
        if (!StringUtil.isEmpty(join.columnDefinition())) {
            col.setTypeIdentifier(DBIdentifier.newColumnDefinition(join.columnDefinition()));
        }
        if (!StringUtil.isEmpty(join.referencedColumnName())) {
            setTargetIdentifier(col, join.referencedColumnName());
        }
        col.setNotNull(!join.nullable());
        col.setFlag(Column.FLAG_UNINSERTABLE, !join.insertable());
        col.setFlag(Column.FLAG_UNUPDATABLE, !join.updatable());
        if (!StringUtil.isEmpty(join.options())) {
            col.setOptions(join.options());
        }
        return col;
    }

    @Override
    protected String normalizeSequenceName(String seqName) {
        if (StringUtil.isEmpty(seqName)) {
            return seqName;
        }
        return _dict.normalize(DBIdentifier.newSequence(seqName, delimit())).getName();
    }

    @Override
    protected String normalizeSchemaName(String schName) {
        if (StringUtil.isEmpty(schName)) {
            return schName;
        }
        return _dict.normalize(DBIdentifier.newSchema(schName, delimit())).getName();
    }

    @Override
    protected String normalizeCatalogName(String catName) {
        if (StringUtil.isEmpty(catName)) {
            return catName;
        }
        return _dict.normalize(DBIdentifier.newCatalog(catName, delimit())).getName();
    }

    private boolean delimit() {
        return _dict.getDelimitIdentifiers();
    }
}
