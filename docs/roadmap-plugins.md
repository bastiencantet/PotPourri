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
