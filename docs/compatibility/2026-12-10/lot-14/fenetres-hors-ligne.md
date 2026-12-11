# Rejeu hors ligne de fenêtres du catalogue

Le banc macOS ARM64 a vérifié l’empreinte des archives épinglées avant chaque essai. Le banc a tenté d’ouvrir les fenêtres dans des JVM OpenJ9 distinctes, sans réseau, sans accès aux répertoires de travail et sans compte. Le tableau donne le résultat du rejeu après les ajouts d’interface génériques. Le banc a aussi utilisé des contrôles de Key Promoter X et de PlantUML dans des sessions dédiées.

| Plugin | Fenêtre | Résultat observé |
|---|---|---|
| Flutter | Flutter Inspector | Fenêtre ouverte avec **No running applications**. Une application Flutter active reste à tester. |
| Dart | Dart Analysis | Fenêtre ouverte. **Group by Severity** et **Autoscroll to Source** changent puis rétablissent chacun leur état dans la même JVM. |
| Translation | Translation.Wordbook | Carnet initialisé et rafraîchi hors ligne avec une base SQLite jetable |
| Key Promoter X | Key Promoter X | Fenêtre ouverte. Activation puis désactivation de `Snooze Notifications` visibles dans le même worker |
| CheckStyle | CheckStyle | Onglet Scan ouvert. Le filtre **Display Warnings** change puis rétablit son état. Analyses et intégration VCS à vérifier |
| PlantUML | PlantUML | Écran d’accueil ouvert. Le menu change puis rétablit l’option de bordure autour des liens |

Le test exige que `Reset Statistics` soit présent et que les deux clics fassent passer `Snooze Notifications` de décoché à coché puis de nouveau à décoché. L’essai couvre l’état du bouton. La réception des raccourcis et les statistiques restent à vérifier.

```sh
script/test-key-promoter-plugin-mac "$KEY_PROMOTER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le test PlantUML exige l’écran d’accueil, ouvre le menu des réglages et vérifie que deux clics sur **Show Border Around Links** changent puis rétablissent l’état. Le rendu d’un diagramme, son actualisation et son enregistrement restent ouverts. Dans un prototype limité aux interfaces des anciens composants, la commande **Reload PlantUml Diagrams** apparaît et accepte un clic. Le fichier factice joint en lecture seule reste visible dans l’éditeur et la fenêtre PlantUML conserve l’écran d’accueil. Aucun rendu n’a été observé.

```sh
script/test-plantuml-plugin-mac "$PLANTUML_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le test CheckStyle exige l’onglet **Scan**, les commandes du plugin et le constat qu’aucune analyse n’a encore été lancée. Il désactive et réactive le filtre **Display Warnings** dans la même fenêtre. **Check Current File** s’affiche désactivé sans fichier sélectionné. Une fixture vérifie le fournisseur de sélection et la fermeture d’un aperçu de texte dans deux projets. L’analyse d’un vrai fichier reste à rejouer. La détection des règles utilise une tâche modale. Avec une racine projet fournie, le plugin trouve `config/checkstyle/checkstyle.xml`, garde la règle lors du deuxième passage, la retire lorsque le fichier disparaît puis confirme son absence. Le banc exige les quatre messages du plugin. La fixture de la JVM partagée vérifie deux racines de même nom, chacune avec un fichier différent. L’analyse du code source reste ouverte. Le journal du banc signale `ChangeListManager` pendant l’actualisation de la barre d’outils. Dans le rejeu de **Check Project** sur un fichier Java jetable, le pont intégré s’arrête sur `ProjectRootManager.getContentSourceRoots`. Le prototype de racine locale atteint la tâche asynchrone, qui signale ensuite `VirtualFileVisitor`. Aucun diagnostic concernant le fichier témoin n’a été produit. Il reste à raccorder le parcours VFS borné et les fichiers PSI hors éditeur avant de compter une analyse.

Le JAR exact du build 51 accepte aussi l’instantané en lecture seule d’un fichier `BadStyle.java` dans le projet jetable. Le bouton **Check Current File** reste désactivé après l’attachement et le fichier témoin conserve son contenu. Le banc n’a lancé aucune analyse. Le chemin du plugin vérifie l’appartenance au contenu source via `ProjectFileIndex` et le type de fichier Java avant analyse.

Le parcours VFS borné passe la fixture locale de visite et de filtrage des liens symboliques. Dans un prototype qui expose la racine du projet jetable à CheckStyle, **Check Project** dépasse `VirtualFileVisitor` et revient de l’état de scan avec « Checkstyle found no problems in the file(s) ». Le PSI du fichier sur disque reste absent avec ce prototype. Le scénario ne valide donc aucun diagnostic de source. Une seconde sonde ajoute un PSI texte pour le fichier Java local et atteint ensuite `ModuleUtil`. La racine source et le PSI de ces sondes restent expérimentaux. Une sonde suivante fournit un module et l’index de `src` dans le projet jetable, puis active une règle locale qui exige un nom de méthode conforme. Elle franchit la vérification du document, le rappel de lecture, la vérification du fichier et le contrôle de présence des plugins montés. La création du moteur CheckStyle s’arrête sur `PluginAwareClassLoader.getPluginDescriptor().getPluginPath()`, dont le plugin attend un dossier comprenant ses bibliothèques imbriquées. Le banc n’a produit aucune violation de la méthode témoin. Les API de lecture, de fichier et de registre sont intégrées avec leurs fixtures. Les modèles de module, d’index et de PSI de la sonde restent expérimentaux.

Les barres Swing affichent maintenant leur état déterminé ou indéterminé. La fixture vérifie le pourcentage, le texte fourni par le plugin, les mises à jour et le retrait des écouteurs quand la barre disparaît ou que la fenêtre ferme. Dans un prototype qui conserve la disposition et les ressources de l’archive CheckStyle, la barre apparaît pendant le scan. Le moteur atteint la création du vérificateur de la règle locale après ajout du pont de journalisation issu d’IDEA, vérifié par empreinte. La sonde reconstruite sur le JAR empaqueté du build 53 vérifie la règle `MethodName` sur deux projets jetables. Pour `BAD_STYLE`, l’arbre indique un résultat pour `Fixture.java` et le diagnostic à la ligne 1, colonne 29. Avec `goodName`, le panneau indique qu’aucun problème n’a été trouvé. Les deux fichiers gardent leur contenu initial. Les deux fermetures signalent `NoClassDefFoundError` pour `OpDestroyChecker`. Le prototype ajoute encore le modèle de module, le PSI texte, l’arborescence des ressources et le pont de journalisation vérifié. L’intégration de ces composants et le nettoyage du moteur à la fermeture restent ouverts.

```sh
script/test-checkstyle-plugin-mac "$CHECKSTYLE_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" --verify-no-file-selection --detect-rules
```

Le test Dart exige l’ouverture de la table et de sa barre d’outils, puis bascule deux fois **Group by Severity** et **Autoscroll to Source**. La fixture Java couvre aussi le tri initial d’une table, la sélection d’une ligne triée et la navigation avec le contexte différé. Le plugin est lancé sans SDK dans ce test. Les diagnostics d’un projet Dart, le filtrage de résultats réels, la navigation dans les fichiers du projet et le redémarrage du serveur d’analyse restent à rejouer.

```sh
script/test-dart-plugin-mac "$DART_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

Le rejeu Flutter Inspector ouvre son écran vide après la prise en charge des tâches de progression, du dossier de plugins privé à la fenêtre et de l’état de fermeture d’un outil. Le test exige le message de l’écran vide et une fermeture normale de la JVM. Avec les JAR de l’archive Dart épinglée, Deep Links, DevTools, DevTools Extensions et Property Editor affichent le message demandant de configurer le SDK Flutter. Le banc vérifie ces quatre écrans avec un lancement sans SDK. Le cas avec un SDK et une application Flutter active reste ouvert. Les fixtures vérifient l’initialisation différée, la fermeture du gestionnaire de contenus, le signal de visibilité dans le projet et l’invalidation du cache après publication d’une racine de bibliothèque. Les fixtures vérifient la portée par projet et l’invalidation sur modification du PSI, d’un fichier local et d’un compteur de modification. Après ajout du lecteur ANSI et de l’exécuteur de tâches par plugin, Widget Preview renvoie une fenêtre sans contrôle exploitable dans ce profil sans SDK. La disposition verticale de Property Editor est couverte par une fixture Swing qui vérifie les colonnes, l’alignement et le remplissage.

```sh
script/test-flutter-inspector-plugin-mac "$FLUTTER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
script/replay-pinned-windows-mac "$PWD" "$ARCHIVES" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" --rank 15 --rank 72
script/replay-pinned-windows-mac "$PWD" "$ARCHIVES" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" --rank 15 --provider-rank 11
```

## Carnet Translation hors ligne

Translation 3.9.4 passe de `INITIALIZING` à `RUNNING` avec le profil de compatibilité `252.28539.166`, l’identité Jzedi et le pilote SQLite JDBC `3.44.1.0` vérifié dans le banc. Le plugin affiche le tableau **ALL**, accepte **Refresh**, puis libère ses services Swing à la fermeture. Le banc ouvre la base `wordbook.sqlite` en lecture seule après l’arrêt et vérifie son schéma et `PRAGMA quick_check`. Ce premier rejeu utilise le pilote fourni manuellement. Les fournisseurs de traduction et l’ajout de mots restent à vérifier. [SQLite JDBC 3.44.1.0](https://github.com/xerial/sqlite-jdbc/discussions/1025)

Le pont donne à chaque fenêtre son propre stockage d’identifiants en mémoire et l’efface à la fermeture. Les tests utilisent une valeur factice. Le lecteur d’icônes SVG respecte les limites d’octets, de dimensions et de complexité du document. La fixture vérifie le pixel produit et le refus d’une référence de fichier externe. [Moteur JSVG](https://github.com/weisJ/jsvg)

```sh
script/test-translation-plugin-mac "$TRANSLATION_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" \
  "$RUNTIME_WITH_JSVG" "$OPENJ9_HOME" "$SQLITE_JDBC_JAR"
```

Le rejeu suivant passe aussi avec SQLite JDBC `3.55.0.0` en deux JAR qui totalisent environ 1,5 Mio. L’installateur accepte `--sqlite-jdbc` et vérifie les deux empreintes. L’installation dans un profil jetable alimente le rejeu standard qui ouvre, rafraîchit et contrôle le carnet sans argument de pilote. Le paquet build 45 réussit ce rejeu Java. Son résolveur Rust embarqué précède la prise en charge des artefacts classifiés. [SQLite JDBC 3.55.0.0](https://github.com/xerial/sqlite-jdbc/releases/tag/3.55.0.0)

```sh
script/install-kotlin-mac --sqlite-jdbc
script/test-translation-plugin-mac "$TRANSLATION_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" \
  "$RUNTIME_WITH_JSVG_AND_SQLITE" "$OPENJ9_HOME"
```

La sonde Rust dédiée du carnet observait qu’OpenJ9 résolvait encore `user.home` hors du profil de test. Chaque JVM du pont reçoit désormais un dossier personnel et un dossier temporaire sous son répertoire de travail jetable. Avec les deux JAR installés et le dossier privé, le parcours normal `Session::open_with_project_root` atteint `RUNNING` et rafraîchit le carnet sans accès au dossier personnel du Mac. Le contrôle automatique des arguments confirme que `HOME`, `user.home` et `java.io.tmpdir` se trouvent dans ce répertoire jetable. Les données de ces workers sont éphémères.
