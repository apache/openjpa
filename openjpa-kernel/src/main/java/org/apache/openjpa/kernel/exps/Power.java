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

import org.apache.openjpa.kernel.Filters;

/**
 * Value produced by one value being powered by another.
 *
 * @author Abe White
 */
class Power
    extends MathVal {

    
    private static final long serialVersionUID = 1L;

    /**
     * Constructor. Provide the values to divide.
     */
    public Power(Val val1, Val val2) {
        super(val1, val2);
    }

    /**
     * POWER returns a double, whatever the types of its arguments.
     */
    @Override
    public Class getType() {
        return Double.class;
    }

    @Override
    protected Object operate(Object o1, Class c1, Object o2, Class c2) {
        return Filters.power(o1, c1, o2, c2);
    }
}

