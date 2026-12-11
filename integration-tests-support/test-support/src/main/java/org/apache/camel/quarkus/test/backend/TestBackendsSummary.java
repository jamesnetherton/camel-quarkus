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

import java.util.TreeMap;

import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;

/**
 * Prints one summary of the backends that test resources selected through {@link TestBackends}.
 * <p>
 * Uses {@code System.out} because the Quarkus log manager has been shut down by the time the session closes.
 */
public class TestBackendsSummary implements LauncherSessionListener {
    @Override
    public void launcherSessionOpened(LauncherSession session) {
        System.getProperties().keySet().removeIf(key -> key.toString().startsWith(TestBackends.PROPERTY_PREFIX));
    }

    @Override
    public void launcherSessionClosed(LauncherSession session) {
        TreeMap<String, String> backends = new TreeMap<>();
        System.getProperties().forEach((key, value) -> {
            String name = key.toString();
            if (name.startsWith(TestBackends.PROPERTY_PREFIX)) {
                backends.put(name.substring(TestBackends.PROPERTY_PREFIX.length()), value.toString());
            }
        });
        if (!backends.isEmpty()) {
            StringBuilder summary = new StringBuilder("Test backends used:");
            backends.forEach((service, backend) -> summary.append("\n    ").append(service).append(": ").append(backend));
            System.out.println(summary);
        }
    }
}
