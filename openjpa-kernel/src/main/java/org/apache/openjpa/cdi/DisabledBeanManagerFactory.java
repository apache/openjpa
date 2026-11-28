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

import org.apache.openjpa.lib.conf.GenericConfigurable;
import org.apache.openjpa.lib.util.Options;

/**
 * Default BeanManager factory, intended to be used in non-CDI environments
 * and in CDI environments where there is no intention to use CDI injection
 * on AttributeConverters and EntityListeners.
 */
public class DisabledBeanManagerFactory implements BeanManagerFactory, GenericConfigurable {
	
	@Override
	public boolean isBeanManagerAvailable() {
		return false;
	}

	@Override
	public Object getBeanManager() {
		return null;
	}
	
	@Override
	public void setInto(Options opts) {
		// swallows without errors any configuration not applicable to this
		// factory
		opts.clear();
	}

}
