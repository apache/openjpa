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
import java.util.Set;

import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.spi.Bean;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.InjectionPoint;
import jakarta.enterprise.inject.spi.InjectionTarget;

public class CDIBeanUtil {

	public static <T> boolean isCacheable(BeanManager beanManager, InjectionTarget<T> target, int depth) {
		Set<InjectionPoint> ips = target.getInjectionPoints();
		boolean hasInjections = !ips.isEmpty();
		if (hasInjections) {
			return ips.stream().allMatch(ip -> isCacheable(beanManager, ip, depth));
		}
		return true;
	}
	
	private static boolean isCacheable(BeanManager beanManager, InjectionPoint ip, int depth) {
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
