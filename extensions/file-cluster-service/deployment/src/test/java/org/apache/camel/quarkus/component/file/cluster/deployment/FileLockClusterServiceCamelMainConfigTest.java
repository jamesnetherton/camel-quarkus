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
package org.apache.camel.quarkus.component.file.cluster.deployment;

import java.util.List;
import java.util.Optional;

import io.quarkus.test.QuarkusExtensionTest;
import jakarta.inject.Inject;
import org.apache.camel.CamelContext;
import org.apache.camel.cluster.CamelClusterService;
import org.apache.camel.component.file.cluster.FileLockClusterService;
import org.apache.camel.support.cluster.ClusterServiceHelper;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * camel.cluster.file.* options take precedence over quarkus.camel.cluster.file.* options.
 */
public class FileLockClusterServiceCamelMainConfigTest {

    @RegisterExtension
    static final QuarkusExtensionTest CONFIG = new QuarkusExtensionTest()
            .setArchiveProducer(() -> ShrinkWrap.create(JavaArchive.class))
            .overrideConfigKey("camel.cluster.file.id", "camel-main-service")
            .overrideConfigKey("camel.cluster.file.root", "target/cluster-camel-main")
            .overrideConfigKey("quarkus.camel.cluster.file.id", "quarkus-service")
            .overrideConfigKey("quarkus.camel.cluster.file.root", "target/cluster-quarkus");

    @Inject
    CamelContext camelContext;

    @Test
    public void camelMainClusterConfigShouldTakePrecedence() {
        List<FileLockClusterService> services = camelContext.getCamelContextExtension()
                .getServices()
                .stream()
                .filter(FileLockClusterService.class::isInstance)
                .map(FileLockClusterService.class::cast)
                .toList();
        assertEquals(1, services.size());

        FileLockClusterService service = services.get(0);
        assertEquals("camel-main-service", service.getId());
        assertEquals("target/cluster-camel-main", service.getRoot());

        Optional<CamelClusterService> lookup = ClusterServiceHelper.lookupService(camelContext);
        assertTrue(lookup.isPresent());
        assertSame(service, lookup.get());
    }
}
