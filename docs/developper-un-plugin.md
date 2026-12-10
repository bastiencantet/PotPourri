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

## Vérifier le contexte de l’éditeur

Dans Jzedi, ouvrir un fichier texte et sélectionner quelques caractères. Utiliser **Tools → Run IntelliJ Action…**, choisir `demo.jar`, sélectionner **Inspect Editor** et vérifier les informations avant de confirmer l’exécution. Le panneau affiche le chemin local quand il existe, la ligne active, les bornes de la sélection principale et les textes sélectionnés. Sans sélection principale, `update` désactive l’action. Essayer aussi **Selection Summary** avec plusieurs curseurs.

Les exemples utilisent [le modèle d’action du SDK JetBrains](https://plugins.jetbrains.com/docs/intellij/working-with-text.html). Le premier lit `CommonDataKeys.EDITOR`, `CARET`, `VIRTUAL_FILE` et `PSI_FILE`. Le second utilise un gestionnaire `EditorActionHandler.ForEachCaret`. Les positions sont exprimées en unités UTF-16. Les sélections sont ordonnées par position, le curseur principal est celui de la sélection la plus récente.

Le chemin peut être absent pour un nouvel onglet. Le document reprend le texte courant, y compris les modifications non enregistrées. La passerelle ne lit pas le fichier sur disque. Un document sans arbre syntaxique reste accessible aux actions de lecture. Par défaut, le document refuse les écritures. Cette restriction des API ne limite pas les permissions du processus Java.

Lancer `cargo test --locked --test editor -- --include-ignored` pour vérifier la sélection inversée, les caractères hors du plan multilingue de base, les fins de ligne, les onglets sans chemin, la désactivation d’une action, le refus sans accord et l’abandon des écritures après une exception.

## Modifier une sélection

Dans Jzedi, sélectionner du texte puis ouvrir **Tools → Run IntelliJ Action…**. Charger le JAR de démonstration et choisir **Wrap Selection** puis **Run and Apply Edits**. Chaque sélection reçoit deux crochets. Sur Mac, ⌘Z annule tous les ajouts ensemble et ⇧⌘Z les rétablit.

[WrapSelection.java](../demo/WrapSelection.java) montre comment dériver une action de `EditorAction` et exécuter un `EditorWriteActionHandler` par curseur. Le document accepte `insertString`, `deleteString`, `replaceString` et `setText` sur le fil de l’action. Les positions Java sont en unités UTF-16. Les fins de ligne insérées sont normalisées en LF. Après modification, le contexte cesse de fournir l’ancien arbre PSI. Il ne recalcule pas le PSI pendant l’action.

Le client Rust appelle `Plugin::execute(index, snapshot, true)` après accord explicite. Le résultat contient un panneau facultatif et, si le texte ou les sélections ont changé, un `DocumentEdit` avec le texte final et les sélections en octets UTF-8. Limites de 1 Mio de texte UTF-8, 4 096 curseurs et 16 384 opérations. Le client vérifie la version du document et les sélections avant de valider la transaction. La passerelle ne sauvegarde pas le fichier. Les réglages de sauvegarde automatique de l’éditeur restent actifs.


## Où lire le code

| Besoin | Exemple PotPourri | Référence JetBrains |
|---|---|---|
| Déclarer les dépendances, actions et extensions | [plugin.xml](../demo/META-INF/plugin.xml) | [Descripteur du plugin](https://plugins.jetbrains.com/docs/intellij/plugin-configuration-file.html) |
| Lire la sélection et les curseurs | [InspectEditor.java](../demo/InspectEditor.java) et [SelectionSummary.java](../demo/SelectionSummary.java) | [Éditeur](https://plugins.jetbrains.com/docs/intellij/editor-basics.html) |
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

## Supprimer un élément de syntaxe

Pour un seul document, `PsiDocumentManager.getInstance(project)` permet de retrouver le document associé au fichier PSI et inversement. Dans une action autorisée en écriture, `WriteCommandAction.runWriteCommandAction(project, element::delete)` supprime la plage de cet élément. La racine du fichier ne peut pas être supprimée. Après une modification, les anciens éléments deviennent invalides et le gestionnaire ne renvoie plus l’arbre obsolète. Il faut relancer l’action après la nouvelle analyse par Jzedi. Voir le [test DeleteElement](../tests/java/DeleteElement.java).

## Barre d’actions dans une fenêtre

Le [test ToolbarWindow](../tests/java/ToolbarWindow.java) crée une barre via `ActionManager.createActionToolbar` et rattache un composant cible avec `setTargetComponent`. Chaque rendu de la fenêtre reconstruit les boutons visibles à partir de `ActionGroup.getChildren(event)`. Un groupe popup se déplie dans la barre. Les actions récupèrent les données du composant cible et de ses parents via `UiDataProvider` ou `DataProvider`. Le moteur vérifie l’état du bouton à chaque clic et crée une présentation indépendante de celle du modèle.

Cette adaptation concerne les fenêtres interactives. Elle ne reproduit ni la géométrie Swing ni les menus flottants de la plateforme. L’expansion est limitée à 512 éléments et 32 niveaux.


## Restaurer les curseurs

La liste fournie par `CaretModel.getCaretsAndSelections()` peut être réordonnée. Utiliser `setCaretsAndSelections` pour restaurer les positions et les bornes en une opération. Le test [RestoreCarets](../tests/java/RestoreCarets.java) vérifie une sélection inversée, un emoji et le refus d’une position invalide sans remplacement partiel.

Un changement limité aux sélections demande aussi le mode édition. Jzedi peut alors déplacer les curseurs sans modifier le texte ni démarrer de transaction de texte. Les positions visuelles correspondent aux positions logiques de la copie. Le modèle ne simule ni les plis, ni les retours à la ligne visuels, ni la largeur des tabulations. Le presse-papiers système reste intact.

## Composants générés par le concepteur de formulaires

Le [test DesignerPreview](../tests/java/DesignerPreview.java) construit un panneau Swing avec `GridLayoutManager`, `GridConstraints`, un espaceur et deux libellés. La passerelle traduit les coordonnées, les portées de cellules, les marges, le remplissage et l’ancrage vers `GridBagLayout`. Les dimensions identiques sont approximées par les poids des lignes et colonnes. L’alignement des grilles imbriquées sur leur parent reste indisponible.

`JBColor` résout les couleurs nommées de Swing et les variantes claires ou sombres lors de la construction. Le processus Java utilise la palette Swing locale. Les panneaux de lecture de Jzedi reçoivent les lignes de contenu, sans coordonnées ni couleurs personnalisées. Un formulaire chargé par la JVM peut donc encore demander des interactions non disponibles dans le client.

## Demander une confirmation

Le [test ConfirmSettings](../tests/java/ConfirmSettings.java) utilise `DialogWrapper.showAndGet()` dans une action. Le processus Java attend la décision du client sur son fil Swing. La JVM conserve le formulaire et les modifications en cours. Aucun redémarrage de l’action n’est nécessaire.

En Rust, `Plugin::execute_with_dialogs` reçoit une fonction qui présente le résumé et renvoie la décision explicite de l’utilisateur. Le client Jzedi attend au maximum 120 secondes par réponse. Le délai de calcul de dix secondes exclut cette attente. Chaque action peut demander jusqu’à huit confirmations de 8 192 octets chacune. Sans gestionnaire de dialogue, la méthode `execute` interrompt l’action.

Le résumé reprend notamment les libellés, les cases, les boutons radio et les valeurs sélectionnées. L’utilisateur peut confirmer ces valeurs ou annuler. Il ne peut pas encore choisir d’autres valeurs. Les champs de mot de passe sont refusés. Une annulation empêche l’application de toutes les modifications du document. Elle ne peut pas annuler les effets externes d’un plugin exécuté avec les autorisations du compte.

## Bibliothèques Java facultatives sur macOS

Pour une action qui appelle `org.bouncycastle.util.encoders.Hex`, le script `script/install-kotlin-mac` installe notamment `bcprov-jdk18on` 1.87. Dans Jzedi, la commande équivalente est `script/install-potpourri-kotlin`. Ces dépendances restent facultatives. La passerelle copie chaque bibliothèque présente et vérifie son empreinte SHA-256 avant de l’ajouter au chemin de classes du processus. La copie utilise des blocs de 64 Kio et refuse les fichiers dépassant 8 Mio. Cette limite concerne les bibliothèques facultatives fournies par l’hôte.

## Insérer du texte aux bornes d’une sélection

Pour une sélection non vide, une insertion à son début décale les deux bornes. Une insertion à sa fin reste hors de la sélection. Les insertions strictement à l’intérieur étendent la sélection et conservent son sens. Les actions peuvent aussi sélectionner la ligne du curseur avec `selectLineAtCaret()`, séparateur compris s’il existe. Voir [BoundaryEdits](../tests/java/BoundaryEdits.java) et [SelectCurrentLine](../tests/java/SelectCurrentLine.java).

Le processus Java ne possède pas de fenêtre d’édition. Les appels à `scrollToCaret` laissent Jzedi rendre visible la sélection finale avec son défilement natif. Le centrage et les déplacements intermédiaires ne sont pas reproduits.

## Paramètres simples et traitements différés

Le [test SettingsRoundTrip](../tests/java/SettingsRoundTrip.java) illustre la sérialisation en mémoire de champs publics et de propriétés JavaBeans accessibles en lecture et en écriture. `XmlSerializer` prend en charge les chaînes, les types primitifs et leurs enveloppes, les valeurs nulles et les énumérations. La classe cible est fournie par le code appelant. La copie avec `XmlSerializerUtil.copyBean` ne sauvegarde aucun fichier.

Le sous-ensemble de JDOM couvre les éléments et attributs de ces paramètres. Les documents sont limités à 1 048 576 caractères Java, 32 niveaux et 4 096 éléments à la lecture. Ni les objets imbriqués ni les annotations de sérialisation générales ne sont pris en charge.

Lors d’une action ponctuelle, les appels à `Application.invokeLater` depuis le fil de cette action rejoignent la file Swing. La passerelle attend la fin de ces rappels et de leurs descendants avant de renvoyer le document. Une exception annule le résultat. La limite est de 1 024 rappels, dans le budget de calcul de l’action. Les tâches arbitraires créées sur d’autres fils ne sont pas suivies. Voir [DeferredEdits](../tests/java/DeferredEdits.java).

### Services et commandes imbriquées

Dans une même session, deux appels à `project.getService(MyService.class)` sur le même projet partagent une instance. Chaque autre projet et l’application ont leur propre instance. Un constructeur sans argument peut être non public. Il faut prévoir séparément la persistance des réglages entre processus.

Dans une commande lancée via `CommandProcessor.executeCommand`, les commandes synchrones imbriquées conservent le contexte de la commande extérieure. La passerelle renvoie les changements de l’action en une seule édition. Ce mécanisme ne fournit pas un historique d’annulation IntelliJ indépendant.

### Transfert de texte dans une action

`CopyPasteManager.getInstance()` conserve un `Transferable` en mémoire dans la JVM. Le presse-papiers macOS n’est ni lu ni modifié par cette API. Une action exécutée dans une JVM neuve démarre sans contenu. Pour tester un collage, appeler `setContents(new StringSelection("example"))` dans le même processus, ou fournir un producteur à `EditorModificationUtil.getContentsToPasteToEditor`.

Le test LocalPaste vérifie deux exécutions indépendantes, une sélection inversée, les fins de ligne CRLF, le partage du texte entre curseurs et la conversion des positions UTF-16 en octets UTF-8. Le composant Swing de l’éditeur est un panneau sans rendu du document. Le mode écrasement et la synchronisation avec les applications du bureau restent indisponibles.

### Actualiser un fichier PSI de texte brut

Après une modification, `PsiDocumentManager.commitDocument(document)` reconstruit le fichier si l’instantané initial était dépourvu de nœuds syntaxiques. Récupérer ensuite le nouveau fichier avec `getPsiFile(document)`. Les anciennes références restent invalides. `commitAllDocuments()` traite l’unique document de cette session.

Sur du texte brut, `CodeStyleManager.adjustLineIndent` valide le fichier et la plage et conserve les espaces fournis. Si le document contenait un arbre syntaxique, sa reconstruction nécessite une nouvelle analyse par l’éditeur. La passerelle refuse alors la validation après modification pour éviter de présenter des nœuds périmés.

### Retrouver la fenêtre d’un plugin

Dans `ToolWindowFactory.init`, `ToolWindowManager.getInstance(window.getProject()).getToolWindow(window.getId())` retrouve déjà la fenêtre. Le gestionnaire de contenu est stable et permet de consulter les onglets et le contenu sélectionné. Les changements de visibilité, d’activation et de sélection sont locaux à la JVM. Le rendu natif continue de parcourir tous les contenus. Une action lancée dans un autre processus ne peut pas retrouver cette fenêtre par son identifiant.

### Actions déclarées dans une fenêtre

Dans une fabrique de fenêtre, `ActionManager.getInstance().getAction(id)` recherche aussi les actions et groupes du premier `META-INF/plugin.xml` accessible au chargeur de cette fenêtre. L’index est construit à la première recherche. Demander un groupe construit ses enfants, y compris les groupes imbriqués, les séparateurs et les références locales résolues. Les autres actions attendent leur première utilisation. Le constructeur sans argument peut être non public.

Les références externes absentes sont ignorées et les cycles refusés. Les inclusions de descripteurs et les traductions ne sont pas résolues par cet index. Un groupe déjà construit conserve ses références si une action est ensuite désinscrite.

### Boutons conditionnels

Une sous-classe de `AnActionButton` peut associer un composant avec `setContextComponent` et lire ses données via `getDataContext()`. Le bouton et la barre d’outils utilisent la même recherche dans les composants parents. Les conditions enregistrées avec `addCustomUpdater` doivent toutes réussir avant l’appel à `updateButton`. Un écouteur enregistré via `addActionButtonListener` est retiré quand son parent est libéré. [API de référence IntelliJ](https://github.com/JetBrains/intellij-community/blob/master/platform/platform-api/src/com/intellij/ui/AnActionButton.java).

### Aperçu de texte indépendant

Créer un document avec `EditorFactory.getInstance().createDocument(text)`, puis ouvrir une vue avec `createViewer(document)` ou `createEditor(document)`. Libérer chaque vue avec `releaseEditor`. Les vues partagent le texte et conservent chacune leur sélection et leurs réglages. La vue en lecture seule accepte les mises à jour programmatiques du document. La fabrique accepte uniquement les documents détachés qu’elle produit.

La vue Swing offre un seul curseur et les couleurs du thème Swing. Les options de gouttière et de guides sont mémorisées sans rendu de ces décorations. La passerelle de dialogue peut extraire le texte de la vue. Elle ne fournit pas de second éditeur GPUI interactif.

### Icônes et boutons dans les aperçus

Les actions du descripteur peuvent déclarer une ressource comme `icon="/icons/run.png"`. IconLoader lit les PNG locaux du chargeur de classes, avec une limite de 1 Mio et de 512 pixels par côté. En thème sombre, une variante `_dark.png` est recherchée en premier. Les SVG et les noms symboliques de la plateforme restent hors périmètre.

Dans une demande de confirmation, les boutons Swing sont signalés par la mention `[Preview only]`. Leur présence ne permet pas de les actionner. Seule la décision de confirmer ou annuler est transmise au plugin.

### Langage du fichier et commentaires

`PsiUtilBase.getLanguageInEditor(editor, project)` utilise l’extension du nom du fichier PSI courant. Les extensions inconnues sont traitées comme du texte brut. Un document modifié sans validation PSI peut renvoyer une valeur nulle. `LanguageCommenters.INSTANCE.forLanguage(language)` fournit les délimiteurs connus, sans détection des langages injectés.

Le processus d’action ne lance aucune indexation de projet. `DumbService.isDumb(project)` renvoie donc faux. Ce résultat ne garantit ni index de symboles ni résolution sémantique.

### Listes et objets de configuration

Le sous-ensemble XML accepte les champs publics et propriétés JavaBeans de type `List<T>` ou `ArrayList<T>` pour les chaînes, nombres simples, booléens, caractères et énumérations. Un objet imbriqué doit avoir le type concret déclaré, le même chargeur de classes que son parent et un constructeur public sans argument pour la restauration. Le XML ne choisit jamais la classe à instancier.

Limites de la passerelle : 2 048 entrées par liste, 4 096 éléments par arbre et 12 niveaux d’objets imbriqués sous la racine. Les graphes cycliques, les dictionnaires et les listes d’objets complexes ne sont pas pris en charge.

### Collections et chaînes Guava

L’installateur macOS ajoute Guava 33.8.0-jre et failureaccess 1.0.3. Les bibliothèques restent facultatives. Si Guava est installé, sa dépendance failureaccess doit être présente. L’installateur et la passerelle contrôlent les deux fichiers avec SHA-256 avant leur utilisation. Relancer l’installateur après une mise à jour si les actions signalent des classes manquantes comme `com.google.common.base.Joiner` ou `com.google.common.collect.ImmutableSet`.

Les versions testées sont disponibles sur Maven Central pour [Guava](https://repo.maven.apache.org/maven2/com/google/guava/guava/33.8.0-jre/) et [failureaccess](https://repo.maven.apache.org/maven2/com/google/guava/failureaccess/1.0.3/).

### Étendre une sélection

`ActionManager.getInstance().getAction("EditorSelectWord")` retourne une action d’éditeur. Avec `editor.getSettings().setCamelWords(true)`, la première sélection vise une partie de l’identifiant, par exemple HTTP dans myHTTPServer. Les appels suivants peuvent étendre la sélection à l’identifiant, à la ligne puis au document. Le traitement est lexical et ne connaît ni les constructions propres à un langage ni les fragments injectés. Le drapeau de contexte injecté est mémorisé uniquement. Utiliser le mode transactionnel pour récupérer les sélections.

### Rechercher les occurrences

`FindManager.getInstance(project).findString(text, offset, model)` effectue une recherche littérale avant ou arrière, avec options de casse et de mots entiers. Les positions sont en unités UTF-16. Une requête vide ne produit aucun résultat. La recherche par expression régulière est explicitement refusée. La restauration des curseurs fusionne les plages identiques en conservant la direction de la sélection primaire.
