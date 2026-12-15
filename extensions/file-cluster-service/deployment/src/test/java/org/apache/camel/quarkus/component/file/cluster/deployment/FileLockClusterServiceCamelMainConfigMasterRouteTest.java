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

import io.quarkus.test.QuarkusExtensionTest;
import jakarta.inject.Inject;
import org.apache.camel.CamelContext;
import org.apache.camel.ServiceStatus;
import org.apache.camel.builder.RouteBuilder;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A master: route can use a File Lock Cluster Service configured by camel.cluster.file.* options.
 */
public class FileLockClusterServiceCamelMainConfigMasterRouteTest {

    @RegisterExtension
    static final QuarkusExtensionTest CONFIG = new QuarkusExtensionTest()
            .setArchiveProducer(() -> ShrinkWrap.create(JavaArchive.class).addClass(Routes.class))
            .overrideConfigKey("camel.cluster.file.id", "camel-main-service")
            .overrideConfigKey("camel.cluster.file.root", "target/cluster-camel-main-route");

    @Inject
    CamelContext camelContext;

    @Test
    public void masterRouteStarts() {
        assertEquals(ServiceStatus.Started, camelContext.getRouteController().getRouteStatus("leader"));
    }

    public static class Routes extends RouteBuilder {
        @Override
        public void configure() {
            from("master:probe:file:target/cluster-camel-main-route-in").routeId("leader").log("leader tick");
        }
    }
}
