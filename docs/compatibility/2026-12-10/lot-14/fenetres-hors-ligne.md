# Rejeu hors ligne de cinq fenêtres du catalogue

Le banc macOS ARM64 a vérifié l’empreinte des archives épinglées avant chaque essai. Le banc a tenté d’ouvrir les cinq fenêtres dans des JVM OpenJ9 distinctes, sans réseau, sans accès aux répertoires de travail et sans compte. Le tableau donne le résultat du rejeu après les ajouts d’interface génériques. Le banc a aussi utilisé des contrôles de Key Promoter X et de PlantUML dans des sessions dédiées.

| Plugin | Fenêtre | Résultat observé |
|---|---|---|
| Dart | Dart Analysis | Fenêtre ouverte. **Group by Severity** et **Autoscroll to Source** changent puis rétablissent chacun leur état dans la même JVM. |
| Translation | Translation.Wordbook | Onglet ouvert avec les actions d’en-tête et le chargement. L’initialisation échoue sur `ApplicationInfo` |
| Key Promoter X | Key Promoter X | Fenêtre ouverte. Activation puis désactivation de `Snooze Notifications` visibles dans le même worker |
| CheckStyle | CheckStyle | Onglet Scan ouvert. Le filtre **Display Warnings** change puis rétablit son état. Analyses et intégration VCS à vérifier |
| PlantUML | PlantUML | Écran d’accueil ouvert. Le menu change puis rétablit l’option de bordure autour des liens |

Le test exige que `Reset Statistics` soit présent et que les deux clics fassent passer `Snooze Notifications` de décoché à coché puis de nouveau à décoché. L’essai couvre l’état du bouton. La réception des raccourcis et les statistiques restent à vérifier.

```sh
script/test-key-promoter-plugin-mac "$KEY_PROMOTER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le test PlantUML exige l’écran d’accueil, ouvre le menu des réglages et vérifie que deux clics sur **Show Border Around Links** changent puis rétablissent l’état. Le rendu d’un diagramme, son actualisation et son enregistrement restent ouverts.

```sh
script/test-plantuml-plugin-mac "$PLANTUML_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le test CheckStyle exige l’onglet **Scan**, les commandes du plugin et le constat qu’aucune analyse n’a encore été lancée. Il désactive et réactive le filtre **Display Warnings** dans la même fenêtre. **Check Current File** s’affiche désactivé sans fichier sélectionné. Une fixture vérifie le fournisseur de sélection et la fermeture d’un aperçu de texte dans deux projets. L’analyse d’un vrai fichier reste à rejouer. La détection des règles réclame encore `com.intellij.openapi.progress.Task`. Le journal du banc signale aussi `ChangeListManager` pendant l’actualisation de la barre d’outils.

```sh
script/test-checkstyle-plugin-mac "$CHECKSTYLE_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le test Dart exige l’ouverture de la table et de sa barre d’outils, puis bascule deux fois **Group by Severity** et **Autoscroll to Source**. La fixture Java couvre aussi le tri initial d’une table, la sélection d’une ligne triée et la navigation avec le contexte différé. Le plugin est lancé sans SDK dans ce test. Les diagnostics d’un projet Dart, le filtrage de résultats réels, la navigation dans les fichiers du projet et le redémarrage du serveur d’analyse restent à rejouer.

```sh
script/test-dart-plugin-mac "$DART_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```
