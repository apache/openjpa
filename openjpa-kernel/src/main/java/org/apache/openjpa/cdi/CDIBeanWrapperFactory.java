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
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.conf.OpenJPAConfigurationImpl;
import org.apache.openjpa.event.BeanWrapper;
import org.apache.openjpa.event.CachedBeanWrapper;
import org.apache.openjpa.lib.conf.Configurable;
import org.apache.openjpa.lib.conf.Configuration;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.J2DoPrivHelper;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.util.UserException;

import jakarta.enterprise.context.spi.CreationalContext;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.spi.AnnotatedType;
import jakarta.enterprise.inject.spi.Bean;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.enterprise.inject.spi.InjectionPoint;
import jakarta.enterprise.inject.spi.InjectionTarget;

public class CDIBeanWrapperFactory implements BeanWrapperFactory, Configurable {
	
	private static final Localizer _loc = Localizer.forPackage(CDIBeanWrapperFactory.class);
	
	private Log _log;
	
	private BeanManager beanManager;
	
	private Map<Class<?>, BeanWrapper<?>> convertersCache = new HashMap<>();
	
	private Map<Class<?>, BeanWrapper<?>> listenersCache = new HashMap<>();

	private String mode = "both";
	
	private boolean checkCacheability = true;
	
	private int cacheabilityCheckDepth = 2;
	
	private boolean contextualConverters = true;
	
	private boolean contextualListeners = true;
	
	public CDIBeanWrapperFactory() {
	}
	
	@Override
	public void setConfiguration(Configuration conf) {
		if (conf instanceof OpenJPAConfigurationImpl c) {
			_log = c.getLog(OpenJPAConfiguration.LOG_RUNTIME);
			Object bm = c.getBeanManagerInstance();
			if (bm == null) {
				Map<String,Object> env = c.getPersistenceEnvironment();
				bm = env == null ? null : env.getOrDefault("jakarta.persistence.bean.manager", null);
			}
			if (bm != null && !(bm instanceof BeanManager)) {
				throw new IllegalStateException(_loc.get("bean-manager-invalid", bm.getClass().getName()).getMessage());
			}
			beanManager = (BeanManager) bm;
		}
	}

	@Override
	public void startConfiguration() {
		if (beanManager != null) {
			// already set
			return;
		}
		beanManager = lookupBeanManager();
		if (beanManager == null) {
			try {
				beanManager = CDI.current().getBeanManager();
			} catch (IllegalStateException ex) {
				String msg = _loc.get("cdi-not-available").getMessage();
				if (_log.isTraceEnabled()) {
					_log.trace(msg);
				}
				throw new IllegalStateException("cdi-not-available");
			}
		}
	}

	@Override
	public void endConfiguration() {
		contextualConverters = switch (mode) {
		case BeanWrapperFactoryValue.BOTH:
		case BeanWrapperFactoryValue.CONVERTERS_ONLY: {
			yield true;
		}
		default:
			yield false;
		};
		
		contextualListeners= switch (mode) {
		case BeanWrapperFactoryValue.BOTH:
		case BeanWrapperFactoryValue.LISTENERS_ONLY: {
			yield true;
		}
		default:
			yield false;
		};
	}

	@Override
	public boolean isBeanManagerAvailable() {
		return beanManager != null;
	}

	@Override
	public Object getBeanManager() {
		return beanManager;
	}
	
	@Override
	public <T> BeanWrapper<T> getConverterWrapper(Class<T> converterClass) {
		return getWrapper(converterClass, convertersCache, contextualConverters);
	}
	
	@Override
	public <T> BeanWrapper<T> getListenerWrapper(Class<T> listenerClass) {
		return getWrapper(listenerClass, listenersCache, contextualListeners);
	}
	
	@Override
	public void dispose() {
		convertersCache.forEach((c, w) -> {
			w.dispose();
		});
		listenersCache.forEach((c, w) -> {
			w.dispose();
		});
		convertersCache.clear();
		listenersCache.clear();
	}
	
	public String getMode() {
		return mode;
	}

	public void setMode(String mode) {
		this.mode = mode;
	}
	
	public boolean isCheckCacheability() {
		return checkCacheability;
	}

	public void setCheckCacheability(boolean checkCacheability) {
		this.checkCacheability = checkCacheability;
	}

	private BeanManager lookupBeanManager() {
		String[] jndiNames = {"java:comp/BeanManager", "java:comp/env/BeanManager"};
		Context ctx;
		try {
			ctx = new InitialContext();
			for (String jndi: jndiNames) {
				try {
					return (BeanManager) ctx.lookup(jndi);
				} catch (NamingException ex) {
					// swallow
				}
			}
		} catch (NamingException ex) {
			// swallow
		}
		return null;
	}

	@SuppressWarnings("unchecked")
	private <T> BeanWrapper<T> getWrapper(Class<T> cls, Map<Class<?>, BeanWrapper<?>> cache, boolean useCDI) {
		if (cache.containsKey(cls)) {
			return (BeanWrapper<T>) cache.get(cls);
		} else {
			BeanWrapper<T> wrapper = createWrapper(beanManager, cls, useCDI);
			if (wrapper.cacheable()) {
				cache.putIfAbsent(cls, wrapper);
			}
			return wrapper;
		}
	}

	private <T> BeanWrapper<T> createWrapper(BeanManager bm, Class<T> cls, boolean useCDI) {
		return bm == null || !useCDI ? createNonContextualWrapper(cls) : createContextualWrapper(bm, cls); 
	}
	
	private <T> BeanWrapper<T> createNonContextualWrapper(Class<T> cls) {
		try {
			T instance = J2DoPrivHelper.newInstance(cls);
			return new CachedBeanWrapper<T>(instance);
		} catch (Throwable t) {
			throw new UserException(_loc.get("bean-constructor", cls.getName()), t);
		}
	}
	
	private <T> BeanWrapper<T> createContextualWrapper(BeanManager bm, Class<T> cls) {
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
			boolean cacheable = checkCacheability ? isCacheable(beanManager, target, cacheabilityCheckDepth) : true;
			final BeanWrapper<T> wrapper = new CDIBeanWrapper<>(instance, target, creationalContext, cacheable);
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

	private <T> boolean isCacheable(BeanManager beanManager, InjectionTarget<T> target, int depth) {
		Set<InjectionPoint> ips = target.getInjectionPoints();
		boolean hasInjections = !ips.isEmpty();
		if (hasInjections) {
			return ips.stream().allMatch(ip -> isCacheable(beanManager, ip, depth));
		}
		return true;
	}
	
	private boolean isCacheable(BeanManager beanManager, InjectionPoint ip, int depth) {
		Set<Bean<?>> candidateBeans = beanManager.getBeans(ip.getType(), ip.getQualifiers().toArray(new Annotation[0]));
		Bean<?> bean = beanManager.resolve(candidateBeans);
		if (depth <= 0) {
			return beanManager.isNormalScope(bean.getScope());
		} else {
			if (bean.getTypes().contains(Instance.class)) {
				return true;
			}
			if (!beanManager.isNormalScope(bean.getScope())) {
				return false;
			}
			for (InjectionPoint iip: bean.getInjectionPoints()) {
				if (!isCacheable(beanManager, iip, depth - 1)) {
					return false;
				}
			}
			return true;
		}
	}

}
