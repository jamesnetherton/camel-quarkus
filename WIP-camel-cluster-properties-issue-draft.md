**Title:** Support Camel Main `camel.cluster.<type>.*` configuration in the cluster service extensions

### Description

Camel 4.22.0 added Camel Main support for configuring cluster services with `camel.cluster.<type>.*` properties (CAMEL-22616). Camel Main resolves the service through the `cluster-service-<type>` factory, sets the properties with the generated configurer, and adds it to the `CamelContext`.

The Camel Quarkus cluster service extensions predate this and have their own `quarkus.camel.cluster.<type>.*` configuration. Each of them registers its own cluster service by default (`quarkus.camel.cluster.<type>.enabled` defaults to `true`), whether or not any `quarkus.camel.cluster.<type>.*` property is set.

When a user configures a cluster service with `camel.cluster.<type>.*`, as described in the Camel documentation, the application ends up with two cluster services of the same type: the Camel Quarkus one (with default or `quarkus.*` values) and the Camel Main one. With the default `ClusterServiceSelectors.SelectSingle` selector, the `master` component then cannot pick a service and the route fails to start:

```
WARN  [org.apache.camel.support.cluster.ClusterServiceSelectors] Multiple CamelClusterService instances available (items=[...FileLockClusterService@..., ...FileLockClusterService@...])
...
Failed to resolve endpoint: master://ns:timer:test due to: No cluster service found
```

Workaround: set `quarkus.camel.cluster.<type>.enabled=false` when using `camel.cluster.<type>.*`.

### Affected extensions

| Extension | Camel Main prefix | Status |
|---|---|---|
| `camel-quarkus-file-cluster-service` | `camel.cluster.file.*` | Two `FileLockClusterService` instances |
| `camel-quarkus-infinispan-cluster-service` | `camel.cluster.infinispan.*` | Two `InfinispanRemoteClusterService` instances |
| `camel-quarkus-kubernetes-cluster-service` | `camel.cluster.kubernetes.*` | Two `KubernetesClusterService` instances, or a `RebalancingCamelClusterService` plus a `KubernetesClusterService` when rebalancing is enabled (the default) |

### Proposed behaviour

- `camel.cluster.<type>.*` works as in plain Camel Main: a single cluster service of that type, configured from those properties.
- When a cluster service of that type was already added (by Camel Main or as a user-supplied bean), the extension does not add its own, and `quarkus.camel.cluster.<type>.*` properties are ignored.
- `quarkus.camel.cluster.<type>.*` keeps working unchanged when no `camel.cluster.<type>.*` configuration is present.
- The decision is taken at runtime, so `camel.cluster.<type>.*` values supplied only at runtime (environment variables, ConfigMaps) are honoured.
- Works in native mode (the Camel configurers for `FileLockClusterService`, `InfinispanRemoteClusterService` and `KubernetesClusterService` avoid reflection).
- Extension docs describe both configuration styles and which one takes precedence.

### Extension-specific notes

- **infinispan-cluster-service:** the extension defaults `infinispan.client.hotrod.marshaller` to `ProtoStreamMarshaller`. A service created through `camel.cluster.infinispan.*` does not get this default, and the Hot Rod client falls back to `BytesOnlyMarshaller`. A second cluster member then fails to start:
  ```
  java.lang.IllegalArgumentException: Only byte[] instances are supported currently!
      at org.infinispan.client.hotrod.marshall.BytesOnlyMarshaller.checkByteArray(BytesOnlyMarshaller.java:27)
      ...
      at org.apache.camel.component.infinispan.remote.cluster.InfinispanRemoteClusterView$LeadershipService.doStart(InfinispanRemoteClusterView.java:171)
  ```
  Setting `camel.cluster.infinispan.configuration-properties[infinispan.client.hotrod.marshaller]=org.infinispan.commons.marshall.ProtoStreamMarshaller` avoids it. The same default should apply to a service created through `camel.cluster.infinispan.*`.
- **kubernetes-cluster-service:** with `quarkus.camel.cluster.kubernetes.rebalancing=true` (the default) the extension registers a `RebalancingCamelClusterService` wrapping the `KubernetesClusterService`. Camel Main has no rebalancing option and does not wrap the service it creates, so rebalancing is not available through `camel.cluster.kubernetes.*`. Needs a decision on whether `quarkus.camel.cluster.kubernetes.rebalancing` should also apply to a service created through `camel.cluster.kubernetes.*`.

### Possible follow-up

Once `camel.cluster.<type>.*` is supported, consider whether the `quarkus.camel.cluster.<type>.*` options should be deprecated in favour of the Camel Main configuration.
