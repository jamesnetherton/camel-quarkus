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
package org.apache.camel.quarkus.component.netty.deployment;

import java.util.ArrayList;
import java.util.List;

import io.quarkus.bootstrap.classloading.QuarkusClassLoader;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.BytecodeTransformerBuildItem;
import io.quarkus.deployment.builditem.CombinedIndexBuildItem;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.deployment.builditem.nativeimage.ReflectiveClassBuildItem;
import io.quarkus.gizmo.Gizmo;
import org.apache.camel.quarkus.core.deployment.spi.CamelSerializationBuildItem;
import org.apache.commons.pool2.impl.DefaultEvictionPolicy;
import org.jboss.jandex.ClassInfo;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

class NettyProcessor {

    private static final String FEATURE = "camel-netty";
    private static final String CAMEL_NETTY_PACKAGE_PREFIX = "org.apache.camel.component.netty.";
    private static final String EPOLL_CLASS = "io.netty.channel.epoll.Epoll";
    private static final String KQUEUE_CLASS = "io.netty.channel.kqueue.KQueue";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    CamelSerializationBuildItem serialization() {
        return new CamelSerializationBuildItem();
    }

    @BuildStep
    ReflectiveClassBuildItem registerForReflection() {
        return ReflectiveClassBuildItem.builder(DefaultEvictionPolicy.class.getName())
                .build();
    }

    /**
     * camel-netty references the Netty epoll and kqueue transport classes, which are excluded from the
     * camel-netty dependency. For each transport that is not on the classpath, rewrite the camel-netty
     * bytecode so that {@code Epoll.isAvailable()} / {@code KQueue.isAvailable()} evaluate to {@code false}
     * and class literals from the transport package become {@code null}. The class literals are only used
     * on code paths guarded by {@code isAvailable()}, so they are never executed. Without this, native image
     * builds fail with unresolved types when linking camel-netty classes at build time.
     */
    @BuildStep
    void disableMissingNativeTransports(
            CombinedIndexBuildItem combinedIndex,
            BuildProducer<BytecodeTransformerBuildItem> bytecodeTransformer) {

        List<String> missingTransportPackages = new ArrayList<>(2);
        if (!QuarkusClassLoader.isClassPresentAtRuntime(EPOLL_CLASS)) {
            missingTransportPackages.add(internalPackageName(EPOLL_CLASS));
        }
        if (!QuarkusClassLoader.isClassPresentAtRuntime(KQUEUE_CLASS)) {
            missingTransportPackages.add(internalPackageName(KQUEUE_CLASS));
        }

        if (missingTransportPackages.isEmpty()) {
            return;
        }

        for (ClassInfo classInfo : combinedIndex.getIndex().getKnownClasses()) {
            String className = classInfo.name().toString();
            if (className.startsWith(CAMEL_NETTY_PACKAGE_PREFIX)) {
                bytecodeTransformer.produce(new BytecodeTransformerBuildItem.Builder()
                        .setClassToTransform(className)
                        .setCacheable(true)
                        .setVisitorFunction((name, classVisitor) -> new NativeTransportClassVisitor(classVisitor,
                                missingTransportPackages))
                        .build());
            }
        }
    }

    private static String internalPackageName(String className) {
        return className.substring(0, className.lastIndexOf('.') + 1).replace('.', '/');
    }

    static final class NativeTransportClassVisitor extends ClassVisitor {
        private final List<String> missingTransportPackages;

        NativeTransportClassVisitor(ClassVisitor classVisitor, List<String> missingTransportPackages) {
            super(Gizmo.ASM_API_VERSION, classVisitor);
            this.missingTransportPackages = missingTransportPackages;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                String[] exceptions) {
            MethodVisitor methodVisitor = super.visitMethod(access, name, descriptor, signature, exceptions);
            return new MethodVisitor(Gizmo.ASM_API_VERSION, methodVisitor) {
                @Override
                public void visitMethodInsn(int opcode, String owner, String methodName, String methodDescriptor,
                        boolean isInterface) {
                    if (opcode == Opcodes.INVOKESTATIC
                            && "isAvailable".equals(methodName)
                            && "()Z".equals(methodDescriptor)
                            && isMissingTransportType(owner)) {
                        super.visitInsn(Opcodes.ICONST_0);
                    } else {
                        super.visitMethodInsn(opcode, owner, methodName, methodDescriptor, isInterface);
                    }
                }

                @Override
                public void visitLdcInsn(Object value) {
                    if (value instanceof Type type
                            && type.getSort() == Type.OBJECT
                            && isMissingTransportType(type.getInternalName())) {
                        super.visitInsn(Opcodes.ACONST_NULL);
                    } else {
                        super.visitLdcInsn(value);
                    }
                }
            };
        }

        private boolean isMissingTransportType(String internalName) {
            for (String missingTransportPackage : missingTransportPackages) {
                if (internalName.startsWith(missingTransportPackage)
                        && internalName.indexOf('/', missingTransportPackage.length()) == -1) {
                    return true;
                }
            }
            return false;
        }
    }
}
