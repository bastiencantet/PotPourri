# Comparer le manifeste de l’éditeur au pod témoin

Le scénario `pod-compare` utilise le plugin Kubernetes 252.28539.170 intact, le module YAML épinglé et OpenJ9 25 sur macOS ARM64. Le sandbox n’autorise que le faux `kubectl` et le port loopback de l’API du banc. Le JAR de développement PotPourri `5f53739` a pour SHA-256 `b0d5e5aa14a9ffdea85e1611ddea4fd3e3085389974328350ed5677cf27279d1`.

1. Le plugin importe et connecte le contexte `test-only`, puis le test sélectionne le namespace `fixture-space` dans Services.
2. Un instantané portant le commentaire `nonk8s` masque la comparaison. L’instantané suivant, qui représente un pod, rend l’action disponible.
3. **Compare with Cluster** ouvre le choix du contexte. Le test confirme **Set Current Cluster**, puis le seul contexte du banc, `test-only`.
4. Le faux `kubectl` reçoit `get pod fixture-worker --output=yaml` avec le namespace du banc. Le test ferme l’onglet de l’éditeur attaché, puis exige que la comparaison affiche encore le marqueur de l’instantané local et l’image issue du manifeste distant.
5. Le fichier sur disque conserve son contenu témoin. Le banc refuse les commandes imprévues et échoue si les diagnostics contiennent une erreur de liaison JVM.

Le pont fournit les actions de l’éditeur, les types PSI YAML, le suivi des modifications, les événements VFS des fichiers en mémoire et les menus d’actions. La recherche d’un fichier local est limitée à la racine autorisée du projet et ne suit pas les liens symboliques. Le cache de recherche fournit des candidats textuels. Les recherches qui exigent un PSI pour les autres fichiers ou des références de langage restent à compléter.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" \
  "$RUNTIME" "$OPENJ9_HOME" "$YAML_JAR" --scenario pod-compare
```

## Rejeux du build 42

Le JAR extrait du ZIP build 42 par comparaison avec les octets du binaire signé a pour SHA-256 `bb9a00f73f9ccd75b29795798b20ca5a033bb717d2cbd5956ba21a3f2aa5eb0d`. Il passe le scénario simulé et la suite de fixtures Java.

Avec `--disposable-guest-port`, le banc lit le manifeste directement sur le proxy en lecture seule du K3s jetable. Il exige le type YAML, le nom du namespace, le nom du pod, le nom du nœud du banc et un UID attribué par le serveur. Le faux `kubectl` restitue cette réponse au plugin lorsqu’il demande le YAML de ce pod. Après le choix explicite du contexte, le test exige l’UID du serveur et le marqueur de l’instantané dans la comparaison. L’API du cluster de travail n’est pas utilisée. Le journal de la VM confirme l’interdiction de suppression pour le compte lecteur, la suppression finale du namespace par le script invité et l’arrêt de la VM.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR"   "$RUNTIME" "$OPENJ9_HOME" "$YAML_JAR" --scenario pod-compare --disposable-guest-port "$PORT"
```

Le parcours depuis la palette et l’application d’un manifeste depuis le plugin sur K3s restent à vérifier.
