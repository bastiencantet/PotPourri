# Deux contextes Kubernetes dans Services

Le scénario `two-contexts` importe `test-only` et `test-backup` depuis un seul kubeconfig jetable. Il connecte `test-only` et choisit `fixture-space`. Le second contexte garde son namespace initial `fixture-backup-space` et propose **Connect Cluster**. Après retour au premier contexte, le test attend **Disconnect Cluster** et vérifie que les deux sélections de namespace sont toujours distinctes.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario two-contexts
```

Le test passe avec le pont Java extrait du build 29. Il utilise un faux `kubectl` et une seule API simulée sur loopback. Il reste à vérifier deux connexions simultanées sur deux API de test distinctes.
