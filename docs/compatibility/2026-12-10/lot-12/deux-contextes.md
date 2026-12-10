# Deux contextes Kubernetes dans Services

Le scénario `two-contexts` importe `test-only` et `test-backup` depuis un seul kubeconfig jetable. Il connecte `test-only`, choisit `fixture-space`, puis connecte `test-backup` avec son namespace `fixture-backup-space`. Le plugin propose **Disconnect Cluster** pour chacun tant que les deux restent connectés. Déconnecter `test-backup` réaffiche **Connect Cluster** pour lui et conserve **Disconnect Cluster** pour `test-only`.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario two-contexts
```

Le faux `kubectl` associe chaque contexte à son propre port loopback. Le profil de la JVM autorise uniquement ces deux ports. Le test exige la requête de suivi des namespaces et la vérification d’accès sur chacune des deux API. Les deux serveurs renvoient des namespaces différents. Le scénario et la lecture des journaux du pod simulé passent avec le pont Java extrait du paquet Jzedi build 32.
