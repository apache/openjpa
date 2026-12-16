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

import java.util.Date;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

/**
 * Entity with attributes to which auto-apply converters must not be applied:
 * the attributes of an embedded id and attributes annotated
 * <code>@Enumerated</code> or <code>@Temporal</code>. The attributes without
 * these annotations get the auto-apply converters.
 */
@Entity
@Table(name = "CONV_EXCLUDED")
public class ConvertExcludedEntity {

    @EmbeddedId
    private ConvertExcludedKey key;

    @Enumerated(EnumType.STRING)
    private ConvertColor color;

    private ConvertColor convertedColor;

    @Temporal(TemporalType.TIMESTAMP)
    private Date created;

    private Date convertedCreated;

    private String name;

    public ConvertExcludedEntity() {
    }

    public ConvertExcludedEntity(String code, ConvertColor color, Date created, String name) {
        this.key = new ConvertExcludedKey(code);
        this.color = color;
        this.convertedColor = color;
        this.created = created;
        this.convertedCreated = created;
        this.name = name;
    }

    public ConvertExcludedKey getKey() {
        return key;
    }

    public ConvertColor getColor() {
        return color;
    }

    public ConvertColor getConvertedColor() {
        return convertedColor;
    }

    public Date getCreated() {
        return created;
    }

    public Date getConvertedCreated() {
        return convertedCreated;
    }

    public String getName() {
        return name;
    }
}
