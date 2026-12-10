# PotPourri

PotPourri est une bibliothèque Rust pour les éditeurs qui veulent lire des extensions IntelliJ. Extraite de [Jzedi](https://github.com/bastiencantet/Jzedi), elle se construit et se teste sans Zed ni GPUI. Elle ne contient pas la plateforme IntelliJ complète.

[Feuille de route jusqu’à la version stable et suivi des 100 plugins](docs/roadmap-plugins.md)

## Ce qui fonctionne

- Examiner les descripteurs et bibliothèques d’un ZIP ou JAR sans lancer Java.
- Convertir les couleurs statiques de thèmes en JSON au format Zed.
- Reconnaître neuf commandes de String Manipulation. L’éditeur hôte fournit les transformations et l’annulation.
- Exécuter une action compatible sur une copie de l’arbre syntaxique et renvoyer un panneau ou proposer une modification du document actif. La démonstration File Outline utilise le sous-ensemble PSI et Swing fourni ici.

## Essayer

Utiliser Rust stable avec l’édition 2024. Placer javac, jar et java du JDK 17 ou supérieur dans le PATH avant la compilation pour inclure la passerelle. Sans JDK, l’inspection et la conversion des thèmes restent disponibles.

```sh
cargo test --locked
cargo run --locked --example inspect_actions -- plugin.zip
cargo test --locked --lib --tests -- --include-ignored --skip local_plugin
```

La dernière commande exécute aussi le plugin de démonstration du dépôt. Le test local_plugin nécessite une archive de thème fournie via JZEDI_TEST_THEME. Pour le benchmark macOS, passer à script/benchmark-intellij-bridge le dossier target/debug/build/potpourri-…/out qui contient java.jar et demo.jar.

## Intégration

L’API Rust expose import pour les thèmes et bridge::Plugin::load pour les actions. Une action détectée peut encore dépendre d’API absentes. Le client gère les permissions, la sélection de l’action, les commandes natives et l’affichage. Pour Java, il construit un bridge::Snapshot avec des positions UTF-16 puis appelle Plugin::run hors du fil graphique. Le processus s’arrête après l’action. Les actions ponctuelles ne conservent aucune JVM.

## Contexte des actions

`Snapshot::with_editor` accepte un chemin local facultatif, un texte et des couples de positions UTF-16 (ancre, curseur) avec l’indice de la sélection principale. La version 2 (lecture) et la version 3 (édition explicite) acceptent 4 096 curseurs et 1 Mio de texte. La passerelle Java sait encore lire les messages de version 1. Pour tester une action avec le document actif, suivre [le guide de l’éditeur](docs/developper-un-plugin.md#vérifier-le-contexte-de-léditeur).

## Fenêtres interactives

`contributions::inspect` lit les menus et les fenêtres déclarées par les descripteurs sans charger Java. Pour une archive approuvée, appeler `bridge::windows::Session::open` hors du fil graphique. Par défaut, la session possède sa JVM et publie ses onglets, libellés, listes, séparateurs et boutons dans `controls`. Appeler `click` avec l’index fourni par un bouton actif pour traiter son écouteur Swing et recevoir une nouvelle vue. Détruire la session après une erreur ou à la fermeture de la fenêtre.

Pour partager le processus entre plusieurs fenêtres de confiance, demander un accord explicite pour chaque archive puis utiliser `Session::open_shared`. Chaque fenêtre dispose de son propre chargeur de classes, de son état Swing et de son répertoire de bibliothèques. Le fil Swing et les ressources du processus sont communs. Les objets globaux et les threads créés par un plugin peuvent survivre à la fermeture de sa fenêtre. Une panne JVM ou un dépassement du délai de 10 secondes peut interrompre les autres sessions. Le processus partagé est arrêté 60 secondes après la fermeture de la dernière fenêtre. Une fenêtre ouverte conserve son état même sans interaction.

Le tas Java est plafonné à 48 Mio par JVM. La mémoire totale du processus comprend aussi les classes, les piles et les bibliothèques. Le test `stateful_window` utilise le plugin de démonstration Counter et vérifie les changements d’état entre clics. Exécuter `cargo test --locked --lib stateful_window -- --ignored` avec un JDK 17 ou supérieur.

**Sécurité.** Une action Java s’exécute avec les permissions du compte et reçoit le contenu du document. Le processus séparé ne fournit pas de bac à sable. N’exécuter que des archives de confiance après accord explicite. Aucun plugin tiers n’est inclus.

## Suite

Étendre les API Editor et Document, diagnostiquer les dépendances manquantes et mesurer l’intérêt de JNI pour les actions répétées.

Licence GPL-3.0-or-later. Projet indépendant de JetBrains.

## Runtime macOS

Pour les fenêtres sur macOS, la passerelle utilise en priorité le runtime IBM Semeru OpenJ9 25 installé dans `~/Library/Application Support/Jzedi/runtimes/openj9-25/Contents/Home` avec `-Xquickstart`. Les actions ponctuelles et les fenêtres sans OpenJ9 utilisent le lanceur suivant.

Au premier lancement, la passerelle cherche un JDK 25 natif avec `/usr/libexec/java_home -F -v 25` et garde le chemin en mémoire. En son absence, elle utilise le lanceur système. Les variables de configuration de la JVM sont isolées dans le processus enfant. Redémarrer l’éditeur après changement de JDK.

Pour comparer les profils sur macOS avec Java 25, passer à `script/benchmark-window` le répertoire de compilation contenant `java.jar` et `demo.jar`. Le script mesure cinq exécutions par profil après échauffement, avec 250 clics par fenêtre. Le RSS est relevé après les clics. Il ne représente ni un plafond ni un pic.

Pour comparer les fenêtres dédiées et partagées sur macOS, exécuter `cargo run --locked --example benchmark_pool -- demo.jar demo.jar demo.jar` avec les JAR de démonstration compilés par ce projet. Cette commande exécute réellement le code Java, vérifie les compteurs indépendants puis attend l’arrêt de la JVM. Le RSS cumulé peut comptabiliser plusieurs fois les pages partagées par le système.

## Vue Services

Les déclarations IntelliJ `serviceViewContributor` et `remoteServer.type` alimentent une fenêtre Services par archive. Les fournisseurs sont chargés à l’ouverture après consentement. Les groupes se déplient à la demande. Les détails de sélection, les boutons et le rafraîchissement passent par la même session Java. Les enregistrements de serveurs restent en mémoire pendant la session. La passerelle ne récupère aucune connexion depuis un autre IDE.

Sur macOS, exécuter `script/install-kotlin-mac` pour installer les bibliothèques facultatives Kotlin, Coroutines, SLF4J, Apache Commons Codec, Bouncy Castle, Guava, failureaccess, Kotlin Serialization, SnakeYAML, Gson, Commons Lang et Jackson dans le répertoire des runtimes de Jzedi. Le script et la passerelle contrôlent leurs empreintes SHA-256. Pour tester la sélection, la gestion d’un fournisseur absent et la remise à zéro, lancer `cargo test --locked --test services -- --ignored` avec un JDK 17 ou plus récent.

### Résolution RPC locale

Les fournisseurs déclarés par `com.intellij.platform.rpc.backend.remoteApiProvider` enregistrent leurs fabriques dans la session. Le descripteur généré par le plugin identifie le backend. Le premier appel crée une instance que les appels suivants réutilisent jusqu’à la fermeture de la fenêtre. La passerelle ne démarre aucun transport RPC. Les classes Kotlin de compilation sont exclues de l’archive hôte. Les plugins s’exécutent toujours avec les droits du compte utilisateur et peuvent contacter un serveur.

Le plugin Docker 262.13037.25 demande Java 25. Dans Services, cliquer sur **+**, déplier le groupe Docker et sélectionner le serveur. Le bouton **−** retire la configuration de la session. Le test isolé vérifie la création du serveur en mémoire et le chargement du fournisseur SSH. Il ne valide ni une connexion SSH ni les opérations sur les conteneurs.

Le plugin Kubernetes 252.28539.170 a chargé un contexte fictif dans un test isolé avec le module YAML d’IntelliJ. Le plugin a exécuté un double local de `kubectl config view --raw` puis appliqué la configuration. La branche d’attente apparaît sans clic Refresh. Le contexte et les namespaces restent à afficher. Le banc interdit le réseau.

Jzedi recherche les dépendances obligatoires des fenêtres dans les archives installées et dans le dossier `potpourri/dependencies` de son répertoire de données. Le résolveur suit les identifiants de plugins et de modules, ignore les dépendances facultatives et refuse les fournisseurs ambigus. Il conserve une copie des archives sélectionnées avant de demander confirmation. Les dépendances absentes peuvent encore produire une erreur au chargement Java. Pour vérifier la sélection sans exécuter de plugin, utiliser `cargo run --example inspect_dependencies -- plugin.zip fournisseur.jar`.

L’option **Open with Commands** autorise les commandes de `GeneralCommandLine` dans une JVM dédiée. Elle permet au plugin et aux dépendances approuvées d’utiliser les outils et l’environnement du compte. Les autres modes désactivent cette API. Une JVM ordinaire permet toujours à du code Java de lancer directement des processus. Les tests isolés utilisent un bac à sable macOS externe. La passerelle gère les flux de texte UTF-8 et le code de sortie. Les pseudo-terminaux restent indisponibles.

Les fenêtres locales ignorent les modules qui exigent `intellij.platform.frontend`. Les valeurs par défaut de `registryKey` et `advancedSetting` viennent des descripteurs du plugin. Les propriétés, les associations de types de fichiers et les identifiants de projet restent propres à la session. SnakeYAML, Gson, Commons Lang et Jackson sont placés après les bibliothèques de la fenêtre pour privilégier les versions du plugin.

Pour vérifier les fenêtres avec les bibliothèques Kotlin installées, exécuter `script/test-service-scopes "$HOME/Library/Application Support/Jzedi/runtimes/kotlin" "$HOST_JAR"`, où `HOST_JAR` désigne le fichier `java.jar` produit par Cargo. Les tests utilisent un fichier temporaire, vérifient le cycle de vie des extensions et lancent un programme Java de test pour contrôler les flux, le code de sortie et la fermeture du processus.


### Protocole de la vue Services

La passerelle transporte le rôle de chaque ligne, sa profondeur, son état de sélection et son ouverture indépendamment du libellé. Les contrôles Swing ordinaires restent disponibles dans le volet de détails. Les contrôles Services utilisent les types 8 à 17. Les deux premiers octets de leur contenu donnent la profondeur puis les indicateurs de sélection et d’ouverture. Les actions de sélection et de double-clic sont réservées aux nœuds. Elles utilisent les plages 512–1023 et 1024–1535. La limite existante de 512 contrôles par trame garantit que les indices ne se chevauchent pas.

Les tests du module `services` vérifient notamment qu’un libellé contenant un chevron Unicode reste intact et que deux fenêtres d’une même JVM conservent chacune leur sélection.

## Développement et compatibilité

[Créer et tester un plugin](docs/developper-un-plugin.md) · [Audit des 100 plugins IntelliJ IDEA les plus téléchargés](docs/compatibility/README.md)
