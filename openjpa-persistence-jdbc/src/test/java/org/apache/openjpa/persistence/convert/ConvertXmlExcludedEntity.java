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

import jakarta.persistence.Entity;

/**
 * Entity mapped in <code>auto-apply-exclusions-orm.xml</code>, which is
 * metadata complete; <code>@Entity</code> only makes the class enhanced at
 * build time. The attributes declared <code>enumerated</code> or
 * <code>temporal</code> in the mapping file must not get the auto-apply
 * converters, the other attributes get them.
 */
@Entity
public class ConvertXmlExcludedEntity {

    private long id;

    private ConvertColor color;

    private ConvertColor ordinalColor;

    private ConvertColor convertedColor;

    private Date created;

    private Date convertedCreated;

    public ConvertXmlExcludedEntity() {
    }

    public ConvertXmlExcludedEntity(long id, ConvertColor color, Date created) {
        this.id = id;
        this.color = color;
        this.ordinalColor = color;
        this.convertedColor = color;
        this.created = created;
        this.convertedCreated = created;
    }

    public long getId() {
        return id;
    }

    public ConvertColor getColor() {
        return color;
    }

    public ConvertColor getOrdinalColor() {
        return ordinalColor;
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
}
