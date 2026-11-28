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

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;

import org.apache.openjpa.conf.OpenJPAConfigurationImpl;
import org.apache.openjpa.lib.conf.Configurable;
import org.apache.openjpa.lib.conf.Configuration;
import org.apache.openjpa.lib.util.Localizer;

import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.CDI;

public abstract class LookupBeanManagerFactory implements BeanManagerFactory, Configurable {
	
	private static final Localizer _loc = Localizer.forPackage(EntityListenerCDIFactory.class);
	
	private BeanManager beanManager;
	
	public LookupBeanManagerFactory() {
	}
	
	@Override
	public boolean isBeanManagerAvailable() {
		return beanManager != null;
	}

	@Override
	public Object getBeanManager() {
		return beanManager;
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

	@Override
	public void setConfiguration(Configuration conf) {
		if (conf instanceof OpenJPAConfigurationImpl c) {
			Map<String,Object> env = c.getPersistenceEnvironment();
			beanManager = env == null ? null : (BeanManager) env.getOrDefault("jakarta.persistence.bean.manager", null);
		}
	}

	@Override
	public void startConfiguration() {
		if (beanManager != null) {
			return;
		}
		beanManager = lookupBeanManager();
		if (beanManager == null) {
			try {
				beanManager = CDI.current().getBeanManager();
			} catch (IllegalStateException ex) {
				throw new IllegalStateException(_loc.get("cdi-not-available").getMessage());
			}
		}
	}

	@Override
	public void endConfiguration() {
	}

}
