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
package org.apache.openjpa.persistence.jdbc.dbcs;

import java.io.Serializable;

import jakarta.persistence.Entity;

@Entity
public class MyDBCSEntity implements Serializable {
    private static final long serialVersionUID = 1259199954797560098L;

    //    @Id
    //    private String 業務id;
    //    private String 閉塞フラグ;
    //
    //    public String get業務id() {
    //        return this.業務id;
    //    }
    //
    //    public void set業務id(String 業務id) {
    //        this.業務id = 業務id;
    //    }
    //
    //    public String get閉塞フラグ() {
    //        return this.閉塞フラグ;
    //    }
    //
    //    public void set閉塞フラグ(String 閉塞フラグ) {
    //        this.閉塞フラグ = 閉塞フラグ;
    //    }
}
