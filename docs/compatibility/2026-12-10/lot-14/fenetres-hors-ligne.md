# Rejeu hors ligne de cinq fenêtres du catalogue

Le banc macOS ARM64 a vérifié l’empreinte des archives épinglées avant chaque essai. Le banc a tenté d’ouvrir les cinq fenêtres dans des JVM OpenJ9 distinctes, sans réseau, sans accès aux répertoires de travail et sans compte. Le tableau donne le résultat du rejeu après les ajouts d’interface génériques. Le banc a aussi utilisé les contrôles de Key Promoter X dans une session dédiée.

| Plugin | Fenêtre | Résultat observé |
|---|---|---|
| Dart | Dart Analysis | `AutoScrollToSourceHandler` absent après la construction de la fabrique |
| Translation | Translation.Wordbook | `LoadingDecorator` absent après la création des actions d’en-tête |
| Key Promoter X | Key Promoter X | Fenêtre ouverte. Activation puis désactivation de `Snooze Notifications` visibles dans le même worker |
| CheckStyle | CheckStyle | `NamedScopesHolder` absent |
| PlantUML | PlantUML | `LocalFileSystem` absent après la construction de l’alarme |

Le test exige que `Reset Statistics` soit présent et que les deux clics fassent passer `Snooze Notifications` de décoché à coché puis de nouveau à décoché. L’essai couvre l’état du bouton. La réception des raccourcis et les statistiques restent à vérifier.

```sh
script/test-key-promoter-plugin-mac "$KEY_PROMOTER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```
