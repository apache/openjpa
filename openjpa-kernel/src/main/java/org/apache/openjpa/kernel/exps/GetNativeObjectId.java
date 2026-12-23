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
package org.apache.openjpa.kernel.exps;

import org.apache.openjpa.kernel.StoreContext;
import org.apache.openjpa.util.OpenJPAId;

/**
 * Get the native identity value of an object, i.e. the raw primary key value
 * the application sees as the entity identifier, rather than the internal
 * {@link OpenJPAId} wrapper. In-memory counterpart of
 * org.apache.openjpa.jdbc.kernel.exps.GetNativeObjectId.
 */
class GetNativeObjectId extends GetObjectId {

    private static final long serialVersionUID = 1L;

    /**
     * Constructor. Provide value whose native oid to extract.
     */
    public GetNativeObjectId(Val val) {
        super(val);
    }

    @Override
    protected Object eval(Object candidate, Object orig, StoreContext ctx, Object[] params) {
        Object oid = super.eval(candidate, orig, ctx, params);
        return (oid != null && OpenJPAId.class.isAssignableFrom(oid.getClass()))
                ? ((OpenJPAId) oid).getIdObject()
                : oid;
    }
}
