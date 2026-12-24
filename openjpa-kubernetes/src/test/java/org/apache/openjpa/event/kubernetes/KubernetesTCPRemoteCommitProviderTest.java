/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.openjpa.event.kubernetes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.apache.openjpa.event.TCPRemoteCommitProvider;
import org.apache.openjpa.lib.conf.Configuration;
import org.apache.openjpa.lib.log.SLF4JLogFactory;
import org.jmock.Expectations;
import org.jmock.Mockery;
import org.jmock.junit5.JUnit5Mockery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodBuilder;
import io.fabric8.kubernetes.api.model.PodCondition;
import io.fabric8.kubernetes.api.model.PodList;
import io.fabric8.kubernetes.api.model.PodStatusBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientException;
import io.fabric8.kubernetes.client.server.mock.EnableKubernetesMockClient;
import io.fabric8.kubernetes.client.server.mock.KubernetesMockServer;

@EnableKubernetesMockClient(https = true, crud = true)
public class KubernetesTCPRemoteCommitProviderTest {

    private static final String NAMESPACE = "ns1";

    private static final String LABEL = "testKey";

    private static final int REFRESH_MILLIS = 100;

    private static List<String> getAddresses(final KubernetesTCPRemoteCommitProvider rcp)
            throws NoSuchFieldException, IllegalArgumentException, IllegalAccessException {
        Field _addresses = TCPRemoteCommitProvider.class.getDeclaredField("_addresses");
        _addresses.setAccessible(true);
        // copy original list to avoid ConcurrentModificationException
        List<? extends Object> addresses = new ArrayList<>((Collection<? extends Object>) _addresses.get(rcp));

        List<String> result = new ArrayList<>();
        for (Object address : addresses) {
            Field _address = address.getClass().getDeclaredField("_address");
            _address.setAccessible(true);

            result.add(_address.get(address).toString().substring(1));
        }
        return result;
    }

    @RegisterExtension
    public Mockery context = new JUnit5Mockery();

    KubernetesMockServer server;

    private Pod pod1;

    private Pod pod2;

    private Pod pod3;

    private Pod pod4;

    @BeforeEach
    void setupKubernetes() {
        KubernetesClient client = server.createClient();

        PodCondition condition = new PodCondition();
        condition.setType("Ready");
        condition.setStatus("True");

        pod1 = new PodBuilder()
                .withNewMetadata()
                .withName("pod1")
                .addToLabels(LABEL, "value1")
                .endMetadata()
                .withStatus(new PodStatusBuilder()
                        .withPodIP("1.1.1.1")
                        .withConditions(condition)
                        .build())
                .build();
        client.pods().inNamespace(NAMESPACE).resource(pod1).create();

        pod2 = new PodBuilder()
                .withNewMetadata()
                .withName("pod2")
                .addToLabels(LABEL, "value2")
                .endMetadata()
                .withStatus(new PodStatusBuilder()
                        .withPodIP("2.2.2.2")
                        .withConditions(condition)
                        .build())
                .build();
        client.pods().inNamespace(NAMESPACE).resource(pod2).create();

        pod3 = new PodBuilder()
                .withNewMetadata()
                .withName("pod3")
                .endMetadata()
                .withStatus(new PodStatusBuilder()
                        .withPodIP("3.3.3.3")
                        .withConditions(condition)
                        .build())
                .build();
        client.pods().inNamespace("ns2").resource(pod3).create();

        pod4 = new PodBuilder()
                .withNewMetadata()
                .withName("pod4")
                .addToLabels("other", "value1")
                .endMetadata()
                .withStatus(new PodStatusBuilder()
                        .withPodIP("4.4.4.4")
                        .withConditions(condition)
                        .build())
                .build();
        client.pods().inNamespace(NAMESPACE).resource(pod4).create();

        PodList podList = client.pods().inNamespace(NAMESPACE).withLabel(LABEL).list();
        assertNotNull(podList);
        assertEquals(2, podList.getItems().size());
        assertTrue(podList.getItems().stream()
                .anyMatch(pod -> "pod1".equals(pod.getMetadata().getName())));
        assertTrue(podList.getItems().stream()
                .anyMatch(pod -> "pod2".equals(pod.getMetadata().getName())));
    }

    @Test
    void addresses() throws Exception {
        // prepare KubernetesTCPRemoteCommitProvider instance, inject mocked Kubernetes client
        KubernetesTCPRemoteCommitProvider rcp = new KubernetesTCPRemoteCommitProvider() {

            @Override
            protected KubernetesClient kubernetesClient() throws KubernetesClientException {
                // a fresh client per invocation, as done by the base implementation:
                // fetchDynamicAddresses() closes the client it is given, so handing out the
                // shared client of the mock server would make every subsequent refresh fail
                // and hence drop all addresses again
                return server.createClient();
            }
        };
        rcp.setNamespace(NAMESPACE);
        rcp.setLabel(LABEL);
        // refresh often, so that the assertions below cover the scheduled refreshes as well
        rcp.setCacheDurationMillis(REFRESH_MILLIS);

        // mock OpenJPA configuration
        Configuration conf = context.mock(Configuration.class);
        context.checking(new Expectations() {

            {
                oneOf(conf).getLog(with(any(String.class)));
                will(returnValue(new SLF4JLogFactory().getLog("")));
            }
        });
        rcp.setConfiguration(conf);

        // finalize
        rcp.endConfiguration();

        // expect to find remote addresses of matching pods
        assertAddresses(rcp);

        // pods that are not ready are no peers, but may still send events
        assertFalse(rcp.isRestrictToPeers());

        // the addresses are periodically refreshed in the background: expect them to be
        // still there after some refreshes have taken place
        Thread.sleep(5 * REFRESH_MILLIS);
        assertAddresses(rcp);
    }

    private void assertAddresses(final KubernetesTCPRemoteCommitProvider rcp) throws Exception {
        List<String> addresses = getAddresses(rcp);
        assertEquals(2, addresses.size());
        assertTrue(addresses.contains(pod1.getStatus().getPodIP()));
        assertTrue(addresses.contains(pod2.getStatus().getPodIP()));
    }
}
