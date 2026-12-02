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

import java.util.UUID;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Prefixes a string with a random salt, so that the same value converts
 * differently on each call, as an encrypting converter with a random IV does.
 */
@Converter
public class SaltedStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return salt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return unsalt(dbData);
    }

    static String salt(String val) {
        if (val == null) {
            return null;
        }
        return UUID.randomUUID().toString().substring(0, 8) + ':' + val;
    }

    static String unsalt(String val) {
        if (val == null) {
            return null;
        }
        return val.substring(val.indexOf(':') + 1);
    }
}
