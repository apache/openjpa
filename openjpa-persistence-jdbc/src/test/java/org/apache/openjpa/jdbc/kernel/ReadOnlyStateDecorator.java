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
package org.apache.openjpa.jdbc.kernel;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.openjpa.lib.jdbc.ConnectionDecorator;

/**
 * Records the calls of <code>isReadOnly()</code> and
 * <code>setReadOnly()</code>. The connections are proxies and not delegating
 * connections, so that <code>getInnermostDelegate()</code> does not get past
 * them.
 */
public class ReadOnlyStateDecorator implements ConnectionDecorator {

    private final List<String> calls = new CopyOnWriteArrayList<>();
    private volatile boolean reportReadOnly;
    private volatile SQLException writableFailure;

    /**
     * The recorded calls, in order.
     */
    public List<String> getCalls() {
        return calls;
    }

    /**
     * Let <code>isReadOnly()</code> return <code>true</code> whatever the
     * state of the connection is.
     */
    public void reportReadOnly() {
        reportReadOnly = true;
    }

    /**
     * Let <code>setReadOnly(false)</code> fail; <code>null</code> to stop.
     */
    public void failWritable(SQLException failure) {
        writableFailure = failure;
    }

    @Override
    public Connection decorate(Connection conn) {
        return (Connection) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "isReadOnly" -> {
                            calls.add("isReadOnly");
                            if (reportReadOnly) {
                                return true;
                            }
                        }
                        case "setReadOnly" -> {
                            calls.add("setReadOnly " + args[0]);
                            if (writableFailure != null && Boolean.FALSE.equals(args[0])) {
                                throw writableFailure;
                            }
                        }
                        default -> {
                            // passed on as it is
                        }
                    }
                    try {
                        return method.invoke(conn, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
