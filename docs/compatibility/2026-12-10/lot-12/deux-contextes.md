# Deux contextes Kubernetes dans Services

Le scénario `two-contexts` importe `test-only` et `test-backup` depuis un seul kubeconfig jetable. Il connecte `test-only`, choisit `fixture-space`, puis connecte `test-backup` avec son namespace `fixture-backup-space`. Le plugin propose **Disconnect Cluster** pour chacun tant que les deux restent connectés. Déconnecter `test-backup` réaffiche **Connect Cluster** pour lui et conserve **Disconnect Cluster** pour `test-only`.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario two-contexts
```

Le faux `kubectl` associe chaque contexte à son propre port loopback. Le profil de la JVM autorise uniquement ces deux ports. Le test exige la requête de suivi des namespaces et la vérification d’accès sur chacune des deux API. Les deux serveurs renvoient des namespaces différents. Le scénario et la lecture des journaux du pod simulé passent avec le pont Java extrait du paquet Jzedi build 32.


## Refus d’accès de l’API et reconnexion

Le JAR extrait du build 39 a démarré le faux proxy et reçu HTTP 403 de l’API jetable pour la revue des droits. Le banc exige le message de refus dans Services et le retour au bouton **Connect Cluster**. Après rétablissement de l’API et un deuxième clic, le plugin se connecte et affiche le namespace témoin. Le banc vérifie l’appel ayant produit le 403, l’ouverture du suivi de namespaces et les deux démarrages du proxy dans la même JVM. Le faux `kubectl` rend un inventaire de plugins vide.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario reconnect-api
```


## Expiration du démarrage du proxy

Le faux `kubectl` termine une première tentative avec le code 2 et sans annoncer de port. Services affiche l’échec dans la console et le bouton **Connecting…** jusqu’à l’expiration de la tentative. Avec le JAR extrait du build 39, le bouton **Connect Cluster** est revenu après 80,1 secondes. Le banc rétablit ensuite le proxy, puis confirme la connexion, la sélection du namespace et le suivi de l’API jetable dans la même JVM. Chaque tentative provoque un seul appel au faux proxy.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario proxy-timeout
```
