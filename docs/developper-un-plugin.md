# Créer un plugin IntelliJ et vérifier son rendu dans Jzedi

Pour créer un nouveau plugin, partir du [guide officiel de création de projet](https://plugins.jetbrains.com/docs/intellij/creating-plugin-project.html) et des [exemples JetBrains](https://github.com/JetBrains/intellij-sdk-code-samples). Le plugin garde son format IntelliJ. PotPourri prend en charge un sous-ensemble des API. Une compilation réussie contre le SDK JetBrains ne garantit donc pas son exécution dans Jzedi.

## Premier essai avec le plugin du dépôt

Le dossier [demo](../demo) contient une petite extension de test compilée contre les API de PotPourri. Les commandes suivantes utilisent Rust et un JDK 17 ou plus récent. Les exécuter depuis la racine du dépôt.

```sh
cargo build --locked
cargo test --locked --test services -- --ignored
find target/debug/build -path '*/out/demo.jar' -print
```

Dans un projet local de confiance, choisir **Tools → Open IntelliJ Tool Window…**, sélectionner le JAR puis **Services · File Outline** et **Open Separately**. Déplier le projet et sélectionner **local**. Le volet de droite doit afficher **Selected local**. Ouvrir aussi **Counter** pour tester les boutons et les onglets Swing. L’option de JVM séparée ne constitue pas un bac à sable.

## Où lire le code

| Besoin | Exemple PotPourri | Référence JetBrains |
|---|---|---|
| Déclarer les dépendances, actions et extensions | [plugin.xml](../demo/META-INF/plugin.xml) | [Descripteur du plugin](https://plugins.jetbrains.com/docs/intellij/plugin-configuration-file.html) |
| Lire le fichier et afficher un résultat | [FileOutline.java](../demo/FileOutline.java) | [Actions](https://plugins.jetbrains.com/docs/intellij/action-system.html) et [PSI](https://plugins.jetbrains.com/docs/intellij/psi.html) |
| Ajouter un panneau avec des boutons | [CounterWindow.java](../demo/CounterWindow.java) | [Tool Windows](https://plugins.jetbrains.com/docs/intellij/tool-windows.html) |
| Déclarer un fournisseur de services | [Inventory.java](../demo/Inventory.java) | [Catalogue des points d’extension](https://plugins.jetbrains.com/docs/intellij/intellij-platform-extension-point-list.html) |

## Tester son propre plugin

1. Créer le projet avec le SDK officiel. Pour un premier essai, limiter la première version à une action ou une fenêtre Swing simple. Déclarer les dépendances réelles dans le descripteur.
2. Lancer `./gradlew runIde` dans le projet du plugin. Vérifier la commande, la sélection et la fermeture dans l’IDE de développement. Produire le ZIP avec `./gradlew buildPlugin`.
3. Depuis PotPourri, lancer `cargo run --locked --example audit_package -- /chemin/plugin.zip`. Les compteurs décrivent les contributions lisibles sans exécuter l’archive. Inspecter les noms des fenêtres avec `cargo run --locked --example inspect_menus -- /chemin/plugin.zip`.
4. Charger uniquement une archive de confiance dans Jzedi. Comparer les mêmes interactions et noter la première différence observable avec la version de l’IDE, le ZIP, la JVM et la première exception éventuelle. Ajouter un test minimal reproductible avant de compléter une API.
5. Pour vérifier la compatibilité binaire avec les versions JetBrains ciblées, utiliser le [Plugin Verifier](https://plugins.jetbrains.com/docs/intellij/verifying-plugin-compatibility.html). Garder un test Jzedi distinct pour la partie native et les rappels Java.

Les classes du répertoire `java/com/intellij` sont des implémentations de compatibilité propres à l’hôte. Ne pas les embarquer dans le plugin. Les composants Swing personnalisés, la résolution sémantique complète du PSI et les changements asynchrones spontanés nécessitent encore des tests et des implémentations supplémentaires.
