# PotPourri

PotPourri est une bibliothèque Rust pour les éditeurs qui veulent lire des extensions IntelliJ. Extraite de [Jzedi](https://github.com/bastiencantet/Jzedi), elle se construit et se teste sans Zed ni GPUI. Elle ne contient pas la plateforme IntelliJ complète.

## Ce qui fonctionne

- Examiner les descripteurs et bibliothèques d’un ZIP ou JAR sans lancer Java.
- Convertir les couleurs statiques de thèmes en JSON au format Zed.
- Reconnaître neuf commandes de String Manipulation. L’éditeur hôte fournit les transformations et l’annulation.
- Exécuter une action compatible sur une copie de l’arbre syntaxique et renvoyer un panneau en lecture seule. La démonstration File Outline utilise le sous-ensemble PSI et Swing fourni ici.

## Essayer

Utiliser Rust stable avec l’édition 2024. Placer javac, jar et java du JDK 17 ou supérieur dans le PATH avant la compilation pour inclure la passerelle. Sans JDK, l’inspection et la conversion des thèmes restent disponibles.

```sh
cargo test --locked
cargo run --locked --example inspect_actions -- plugin.zip
cargo test --locked --lib --tests -- --include-ignored --skip local_plugin
```

La dernière commande exécute aussi le plugin de démonstration du dépôt. Le test local_plugin nécessite une archive de thème fournie via JZEDI_TEST_THEME. Pour le benchmark macOS, passer à script/benchmark-intellij-bridge le dossier target/debug/build/potpourri-…/out qui contient java.jar et demo.jar.

## Intégration

L’API Rust expose import pour les thèmes et bridge::Plugin::load pour les actions. Une action détectée peut encore dépendre d’API absentes. Le client gère les permissions, la sélection de l’action, les commandes natives et l’affichage. Pour Java, il construit un bridge::Snapshot avec des positions UTF-16 puis appelle Plugin::run hors du fil graphique. Le processus s’arrête après l’action. Il n’y a pas de JVM persistante ni de JNI dans cette version.

**Sécurité.** Une action Java s’exécute avec les permissions du compte et reçoit le contenu du document. Le processus séparé ne fournit pas de bac à sable. N’exécuter que des archives de confiance après accord explicite. Aucun plugin tiers n’est inclus.

## Suite

Étendre les API Editor et Document, diagnostiquer les dépendances manquantes et mesurer l’intérêt de JNI pour les actions répétées.

Licence GPL-3.0-or-later. Projet indépendant de JetBrains.
