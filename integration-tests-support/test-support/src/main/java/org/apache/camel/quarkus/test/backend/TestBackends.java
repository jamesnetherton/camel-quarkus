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
package org.apache.camel.quarkus.test.backend;

import java.util.Arrays;
import java.util.List;

import org.eclipse.microprofile.config.ConfigProvider;
import org.jboss.logging.Logger;

/**
 * Decides whether a test resource talks to the real service or to a stand-in (WireMock, a container, an in-process
 * server...), and records the decision so that it is reported once per test run by {@link TestBackendsSummary}.
 * <p>
 * Policy: {@code camel.quarkus.start-mock-backend} (default {@code true}) is the master switch. When it is
 * {@code true}, every resource uses its mock. When it is {@code false}, a resource uses the real service if all of
 * its required configuration is present, and fails fast otherwise. Resources that have no real service at all
 * declare it with {@link #mockOnly(String, String)} and are never blocked.
 */
public final class TestBackends {
    private static final Logger LOG = Logger.getLogger(TestBackends.class);

    /*
     * Stored in system properties rather than a static field: test resources may be loaded by a Quarkus class loader
     * other than the one that loads the JUnit launcher listener, so a static field would not be shared.
     */
    static final String PROPERTY_PREFIX = "camel.quarkus.test.backend.";

    public enum Backend {
        REAL,
        MOCK
    }

    private TestBackends() {
    }

    /**
     * Selects the backend for {@code service}.
     *
     * @param  service        a short name used in log output, e.g. {@code aws2-ecs}
     * @param  mockedBy       what stands in for the real service, e.g. {@code WireMock} or {@code Weaviate container}
     * @param  requiredConfig config properties or environment variables that the real service needs
     * @return                the selected backend
     */
    public static Backend select(String service, String mockedBy, String... requiredConfig) {
        if (mockBackendAllowed()) {
            return record(service, Backend.MOCK, mockedBy);
        }

        List<String> missing = Arrays.stream(requiredConfig)
                .filter(name -> ConfigProvider.getConfig().getOptionalValue(name, String.class).isEmpty())
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException(String.format(
                    "camel.quarkus.start-mock-backend=false but %s cannot use the real backend. Missing configuration: %s",
                    service, String.join(", ", missing)));
        }
        return record(service, Backend.REAL, null);
    }

    /**
     * For resources that have no real service to test against: always selects {@link Backend#MOCK}.
     */
    public static Backend mockOnly(String service, String mockedBy) {
        return record(service, Backend.MOCK, mockedBy + ", no real backend available");
    }

    /**
     * Records a decision made by custom logic, e.g. a health check against the real service.
     */
    public static Backend record(String service, Backend backend, String detail) {
        String value = detail == null ? backend.name() : backend + " (" + detail + ")";
        System.setProperty(PROPERTY_PREFIX + service, value);
        LOG.infof("Backend for %s: %s", service, value);
        return backend;
    }

    /**
     * @return {@code false} if {@code camel.quarkus.start-mock-backend=false}
     */
    public static boolean mockBackendAllowed() {
        return ConfigProvider.getConfig()
                .getOptionalValue("camel.quarkus.start-mock-backend", Boolean.class)
                .orElse(Boolean.TRUE);
    }
}
