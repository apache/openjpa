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

import java.util.Collection;

import org.apache.openjpa.kernel.Filters;

/**
 * Average values.
 *
 * @author Abe White
 */
class Avg extends AggregateVal {

    private static final long serialVersionUID = 1L;

    /**
     * Constructor. Provide the value to average.
     */
    public Avg(Val val) {
        super(val);
    }

    /**
     * AVG returns a Double, whatever the type of the averaged values.
     */
    @Override
    protected Class getType(Class c) {
        return Double.class;
    }

    @Override
    protected Object operate(Collection os, Class c) {
        if (os.isEmpty()) {
            return null;
        }

        double sum = 0;
        int size = 0;
        for (Object o : os) {
            if (o == null) {
                continue;
            }

            sum += ((Number) Filters.convert(o, Double.class)).doubleValue();
            size++;
        }
        if (size == 0) {
            return null;
        }
        return sum / size;
    }
}
