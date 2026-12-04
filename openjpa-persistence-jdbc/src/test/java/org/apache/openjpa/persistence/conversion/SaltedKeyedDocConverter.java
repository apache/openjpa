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
package org.apache.openjpa.persistence.conversion;

import java.util.List;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class SaltedKeyedDocConverter implements AttributeConverter<KeyedDoc, String> {

    private final SaltedKeyedDocListConverter _list = new SaltedKeyedDocListConverter();

    @Override
    public String convertToDatabaseColumn(KeyedDoc attribute) {
        return attribute == null ? null : _list.convertToDatabaseColumn(List.of(attribute));
    }

    @Override
    public KeyedDoc convertToEntityAttribute(String dbData) {
        return dbData == null ? null : _list.convertToEntityAttribute(dbData).get(0);
    }
}
