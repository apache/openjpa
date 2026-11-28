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

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.lib.conf.Configurable;
import org.apache.openjpa.lib.conf.Configuration;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.J2DoPrivHelper;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.util.UserException;

import jakarta.enterprise.context.spi.CreationalContext;
import jakarta.enterprise.inject.spi.AnnotatedType;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.InjectionTarget;

public class ConverterCDIFactory implements ConverterFactory, Configurable {
	
	private static final Localizer _loc = Localizer.forPackage(ConverterCDIFactory.class);
	
	private OpenJPAConfiguration _conf;
	
	private Log _log;
	
	private static final int NORMAL_BEAN_CHECK_DEPTH = 2;

	private BeanManager beanManager;
	
	private Map<Class<?>, ConverterWrapper<?>> cache = new ConcurrentHashMap<>();
	
	private boolean checkCacheability = true;
	
	public ConverterCDIFactory() {
	}
	
	@SuppressWarnings("unchecked")
	@Override
	public <T> ConverterWrapper<T> getWrapper(Class<T> converterClass) {
		if (cache.containsKey(converterClass)) {
			return (ConverterWrapper<T>) cache.get(converterClass);
		} else {
			ConverterWrapper<T> wrapper = createWrapper(beanManager, converterClass);
			if (wrapper.cacheable()) {
				cache.putIfAbsent(converterClass, wrapper);
			}
			return wrapper;
		}
	}
	
	@Override
	public void dispose() {
		cache.forEach((c, w) -> {
			w.dispose();
		});
		cache.clear();
	}
	
	public boolean isCheckCacheability() {
		return checkCacheability;
	}

	public void setCheckCacheability(boolean checkCacheability) {
		this.checkCacheability = checkCacheability;
	}

	private <T> ConverterWrapper<T> createWrapper(BeanManager bm, Class<T> cls) {
		return bm == null ? createNonContextualWrapper(cls) : createContextualWrapper(bm, cls); 
	}
	
	private <T> ConverterWrapper<T> createNonContextualWrapper(Class<T> cls) {
		try {
			T instance = J2DoPrivHelper.newInstance(cls);
			return new CacheableConverter<T>(instance);
		} catch (Throwable t) {
			throw new UserException(_loc.get("bean-constructor", cls.getName()), t);
		}
	}
	
	private <T> ConverterWrapper<T> createContextualWrapper(BeanManager bm, Class<T> cls) {
		// based on DeltaSpike BeanProvider#injectFields
		// added map to allow disposing afterwards as expected by JPA API
		final AnnotatedType<T> type = beanManager.createAnnotatedType(cls);
		final InjectionTarget<T> target = beanManager.getInjectionTargetFactory(type).createInjectionTarget(null);
		final CreationalContext<T> creationalContext = beanManager.createCreationalContext(null);
		T instance = null;
		try {
			instance = target.produce(creationalContext);
			target.inject(instance, creationalContext);
			target.postConstruct(instance);
			boolean cacheable = checkCacheability ? CDIBeanUtil.isCacheable(beanManager, target, NORMAL_BEAN_CHECK_DEPTH) : true;
			final ConverterWrapper<T> wrapper = new CDIConverterWrapper<>(instance, target, creationalContext, cacheable);
			return wrapper;
		} catch (Throwable t) {
			try {
				if (instance != null) {
					target.dispose(instance);
				}
			} finally {
				if (creationalContext != null) {
					creationalContext.release();
				}
			}
			throw new UserException(_loc.get("cdi-bean-constructor", cls.getName(), t));
		}
	}

	@Override
	public void setConfiguration(Configuration conf) {
		if (conf instanceof OpenJPAConfiguration c) {
			_conf = c;
			_log = c.getLog(OpenJPAConfiguration.LOG_RUNTIME);
		}
	}

	@Override
	public void startConfiguration() {
		BeanManagerFactory bmf = null;
		if (_conf != null && (bmf = _conf.getBeanManagerFactory()).isBeanManagerAvailable()) {
			switch (bmf.getAffects()) {
			case BeanManagerFactoryValue.BOTH_ALIAS:
			case BeanManagerFactoryValue.CONVERTERS_ONLY:
				beanManager = (BeanManager) bmf.getBeanManager();
				break;
			default:
				if (_log != null && _log.isTraceEnabled()) {
					_log.trace(_loc.get("cdi-converters-disabled").getMessage());
				}
				throw new IllegalStateException("cdi-converters-disabled");
			}
		} else {
			if (_log != null && _log.isTraceEnabled()) {
				_log.trace(_loc.get("cdi-not-available").getMessage());
			}
			throw new IllegalStateException(_loc.get("cdi-not-available").getMessage());
		}
	}

	@Override
	public void endConfiguration() {
	}
	
}
