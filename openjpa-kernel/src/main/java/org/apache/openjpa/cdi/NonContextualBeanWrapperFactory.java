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
package org.apache.openjpa.cdi;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.conf.OpenJPAConfigurationImpl;
import org.apache.openjpa.event.BeanWrapper;
import org.apache.openjpa.event.CachedBeanWrapper;
import org.apache.openjpa.lib.conf.Configurable;
import org.apache.openjpa.lib.conf.Configuration;
import org.apache.openjpa.lib.conf.GenericConfigurable;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.J2DoPrivHelper;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.Localizer.Message;
import org.apache.openjpa.lib.util.Options;
import org.apache.openjpa.util.UserException;

/**
 * Default BeanManager factory, intended to be used in non-CDI environments
 * and in CDI environments where there is no intention to use CDI injection
 * on AttributeConverters and EntityListeners.
 */
public class NonContextualBeanWrapperFactory implements BeanWrapperFactory, GenericConfigurable, Configurable {

    private static final Localizer _loc = Localizer.forPackage(NonContextualBeanWrapperFactory.class);

    private OpenJPAConfiguration _conf;

    private Map<Class<?>, BeanWrapper<?>> converterCache = new ConcurrentHashMap<>();

    private Map<Class<?>, BeanWrapper<?>> listenerCache = new ConcurrentHashMap<>();

    private boolean strict = false;

    @Override
    public boolean isBeanManagerAvailable() {
        return false;
    }

    @Override
    public Object getBeanManager() {
        return null;
    }

    @Override
    public <T> BeanWrapper<T> getListenerWrapper(Class<T> listenerClass) {
        return (BeanWrapper<T>) createWrapper(listenerClass, listenerCache, "listener");
    }

    @Override
    public <T> BeanWrapper<T> getConverterWrapper(Class<T> converterClass) {
        return (BeanWrapper<T>) createWrapper(converterClass, converterCache, "converter");
    }

    @Override
    public void setInto(Options opts) {
        opts.clear();
    }

    @Override
    public <T> void dropCachedConverter(Class<T> converterClass) {
        converterCache.remove(converterClass);
    }

    @Override
    public <T> void dropCachedListener(Class<T> listenerClass) {
        listenerCache.remove(listenerClass);
    }

    @Override
    public void setConfiguration(Configuration conf) {
        if (conf instanceof OpenJPAConfigurationImpl c) {
            _conf = c;
        }
    }

    @Override
    public void startConfiguration() {}

    @Override
    public void endConfiguration() {}

    public boolean isStrict() {
        return strict;
    }

    public void setStrict(boolean strict) {
        this.strict = strict;
    }

    @SuppressWarnings("unchecked")
    private <T> BeanWrapper<T> createWrapper(Class<T> cls, Map<Class<?>, BeanWrapper<?>> cache, String errorPrefix) {
        if (strict && hasInjection(cls)) {
            Message msg = _loc.get(errorPrefix + "-bean-has-injections");
            Log log = _conf.getLog(OpenJPAConfiguration.LOG_RUNTIME);
            log.warn(msg);
            throw new UserException(msg);
        } else {
            return (BeanWrapper<T>) cache.computeIfAbsent(cls, c -> createCachedWrapper(c, errorPrefix));
        }
    }

    private <T> BeanWrapper<T> createCachedWrapper(Class<T> cls, String errorPrefix) {
        try {
            T instance = J2DoPrivHelper.newInstance(cls);
            return new CachedBeanWrapper<T>(instance);
        } catch (Throwable t) {
            throw new UserException(_loc.get(errorPrefix + "-bean-converter", cls.getName()), t);
        }
    }

    private <T> boolean hasInjection(Class<T> cls) {
        Class<?> current = cls;
        while (current != null && current != Object.class) {
            for (Field f : current.getDeclaredFields()) {
                for (Annotation annot : f.getAnnotations()) {
                    if ("jakarta.inject.Inject"
                            .contentEquals(annot.annotationType().getName())) {
                        return true;
                    }
                }
            }
            current = current.getSuperclass();
        }
        return false;
    }
}
