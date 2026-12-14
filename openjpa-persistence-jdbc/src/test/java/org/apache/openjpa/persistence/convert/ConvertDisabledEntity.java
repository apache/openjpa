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

import jakarta.persistence.Convert;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Entity with string attributes for which the auto-apply
 * {@link AutoApplyStringConverter} is disabled on the field, on the class
 * and for an attribute of an embeddable.
 */
@Entity
@Table(name = "CONV_DISABLED")
@Convert(attributeName = "classPlain", disableConversion = true)
public class ConvertDisabledEntity {

    @Id
    private long id;

    private String cooked;

    @Convert(disableConversion = true)
    private String plain;

    private String classPlain;

    @Embedded
    @Convert(attributeName = "street", disableConversion = true)
    private ConvertAddress address;

    public ConvertDisabledEntity() {
    }

    public ConvertDisabledEntity(long id, String value, ConvertAddress address) {
        this.id = id;
        this.cooked = value;
        this.plain = value;
        this.classPlain = value;
        this.address = address;
    }

    public long getId() {
        return id;
    }

    public String getCooked() {
        return cooked;
    }

    public String getPlain() {
        return plain;
    }

    public String getClassPlain() {
        return classPlain;
    }

    public ConvertAddress getAddress() {
        return address;
    }
}
