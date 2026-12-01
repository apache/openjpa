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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.openjpa.event.BeanWrapper;
import org.apache.openjpa.event.CachedBeanWrapper;
import org.apache.openjpa.lib.conf.GenericConfigurable;
import org.apache.openjpa.lib.util.J2DoPrivHelper;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.Options;
import org.apache.openjpa.util.UserException;

/**
 * Default BeanManager factory, intended to be used in non-CDI environments
 * and in CDI environments where there is no intention to use CDI injection
 * on AttributeConverters and EntityListeners.
 */
public class NonContextualBeanWrapperFactory implements BeanWrapperFactory, GenericConfigurable {
	
	private static final Localizer _loc = Localizer.forPackage(NonContextualBeanWrapperFactory.class);
	
	private Map<Class<?>, BeanWrapper<?>> converterCache = new ConcurrentHashMap<>();
	
	private Map<Class<?>, BeanWrapper<?>> listenerCache = new ConcurrentHashMap<>();
	
	@Override
	public boolean isBeanManagerAvailable() {
		return false;
	}

	@Override
	public Object getBeanManager() {
		return null;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	public <T> BeanWrapper<T> getListenerWrapper(Class<T> listenerClass) {
		return (BeanWrapper<T>) listenerCache.computeIfAbsent(listenerClass, this::createCacheableListener);
	}
	
	@SuppressWarnings("unchecked")
	@Override
	public <T> BeanWrapper<T> getConverterWrapper(Class<T> converterClass) {
		return (BeanWrapper<T>) converterCache.computeIfAbsent(converterClass, this::createCacheableConverter);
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

	private <T> BeanWrapper<T> createCacheableListener(Class<T> cls) {
		return createCachedWrapper(cls, "listener-bean-constructor");
	}
	
	private <T> BeanWrapper<T> createCacheableConverter(Class<T> cls) {
		return createCachedWrapper(cls, "converter-bean-constructor");
	}
	
	private <T> BeanWrapper<T> createCachedWrapper(Class<T> cls, String errorCode) {
		try {
			T instance = J2DoPrivHelper.newInstance(cls);
			return new CachedBeanWrapper<T>(instance);
		} catch (Throwable t) {
			throw new UserException(_loc.get(errorCode, cls.getName()), t);
		}
		
	}

}
