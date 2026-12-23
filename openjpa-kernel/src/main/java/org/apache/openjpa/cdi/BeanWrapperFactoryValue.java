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

import org.apache.openjpa.conf.OpenJPAConfiguration;
import org.apache.openjpa.lib.conf.Configurable;
import org.apache.openjpa.lib.conf.Configuration;
import org.apache.openjpa.lib.conf.PluginValue;
import org.apache.openjpa.lib.conf.Value;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.Localizer;

public class BeanWrapperFactoryValue extends PluginValue implements Configurable {

    private static final Localizer _loc = Localizer.forPackage(BeanWrapperFactoryValue.class);

    private static final String KEY = "CDISupport";

    public static final String DISABLED_ALIAS = "none";

    public static final String CDI_ALIAS = "cdi";

    public static final String LISTENERS_ONLY = "listeners";

    public static final String CONVERTERS_ONLY = "converters";

    public static final String BOTH = "both";

    private static final String CDI_FACTORY_CLASSNAME = "org.apache.openjpa.cdi.CDIBeanWrapperFactory";

    private OpenJPAConfiguration _conf;

    public BeanWrapperFactoryValue() {
        super(KEY, true);
        String[] aliases = new String[] {
            DISABLED_ALIAS, NonContextualBeanWrapperFactory.class.getName(), CDI_ALIAS, CDI_FACTORY_CLASSNAME
        };
        setAliases(aliases);
        setDefault(DISABLED_ALIAS);
    }

    @Override
    public Object instantiate(Class<?> type, Configuration conf) {
        Object instance = null;
        try {
            instance = super.instantiate(type, conf, true);
        } catch (Throwable t) {
            Log log = _conf.getLog(OpenJPAConfiguration.LOG_RUNTIME);
            if (log.isTraceEnabled()) {
                log.trace(_loc.get("bean-wrapper-instantiation-exception", t.getMessage()), t);
            }
            if (_conf.getBeanManagerInstance() != null) {
                log.warn(_loc.get("cdi-passed-bean-manager-not-used", t.getMessage()), t);
            }
            setClassName(NonContextualBeanWrapperFactory.class.getName());
            instance = super.instantiate(type, conf, true);
        }
        return instance;
    }

    @Override
    public void setConfiguration(Configuration conf) {
        if (conf instanceof OpenJPAConfiguration c) {
            _conf = c;
            if (_conf.getBeanManagerInstance() != null) {
                Log log = _conf.getLog(OpenJPAConfiguration.LOG_RUNTIME);
                log.info(_loc.get("cdi-enabled-by-default"));
                setDefault(CDI_ALIAS);
            }
            Value value = c.getValue(KEY);
            if (value != null) {
                setString(value.getString());
            }
        }
    }

    @Override
    public void startConfiguration() {}

    @Override
    public void endConfiguration() {}
}
