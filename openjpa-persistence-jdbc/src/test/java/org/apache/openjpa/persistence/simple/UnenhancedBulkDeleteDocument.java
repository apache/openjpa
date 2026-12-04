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
package org.apache.openjpa.persistence.simple;

import java.io.Serializable;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;

/**
 * Field access entity with array, lob, embedded and relation fields, left to
 * runtime enhancement.
 */
@Entity
public class UnenhancedBulkDeleteDocument {

    static Runnable preUpdate;

    @Id
    private long id;

    private String name;

    @Lob
    private byte[] data;

    @Lob
    private UnenhancedBulkDeleteNote note;

    @Lob
    private Serializable payload;

    @Embedded
    private UnenhancedBulkDeleteAddress address;

    @ManyToOne(cascade = CascadeType.PERSIST)
    private UnenhancedBulkDeleteDocument next;

    public UnenhancedBulkDeleteDocument() {
    }

    public UnenhancedBulkDeleteDocument(long id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public byte[] getData() {
        return data;
    }

    public void setData(byte[] data) {
        this.data = data;
    }

    public UnenhancedBulkDeleteNote getNote() {
        return note;
    }

    public void setNote(UnenhancedBulkDeleteNote note) {
        this.note = note;
    }

    public Serializable getPayload() {
        return payload;
    }

    public void setPayload(Serializable payload) {
        this.payload = payload;
    }

    public UnenhancedBulkDeleteAddress getAddress() {
        return address;
    }

    public void setAddress(UnenhancedBulkDeleteAddress address) {
        this.address = address;
    }

    public UnenhancedBulkDeleteDocument getNext() {
        return next;
    }

    public void setNext(UnenhancedBulkDeleteDocument next) {
        this.next = next;
    }

    @PreUpdate
    void onPreUpdate() {
        if (preUpdate != null) {
            preUpdate.run();
        }
    }
}
