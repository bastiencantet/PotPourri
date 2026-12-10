# Jzedi et PotPourri · feuille de route des plugins IntelliJ

## Point de départ du 10 décembre 2026

[Classement figé](compatibility/2026-12-10/snapshot.json) · [100 archives](compatibility/2026-12-10/plugins.csv) · [472 actions](compatibility/2026-12-10/actions.csv) · [23 fenêtres](compatibility/2026-12-10/windows.csv)

PotPourri 321a000 et Jzedi b21cfe3. Sur 100 archives, 57 déclarent des contributions, 52 passent la préparation des bibliothèques et 39 ont un essai Java. Les 32 modifications de texte proviennent de StringManipulation. Seule la vue Services de Docker renvoie des contrôles. Aucun parcours complet validé.

OpenJ9 25 avec 48 Mio de tas maximum. Sur trois passages des fenêtres, l’empreinte physique médiane de la JVM mesurée avec vmmap passe de 17,4 à 50,0 Mio, avec un pic médian de 54,1 Mio. Les actions tournent en JVM isolée sur un document synthétique. Le réseau et les commandes externes sont désactivés.

## Lot 1 · travaux parallèles

| Session | Travail | Critère de sortie |
|---|---|---|
| Archives Rust | Extraire les JAR en flux, borner la taille unitaire, le cumul et le nombre de fichiers | Tester un JAR de 85,2 Mio, les dépassements et le nettoyage. Vérifier séparément les lecteurs du store et des fenêtres. |
| Actions | ToggleAction, état sélectionné, actualisation, changement d’état | Deux bascules restaurent l’état initial. Vérifier les présentations indépendantes et les actions désactivées. |
| Swing | JBLabel et SimpleToolWindowPanel | Vérifier le remplacement du contenu et de la barre d’outils, puis les six fenêtres Flutter et Dart Analysis. |
| VCS | AbstractVcs et contexte projet | Vérifier l’identité par projet et les appels utilisables sur données synthétiques, sans lancer de commande externe. |
| Intégration | Métadonnées ToolWindow et comparaison du benchmark | Tester les titres dynamiques, l’aide et l’isolation des fenêtres. Rejouer les mêmes classes et relever le prochain blocage. |

## Lot 2 · après intégration du lot 1

1. **Archives et dépendances.** Aligner les budgets entre catalogue, extraction, actions et fenêtres. Tester une installation depuis une archive intacte, puis retrait et mise à jour. Signaler chaque dépendance manquante. Préserver les contrôles de taille et les restrictions de distribution.
2. **Interface.** Relier les titres de la JVM aux boutons de Jzedi. Traiter les listes, arbres, zones de texte et onglets d’après les erreurs restantes. Vérifier la sélection, le focus, les clics, la fermeture puis la réouverture.
3. **Éditeur et PSI.** Tester fichier vide, curseur seul, sélection multiple et caractères hors BMP. Comparer les résultats attendus, l’annulation et la restauration. Distinguer une action indisponible d’une API absente.
4. **Services et cycle de vie.** Vérifier les services par projet, les tâches asynchrones, la libération des chargeurs et l’arrêt des tâches à la fermeture. Tester deux projets simultanés.

## Lot 3 · validation dans Jzedi

- Docker et Kubernetes servent de scénarios de validation. Passer par les extensions génériques du store et de Services. Vérifier l’affichage, la sélection, le détail, les journaux et le rafraîchissement sur des environnements de test dédiés, en lecture seule.
- Mesurer Jzedi seul, JVM seule et ensemble sur le même projet. Faire trois démarrages à froid et dix cycles d’ouverture et fermeture. Relever médiane, pic et mémoire résiduelle. Documenter les écarts avec le nombre de fenêtres effectivement ouvertes.
- Vérifier le paquet macOS, la mise à jour de PotPourri dans Jzedi et la non-régression des extensions Zed avant diffusion.

## Règles de comparaison

Conserver le classement, les versions et les empreintes des archives. Comparer les essais par identifiant de plugin et classe ou fenêtre, jamais par le seul nombre de succès. Présenter les nouveaux essais séparément. Une erreur qui change indique un nouveau diagnostic. Une réponse de la JVM ne valide ni le rendu dans Jzedi ni le comportement métier. Ne déclarer un parcours validé qu’avec son résultat attendu et une preuve reproductible.

## Contrôle du lot 1

La préparation des JAR est commune aux actions et aux fenêtres. Elle écrit dans un dossier temporaire, avec 128 Mio par bibliothèque, 256 Mio cumulés et 128 bibliothèques au maximum, dépendances comprises pour les fenêtres. Le filtre du catalogue et le lecteur de contributions restent distincts. Les 57 archives de la campagne Java ont été vérifiées par SHA-256. Les 43 autres conservent leur classement initial sans nouvel essai.

Le pont prend désormais en charge les états de ToggleAction, les titres et identifiants d’aide des fenêtres, JBLabel, SimpleToolWindowPanel et des associations VCS en mémoire. Les styles Swing, le défilement et les opérations sur des dépôts réels restent à valider.

La vue Services de Kubernetes renvoie les lignes « Refresh » et « Kubernetes ». Docker conserve ses contrôles. Aucun serveur n’a été interrogé. Les six fenêtres Flutter dépassent les premiers appels Swing, puis rencontrent notamment DartSdk, Task.Backgroundable et PluginManagerCore. Pull Requests atteint ActionUtil et Endpoints atteint EndpointsProjectModel.

### Vérification locale

Depuis la racine du dépôt, exécuter `script/test`, puis `script/test-service-scopes <répertoire-Kotlin> <java.jar>` avec le pont compilé. Pour examiner les déclarations sans exécuter les plugins, utiliser `cargo run --locked --example window_inventory -- <archive>`. Pour comparer les deux jeux de mesures enregistrés, exécuter la commande suivante.

```sh
script/compare-plugin-runs docs/compatibility/2026-12-10 docs/compatibility/2026-12-10/lot-1
```

Le comparateur utilise l’identifiant Marketplace, la mise à jour, le SHA-256, le type d’essai et le nom de classe ou de fenêtre. Il compare les observations enregistrées sans lancer de code tiers.

### Résultats du premier passage intégré

[Archives rejouées](compatibility/2026-12-10/lot-1/plugins.csv) · [Actions](compatibility/2026-12-10/lot-1/actions.csv) · [Fenêtres](compatibility/2026-12-10/lot-1/windows.csv) · [Écarts](compatibility/2026-12-10/lot-1/changes.csv)

| Mesure | Référence | Lot 1 |
|---|---:|---:|
| Archives avec bibliothèques préparées | 52 | 56 |
| Plugins avec au moins un essai Java | 39 | 43 |
| Actions essayées | 472 | 501 |
| Modifications de texte | 32 | 31 |
| Fenêtres renvoyant des contrôles | 1 sur 23 | 2 sur 27 |
| Empreinte finale médiane de la JVM partagée | 50,0 Mio | 51,5 Mio |
| Pic médian sur trois passages | 54,1 Mio | 55,6 Mio |

Quatre actions PlantUML passent d’une erreur à une réponse sans effet sur le texte. Leur état dans l’interface reste à vérifier. Les 29 nouvelles actions échouent. La seule modification de texte perdue est ShuffleLinesAction. Sur 12 répétitions supplémentaires, cette permutation aléatoire modifie le document 8 fois et conserve le texte 4 fois. Les deux lignes identiques rendent le décompte variable.

Les 501 actions produisent 378 erreurs, 83 réponses sans effet observable, 31 modifications, 7 annulations, une réponse de sélection et une demande de panneau. Les 27 fenêtres donnent les mêmes statuts en mode isolé et partagé. Les 25 fenêtres en erreur restent ouvertes au diagnostic. Terraform and HCL dépasse toujours la limite unitaire avec une bibliothèque de 305 121 868 octets.

Validation locale du pont avec les 54 tests de la suite standard et les tests Java ciblés. Les essais Marketplace ont utilisé le protocole Java en environnement isolé. L’intégration graphique dans la distribution macOS reste à effectuer.

## Lot 2 · modules, contexte et contrôles Swing

[Archives et versions](compatibility/2026-12-10/lot-2/plugins.csv) · [Actions](compatibility/2026-12-10/lot-2/actions.csv) · [Fenêtres](compatibility/2026-12-10/lot-2/windows.csv) · [Écarts avec le lot 1](compatibility/2026-12-10/lot-2/changes.csv)

Les quatre sessions ont partagé leurs contrats de données et leurs résultats. Le test croisé vérifie que le promoteur et l’action lisent la même clé de composant dans un contexte synthétique. Le test éditeur vérifie séparément les clés effectivement disponibles. Les clés d’interface sans producteur restent nulles.

- Les déclarations locales des modules XML sont lues en complément du descripteur principal. Le lecteur déduplique les identifiants et exclut les modules exigeant le frontend distant. La présence d’une classe ne garantit pas la résolution de ses dépendances.
- Le pont expose ActionPromoter, DumbAwareToggleAction, PlatformDataKeys, PlatformCoreDataKeys et l’accès Kotlin à DataKey. Le test des promoteurs ne valide pas le routage des raccourcis dans Jzedi.
- JBList, JBTextArea et Tree utilisent les modèles Swing. La fenêtre de test couvre la sélection, le dépliage et le rejet d’un clic périmé. Les lignes interactives utilisent les boutons du protocole existant. Les zones de texte modifiables et le déplacement visuel des fenêtres ne sont pas validés. La position demandée par un plugin est conservée dans son hôte Java.

### Résultats du 10 décembre 2026

Les 57 archives de la campagne Java ont été revérifiées par empreinte. Les 43 autres n’ont pas été rejouées. Sur 56 plugins sollicités, 1 056 classes d’actions sont testées contre 501 auparavant. Les 555 nouveaux essais donnent 547 erreurs et 8 réponses sans effet observable. Sur les 501 essais communs, quatre erreurs deviennent des réponses sans effet et les autres statuts sont conservés.

Le total comprend 921 erreurs ou indisponibilités, 95 réponses sans effet sur le texte, 31 modifications, 7 annulations, une réponse de sélection et une demande de panneau. Les résultats incluent la reprise ciblée des 71 actions arrêtées sur DataKey.Companion après correction. Cinq reviennent sans effet et 66 rencontrent une autre erreur. Les autres essais et la mémoire correspondent au passage précédant ce dernier correctif.

Les 27 fenêtres donnent les mêmes statuts en JVM isolée et partagée. Seules les vues Services de Docker et Kubernetes renvoient des contrôles. Sur trois passages, les empreintes physiques finales de la JVM sont 54,7, 52,4 et 56,8 Mio, pour un pic médian de 58,8 Mio. La mesure porte sur le processus Java pendant des tests concurrents, hors IDE. Aucune connexion externe.

### Prochains travaux issus des mesures

1. Vérifier ServiceViewActionUtils dans un contexte de sélection Services. Sur 61 actions Docker, 60 échouent, dont 30 sur cette classe, et une revient sans effet.
2. Traiter ArrayUtil et LightVirtualFile. Les 62 actions Kubernetes échouent sur le document de test, dont 26 sur ArrayUtil et 10 sur LightVirtualFile.
3. Vérifier JBSplitter, NamedScopesHolder, Alarm et les constructeurs de fenêtres avec injection de dépendances. Comparer les erreurs de Key Promoter X, CheckStyle, PlantUML et Dart Analysis.
4. Rejouer les fenêtres dans la distribution macOS et contrôler les interactions avec des services de test dédiés.

Pour reproduire la comparaison des résultats enregistrés, lancer `script/compare-plugin-runs docs/compatibility/2026-12-10/lot-1 docs/compatibility/2026-12-10/lot-2`.

## Lot 3 · sélection de services et actions Docker et Kubernetes

[Comparaison des 123 actions avec le lot 2](compatibility/2026-12-10/lot-3/actions.csv) · [Fenêtres isolées et partagées](compatibility/2026-12-10/lot-3/windows.csv)

Le pont Java lit les groupes d’actions des modules déclarés, en complément du descripteur principal. La barre d’actions du descripteur reçoit la sélection métier, les contributeurs, le projet, la fenêtre et les données du fournisseur. Le test synthétique sélectionne deux services, rejette les clics obsolètes et vérifie que les détails restent lisibles quand la barre échoue. La gestion des actions distantes se limite aux métadonnées. Les fichiers virtuels légers restent en mémoire, sans notification VFS.

Les essais reprennent les versions et empreintes des rangs 9 et 25 du lot 2. Le document fictif reste identique. Pour être comparables, les réponses indisponibles pour la sélection restent marquées comme erreurs dans le CSV.

| Diagnostic sur les 123 classes | Lot 2 | Lot 3 |
|---|---:|---:|
| Classe introuvable | 100 | 24 |
| Méthode introuvable | 17 | 6 |
| Action indisponible pour la sélection | 2 | 86 |
| Autre erreur | 3 | 3 |
| Retour sans effet observable | 1 | 4 |

Docker comporte 47 indisponibilités, 13 autres erreurs et un retour sans effet. Kubernetes comporte 39 indisponibilités, 20 autres erreurs et trois retours sans effet. Aucun succès métier ne peut être déduit du document fictif.

Les deux fenêtres renvoient des contrôles en JVM isolée et partagée. Dans un essai de navigation distinct sans réseau, la sélection, le dépliage et le rafraîchissement des racines Docker, Docker Registries et Kubernetes aboutissent à des listes vides. Aucun bouton métier supplémentaire observé à la racine Docker. Le contributeur de suggestions Kubernetes intégré à Docker reste bloqué sur PluginManager. Aucune connexion au moteur ni au cluster.

Prochaine étape, fournir le registre des plugins chargés à chaque fenêtre, puis tester une sélection de conteneur et de ressource Kubernetes dans des environnements dédiés en lecture seule. Distinguer les commandes indisponibles faute de sélection de celles qui échouent à l’exécution.

## Lot 4 · registre des plugins et configuration de session

[Comparaison des 123 actions avec le lot 3](compatibility/2026-12-10/lot-4/actions.csv) · [Fenêtres en JVM isolée et partagée](compatibility/2026-12-10/lot-4/windows.csv)

Le registre expose les descripteurs des plugins montés sur le chemin de classes du travailleur. Il ne consulte pas les installations du Mac. Deux chargeurs d’une JVM partagée conservent des inventaires indépendants. Les actions isolées reçoivent désormais les déclarations d’extensions et de services avant l’initialisation de leur classe. Les types de serveurs sont résolus à la demande. Les libellés de barre d’outils utilisent aussi les fichiers de messages des modules.

| Essais sur le même document | Docker | Kubernetes |
|---|---:|---:|
| Actions testées | 61 | 62 |
| Indisponibles pour la sélection | 50 | 41 |
| Autres erreurs | 5 | 18 |
| Retour sans effet sur le texte | 6 | 3 |

Les trois actions de filtre Docker atteignent maintenant leur registre backend. Cinq erreurs Docker deviennent des retours sans modification observable. Ce test n’évalue pas l’effet des filtres sur les conteneurs.

### Navigation avec les archives du Marketplace

Les quatre branches Docker, Docker Registries, suggestion Kubernetes et Kubernetes supportent la sélection, le dépliage et le rafraîchissement sans erreur dans le banc isolé. Le plugin Docker ajoute une configuration temporaire, la conserve au rafraîchissement puis la retire. La sélection du serveur produit trois commandes actives (Connect, Edit Configuration et Delete Connections) et une commande inactive (Pull Image…). Les libellés ont été vérifiés dans la sortie du pont. Aucune commande de connexion ou de suppression du plugin n’a été déclenchée.

Les tests distincts du client natif Jzedi utilisent des serveurs HTTP locaux simulés. Ils vérifient les opérations Docker de démarrage, redémarrage, arrêt et rafraîchissement ainsi que les contextes, espaces de noms, charges de travail et journaux Kubernetes. Aucun accès du plugin au moteur Docker du Mac ni au cluster de staging. Les étapes suivantes sont la validation graphique dans Jzedi, les actions sur une ressource de test et le traitement des API PSI manquantes.

## Lot 5 · documents, coroutines et événements de Services

Le pont associe le fichier virtuel au document et au PSI du même projet. Les actions de création par modèle peuvent vérifier la sélection. La création effective reste à raccorder à Jzedi. La sauvegarde refuse explicitement les modifications en mémoire quand aucune écriture disque n’est disponible. Les coroutines peuvent reprendre sur le thread Swing et attendre les résultats de tâches. Les événements de Services transportent le type, la cible, le contributeur et le parent éventuel.

### Mesure du 10 décembre 2026

Les [123 actions](compatibility/2026-12-10/lot-5/actions.csv) sont appariées par rang et classe au lot 4. Les deux [fenêtres Services](compatibility/2026-12-10/lot-5/windows.csv) produisent un arbre dans le pont, en processus séparés et en processus partagé. Le rendu graphique dans Jzedi reste à vérifier.

| Même sélection de texte | Docker | Kubernetes |
|---|---:|---:|
| Actions testées | 61 | 62 |
| Indisponibles pour la sélection | 52 | 42 |
| Autres erreurs | 3 | 17 |
| Retour sans effet sur le texte | 6 | 3 |

Les erreurs techniques passent de 23 à 20. Les actions de création Dockerfile, Compose et Kubernetes atteignent désormais le contrôle de sélection. Aucun succès fonctionnel supplémentaire n’est établi. Quatre parcours attendent encore le PSI YAML, dont Apply, Compare et Delete.

### Clics du plugin Docker en environnement isolé

Sur une configuration éphémère, Connect renvoie immédiatement un arbre puis échoue en arrière-plan sur Jackson ObjectMapper. Edit Configuration attend ShowSettingsUtil. Les essais bloquent les accès au moteur du Mac et au cluster. Le prochain essai devra vérifier les erreurs asynchrones après chaque clic, charger les dépendances Jackson compatibles et tester une ressource YAML isolée avant toute opération réelle.
