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
package org.apache.openjpa.persistence;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;

import org.apache.openjpa.kernel.DataCacheRetrieveMode;
import org.apache.openjpa.kernel.DataCacheStoreMode;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.StringUtil;

/**
 * Enumerates configuration property keys defined in JPA 2.0 Specification.
 * <br>
 * Provides static utility functions to read their values from supplied map of properties.
 * <br>
 * Provides static utility functions to convert them to values that are fit for OpenJPA implementation.
 * <br>
 * @author Pinaki Poddar
 * @since 2.0.0
 *
 */
public class JPAProperties {
    private static final Localizer _loc = Localizer.forPackage(JPAProperties.class);

    private static final String REGEX_DOT           = "\\.";
    public static final String PREFIX              = "jakarta.persistence.";

    public static final String PROVIDER            = PREFIX + "provider";
    public static final String TRANSACTION_TYPE    = PREFIX + "transactionType";

    public static final String DATASOURCE          = PREFIX + "dataSource";
    public static final String DATASOURCE_JTA      = PREFIX + "jtaDataSource";
    public static final String DATASOURCE_NONJTA   = PREFIX + "nonJtaDataSource";

    public static final String JDBC_DRIVER          = PREFIX + "jdbc.driver";
    public static final String JDBC_URL             = PREFIX + "jdbc.url";
    public static final String JDBC_USER            = PREFIX + "jdbc.user";
    public static final String JDBC_PASSWORD        = PREFIX + "jdbc.password";

    public static final String LOCK_SCOPE           = PREFIX + "lock.scope";
    public static final String LOCK_TIMEOUT         = PREFIX + "lock.timeout";

    public static final String QUERY_TIMEOUT        = PREFIX + "query.timeout";

    /**
     * Names of the two entity graph hints defined by the JPA specification. Both accept a
     * {@link jakarta.persistence.EntityGraph} value, or the name of a named entity graph, either as a query
     * hint or as a property of the {@code find(Class, Object, Map)} operation.
     */
    public static final String FETCH_GRAPH          = PREFIX + "fetchgraph";
    public static final String LOAD_GRAPH           = PREFIX + "loadgraph";

    public static final String CACHE_MODE           = PREFIX + "sharedCache.mode";
    public static final String CACHE_STORE_MODE     = PREFIX + "cache.storeMode";
    public static final String CACHE_RETRIEVE_MODE  = PREFIX + "cache.retrieveMode";

    public static final String VALIDATE_FACTORY     = PREFIX + "validation.factory";
    public static final String VALIDATE_MODE        = PREFIX + "validation.mode";
    public static final String VALIDATE_PRE_PERSIST = PREFIX + "validation.group.pre-persist";
    public static final String VALIDATE_PRE_REMOVE  = PREFIX + "validation.group.pre-remove";
    public static final String VALIDATE_PRE_UPDATE  = PREFIX + "validation.group.pre-update";
    public static final String VALIDATE_GROUP_DEFAULT = "jakarta.validation.groups.Default";
    
    public static final String BEAN_MANAGER         = PREFIX + "bean.manager";

    private static Map<String,String> _names = new HashMap<>();

    /**
     * Record the given kernel property key (which is a bean property name without any suffix)
     * corresponding to the given original JPA/OpenJPA property used by the user to set the values.
     */
    static void record(String kernel, String user) {
        _names.put(kernel, user);
    }

    /**
     * Gets the original JPA Property name corresponding to the kernel property key
     * (which is a bean property name without any suffix).
     */
    static String getUserName(String beanProperty) {
        return _names.getOrDefault(beanProperty, beanProperty);
    }

    /**
     * Is the given key appears to be a valid JPA specification defined key?
     *
     * @return true if the given string merely prefixed with <code>jakarta.persistence.</code>.
     * Does not really check all the keys defined in the specification.
     */
    public static boolean isValidKey(String key) {
        return key != null && key.startsWith(PREFIX);
    }

    /**
     * Gets a bean-style property name from the given key.
     *
     * @param key must begin with JPA property prefix <code>jakarta.persistence</code>
     *
     * @return concatenates each part of the string leaving out <code>jakarta.persistence.</code> prefix.
     * Part of string is what appears between DOT character.
     */
    public static String getBeanProperty(String key) {
        if (!isValidKey(key))
            throw new IllegalArgumentException("Invalid JPA property " + key);
        String[] parts = key.split(REGEX_DOT);
        StringBuilder buf = new StringBuilder();
        for (int i = 2; i < parts.length; i++) {
            buf.append(StringUtil.capitalize(parts[i]));
        }
        return buf.toString();
    }

    /**
     * Convert the given user value to a value consumable by OpenJPA kernel constructs.
     *
     * @return the same value if the given key is not a valid JPA property key or the value is null.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> T  convertToKernelValue(Class<T> resultType, String key, Object value) {
        if (value == null) {
            return null;
        }
        if (!isValidKey(key) || resultType == null || resultType.isInstance(value)) {
            return (T) value;
        }
        if (value instanceof String) {
            String str = (String) value;
            if ("null".equals(str)) {
                return null;
            }
            if (resultType.isEnum()) {
                return (T) toEnumValue(resultType, key, str);
            }
            return StringUtil.parse(str, resultType);
        }
        // e.g. jakarta CacheStoreMode -> kernel DataCacheStoreMode; the constant names are identical
        if (resultType.isEnum() && value instanceof Enum<?>) {
            return (T) toEnumValue(resultType, key, ((Enum<?>) value).name());
        }
        return (T) value;
    }

    /**
     * Converts the given constant name to a constant of the given enumerated type.
     *
     * @throws IllegalArgumentException if the given name does not denote a constant of the given type.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object toEnumValue(Class<?> type, String key, String name) {
        try {
            return Enum.valueOf((Class<Enum>) type, name.trim().toUpperCase(Locale.ENGLISH));
        } catch (IllegalArgumentException iae) {
            throw new IllegalArgumentException(_loc.get("bad-jpa-prop-value", name, key,
                Arrays.toString(type.getEnumConstants())).getMessage(), iae);
        }
    }

    /**
     * Convert the given kernel value to a value visible to the user.
     *
     * @return the same value if the given key is not a valid JPA property key or the value is null.
     */
    public static Object convertToUserValue(String key, Object value) {
        if (value == null)
            return null;
        if (JPAProperties.isValidKey(key)) {
            // works because enum values are identical String
            if (value instanceof DataCacheRetrieveMode) {
                return CacheRetrieveMode.valueOf(value.toString().trim().toUpperCase(Locale.ENGLISH));
            } else if (value instanceof DataCacheStoreMode) {
                return CacheStoreMode.valueOf(value.toString().trim().toUpperCase(Locale.ENGLISH));
            }
        }
        return value;
    }

    /**
     * Get the value of the given key from the given properties after converting it to the given
     * enumerated value.
     */
    public static <E extends Enum<E>> E getEnumValue(Class<E> type, String key, Map<String,Object> prop) {
        return getEnumValue(type, null, key, prop);
    }

    /**
     * Gets a enum value of the given type from the given properties looking up with the given key.
     * Converts the original value from a String or ordinal number, if necessary.
     * Conversion from an integral number to enum value is only attempted if the allowed enum values
     * are provided as non-null, non-empty array.
     *
     * @return null if the key does not exist in the given properties.
     */
    public static <E extends Enum<E>> E getEnumValue(Class<E> type, E[] values, String key, Map<String,Object> prop) {
        if (prop == null)
            return null;
        return getEnumValue(type, values, prop.get(key));
    }

    /**
     * Gets a enum value of the given type from the given value.
     * Converts the original value from a String, if necessary.
     *
     * @return null if the key does not exist in the given properties.
     */
    public static <E extends Enum<E>> E  getEnumValue(Class<E> type, Object val) {
        return getEnumValue(type, null, val);
    }

    /**
     * Gets a enum value of the given type from the given value.
     * Converts the original value from a String or ordinal number, if necessary.
     * Conversion from an integral number to enum value is only attempted if the allowed enum values
     * are provided as non-null, non-empty array.
     *
     * @return null if the key does not exist in the given properties.
     */
    public static <E extends Enum<E>> E  getEnumValue(Class<E> type, E[] values, Object val) {
        if (val == null)
            return null;
        if (type.isInstance(val))
            return (E)val;
        if (val instanceof String) {
            return Enum.valueOf(type, val.toString().trim().toUpperCase(Locale.ENGLISH));
        }
        if (values != null && values.length > 0 && val instanceof Number) {
            return values[((Number)val).intValue()];
        }
        return null;
    }
}
