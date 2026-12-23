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
package org.apache.openjpa.kernel;

import java.io.IOException;
import java.io.ObjectOutput;
import java.io.Serializable;
import java.util.BitSet;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

import org.apache.openjpa.conf.Compatibility;
import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.enhance.StateManager;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.meta.ClassMetaData;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.meta.JavaTypes;
import org.apache.openjpa.meta.ValueMetaData;
import org.apache.openjpa.util.Exceptions;
import org.apache.openjpa.util.ImplHelper;
import org.apache.openjpa.util.Proxy;
import org.apache.openjpa.util.UnsupportedException;

/**
 * Internal state manager for detached instances. Does not fully
 * implement {@link OpenJPAStateManager} contract to allow for serialization.
 *
 * @author Steve Kim
 */
public class DetachedStateManager extends AttachStrategy implements OpenJPAStateManager, Serializable {

    private static final long serialVersionUID = 4112223665584731100L;

    private static final Localizer _loc = Localizer.forPackage(DetachedStateManager.class);

    private final PersistenceCapable _pc;
    private final boolean _embedded;
    private final boolean _access;
    private final BitSet _loaded;
    private final BitSet _dirty;
    private final Object _oid;
    private final Object _version;
    private final ReentrantLock _lock;
    private final boolean _useDSFForUnproxy; // old releases will default to FALSE, which is the old behavior

    /**
     * Constructor.
     *
     * @param pc the managed instance
     * @param sm the instance's state manager
     * @param load the set of detached field indexes
     * @param access whether to allow access to unloaded fields
     * @param multithreaded whether the instance will be used concurrently
     * by multiple threads
     */
    public DetachedStateManager(
            PersistenceCapable pc, OpenJPAStateManager sm, BitSet load, boolean access, boolean multithreaded) {
        _pc = pc;
        _embedded = sm.isEmbedded();
        _loaded = load;
        _access = access;
        if (!sm.isFlushed()) {
            _dirty = (BitSet) sm.getDirty().clone();
        } else {
            _dirty = new BitSet(_loaded.length());
        }
        _oid = sm.fetchObjectId();
        _version = sm.getVersion();
        if (multithreaded) {
            _lock = new ReentrantLock();
        } else {
            _lock = null;
        }
        if (sm.getContext() != null && sm.getContext().getConfiguration() != null) {
            Compatibility compat = sm.getContext().getConfiguration().getCompatibilityInstance();
            if (compat != null && !compat.getIgnoreDetachedStateFieldForProxySerialization()) {
                _useDSFForUnproxy = true; // new 2.0 behavior
            } else {
                _useDSFForUnproxy = false;
            }
        } else {
            _useDSFForUnproxy = false;
        }
    }

    /////////////////////////////////
    // AttachStrategy implementation
    /////////////////////////////////

    @Override
    public Object attach(
            AttachManager manager,
            Object toAttach,
            ClassMetaData meta,
            PersistenceCapable into,
            OpenJPAStateManager owner,
            ValueMetaData ownerMeta,
            boolean explicit) {
        BrokerImpl broker = manager.getBroker();
        StateManagerImpl sm;
        if (_embedded) {
            if (_dirty.length() > 0 || isEmbeddedWholeConvertedChanged(broker, meta, owner, ownerMeta)) {
                owner.dirty(ownerMeta.getFieldMetaData().getIndex());
            }
            sm = (StateManagerImpl) broker.embed(_pc, _oid, owner, ownerMeta);
            ImplHelper.toPersistenceCapable(toAttach, broker.getConfiguration()).pcReplaceStateManager(this);
        } else {
            PCState state = (_dirty.length() > 0) ? PCState.PDIRTY : PCState.PCLEAN;
            sm = (StateManagerImpl) broker.copy(this, state);
        }
        PersistenceCapable pc = sm.getPersistenceCapable();
        manager.setAttachedCopy(toAttach, pc);

        manager.fireBeforeAttach(toAttach, meta);

        // pre-load for efficiency: current field values for restore, dependent
        // for delete
        FieldMetaData[] fields = sm.getMetaData().getFields();
        int restore = broker.getRestoreState();

        boolean postLoadOnMerge = broker.getPostLoadOnMerge();
        if (_dirty.length() > 0 || postLoadOnMerge) {
            BitSet load = new BitSet(fields.length);
            if (postLoadOnMerge && broker.getLifecycleEventManager().hasLoadListeners(pc, meta)) {
                // load all fields
                // this will automatically lead to invoking the PostLoad lifecycle event
                // when the last field got set
                // @see StateManagerImpl#postLoad(String, FetchConfiguration)
                load.set(0, fields.length);
            } else {
                for (int i = 0; i < fields.length; i++) {
                    if (!_dirty.get(i)) {
                        continue;
                    }

                    switch (fields[i].getDeclaredTypeCode()) {
                        case JavaTypes.ARRAY:
                        case JavaTypes.COLLECTION:
                            if (restore == RestoreState.RESTORE_ALL
                                    || fields[i].getElement().getCascadeDelete() == ValueMetaData.CASCADE_AUTO) {
                                load.set(i);
                            }
                            break;
                        case JavaTypes.MAP:
                            if (restore == RestoreState.RESTORE_ALL
                                    || fields[i].getElement().getCascadeDelete() == ValueMetaData.CASCADE_AUTO
                                    || fields[i].getKey().getCascadeDelete() == ValueMetaData.CASCADE_AUTO) {
                                load.set(i);
                            }
                            break;
                        default:
                            if (restore != RestoreState.RESTORE_NONE
                                    || fields[i].getCascadeDelete() == ValueMetaData.CASCADE_AUTO) {
                                load.set(i);
                            }
                    }
                }
            }

            if (!postLoadOnMerge) {
                // prevent PostLoad callbacks even for the load operation
                sm.setPostLoadCallback(false);
            }
            FetchConfiguration fc = broker.getFetchConfiguration();
            sm.loadFields(load, fc, fc.getWriteLockLevel(), null);
        }

        // load the stored value of each field converted as a whole that is
        // not dirty, and of each embedded field with such fields, to find a
        // value or element changed in place while detached
        BitSet whole = null;
        for (FieldMetaData fmd : fields) {
            int i = fmd.getIndex();
            if (_loaded.get(i)
                    && !_dirty.get(i)
                    && (sm.isWholeConverted(i)
                            || (fmd.isEmbeddedPC()
                                    && fmd.getEmbeddedMetaData().getWholeConvertedFields().length > 0))) {
                if (whole == null) {
                    whole = new BitSet(fields.length);
                }
                whole.set(i);
            }
        }
        if (whole != null) {
            if (!postLoadOnMerge) {
                sm.setPostLoadCallback(false);
            }
            FetchConfiguration fc = broker.getFetchConfiguration();
            sm.loadFields(whole, fc, fc.getWriteLockLevel(), null);
        }
        Object origVersion = sm.getVersion();
        sm.setVersion(_version);

        BitSet loaded = sm.getLoaded();
        int set = StateManager.SET_ATTACH;
        sm.setPostLoadCallback(false);
        for (int i = 0; i < fields.length; i++) {
            if (!_loaded.get(i)) {
                continue;
            }
            // don't reload already loaded non-mutable objects; a converted
            // value may be mutable even when its column type is not
            if (!_dirty.get(i) && loaded.get(i) && ignoreLoaded(fields[i]) && !fields[i].isConvertedObject()) {
                continue;
            }

            provideField(i);
            switch (fields[i].getDeclaredTypeCode()) {
                case JavaTypes.BOOLEAN:
                    if (_dirty.get(i)) {
                        sm.settingBooleanField(pc, i, (loaded.get(i)) && sm.fetchBooleanField(i), longval == 1, set);
                    } else {
                        sm.storeBooleanField(i, longval == 1);
                    }
                    break;
                case JavaTypes.BYTE:
                    if (_dirty.get(i)) {
                        sm.settingByteField(
                                pc, i, (!loaded.get(i)) ? (byte) 0 : sm.fetchByteField(i), (byte) longval, set);
                    } else {
                        sm.storeByteField(i, (byte) longval);
                    }
                    break;
                case JavaTypes.CHAR:
                    if (_dirty.get(i)) {
                        sm.settingCharField(
                                pc, i, (!loaded.get(i)) ? (char) 0 : sm.fetchCharField(i), (char) longval, set);
                    } else {
                        sm.storeCharField(i, (char) longval);
                    }
                    break;
                case JavaTypes.INT:
                    if (_dirty.get(i)) {
                        sm.settingIntField(pc, i, (!loaded.get(i)) ? 0 : sm.fetchIntField(i), (int) longval, set);
                    } else {
                        sm.storeIntField(i, (int) longval);
                    }
                    break;
                case JavaTypes.LONG:
                    if (_dirty.get(i)) {
                        sm.settingLongField(pc, i, (!loaded.get(i)) ? 0L : sm.fetchLongField(i), longval, set);
                    } else {
                        sm.storeLongField(i, longval);
                    }
                    break;
                case JavaTypes.SHORT:
                    if (_dirty.get(i)) {
                        sm.settingShortField(
                                pc, i, (!loaded.get(i)) ? (short) 0 : sm.fetchShortField(i), (short) longval, set);
                    } else {
                        sm.storeShortField(i, (short) longval);
                    }
                    break;
                case JavaTypes.FLOAT:
                    if (_dirty.get(i)) {
                        sm.settingFloatField(pc, i, (!loaded.get(i)) ? 0F : sm.fetchFloatField(i), (float) dblval, set);
                    } else {
                        sm.storeFloatField(i, (float) dblval);
                    }
                    break;
                case JavaTypes.DOUBLE:
                    if (_dirty.get(i)) {
                        sm.settingDoubleField(pc, i, (!loaded.get(i)) ? 0D : sm.fetchDoubleField(i), dblval, set);
                    } else {
                        sm.storeDoubleField(i, dblval);
                    }
                    break;
                case JavaTypes.STRING:
                    if (_dirty.get(i)) {
                        sm.settingStringField(
                                pc, i, (!loaded.get(i)) ? null : sm.fetchStringField(i), (String) objval, set);
                    } else {
                        sm.storeStringField(i, (String) objval);
                    }
                    objval = null;
                    break;
                case JavaTypes.PC:
                case JavaTypes.PC_UNTYPED:
                    if (fields[i].getCascadeAttach() == ValueMetaData.CASCADE_NONE) {
                        // Use the attached copy of the object, if available
                        PersistenceCapable cpy = manager.getAttachedCopy(objval);
                        if (cpy != null) {
                            objval = cpy;
                        } else {
                            objval = getReference(manager, objval, sm, fields[i]);
                        }
                    } else {
                        PersistenceCapable toPC = null;
                        if (objval != null && fields[i].isEmbeddedPC()) {
                            toPC = ImplHelper.toPersistenceCapable(objval, broker.getConfiguration());
                        }
                        objval = manager.attach(objval, toPC, sm, fields[i], false);
                    }
                    if (_dirty.get(i)) {
                        sm.settingObjectField(pc, i, (!loaded.get(i)) ? null : sm.fetchObjectField(i), objval, set);
                    } else {
                        sm.storeObjectField(i, objval);
                    }
                    objval = null;
                    break;
                case JavaTypes.COLLECTION:
                    Collection coll = (Collection) objval;
                    objval = null;
                    if (coll != null) {
                        coll = attachCollection(manager, coll, sm, fields[i]);
                    }
                    // an element changed in place does not mark the
                    // field dirty, but changes a value converted as a whole
                    if (_dirty.get(i) || (fields[i].convertsWholeValue() && sm.isWholeConvertedChanged(i, coll))) {
                        sm.settingObjectField(pc, i, (!loaded.get(i)) ? null : sm.fetchObjectField(i), coll, set);
                    } else {
                        sm.storeObjectField(i, coll);
                    }
                    break;
                case JavaTypes.MAP:
                    Map map = (Map) objval;
                    objval = null;
                    if (map != null) {
                        map = attachMap(manager, map, sm, fields[i]);
                    }
                    // an element changed in place does not mark the
                    // field dirty, but changes a value converted as a whole
                    if (_dirty.get(i) || (fields[i].convertsWholeValue() && sm.isWholeConvertedChanged(i, map))) {
                        sm.settingObjectField(pc, i, (!loaded.get(i)) ? null : sm.fetchObjectField(i), map, set);
                    } else {
                        sm.storeObjectField(i, map);
                    }
                    break;
                default:
                    // the managed instance gets its own copy of a converted
                    // value, as it does of a collection or map
                    if (objval != null && fields[i].isConvertedObject()) {
                        Object copy = fields[i].copyConvertedValue(objval, broker);
                        if (copy != null) {
                            objval = copy;
                        }
                    }
                    // a converted value changed in place does not mark
                    // the field dirty, but changes the converted column
                    if (_dirty.get(i) || (fields[i].isConvertedObject() && sm.isWholeConvertedChanged(i, objval))) {
                        sm.settingObjectField(pc, i, (!loaded.get(i)) ? null : sm.fetchObjectField(i), objval, set);
                    } else {
                        sm.storeObjectField(i, objval);
                    }
                    objval = null;
            }
        }
        sm.setPostLoadCallback(true);
        pc.pcReplaceStateManager(sm);

        // if we were clean at least make sure a version check is done to
        // prevent using old state
        if (!sm.isVersionCheckRequired()
                && broker.isActive()
                && _version != origVersion
                && (origVersion == null
                        || broker.getStoreManager().compareVersion(sm, _version, origVersion)
                                != StoreManager.VERSION_SAME)) {
            broker.transactional(sm.getManagedInstance(), false, manager.getBehavior());
        }

        return sm.getManagedInstance();
    }

    @Override
    protected Object getDetachedObjectId(AttachManager manager, Object toAttach) {
        return _oid;
    }

    /**
     * Whether a field converted as a whole of this embedded instance
     * converts differently than in the embedded instance its managed owner
     * holds, since a value or element changed in place while detached does
     * not mark the field dirty. Assumes a change when there is no such
     * instance to compare with.
     */
    private boolean isEmbeddedWholeConvertedChanged(
            BrokerImpl broker, ClassMetaData meta, OpenJPAStateManager owner, ValueMetaData ownerMeta) {
        FieldMetaData[] fmds = meta.getWholeConvertedFields();
        if (fmds.length == 0) {
            return false;
        }
        FieldMetaData ownerField = ownerMeta.getFieldMetaData();
        if (ownerMeta != ownerField || !owner.getLoaded().get(ownerField.getIndex())) {
            return true;
        }
        if (!(broker.getStateManager(owner.fetchField(ownerField.getIndex(), false)) instanceof StateManagerImpl cur)) {
            return true;
        }
        for (FieldMetaData fmd : fmds) {
            int i = fmd.getIndex();
            if (!_loaded.get(i)) {
                continue;
            }
            provideField(i);
            Object val = objval;
            objval = null;
            if (cur.isWholeConvertedChanged(i, val)) {
                return true;
            }
        }
        return false;
    }

    void provideField(int field) {
        _pc.pcProvideField(field);
    }

    @Override
    protected void provideField(Object toAttach, StateManagerImpl sm, int field) {
        provideField(field);
    }

    /**
     * Ignore if the field is not dirty but loaded
     */
    protected static boolean ignoreLoaded(FieldMetaData fmd) {
        switch (fmd.getTypeCode()) {
            case JavaTypes.BOOLEAN:
            case JavaTypes.BOOLEAN_OBJ:
            case JavaTypes.BYTE:
            case JavaTypes.BYTE_OBJ:
            case JavaTypes.INT:
            case JavaTypes.INT_OBJ:
            case JavaTypes.LONG:
            case JavaTypes.LONG_OBJ:
            case JavaTypes.SHORT:
            case JavaTypes.SHORT_OBJ:
            case JavaTypes.DOUBLE:
            case JavaTypes.DOUBLE_OBJ:
            case JavaTypes.FLOAT:
            case JavaTypes.FLOAT_OBJ:
            case JavaTypes.CHAR:
            case JavaTypes.CHAR_OBJ:
            case JavaTypes.STRING:
                return true;
        }
        return false;
    }

    ///////////////////////////////
    // StateManager implementation
    ///////////////////////////////

    @Override
    public Object getGenericContext() {
        return null;
    }

    @Override
    public Object getPCPrimaryKey(Object oid, int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public StateManager replaceStateManager(StateManager sm) {
        return sm;
    }

    @Override
    public Object getVersion() {
        return _version;
    }

    @Override
    public void setVersion(Object version) {
        throw new UnsupportedException();
    }

    @Override
    public boolean isDirty() {
        return _dirty.length() != 0;
    }

    @Override
    public boolean isTransactional() {
        return false;
    }

    @Override
    public boolean isPersistent() {
        return false;
    }

    @Override
    public boolean isNew() {
        return false;
    }

    @Override
    public boolean isDeleted() {
        return false;
    }

    @Override
    public boolean isDetached() {
        return true;
    }

    @Override
    public boolean isVersionUpdateRequired() {
        return false;
    }

    @Override
    public boolean isVersionCheckRequired() {
        return false;
    }

    @Override
    public void dirty(String field) {
        // should we store ClassMetaData?
        throw new UnsupportedException();
    }

    @Override
    public Object fetchObjectId() {
        return _oid;
    }

    @Override
    public void accessingField(int idx) {
        if (!_access && !_loaded.get(idx)) {
            // do not access the pc fields by implictly invoking _pc.toString()
            // may cause infinite loop if again tries to access unloaded field
            throw new IllegalStateException(
                    _loc.get("unloaded-detached", Exceptions.toString(_pc)).getMessage());
        }
    }

    @Override
    public boolean serializing() {
        return false;
    }

    @Override
    public boolean writeDetached(ObjectOutput out) throws IOException {
        out.writeObject(_pc.pcGetDetachedState());
        out.writeObject(this);
        return false;
    }

    @Override
    public void proxyDetachedDeserialized(int idx) {
        lock();
        try {
            _pc.pcProvideField(idx);
            if (objval instanceof Proxy) {
                ((Proxy) objval).setOwner(this, idx);
            }
            objval = null;
        } finally {
            unlock();
        }
    }

    @Override
    public void settingBooleanField(PersistenceCapable pc, int idx, boolean cur, boolean next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            longval = next ? 1 : 0;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingCharField(PersistenceCapable pc, int idx, char cur, char next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            longval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingByteField(PersistenceCapable pc, int idx, byte cur, byte next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            longval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingShortField(PersistenceCapable pc, int idx, short cur, short next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            longval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingIntField(PersistenceCapable pc, int idx, int cur, int next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            longval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingLongField(PersistenceCapable pc, int idx, long cur, long next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            longval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingFloatField(PersistenceCapable pc, int idx, float cur, float next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            dblval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingDoubleField(PersistenceCapable pc, int idx, double cur, double next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            dblval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
        }
    }

    @Override
    public void settingStringField(PersistenceCapable pc, int idx, String cur, String next, int set) {
        accessingField(idx);
        if (cur == next || (cur != null && cur.equals(next)) || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            objval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
            objval = null;
        }
    }

    @Override
    public void settingObjectField(PersistenceCapable pc, int idx, Object cur, Object next, int set) {
        accessingField(idx);
        if (cur == next || !_loaded.get(idx)) {
            return;
        }
        lock();
        try {
            _dirty.set(idx);
            objval = next;
            pc.pcReplaceField(idx);
        } finally {
            unlock();
            objval = null;
        }
    }

    @Override
    public void providedBooleanField(PersistenceCapable pc, int idx, boolean cur) {
        longval = cur ? 1 : 0;
    }

    @Override
    public void providedCharField(PersistenceCapable pc, int idx, char cur) {
        longval = cur;
    }

    @Override
    public void providedByteField(PersistenceCapable pc, int idx, byte cur) {
        longval = cur;
    }

    @Override
    public void providedShortField(PersistenceCapable pc, int idx, short cur) {
        longval = cur;
    }

    @Override
    public void providedIntField(PersistenceCapable pc, int idx, int cur) {
        longval = cur;
    }

    @Override
    public void providedLongField(PersistenceCapable pc, int idx, long cur) {
        longval = cur;
    }

    @Override
    public void providedFloatField(PersistenceCapable pc, int idx, float cur) {
        dblval = cur;
    }

    @Override
    public void providedDoubleField(PersistenceCapable pc, int idx, double cur) {
        dblval = cur;
    }

    @Override
    public void providedStringField(PersistenceCapable pc, int idx, String cur) {
        objval = cur;
    }

    @Override
    public void providedObjectField(PersistenceCapable pc, int idx, Object cur) {
        objval = cur;
    }

    @Override
    public boolean replaceBooleanField(PersistenceCapable pc, int idx) {
        return longval == 1;
    }

    @Override
    public char replaceCharField(PersistenceCapable pc, int idx) {
        return (char) longval;
    }

    @Override
    public byte replaceByteField(PersistenceCapable pc, int idx) {
        return (byte) longval;
    }

    @Override
    public short replaceShortField(PersistenceCapable pc, int idx) {
        return (short) longval;
    }

    @Override
    public int replaceIntField(PersistenceCapable pc, int idx) {
        return (int) longval;
    }

    @Override
    public long replaceLongField(PersistenceCapable pc, int idx) {
        return longval;
    }

    @Override
    public float replaceFloatField(PersistenceCapable pc, int idx) {
        return (float) dblval;
    }

    @Override
    public double replaceDoubleField(PersistenceCapable pc, int idx) {
        return dblval;
    }

    @Override
    public String replaceStringField(PersistenceCapable pc, int idx) {
        String str = (String) objval;
        objval = null;
        return str;
    }

    @Override
    public Object replaceObjectField(PersistenceCapable pc, int idx) {
        Object ret = objval;
        objval = null;
        return ret;
    }

    //////////////////////////////////////
    // OpenJPAStateManager implementation
    //////////////////////////////////////

    @Override
    public void initialize(Class forType, PCState state) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void load(FetchConfiguration fetch) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object getManagedInstance() {
        return _pc;
    }

    @Override
    public PersistenceCapable getPersistenceCapable() {
        return _pc;
    }

    @Override
    public ClassMetaData getMetaData() {
        throw new UnsupportedOperationException();
    }

    @Override
    public OpenJPAStateManager getOwner() {
        throw new UnsupportedOperationException();
    }

    @Override
    public int getOwnerIndex() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isEmbedded() {
        return _embedded;
    }

    @Override
    public boolean isFlushed() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isFlushedDirty() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isProvisional() {
        throw new UnsupportedOperationException();
    }

    @Override
    public BitSet getLoaded() {
        return _loaded;
    }

    @Override
    public BitSet getDirty() {
        return _dirty;
    }

    /**
     * Should DetachedStateField be used by Proxies to determine when to remove
     * $proxy wrappers during serialization.
     * @since 2.0.0
     */
    public boolean getUseDSFForUnproxy() {
        return _useDSFForUnproxy;
    }

    @Override
    public BitSet getFlushed() {
        throw new UnsupportedOperationException();
    }

    @Override
    public BitSet getUnloaded(FetchConfiguration fetch) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object newProxy(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object newFieldProxy(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isDefaultValue(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public StoreContext getContext() {
        return null;
    }

    @Override
    public PCState getPCState() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object getObjectId() {
        return _oid;
    }

    @Override
    public void setObjectId(Object oid) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean assignObjectId(boolean flush) {
        return true;
    }

    @Override
    public Object getId() {
        return getObjectId();
    }

    @Override
    public Object getLock() {
        throw new UnsupportedOperationException();
    }

    @Override
    public void setLock(Object lock) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void setNextVersion(Object version) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object getImplData() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object setImplData(Object data, boolean cacheable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isImplDataCacheable() {
        return false;
    }

    @Override
    public Object getImplData(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object setImplData(int field, Object data) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isImplDataCacheable(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object getIntermediate(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void setIntermediate(int field, Object data) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void removed(int field, Object removed, boolean key) {
        dirty(field);
    }

    @Override
    public boolean beforeRefresh(boolean all) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void dirty(int field) {
        lock();
        try {
            _dirty.set(field);
        } finally {
            unlock();
        }
    }

    @Override
    public void storeBoolean(int field, boolean extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeByte(int field, byte extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeChar(int field, char extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeInt(int field, int extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeShort(int field, short extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeLong(int field, long extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeFloat(int field, float extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeDouble(int field, double extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeString(int field, String extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeObject(int field, Object extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void store(int field, Object extVal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void storeField(int field, Object value) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean fetchBoolean(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public byte fetchByte(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public char fetchChar(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public short fetchShort(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int fetchInt(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public long fetchLong(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public float fetchFloat(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public double fetchDouble(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public String fetchString(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object fetchObject(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object fetch(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object fetchField(int field, boolean transitions) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object fetchInitialField(int field) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void setRemote(int field, Object value) {
        throw new UnsupportedOperationException();
    }

    public void lock() {
        if (_lock != null) {
            _lock.lock();
        }
    }

    public void unlock() {
        if (_lock != null) {
            _lock.unlock();
        }
    }

    @Override
    public boolean isDelayed(int field) {
        return false;
    }

    @Override
    public void setDelayed(int field, boolean delay) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void loadDelayedField(int field) {
        throw new UnsupportedOperationException();
    }
}
