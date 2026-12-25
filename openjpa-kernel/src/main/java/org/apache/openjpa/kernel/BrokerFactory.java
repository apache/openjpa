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
package org.apache.openjpa.kernel;

import java.io.Serializable;
import java.util.Map;
import java.util.Set;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.lib.util.Closeable;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.util.UnsupportedException;

/**
 * Factory for {@link Broker} instances.
 *
 * @author Abe White
 * @since 0.4.0
 */
public interface BrokerFactory extends Serializable, Closeable {

    /**
     * Return the configuration for this factory.
     */
    OpenJPAConfiguration getConfiguration();

    /**
     * Return properties describing this runtime.
     */
    Map<String, Object> getProperties();

    /**
     * Return all of the supported properties as a set of keys. If a property
     * has multiple keys, all keys will be returned.
     *
     * @since 2.0.0
     */
    Set<String> getSupportedProperties();

    /**
     * Put the specified key-value pair into the map of user objects.
     */
    Object putUserObject(Object key, Object val);

    /**
     * Get the value for the specified key from the map of user objects.
     */
    Object getUserObject(Object key);

    /**
     * Return a broker with default settings.
     */
    Broker newBroker();

    /**
     * Return a broker using the given credentials and in the given
     * transaction and connection retain mode, optionally finding
     * existing broker in the global transaction.
     */
    Broker newBroker(String user, String pass, boolean managed, int connRetainMode, boolean findExisting);

    /**
     * Return a new broker using the supplied
     * <ul>
     * <li>credentials</li>
     * <li>transaction management mode</li>
     * <li>connectionRetainMode</li>
     * <li>connectionFactories</li>
     * </ul>
     *
     * @param user  Username to use when obtaining a connection. Will be ignored if a connection factory is
     *     obtained from JNDI.
     * @param pass  Password to use when obtaining a connection. Will be ignored if a connection factory is
     *     obtained from JNDI.
     * @param managed Whether managed transactions will be used by this Broker
     * @param connRetainMode {@link ConnectionRetainModes}
     * @param findExisting Whether the internal pool of brokers should be used.
     * @param cfName  JTA ConnectionFactory to use
     * @param cf2Name  Non-JTA ConnectionFactory to use.
     * @return A Broker which matches the provided criteria.
     */
    Broker newBroker(
            String user,
            String pass,
            boolean managed,
            int connRetainMode,
            boolean findExisting,
            String cfName,
            String cf2Name);

    /**
     * Return a broker like
     * {@link #newBroker(String, String, boolean, int, boolean, String, String)}
     * does, and optionally one that is not synchronized with managed
     * transactions. An unsynchronized broker takes part in a managed
     * transaction only after an explicit call of
     * {@link Broker#syncWithManagedTransaction()} and until the end of that
     * transaction. It is always a new broker, even if <code>findExisting</code>
     * is set.
     * <br>
     * The default implementation does not support unsynchronized brokers.
     *
     * @param unsynchronized Whether the broker must not join managed
     *     transactions on its own.
     * @since 4.3.0
     */
    default Broker newBroker(
            String user,
            String pass,
            boolean managed,
            int connRetainMode,
            boolean findExisting,
            String cfName,
            String cf2Name,
            boolean unsynchronized) {
        if (unsynchronized) {
            throw new UnsupportedException(Localizer.forPackage(BrokerFactory.class)
                    .get("unsynchronized-not-supported", getClass().getName()));
        }
        return newBroker(user, pass, managed, connRetainMode, findExisting, cfName, cf2Name);
    }

    /**
     * Register a listener for lifecycle-related events on the specified
     * classes. If the classes are null, all events will be propagated to
     * the listener. The listener will be passed on to all new brokers.
     *
     * @since 0.3.3
     */
    void addLifecycleListener(Object listener, Class<?>[] classes);

    /**
     * Remove a listener for lifecycle-related events.
     *
     * @since 0.3.3
     */
    void removeLifecycleListener(Object listener);

    /**
     * Register a listener for transaction-related events on the specified
     * classes. It will be registered with all {@link Broker}s created
     * from this instance moving forward.
     *
     * @since 1.0.0
     */
    void addTransactionListener(Object listener);

    /**
     * Remove a listener for transaction-related events. It will no longer
     * be registered with new {@link Broker}s created from this instance.
     *
     * @since 1.0.0
     */
    void removeTransactionListener(Object listener);

    /**
     * Close the factory.
     */
    @Override
    void close();

    /**
     * Returns true if this broker factory is closed.
     */
    boolean isClosed();

    /**
     * Synchronizes on an internal lock.
     */
    void lock();

    /**
     * Release the internal lock.
     */
    void unlock();

    /**
     * assert that this broker is open. If the broker has been closed an IllegalStateException will be thrown
     * with information on when the broker was closed.
     */
    void assertOpen();

    /**
     * This method is invoked AFTER a BrokerFactory has been instantiated.
     */
    void postCreationCallback();

    /**
     * Creates the database schema and tables required by the persistence
     * unit. Implements the {@code create} action of the JPA 3.2
     * {@code jakarta.persistence.SchemaManager} contract.
     *
     * @since 4.2.0
     */
    void createPersistenceStructure(boolean createSchemas);

    /**
     * Drops the database schema and tables managed by the persistence
     * unit. Implements the {@code drop} action of the JPA 3.2
     * {@code jakarta.persistence.SchemaManager} contract.
     *
     * @since 4.2.0
     */
    void dropPersistenceStructure(boolean dropSchemas);

    /**
     * Validates that the live database schema matches the metadata of the
     * persistence unit. Implements the {@code validate} action of the
     * JPA 3.2 {@code jakarta.persistence.SchemaManager} contract.
     *
     * @since 4.2.0
     */
    void validatePersistenceStructure() throws Exception;

    /**
     * Truncates all rows from tables managed by the persistence unit.
     * Implements the {@code truncate} action of the JPA 3.2
     * {@code jakarta.persistence.SchemaManager} contract.
     *
     * @since 4.2.0
     */
    void truncateData();
}
