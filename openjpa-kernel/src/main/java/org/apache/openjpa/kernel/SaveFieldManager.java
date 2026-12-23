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
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.BitSet;
import java.util.Collection;
import java.util.Date;
import java.util.Map;
import java.util.Objects;

import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.meta.JavaTypes;
import org.apache.openjpa.util.Proxy;
import org.apache.openjpa.util.ProxyManager;
import org.apache.openjpa.util.Serialization;

/**
 * FieldManager type used to store information for rollback.
 *
 * @author Abe White
 */
public class SaveFieldManager extends ClearFieldManager implements Serializable {

    private static final long serialVersionUID = 1L;
    private final StateManagerImpl _sm;
    private final BitSet _unloaded;
    private BitSet _saved = null;
    private int[] _copyField = null;
    private transient PersistenceCapable _state = null;

    // values loaded or last written of an untracked instance, for its dirty check
    private transient BitSet _checked = null;
    private transient PersistenceCapable _checkedState = null;

    // used to track field value during store/fetch cycle
    private Object _field = null;

    /**
     * Constructor. Provide {@link StateManagerImpl} of instance to save.
     */
    SaveFieldManager(StateManagerImpl sm, PersistenceCapable pc, BitSet dirty) {
        _sm = sm;
        _state = pc;

        // if instance is new or transient all fields will be marked dirty even
        // though they have their original values, so we can restore them;
        // otherwise, we need to record already-dirty persistent fields as
        // ones we won't be able to restore
        FieldMetaData[] fields = _sm.getMetaData().getFields();
        if (_sm.isNew() || !_sm.isPersistent() || dirty == null) {
            _unloaded = new BitSet(fields.length);
        } else {
            _unloaded = (BitSet) dirty.clone();
            for (int i = 0; i < fields.length; i++) {
                if (fields[i].getManagement() != FieldMetaData.MANAGE_PERSISTENT) {
                    _unloaded.clear(i);
                }
            }
        }
    }

    /**
     * Return the persistence capable copy holding the rollback field values.
     */
    public PersistenceCapable getState() {
        return _state;
    }

    /**
     * Return the currently-loaded fields that will be unloaded after rollback.
     */
    public BitSet getUnloaded() {
        return _unloaded;
    }

    /**
     * Save the given field. If this method returns true, then you need
     * to use this field manager to replace the given field in the instance
     * returned by {@link #getState}.
     */
    public boolean saveField(int field) {
        // if not loaded we can't save orig value; mark as unloaded on rollback
        if (_sm.getLoaded() != null && !_sm.getLoaded().get(field)) {
            _unloaded.set(field);
            return false;
        }

        // already saved?
        if (_saved != null && _saved.get(field)) {
            return false;
        }

        FieldMetaData fmd = _sm.getMetaData().getField(field);
        boolean mutable = isMutable(fmd);

        // if this is not an inverse field and the proper restore flag is
        // not set, skip it

        if (_sm.getBroker().getInverseManager() == null || fmd.getInverseMetaDatas().length == 0) {
            // use sm's restore directive, not broker's
            int restore = _sm.getBroker().getRestoreState();
            if (restore == RestoreState.RESTORE_NONE || (mutable && restore == RestoreState.RESTORE_IMMUTABLE)) {
                _unloaded.set(field);
                return false;
            }
        }

        // prepare to save the field
        if (_state == null) {
            _state = _sm.getPersistenceCapable().pcNewInstance(_sm, true);
        }
        if (_saved == null) {
            _saved = new BitSet(_sm.getMetaData().getFields().length);
        }

        _saved.set(field);

        // if mutable, return true to indicate that the field needs to be
        // copied by providing and replacing it using this field manager
        if (mutable) {
            return true;
        }

        // immutable fields can just be copied over
        if (_copyField == null) {
            _copyField = new int[1];
        }
        _copyField[0] = field;
        getState().pcCopyFields(_sm.getPersistenceCapable(), _copyField);
        return false;
    }

    /**
     * Restore the given field. If this method returns true, then you need
     * to use this field manager to replace the given field in the state
     * manager's instance.
     */
    public boolean restoreField(int field) {
        // if the given field needs to be unloaded, return true so that it gets
        // replaced with a default value
        if (_unloaded.get(field)) {
            return true;
        }

        // if the field was not saved, it must not have gotten dirty; just
        // return false so that the current value is kept
        if (_saved == null || !_saved.get(field)) {
            return false;
        }

        // copy the saved field over
        if (_copyField == null) {
            _copyField = new int[1];
        }
        _copyField[0] = field;
        _sm.getPersistenceCapable().pcCopyFields(getState(), _copyField);
        return false;
    }

    /**
     * Compare the given field.
     * @return <code>true</code> if the field is the same in the current
     * state and in the saved state; otherwise, <code>false</code>.
     */
    public boolean isFieldEqual(int field, Object current) {
        Object old;
        if (_checked != null && _checked.get(field)) {
            old = fetchField(_checkedState, field);
        } else if (_saved != null && _saved.get(field)) {
            old = fetchField(getState(), field);
        } else {
            // if the field is not available, assume that it has changed.
            return false;
        }
        // an embedded value without a state manager of this instance is not
        // dirty checked itself
        if (current != null
                && _sm.getMetaData().getField(field).isEmbeddedPC()
                && !(current instanceof PersistenceCapable pc
                        && pc.pcGetStateManager() instanceof StateManagerImpl sm
                        && sm.getOwner() == _sm)) {
            return false;
        }
        return Objects.deepEquals(current, old);
    }

    /**
     * Record the current value of the given field, as loaded or about to be
     * written, as the one the dirty check of an untracked instance compares
     * with.
     */
    void checkField(int field) {
        if (_checkedState == null) {
            _checkedState = _sm.getPersistenceCapable().pcNewInstance(_sm, true);
            _checked = new BitSet(_sm.getMetaData().getFields().length);
        }
        FieldMetaData fmd = _sm.getMetaData().getField(field);
        if (isMutable(fmd)) {
            TransferFieldManager fm = new TransferFieldManager();
            _sm.provideField(_sm.getPersistenceCapable(), fm, field);
            Object val = fm.fetchObjectField(field);
            Object copy = val == null ? null : checkedCopy(fmd, val);
            if (val != null && (copy == null || copy == val)) {
                // an in place change cannot be detected without a copy
                _checked.clear(field);
                return;
            }
            fm.storeObjectField(field, copy);
            _sm.replaceField(_checkedState, fm, field);
        } else {
            _checkedState.pcCopyFields(_sm.getPersistenceCapable(), new int[] {field});
        }
        _checked.set(field);
    }

    /**
     * Copy the given value of a mutable field for {@link #checkField}, or
     * return null if it cannot be copied.
     */
    @SuppressWarnings("unchecked")
    private Object checkedCopy(FieldMetaData fmd, Object val) {
        if (val instanceof Proxy) {
            return copy(fmd, val);
        }
        switch (fmd.getDeclaredTypeCode()) {
            case JavaTypes.COLLECTION:
            case JavaTypes.MAP:
                // a value not yet proxied may be of a type that cannot be
                // proxied, so copy it into a proxy of the field type
                Object proxy = _sm.newFieldProxy(fmd.getIndex());
                if (proxy instanceof Collection<?> && val instanceof Collection<?> coll) {
                    ((Collection<Object>) proxy).addAll(coll);
                    return proxy;
                }
                if (proxy instanceof Map<?, ?> && val instanceof Map<?, ?> map) {
                    ((Map<Object, Object>) proxy).putAll(map);
                    return proxy;
                }
                return null;
            case JavaTypes.OBJECT:
                if (val instanceof Collection || val instanceof Map) {
                    return null;
                }
                Object copied = copy(fmd, val);
                if ((copied == null || copied == val) && !fmd.isConvertedObject() && val instanceof Serializable) {
                    // copy a value that cannot be proxied through serialization
                    try {
                        copied = Serialization.deserialize(
                                Serialization.serialize(val, _sm.getBroker()), _sm.getBroker());
                    } catch (RuntimeException e) {
                        return null;
                    }
                }
                return copied;
            default:
                return copy(fmd, val);
        }
    }

    /**
     * Forget the values recorded by {@link #checkField}.
     */
    void clearCheckedFields() {
        _checked = null;
        _checkedState = null;
    }

    private Object fetchField(PersistenceCapable pc, int field) {
        TransferFieldManager fm = new TransferFieldManager();
        _sm.provideField(pc, fm, field);
        switch (_sm.getMetaData().getField(field).getDeclaredTypeCode()) {
            case JavaTypes.BOOLEAN:
                return fm.fetchBooleanField(field);
            case JavaTypes.BYTE:
                return fm.fetchByteField(field);
            case JavaTypes.CHAR:
                return fm.fetchCharField(field);
            case JavaTypes.DOUBLE:
                return fm.fetchDoubleField(field);
            case JavaTypes.FLOAT:
                return fm.fetchFloatField(field);
            case JavaTypes.INT:
                return fm.fetchIntField(field);
            case JavaTypes.LONG:
                return fm.fetchLongField(field);
            case JavaTypes.SHORT:
                return fm.fetchShortField(field);
            default:
                return fm.fetchObjectField(field);
        }
    }

    @Override
    public Object fetchObjectField(int field) {
        // return the copied field during save, or a null value during restore
        return _field;
    }

    @Override
    public void storeObjectField(int field, Object curVal) {
        _field = copy(_sm.getMetaData().getField(field), curVal);

        // if we couldn't get a copy of the sco, act like it wasn't saved
        if (curVal != null && _field == null) {
            _unloaded.set(field);
            _saved.clear(field);
        }
    }

    private static boolean isMutable(FieldMetaData fmd) {
        switch (fmd.getDeclaredTypeCode()) {
            case JavaTypes.DATE:
            case JavaTypes.ARRAY:
            case JavaTypes.COLLECTION:
            case JavaTypes.MAP:
            case JavaTypes.OBJECT:
                return true;
            default:
                return false;
        }
    }

    /**
     * Copy the given value of a mutable field, or return null if it cannot
     * be copied.
     */
    private Object copy(FieldMetaData fmd, Object curVal) {
        ProxyManager proxy = _sm.getBroker().getConfiguration().getProxyManagerInstance();
        switch (fmd.getDeclaredTypeCode()) {
            case JavaTypes.ARRAY:
                return proxy.copyArray(curVal);
            case JavaTypes.COLLECTION:
                return proxy.copyCollection((Collection) curVal);
            case JavaTypes.MAP:
                return proxy.copyMap((Map) curVal);
            case JavaTypes.DATE:
                return proxy.copyDate((Date) curVal);
            case JavaTypes.OBJECT:
                // a converted value is copied through its converter, and
                // is not saved when that fails
                if (fmd.isConvertedObject()) {
                    return fmd.copyConvertedValue(curVal, _sm.getBroker());
                }
                Object copy = proxy.copyCustom(curVal);
                return copy == null ? curVal : copy;
            default:
                return curVal;
        }
    }

    private void writeObject(ObjectOutputStream oos) throws IOException {
        oos.defaultWriteObject();
        _sm.writePC(oos, _state);
    }

    private void readObject(ObjectInputStream ois) throws IOException, ClassNotFoundException {
        ois.defaultReadObject();
        _state = _sm.readPC(ois);
    }
}
