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

import org.apache.openjpa.event.BeanWrapper;

/**
 * Factory that controls production and cache of EntityListeners 
 * and AttributeConverters.
 */
public interface BeanWrapperFactory {
	
	/**
	 * Indicates if there is a BeanManager available during runtiime.
	 * 
	 * @return true, if there is a BeanManager available; false, otherwise.
	 */
	boolean isBeanManagerAvailable();
	
	/**
	 * Gives access to the BeanManager. 
	 * The interface returns Object to keep cdi-api optional.
	 *  
	 * @return the jakarta.enterprise.inject.spi.BeanManager, if available; null, otherwise
	 */
	Object getBeanManager();

	/**
	 * Indicates if the CDI support is none, affects listeners, converters or both.
	 * 
	 * @return the affected instances
	 */
	default String getAffects() {
		return "none";
	}

	<T> BeanWrapper<T> getListenerWrapper(Class<T> listenerClass);
	
	<T> BeanWrapper<T> getConverterWrapper(Class<T> converterClass);
	
	default void dispose() {
	}
	
}
