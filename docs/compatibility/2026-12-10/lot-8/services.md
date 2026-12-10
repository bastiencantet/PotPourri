# Lot 8 · onglets et événements de Services

## Résultats du 10 décembre 2026

| Parcours | Environnement et résultat |
|---|---|
| Onglets du pont | Le test `service_tabs_select_replace_and_dispose_content` sélectionne le second onglet, vérifie le remplacement de son composant après l’événement, ferme et dispose l’onglet puis vérifie la sélection de repli. |
| Événements de Services | Le test `service_events_preserve_selection_and_stay_in_their_window` utilise deux projets dans la même JVM. Un événement ajoute puis retire un service sans action Refresh. La branche reste dépliée, la sélection est conservée pendant l’ajout et retirée lorsque le service sélectionné disparaît. Le second projet ne reçoit pas le changement. |
| Diagnostic Java | `WindowAsyncErrorsTest` vérifie le signalement au bon hôte d’une exception capturée et journalisée par le plugin, puis la consommation unique du signal. Lors de l’essai Docker, le diagnostic auparavant limité à la sortie d’erreur arrive dans la réponse affichable du pont. |
| Docker 262.13037.25 · connexion | macOS ARM64, OpenJ9 25, archive Marketplace intacte et socket Unix simulée. La version, le ping et les conteneurs sont demandés au simulateur. `fixture-app` est visible. La déconnexion retire le nœud, la configuration est supprimée et la fenêtre peut être rouverte dans la même JVM. |
| Docker 262.13037.25 · détails et journaux | La sélection de `fixture-app` franchit `ContentManagerImpl` et échoue à l’initialisation du tableau de bord sur `com.intellij.ui.dsl.gridLayout.UnscaledGapsKt`. Le test complet échoue. La surface Dashboard, le contenu de l’inspection et la lecture du journal restent à valider. |
| Kubernetes 252.28539.170 · configuration | macOS ARM64, OpenJ9 25, archive Marketplace intacte et module YAML épinglé. Le faux `kubectl` reçoit `config view --raw`. Une fois la réponse autorisée, le plugin applique la configuration et ajoute la branche d’attente sans clic Refresh. La fermeture arrête l’observateur de configuration. |
| Kubernetes 252.28539.170 · contexte | Le test complet échoue. Le nœud du contexte `test-only` ne remplace pas le nœud d’attente. Les namespaces, charges de travail et journaux restent à vérifier. |

Les tests d’onglets et d’événements utilisent des fixtures locales. Les preuves Docker et Kubernetes utilisent les contrôles des plugins via le protocole de PotPourri. La validation graphique dans Jzedi et les parcours sur une infrastructure jetable restent ouverts.

## Intégration de PotPourri `145f4a6` dans Jzedi

Le tableau de bord Docker franchit `UnscaledGapsKt`, les liens et la copie des présentations d’action. Le dernier essai de cette révision bloque sur `ActionToolbar.DEFAULT_MINIMUM_BUTTON_SIZE` avant d’afficher les résultats d’inspection et les journaux. Le scénario de connexion et de déconnexion reste vert.

Kubernetes lit de nouveau le kubeconfig via l’action « From Default Directory » et construit la grille et l’arbre de sélection. Cette révision bloque sur `DialogWrapper.setOKButtonText`. Le scénario de chargement initial reste vert. L’ajout effectif du contexte exige une interaction confirmée avec le formulaire et une observation du nœud Services.

Les 63 tests Rust, la suite Java et les six tests Python de l’inventaire passent. Le PSI YAML de la fixture couvre les entrées, les collections imbriquées, les positions UTF-16, les valeurs invalidées après une modification et les nœuds d’erreur. La sauvegarde et l’annulation de corrections réalisées par un plugin YAML restent à vérifier dans Jzedi. Le catalogue peut rechercher les déclarations exactes de champs et méthodes dans les JAR vérifiés. Le rapprochement des builds IDEA et WebStorm 252 et 262 reste à compléter à partir des distributions correspondantes.

Jzedi `e07fc47` compile avec le pont `145f4a6`. Le binaire contient le JAR produit par cette compilation et répond à `--help`. Le ZIP local déjà validé reste associé à la révision `dccd2f2`.

## Dialogues et mises à jour de Services

La fixture Rust `modal_waits_for_confirmation_without_blocking_another_window` vérifie la sélection, la validation refusée, la confirmation, l’annulation et la fermeture du dialogue dans une JVM partagée par deux projets. La suite Java vérifie les listeners déclarés, leur création à la première publication dans chaque projet, la sélection de services et l’écriture suspendue sur l’EDT avec le chargeur du projet. Le pont autorise un dialogue bloquant à la fois par EDT. La saisie simple est intégrée à Jzedi. La fixture confirme un champ Unicode et le test Kubernetes vérifie le filtrage par nom. Le scénario `event-settings` ouvre les réglages du plugin Kubernetes depuis la branche Event. Il sélectionne le mode In services, annule et confirme que le mode In editor est encore sélectionné en rouvrant la page. Il applique ensuite le nouveau mode et vérifie que la branche ne renvoie plus vers l’éditeur. Les réglages de la fixture restent dans la session jetable. L’essai visuel dans Jzedi ainsi que la persistance des réglages du plugin après redémarrage restent ouverts.

Le plugin Kubernetes propose `test-only` à partir du kubeconfig fictif. Le test filtre par nom, confirme l’ajout et observe le nœud `test-only` dans Services sans cliquer sur Refresh. Le même scénario passe avec Ktor CIO 3.2.3 et ses dépendances épinglées depuis Maven Central. Le scénario `namespace` lance un faux proxy, connecte le contexte au serveur HTTP local, observe la requête de surveillance, lit la réponse `get namespace --output=json` et vérifie que la sélection de `fixture-space` change le libellé de Services. Le scénario `workloads` déplie Workloads puis Pod et observe `fixture-worker` après la lecture et la surveillance du namespace `fixture-space`. Le scénario `pod-details` sélectionne le pod et lit son nom et sa phase dans le tableau de détails. Le scénario `pod-logs` ouvre l’onglet de journaux depuis les détails du pod. Il vérifie la requête GET vers le journal de ce pod et l’affichage d’une ligne horodatée fournie par le simulateur. Il ferme l’onglet, vérifie que la ligne a disparu et contrôle les erreurs de compatibilité JVM dans les diagnostics. Le gestionnaire d’éditeurs temporaires est commun aux fournisseurs déclarés. La fixture Java vérifie les événements, la libération du document et la séparation de deux projets portant le même nom. Le scénario `pod-yaml` vérifie la commande `kubectl get pod fixture-worker --output=yaml` avec le namespace du banc. Le manifeste fourni par le faux client est affiché en lecture seule puis fermé. La fixture Java vérifie que les fichiers temporaires restent distincts entre projets et qu’un chemin sortant de leur racine est refusé. Le scénario `events` sélectionne Event et ouvre son onglet de journaux. Le plugin demande la liste des événements du namespace à l’API simulée. L’événement horodaté apparaît dans l’onglet puis disparaît quand l’onglet est fermé. Le test vérifie ce contenu avec le pont Java embarqué dans Jzedi `a1b5a11c6d`. La réception de nouveaux événements en continu, la comparaison et la correction du YAML et les autres charges restent à vérifier.

Sur OpenJ9 25, le scénario `logs` observe l’environnement `FIXTURE_DETAIL = fixture-detail-value` dans Dashboard et la ligne `fixture-log-line` dans Log. Les deux valeurs viennent des réponses du simulateur, qui confirme les requêtes d’inspection et de journaux. Le scénario vérifie ensuite la déconnexion, la suppression de la configuration de session et la réouverture dans la même JVM. Le tableau de bord affiche aussi l’association des ports `18080` et `8080`, ainsi que les chemins du montage `/fixture/source` vers `/fixture/target`. Les opérations sur le cycle de vie du conteneur restent à vérifier.

La suite Java accepte en troisième argument le JAR Jackson Core 2.16.0 d’IDEA 252.28539.166. Deux chargeurs lisent un document dans une même JVM avec Jackson Core 2.16.0 et 2.23.0. Le second reste utilisable après la fermeture du premier. Ce test couvre le chargement de la bibliothèque. L’installation, la désactivation et la mise à jour des archives Marketplace dans Jzedi demandent encore un parcours dédié.

## Reproduction

Compiler le pont et l’exemple `window_inventory`, puis prendre le fichier `java.jar` produit par cette compilation. Le script vérifie l’empreinte de l’archive et des dépendances du catalogue, lance le plugin dans une JVM confinée et ne donne à cette JVM accès qu’à la socket Unix du simulateur.

```sh
cargo build --locked --example window_inventory
script/test-docker-plugin-mac "$archive" "$inventory" "$host" "$runtime" "$openj9_home" --scenario connection
script/test-docker-plugin-mac "$archive" "$inventory" "$host" "$runtime" "$openj9_home"
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario config
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar"
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario namespace
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario workloads
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario pod-details
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario pod-logs
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario pod-yaml
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario events
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario event-settings
cargo test --locked --test editor service_ -- --include-ignored
script/test-service-scopes "$runtime" "$host"
```

Le tableau de bord utilise les bibliothèques facultatives installées par `script/install-kotlin-mac --jackson-kotlin` et `script/install-kotlin-mac --miglayout-only`. Le module Jackson Kotlin et les deux JAR MigLayout restent dans le chargeur privé. Kotlin Reflect est dans le classpath partagé de la JVM pour que la bibliothèque standard puisse l’initialiser.

Le scénario par défaut exige la donnée de l’inspection dans le tableau de bord, le contenu du journal dans l’onglet Log et les deux requêtes correspondantes dans le simulateur. Les scénarios `details` et `logs-only` vérifient chacun leur donnée puis la déconnexion.

Le scénario Kubernetes par défaut exige l’apparition du contexte fictif. Le répertoire de runtime du banc doit contenir le groupe Ktor optionnel épinglé par `script/install-kotlin-mac --ktor-only`. Le scénario `config` valide la commande, la réponse et la mise à jour de la branche Services. Le profil de la JVM autorise uniquement le faux `kubectl` et, pour `namespace`, le port IPv4 local choisi pour le serveur de test. L’unique requête POST acceptée est la vérification d’autorisation `SelfSubjectAccessReview`. Le sélecteur d’actions utilise les libellés, les états activés et une confirmation du pont. Les comportements graphiques propres aux popups IntelliJ ne sont pas couverts par ce scénario.

## Non-régression et mesures

Les 67 tests Rust locaux passent, ainsi que les tests Python de l’inventaire et la suite Java de compatibilité. Les vérifications Java incluent le cycle de vie des réglages, le snapshot YAML et deux chargeurs Jackson de la même version. Le scénario des versions concurrentes reste ouvert.

Sur la fenêtre Counter de démonstration, `script/benchmark-window` rapporte pour le profil PotPourri sous Temurin 25 une médiane de 128,81 ms jusqu’à la première réponse, 57,88 Mio de RSS et 78,67 µs par clic, avec un p95 de 128,88 µs. Cinq JVM par profil sont mesurées après un passage d’échauffement. Le benchmark porte sur la JVM de la fixture. La mesure combinée de Jzedi et de 1, 5 ou 10 plugins reste ouverte.

## Dix fenêtres de démonstration

Sur le même Mac, trois lancements à froid de `benchmark_pool` utilisent dix copies de la fenêtre Counter, ouvertes pour des projets distincts. Chaque fenêtre conserve son propre compteur. Le tableau indique la médiane des trois passages pour le worker partagé. Le RSS est celui du seul processus Java.

| Fenêtres ouvertes | JVM | RSS | Latence d’ouverture de la dernière fenêtre |
|---|---:|---:|---:|
| 1 | 1 | 59,2 Mio | 894 ms |
| 5 | 1 | 59,7 Mio | 25 ms |
| 10 | 1 | 61,3 Mio | 26 ms |

Le worker partagé sort après 60,10 à 60,22 secondes sans fenêtre. La charge, les archives et les projets sont synthétiques. Le RSS de Jzedi sans plugin et la mémoire physique cumulée avec des plugins hétérogènes restent à mesurer.


## Formulaire de connexion Docker

Le scénario `settings` du plugin Docker 262.13037.25 ouvre **Edit Configuration** sur une configuration de session. Le test change le nom et l’adresse puis annule. Les deux valeurs initiales sont relues à la réouverture. Le test choisit ensuite le type de connexion, saisit une adresse Unix du banc et clique sur **Apply**. Le nouveau nom arrive dans Services par l’événement de modification du serveur. Le formulaire rouvert affiche le nom et l’adresse appliqués. La connexion à cette adresse rend visibles le conteneur `fixture-app` et la commande **Disconnect**. Le moteur simulé confirme les requêtes `_ping`, `version` et `containers/json`. Le test finit par la déconnexion.

```sh
script/test-docker-plugin-mac "$DOCKER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario settings
```

Le groupe `--platform-coroutines` est facultatif. Il ajoute au catalogue cinq JAR dont les empreintes sont vérifiées avant chargement dans le chargeur privé. Les JAR Maven JetBrains `util-coroutines`, `util-ex` et `remote-servers` correspondent au manifeste IDEA `262.12573.28`. Le JAR Maven JetBrains `util` est un artefact distinct du JAR agrégé `lib/util.jar` de la distribution. Le groupe emploie aussi Kotlinx Immutable Collections 0.5.0. Les JAR restent dans le répertoire de runtime. [Manifeste IDEA](../lot-6/idea-262-manifest.json), [dépôt JetBrains](https://plugins.jetbrains.com/docs/intellij/intellij-artifacts.html).

Le banc cantonne le plugin à la socket Unix de test et bloque l’exécution des outils de détection de la machine. Le test couvre la réouverture du formulaire dans la même session. La persistance des connexions après fermeture de la JVM, les autres types de connexion et Compose restent ouverts.

### Contexte de l’éditeur dans Services

La JVM d’une fenêtre peut recevoir un instantané en lecture seule et afficher les actions que les descripteurs déclarent dans les groupes de l’éditeur. L’instantané est associé au projet et au chargeur de cette fenêtre. Il fournit le document, le PSI, le fichier virtuel et les sélections. Une nouvelle copie remplace la précédente. Le bouton de fermeture libère son contexte.

La fixture locale ouvre deux projets dans la même JVM et leur transmet deux instantanés distincts portant le même chemin. Chaque action de comparaison affiche la copie de son propre projet et la version distante de la fixture. La copie du fichier sur disque conserve son contenu. Un chemin situé hors de la racine autorisée est refusé. Ce test isole les fonctions du pont. La comparaison du plugin Kubernetes passe sur le [serveur simulé](../lot-12/comparaison-yaml.md).
