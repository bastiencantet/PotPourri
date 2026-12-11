# Rejeu statique des archives Marketplace épinglées

Le [rejeu complet du 10 décembre 2026](rejeu-statique-100.csv) a vérifié le SHA-256 des 100 archives épinglées, y compris les seize archives au-dessus du seuil d’installation et les cinq entrées écartées par le filtre tarifaire. Les totaux des catégories restent stables. L’inspection des classes signale trois lectures partielles au plafond appliqué aux JAR imbriqués. Le compteur passe de 62 177 à 57 437 références absentes selon les deux inventaires. Les archives ont été lues comme données, avec les limites du lecteur conservées dans le CSV.

Le [premier passage sur 79 archives](rejeu-statique-79.csv) reste disponible pour comparer l’évolution du banc. Les preuves d’exécution restent dans le registre des actions et les rapports par scénario.

Le [classement des métadonnées publiques relevé le 10 décembre à 16 h 04 UTC](classement-2026-12-10-1604z.csv) conserve les mêmes 100 identifiants dans le même ordre. Vingt-six entrées ont changé de version, dont Kubernetes, Java, Kotlin et HTTP Client. Le rejeu par empreinte reste attaché aux versions épinglées.

Les [points d’extension des 19 archives sans entrée](points-sans-entree.csv) donnent les premiers cas pour le lot 14. VSCode Keymap déclare un jeu de raccourcis et le pack de langue chinoise un bundle de traduction. Ini, Toml et Gherkin déclarent une intégration de langage. Le prochain passage doit vérifier ces familles dans Jzedi et compléter la prise en charge selon le contrat de chaque point d’extension.

```sh
script/audit-marketplace --reference docs/compatibility/2026-12-10 \\
  --archive-dir "$archives" --output "$report"
```

## Mesure du lecteur sur deux archives au-dessus du seuil

Le lecteur conserve jusqu’à 1 Mio par JAR imbriqué en mémoire et utilise un fichier temporaire au-delà. Les archives épinglées Java et HTTP Client ont été vérifiées par empreinte. Les sorties de l’analyse sont identiques sur les trois passages de chaque variante.

| Archive | RSS maximal médian avant | RSS maximal médian avec fichier temporaire | Durée médiane avant | Durée médiane avec fichier temporaire |
|---|---:|---:|---:|---:|
| Java 263.8311.190 | 152,55 Mio | 83,91 Mio | 6,12 s | 6,32 s |
| HTTP Client 252.28539.166 | 293,67 Mio | 81,39 Mio | 5,76 s | 8,94 s |

Cette mesure concerne l’analyse statique sur macOS ARM64. Le périmètre d’installation dans Jzedi reste à valider pour les archives de cette taille.

## Ouverture isolée de dix-huit fenêtres après le rejeu Dart

Le pont PotPourri `6716647` a rejoué les fenêtres du relevé initial pour onze archives épinglées. L’exécution utilise OpenJ9 25 sur macOS ARM64. Les JVM sont isolées par fenêtre, avec des répertoires jetables et sans réseau. Le carnet Translation affiche ses contrôles puis échoue sur le profil d’application. Les dix-sept autres fenêtres s’arrêtent sur un symbole manquant, un accès réflexif interdit par la JVM ou une fenêtre vide. Le [relevé d’exécution](rejeu-fenetres-post-dart.csv) garde le premier diagnostic par fenêtre. Il complète le rejeu des empreintes. L’état d’une fenêtre ne classe pas la totalité du plugin.

```sh
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --rank 12 --rank 13 --rank 15 --rank 46 --rank 52 --rank 54 --rank 71 --rank 79 --rank 86 --rank 97 --rank 99
```


## Rejeu des dix-huit fenêtres sur le build 40

Le [relevé du paquet build 40](rejeu-fenetres-build40.csv) garde les libellés et les premiers diagnostics des mêmes dix-huit fenêtres. Cinq fenêtres Flutter s’affichent lorsque les JAR de Dart épinglés sont ajoutés au banc. Inspector affiche son état vide. Deep Links, DevTools, DevTools Extensions et Property Editor demandent de configurer le SDK Flutter. Wordbook reste partiel en raison du profil d’application. Les douze autres fenêtres atteignent un premier blocage, dont Widget Preview sur `ColoredProcessHandler`.

```sh
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --rank 15 --provider-rank 11
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --rank 12 --rank 13 --rank 46 --rank 52 --rank 54 --rank 71 --rank 79 --rank 86 --rank 97 --rank 99
```

## Rejeux ciblés du 11 décembre

Pull Requests dépasse le raccourci Swing, le glyphe Locate et le chargement de `Dispatchers.Main` avec le dispatcher vérifié de Kotlin. La fenêtre reste bloquée pendant l’initialisation sur `com.intellij.collaboration.async.CoroutineUtilKt`, et le rejeu hors réseau ne présente aucun contenu. Le build 40 laisse le carnet Translation partiel sur `ApplicationInfo`. Le [rejeu ciblé du carnet](../lot-14/fenetres-hors-ligne.md#carnet-translation-hors-ligne) atteint ensuite l’état actif avec le profil explicite et le pilote vérifié. Aucun compte ni service externe n’a participé au rejeu. [Dispatcher Swing de Kotlin](https://github.com/Kotlin/kotlinx.coroutines/tree/1.11.0/ui/kotlinx-coroutines-swing)


GraphQL 263.8311.30 ouvre **Schemas and Project Structure** et **Query Result** dans le banc isolé. Le premier onglet affiche les commandes d’ajout de configuration et de redécouverte, avec l’état « Schema discovery has not completed ». Dans un projet jetable comportant une configuration et un schéma locaux, **Restart Schema Discovery** invalide le compteur PSI du projet. Le build 44 signale un appel à `com.intellij.ui.EditorNotifications` pendant cette action. Après raccordement des notifications d’éditeur, le même clic ne signale plus ce symbole et le panneau conserve l’état d’attente. **Add Schema Configuration** ouvre désormais le sélecteur de dossier du projet. Le banc sélectionne un sous-dossier, annule et vérifie que le dossier reste vide. Un lien symbolique vers un dossier témoin hors du projet est absent du sélecteur. La confirmation du dossier atteint `VirtualFile.createChildData` et ne crée pas de fichier. La création de configuration, la découverte et l’interrogation restent à vérifier.

```sh
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" --rank 79
```


Le pont transmet les extensions déclarées aux fenêtres ordinaires, y compris les fournisseurs de notifications d’éditeur. Les tests vérifient les avis par projet, les fragments avant et après édition, le retrait des écouteurs et la lecture d’une entrée JAR depuis un chemin encodé. Dans le prototype de démarrage GraphQL, les services progressent jusqu’à la lecture des définitions locales et à `com.intellij.platform.backend.workspace.WorkspaceModel`. Le prototype de démarrage reste hors de l’intégration. Le modèle d’espace de travail reste à raccorder pour le démarrage de la découverte.

La progression de Makefile s’arrête sur `ProjectUtil`, `StringStubIndexExtension` et `ToolWindowManagerEx.getLayout`. Les autres fenêtres découvertes par le relevé des petites archives comprennent Space Code Reviews, les deux fenêtres Material Theme, Jupyter Variables, PHP Control Flow Viewer et Terminal. Elles font l’objet de rejeux ciblés.


Le rejeu par nom de fenêtre ouvre **Jupyter Variables** (Jupyter 263.8311.30, rang 29) dans une JVM isolée sans réseau. Il affiche « Open and run a Jupyter notebook file to preview Jupyter variables » sans diagnostic JVM. Un notebook exécuté et la lecture de ses variables restent à vérifier.

```sh
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --window '29:Jupyter Variables'
```


```sh
script/test-graphql-project-chooser-mac "$GRAPHQL_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
```

La fenêtre **Material Theme: Favorite Themes Shuffle** (14.3.1, rang 28) affiche « Not running » et « Next Themes » sans diagnostic JVM dans le banc hors ligne. Le rejeu couvre son ouverture. La rotation et la disponibilité des fonctions selon la licence restent à vérifier.


## Rejeu des fenêtres sur le build 50

Le [relevé du paquet build 50](rejeu-fenetres-build50.csv) couvre les 23 fenêtres historiques avec leur premier diagnostic dans le JAR empaqueté. Huit affichent des contrôles sans diagnostic JVM observé au démarrage, une les affiche avec un diagnostic, treize sont bloquées et une reste sans contrôle exploitable. Les deux rejeux ciblés Material Theme et Jupyter ouvrent leurs écrans attendus. Les six rejeux Flutter avec le fournisseur Dart épinglé donnent cinq écrans visibles et un Widget Preview sans contrôle exploitable. Les écrans d’attente et les diagnostics d’actions indisponibles restent distincts des parcours fonctionnels. Les preuves Docker et Kubernetes de ce paquet utilisent leurs tests de scénario.

```sh
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --window '28:Material Theme: Favorite Themes Shuffle' --window '29:Jupyter Variables'
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --rank 15 --provider-rank 11
```


## Rejeu statique avec le pont du build 51

Le [relevé des 100 archives épinglées](rejeu-statique-build51.csv) vérifie à nouveau les 100 empreintes avec l’inventaire du pont PotPourri `6b520b9`. Le compteur de références de classes absentes passe de 57 437 à 50 320. Les trois mêmes archives gardent une lecture partielle. L’archive PHP épinglée, rang 73, expose désormais 56 actions et une fenêtre au lecteur. Le classement statique compte 58 archives avec déclarations et 18 sans entrée reconnue. Il ne valide aucun appel au runtime PHP.

Le [rejeu ciblé de PHP](rejeu-fenetres-build51.csv) sur le JAR empaqueté rend `No window content`. Dans l’archive épinglée, `PhpControlFlowViewerToolWindowFactory.isApplicableAsync` exige le mode interne de PhpStorm. `createToolWindowContent` exige également un éditeur texte sélectionné avant d’ajouter un panneau. Le banc utilise un projet jetable sans éditeur PHP. Consigner ce prérequis produit pour la fenêtre interne et vérifier à part les actions et inspections PHP.

```sh
script/replay-pinned-windows-mac "$PWD" "$ARCHIVE_DIR" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --window '73:PHP Control Flow Viewer'
```


## Enrichissement du pont empaqueté au build 52

La comparaison des JAR extraits des builds 51 et 52 trouve quatre classes de `VirtualFileVisitor` qui figuraient dans les diagnostics statiques de la campagne épinglée. Elles représentent 75 références dans 25 archives. Cette comparaison rapproche les classes nouvellement présentes du relevé existant par symbole et rang. Pour CheckStyle, le rejeu isolé avec une racine factice confirme aussi que le parcours dépasse cette interface. [Classes désormais présentes](classes-pont-build52.csv)


## Rejeu des fenêtres sur le build 53

Le [relevé du JAR empaqueté](rejeu-fenetres-build53.csv) reprend 23 fenêtres historiques. Huit affichent des contrôles sans diagnostic, deux ont un diagnostic de démarrage et treize restent bloquées. Flutter Widget Preview sans Dart épinglé signale désormais une classe `DartSdk` manquante. Avec Dart épinglé, cinq fenêtres s’affichent et Widget Preview garde un écran sans contrôle exploitable. Les trois rejeux ciblés ouvrent les écrans Material Theme et Jupyter attendus et reproduisent la fenêtre PHP vide. Le banc classe les écrans d’attente par ce qu’ils affichent, et les parcours complets restent à vérifier.


## Rejeu statique avec le pont du build 53

Le [relevé du 11 décembre](rejeu-statique-build53.csv) vérifie les versions et empreintes des mêmes 100 archives avec le lecteur PotPourri `8907234`. Les références sans classe correspondante passent de 50 320 à 50 189 depuis le build 51. `VirtualFileVisitor` et ses types associés représentent 75 de ces correspondances à partir du build 52. `ThrowableRunnable`, présent dans le JAR empaqueté du build 53, en représente 56. Le lecteur signale trois lectures partielles (Qoder CN (Formerly Lingma) - Alibaba Cloud AI Coding Assistant, Kotlin, Terraform and HCL). Il compte 58 archives avec déclarations et 18 sans entrée reconnue. Les parcours d’exécution restent suivis dans les rapports par scénario.
