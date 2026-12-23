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
package org.apache.openjpa.persistence.callbacks;

import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

public class CDIListener {

    @Inject
    private CDIBean bean;

    @Inject
    @QualifiedCDI
    private Integer random;

    @Inject
    @QualifiedCDI
    private Instance<Integer> randomInstance;

    @PrePersist
    public void prePersist(Object entity) {
        if (entity instanceof CDIListenedEntity cle) {
            if (bean != null) {
                bean.call();
            }
            preUpdate(cle);
        }
    }

    @PreUpdate
    public void preUpdate(Object entity) {
        if (entity instanceof CDIListenedEntity cle) {
            cle.setValue(random);
            if (randomInstance != null) {
                cle.setCdiRandomInstanceValue(randomInstance.get());
            }
        }
    }
}
