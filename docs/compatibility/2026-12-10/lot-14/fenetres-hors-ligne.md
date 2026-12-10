# Rejeu hors ligne de cinq fenêtres du catalogue

Le banc macOS ARM64 a vérifié l’empreinte des archives épinglées avant chaque essai. Le banc a tenté d’ouvrir les cinq fenêtres dans des JVM OpenJ9 distinctes, sans réseau, sans accès aux répertoires de travail et sans compte. Le tableau conserve le premier diagnostic observé avant puis après les ajouts pour les réglages. Les fenêtres restent bloquées au démarrage.

| Plugin | Fenêtre | Premier diagnostic après les ajouts |
|---|---|---|
| Dart | Dart Analysis | `AutoScrollToSourceHandler` absent après la construction de la fabrique |
| Translation | Translation.Wordbook | Signature `Application.assertIsDispatchThread()` absente après le chargement du bundle |
| Key Promoter X | Key Promoter X | `JBSplitter` absent |
| CheckStyle | CheckStyle | `NamedScopesHolder` absent |
| PlantUML | PlantUML | `LocalFileSystem` absent après la construction de l’alarme |

Les trois changements de diagnostic ne valident aucune fonctionnalité du plugin. Les seules actions du banc sont la demande d’ouverture de la fenêtre déclarée puis la fermeture du worker.
