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

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.kernel.JDBCStore;
import org.apache.openjpa.jdbc.meta.ClassMapping;
import org.apache.openjpa.jdbc.meta.FieldMapping;
import org.apache.openjpa.jdbc.meta.MappingRepository;
import org.apache.openjpa.jdbc.meta.ValueMapping;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.ColumnIO;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.jdbc.sql.DBDictionary;
import org.apache.openjpa.kernel.ObjectIdStateManager;
import org.apache.openjpa.kernel.OpenJPAStateManager;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.util.InternalException;

/**
 * Handler for embedded object id fields.
 *
 * @author Abe White
 * @since 0.4.0
 */
public class ObjectIdValueHandler extends EmbedValueHandler {

    private static final long serialVersionUID = 1L;
    private Object[] _args = null;

    /**
     * @deprecated
     */
    @Deprecated
    @Override
    public Column[] map(ValueMapping vm, String name, ColumnIO io, boolean adapt) {
        DBDictionary dict = vm.getMappingRepository().getDBDictionary();
        DBIdentifier colName = DBIdentifier.newColumn(name, dict != null ? dict.delimitAll() : false);
        return map(vm, colName, io, adapt);
    }

    public Column[] map(ValueMapping vm, DBIdentifier name, ColumnIO io, boolean adapt) {
        List cols = new ArrayList();
        List args = new ArrayList();
        setMapsIdCol(vm);
        super.map(vm, name, io, adapt, cols, args);

        vm.setColumns((Column[]) cols.toArray(new Column[cols.size()]));
        _args = args.toArray();
        return vm.getColumns();
    }

    private void setMapsIdCol(ValueMapping vm) {
        if (!(vm instanceof FieldMapping fm)) {
            return;
        }
        setDefaultMapsIdCols(fm);
        if (!fm.hasMapsIdCols()) {
            return;
        }
        ClassMapping embeddedMeta = (ClassMapping) fm.getValue().getEmbeddedMetaData();
        if (embeddedMeta == null) {
            return;
        }
        List mapsIdColList = fm.getValueInfo().getMapsIdColumns();
        if (mapsIdColList.size() > 0) {
            setMapsIdCols(mapsIdColList, embeddedMeta);
            return;
        }

        FieldMapping[] fmds = embeddedMeta.getFieldMappings();
        for (FieldMapping fmd : fmds) {
            mapsIdColList = fmd.getValueInfo().getMapsIdColumns();
            if (mapsIdColList.isEmpty()) {
                continue;
            }
            ClassMapping embeddedMeta1 = (ClassMapping) fmd.getEmbeddedMetaData();
            if (embeddedMeta1 != null) {
                setMapsIdCols(mapsIdColList, embeddedMeta1);
            } else {
                setMapsIdCols(mapsIdColList, fmd);
            }
        }
    }

    /**
     * Gives each attribute of the given embedded id that a relationship maps
     * with <code>MapsId</code>, and that has no columns of its own, the
     * default join columns of that relationship: as the specification
     * requires (2.4.1.3), the attribute is mapped by the join columns of the
     * relationship, not by columns named after the attribute.
     */
    private static void setDefaultMapsIdCols(FieldMapping id) {
        ClassMapping embedded = id.getEmbeddedMapping();
        if (embedded == null || !useJoinColumnNames(id)) {
            return;
        }
        for (FieldMapping rel : id.getDefiningMapping().getFieldMappings()) {
            String attr = rel.getMappedByIdValue();
            if (attr == null || attr.isEmpty() || rel.getDeclaredTypeMapping() == null) {
                continue;
            }
            FieldMapping fm = embedded.getFieldMapping(attr);
            if (fm == null || !fm.getValueInfo().getMapsIdColumns().isEmpty() || hasOwnColumns(fm)) {
                continue;
            }
            List<Column> cols = getDefaultJoinColumns(rel);
            if (!cols.isEmpty()) {
                fm.getValueInfo().setMapsIdColumns(cols);
                id.setMapsIdCols(true);
            }
        }
    }

    private static boolean useJoinColumnNames(FieldMapping fm) {
        OpenJPAConfiguration conf = fm.getRepository().getConfiguration();
        return conf.isSpecCompliantSchemaGeneration()
                || !conf.getCompatibilityInstance().getMapsIdColumnsNamedAfterIdAttribute();
    }

    /**
     * Whether the given attribute of an embedded id is mapped to columns
     * given for this embedded id, with <code>Column</code> on the attribute
     * or with <code>AttributeOverride</code>. When the attribute is itself an
     * embeddable, such as the id class of the parent entity, the columns
     * declared in that embeddable class are not the attribute's own.
     */
    private static boolean hasOwnColumns(FieldMapping fm) {
        if (!fm.getValueInfo().getColumns().isEmpty()) {
            return true;
        }
        ClassMapping embedded = fm.getEmbeddedMapping();
        if (embedded == null) {
            return false;
        }
        ClassMetaData declared = fm.getRepository().getCachedMetaData(embedded.getDescribedType());
        return differsFromDeclared(embedded, declared instanceof ClassMapping cm ? cm : null);
    }

    /**
     * Whether an attribute of the given embedded copy, or of an embeddable
     * nested in it, has other columns than the same attribute of the
     * embeddable class.
     */
    private static boolean differsFromDeclared(ClassMapping embedded, ClassMapping declared) {
        for (FieldMapping fm : embedded.getFieldMappings()) {
            FieldMapping declaredFm = declared == null ? null : declared.getFieldMapping(fm.getName());
            if (!sameColumnNames(fm, declaredFm)) {
                return true;
            }
            ClassMapping nested = fm.getEmbeddedMapping();
            if (nested != null
                    && differsFromDeclared(nested, declaredFm == null ? null : declaredFm.getEmbeddedMapping())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the given attribute of an embedded copy has the column names
     * declared for the same attribute of the embeddable class.
     */
    private static boolean sameColumnNames(FieldMapping fm, FieldMapping declared) {
        List<Column> cols = fm.getValueInfo().getColumns();
        List<Column> declaredCols =
                declared == null ? List.of() : declared.getValueInfo().getColumns();
        if (cols.size() != declaredCols.size()) {
            return false;
        }
        for (int i = 0; i < cols.size(); i++) {
            if (!cols.get(i).getIdentifier().equals(declaredCols.get(i).getIdentifier())) {
                return false;
            }
        }
        return true;
    }

    /**
     * The columns the given relationship joins with by default, named by the
     * mapping defaults and referencing the primary key columns of its type.
     * The type is not resolved here: resolving its whole mapping while this
     * embedded id is mapped would also map its inverse relationships, whose
     * owners may not be mapped yet. The repository prepares the mapping of
     * the type first, as for any type a primary key depends on.
     */
    private static List<Column> getDefaultJoinColumns(FieldMapping rel) {
        ClassMapping type = rel.getDeclaredTypeMapping();
        Column[] pks = type.getPrimaryKeyColumns();
        Table local = rel.getDefiningMapping().getTable();
        if (pks.length == 0 || local == null || type.getTable() == null) {
            return Collections.emptyList();
        }
        MappingRepository repos = rel.getMappingRepository();
        DBIdentifier name = repos.getDBDictionary().normalize(DBIdentifier.newColumn(rel.getName()));
        List<Column> cols = new ArrayList<>(pks.length);
        for (int i = 0; i < pks.length; i++) {
            Column col = new Column();
            repos.getMappingDefaults()
                    .populateForeignKeyColumn(rel, name, local, type.getTable(), col, pks[i], false, i, pks.length);
            if (DBIdentifier.isNull(col.getIdentifier())) {
                return Collections.emptyList();
            }
            col.setTargetIdentifier(pks[i].getIdentifier());
            cols.add(col);
        }
        return cols;
    }

    private void setMapsIdCols(List cols, ClassMapping cm) {
        for (Object col : cols) {
            DBIdentifier refColName = ((Column) col).getTargetIdentifier();
            FieldMapping fm = getReferenceField(cm, refColName);
            if (fm != null) {
                List colList1 = new ArrayList();
                colList1.add(col);
                fm.setMapsIdCols(true);
                fm.getValueInfo().setMapsIdColumns(colList1);
            }
        }
    }

    private void setMapsIdCols(List cols, FieldMapping fm) {
        if (cols.size() == 1) {
            fm.setMapsIdCols(true);
            fm.getValueInfo().setMapsIdColumns(cols);
            return;
        }

        for (Object col : cols) {
            DBIdentifier refColName = ((Column) col).getTargetIdentifier();
            if (isReferenceField(fm, refColName)) {
                List colList1 = new ArrayList();
                colList1.add(col);
                fm.setMapsIdCols(true);
                fm.getValueInfo().setMapsIdColumns(colList1);
            }
        }
    }

    private FieldMapping getReferenceField(ClassMapping cm, DBIdentifier refColName) {
        FieldMapping[] fmds = cm.getFieldMappings();
        for (FieldMapping fmd : fmds) {
            if (isReferenceField(fmd, refColName)) {
                return fmd;
            }
        }
        return null;
    }

    private boolean isReferenceField(FieldMapping fm, DBIdentifier refColName) {
        List cols = fm.getValueInfo().getColumns();
        if (cols.isEmpty()) {
            if (fm.getName().equals(refColName.getName())) {
                return true;
            }
        } else {
            if (((Column) cols.get(0)).getIdentifier().equals(refColName)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Object getResultArgument(ValueMapping vm) {
        return _args;
    }

    @Override
    public Object toDataStoreValue(ValueMapping vm, Object val, JDBCStore store) {
        OpenJPAStateManager sm = (val == null) ? null : new ObjectIdStateManager(val, null, vm);
        Column[] cols = vm.getColumns();
        Object rval = null;
        if (cols.length > 1) {
            rval = new Object[cols.length];
        }
        return super.toDataStoreValue(sm, vm, store, cols, rval, 0);
    }

    @Override
    public Object toObjectValue(ValueMapping vm, Object val) {
        if (val == null) {
            return null;
        }

        OpenJPAStateManager sm = new ObjectIdStateManager(null, null, vm);
        try {
            super.toObjectValue(sm, vm, val, null, null, vm.getColumns(), 0);
        } catch (SQLException se) {
            // shouldn't be possible
            throw new InternalException(se);
        }
        return sm.getManagedInstance();
    }
}
