# Rejeu hors ligne de cinq fenêtres du catalogue

Le banc macOS ARM64 a vérifié l’empreinte des archives épinglées avant chaque essai. Le banc a tenté d’ouvrir les cinq fenêtres dans des JVM OpenJ9 distinctes, sans réseau, sans accès aux répertoires de travail et sans compte. Le tableau donne le résultat du rejeu après les ajouts d’interface génériques. Le banc a aussi utilisé des contrôles de Key Promoter X et de PlantUML dans des sessions dédiées.

| Plugin | Fenêtre | Résultat observé |
|---|---|---|
| Dart | Dart Analysis | `AutoScrollToSourceHandler` absent après la construction de la fabrique |
| Translation | Translation.Wordbook | Onglet ouvert avec les actions d’en-tête et le chargement. L’initialisation échoue sur `ApplicationInfo` |
| Key Promoter X | Key Promoter X | Fenêtre ouverte. Activation puis désactivation de `Snooze Notifications` visibles dans le même worker |
| CheckStyle | CheckStyle | `NamedScopesHolder` absent |
| PlantUML | PlantUML | Écran d’accueil ouvert. Le menu change puis rétablit l’option de bordure autour des liens |

Le test exige que `Reset Statistics` soit présent et que les deux clics fassent passer `Snooze Notifications` de décoché à coché puis de nouveau à décoché. L’essai couvre l’état du bouton. La réception des raccourcis et les statistiques restent à vérifier.

```sh
script/test-key-promoter-plugin-mac "$KEY_PROMOTER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le test PlantUML exige l’écran d’accueil, ouvre le menu des réglages et vérifie que deux clics sur **Show Border Around Links** changent puis rétablissent l’état. Le rendu d’un diagramme, son actualisation et son enregistrement restent ouverts.

```sh
script/test-plantuml-plugin-mac "$PLANTUML_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```
