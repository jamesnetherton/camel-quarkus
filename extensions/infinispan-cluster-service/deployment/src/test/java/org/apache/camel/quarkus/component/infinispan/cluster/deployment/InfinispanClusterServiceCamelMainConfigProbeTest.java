/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.camel.quarkus.component.infinispan.cluster.deployment;

import io.quarkus.test.QuarkusExtensionTest;
import jakarta.inject.Inject;
import org.apache.camel.CamelContext;
import org.apache.camel.cluster.CamelClusterService;
import org.apache.camel.support.cluster.ClusterServiceHelper;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

public class InfinispanClusterServiceCamelMainConfigProbeTest {

    @RegisterExtension
    static final QuarkusExtensionTest CONFIG = new QuarkusExtensionTest()
            .setArchiveProducer(() -> ShrinkWrap.create(JavaArchive.class))
            .overrideConfigKey("quarkus.infinispan-client.devservices.enabled", "false")
            .overrideConfigKey("quarkus.infinispan-client.devservices.create-default-client", "false")
            .overrideConfigKey("camel.cluster.infinispan.id", "camel-main-service")
            .overrideConfigKey("camel.cluster.infinispan.hosts", "localhost:11222");

    @Inject
    CamelContext camelContext;

    @Test
    public void probe() {
        camelContext.getCamelContextExtension().getServices().stream()
                .filter(CamelClusterService.class::isInstance)
                .map(CamelClusterService.class::cast)
                .forEach(s -> System.out.printf("PROBE service %s id=%s order=%d%n", s.getClass().getName(), s.getId(),
                        s.getOrder()));
        System.out.println("PROBE lookupService = " + ClusterServiceHelper.lookupService(camelContext));
    }
}
