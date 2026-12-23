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
package org.apache.openjpa.persistence.convert;

import jakarta.inject.Inject;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class CDIStringPrefixConverter implements AttributeConverter<String, String> {

    @Inject
    private CDISpy spy;

    protected static int calls = 0;

    @Override
    public String convertToDatabaseColumn(String attribute) {
        countCalls();
        if (attribute == null) {
            return null;
        }
        return "DB_" + attribute;
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        countCalls();
        if (dbData == null) {
            return null;
        }
        if (dbData.startsWith("DB_")) {
            return dbData.substring(3);
        }
        return dbData;
    }

    private void countCalls() {
        calls++;
        if (spy != null) {
            spy.count();
        }
    }
}
