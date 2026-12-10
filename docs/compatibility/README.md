# Compatibilité des 100 plugins IntelliJ IDEA les plus téléchargés

[Roadmap et campagne Java du 10 décembre 2026](../roadmap-plugins.md)

Relevé du 9 décembre 2026. [Matrice interactive hors ligne](index.html) · [Résultats CSV](plugins.csv) · [Classes absentes](missing-classes.csv) · [Points d’extension](extension-points.csv) · [Guide pour créer un plugin](../developper-un-plugin.md)

## Ce que le store reconnaît

Les 100 archives ont été téléchargées et analysées sans exécuter le code des plugins. Le classement provient du [Marketplace JetBrains](https://plugins.jetbrains.com/), produit `idea`, tri par téléchargements cumulés. Chaque ligne retient la dernière mise à jour publique et stable disponible pour le plugin, sans cibler un build unique. Les produits et builds réellement compatibles peuvent donc varier. Les versions, identifiants et volumes annoncés figurent dans [le relevé figé](snapshot.json). Les empreintes SHA-256 sont dans le CSV.

| Premier résultat du filtre | Plugins | Interprétation |
|---|---:|---|
| Déclarations détectées | 59 | 57 avec actions, 22 avec fenêtres, dont 3 avec des fournisseurs de la vue Services. Ces catégories se recoupent. |
| Thème converti | 1 | One Dark Theme. La validation finale du thème par Jzedi reste à tester. |
| Aucune entrée reconnue | 17 | Dont YAML et VSCode Keymap. Leurs extensions nécessitent d’autres mécanismes. |
| Archive de plus de 32 Mio | 16 | Dont GitHub Copilot, Kotlin et Scala. |
| Tarification exclue | 5 | Le store accepte uniquement le modèle FREE. Ce filtre précède celui de taille. |
| Taille incohérente | 1 | BashSupport annonce 20 697 octets, le téléchargement en retourne 26 293. |
| Limite du lecteur | 1 | JavaScript and TypeScript dépasse le budget de lecture des métadonnées. |

**Aucun taux de compatibilité fonctionnelle ne découle de ce tableau.** Le test automatique s’arrête avant l’exécution Java. Il utilise les lecteurs Rust de PotPourri puis reproduit les filtres de la version locale du store. Il ne valide ni le chargement dans l’IDE, ni les licences, ni la connexion à des services externes. La colonne `runtime` décrit uniquement cette campagne. Le test graphique séparé de Docker 262.13037.25 a validé l’ouverture de Services, l’ajout d’une configuration et la sélection du serveur. L’accès au moteur reste à vérifier.

## Première passe sur le contexte d’éditeur

Le calcul des classes absentes a été refait sur les mêmes archives en soustrayant les nouvelles classes de la passerelle. Vingt symboles auparavant manquants figurent dans 96 archives distinctes. Cette mesure porte sur les noms des classes. Les méthodes disponibles restent partielles.

Un essai distinct de StringManipulation 9.16.0 sur OpenJ9 25, sans réseau ni accès aux dossiers utilisateur, atteint le gestionnaire d’écriture de **Group and Count** après lecture du contexte. En lecture seule, le document refuse la modification. En mode édition, la sélection complète `alpha\nbeta\nalpha` produit `2 alpha\n1 beta` avec une sélection de 0 à 14. Cet essai valide cette action uniquement. La campagne statique reste indépendante de cet essai. Les 180 classes absentes de cette archive contre 197 auparavant ne sont pas toutes nécessaires à cette action.

## Priorités de développement

1. **Contexte de l’éditeur.** Sur les 59 archives avec déclarations détectées, 56 référencent VirtualFile et 55 DataContext. Les exemples Inspect Editor et Selection Summary couvrent la lecture du chemin, du document et des sélections. Vérifier la commande avec et sans fichier actif, puis après un changement d’onglet. Commencer par StringManipulation, dont le lecteur trouve 130 actions et une fenêtre.
2. **Services et cycle de vie.** Le relevé XML trouve 72 archives déclarant applicationService et 59 déclarant projectService. Tester la création à la demande, le partage dans une fenêtre, l’isolation entre projets et la fermeture. Comparer les résultats des fournisseurs Docker et Kubernetes. Les services applicatifs du SDK et les nœuds de la vue Services sont deux API distinctes.
3. **Modifications et PSI.** Tester d’abord une édition annulable, puis l’invalidation du PSI, les références et la complétion. Garder les inspections dépendantes des index dans une catégorie séparée.
4. **Extensions déclaratives.** Prendre un thème, un jeu de raccourcis et une langue comme cas indépendants. Vérifier que leur installation, leur activation et leur suppression rétablissent l’état prévu.

Pour chaque scénario, comparer le comportement du même exemple dans une instance IntelliJ de référence et dans Jzedi. Conserver séparément le résultat de la lecture, de l’ouverture, de l’interaction et de la fermeture. Utiliser les [exemples officiels](https://github.com/JetBrains/intellij-sdk-code-samples), la [liste des points d’extension](https://plugins.jetbrains.com/docs/intellij/intellij-platform-extension-point-list.html) et le [guide des tests](https://plugins.jetbrains.com/docs/intellij/testing-plugins.html).

## Limites de mesure

- Les symboles sont des chaînes de type classe relevées dans les fichiers Java compilés de certains espaces de noms IntelliJ. Les classes embarquées dans l’archive et celles de la passerelle sont soustraites. Des références peuvent provenir de dépendances, de chaînes littérales ou de fonctions facultatives. La présence d’une classe dans PotPourri ne valide ni ses méthodes ni leur comportement.
- Les déclarations sont comptées une fois par archive, y compris les modules facultatifs trouvés dans les XML. Les inclusions dynamiques et les classes chargées par réflexion peuvent échapper au relevé. La colonne `ranks` renvoie aux rangs dans le CSV.
- Le scan complémentaire est partiel pour Qoder CN, Kotlin et Terraform and HCL. Il limite les JAR internes à 180 Mio, les fichiers de classe et XML à 4 Mio et la lecture décompressée à 768 Mio par archive. Un XML illisible marque également le scan comme partiel.
- Les zéros dans les compteurs d’un lecteur en erreur indiquent une absence de mesure. Le rapport interactif affiche un tiret dans ce cas. Le champ `candidates` correspond au lecteur d’actions Java, plus restrictif que le comptage des déclarations.

## Reproduire

Depuis la racine de PotPourri avec Python 3.11+, curl, Rust et un JDK 17+. Prévoir environ 3 Go de téléchargements et de la place pour la plus grande archive temporaire. Chaque archive est supprimée après inspection. Aucune installation de plugin n’est effectuée.

```sh
script/audit-marketplace
script/test-audit-marketplace
```

La commande sans argument relit les versions figées et dépend de leur disponibilité sur le Marketplace. Ajouter `--refresh` pour actualiser les versions et le classement. Les chiffres de cette page décrivent le relevé daté et doivent être recalculés après actualisation. Ouvrir `index.html` dans un navigateur local pour filtrer les résultats par plugin, classe ou point d’extension.

## Essai dynamique du 10 décembre 2026 à 01 h 47

[Relevé des 130 actions de String Manipulation 9.16.0](string-manipulation-9.16.0.csv). Chaque déclaration a été invoquée dans une JVM OpenJ9 25 isolée sur macOS avec 48 Mio de tas maximal, le texte `alpha\nbeta\nalpha` entièrement sélectionné, sans arbre syntaxique, avec les bibliothèques facultatives installées dans le dossier d’essai. Les demandes de confirmation ont été annulées pour ce relevé. Le premier diagnostic de chaque erreur est conservé.

| Réponse observée | Nombre |
|---|---:|
| Texte différent | 31 |
| Sélections seules | 1 |
| Dialogue annulé | 7 |
| Panneau | 1 |
| Aucun effet observable | 75 |
| Erreur ou action indisponible | 15 |

Au relevé du 10 décembre à 07 h 26, les deux actions de sélection ne renvoient plus d’erreur. Elles ne changent rien quand tout est déjà sélectionné. Les essais ciblés sur des sélections partielles figurent dans le [journal](../nuit-2026-12-10.md). Le mélange aléatoire des lignes a conservé l’ordre initial pendant ce passage. La minification JSON rejette le texte de référence, qui n’est pas du JSON, et réussit sur un objet valide. Le presse-papiers de la JVM est vide dans ce relevé.

Les 130 identifiants correspondent à 128 classes distinctes. Les résultats décrivent les réponses de la passerelle sur cette entrée, sans présumer que toute modification est correcte. Ils ne mesurent ni le rendu dans Jzedi ni la compatibilité des autres plugins.

## CamelCase 3.0.14

L’action principale de [CamelCase](https://plugins.jetbrains.com/plugin/7160-camelcase) a été testée dans une JVM isolée sur macOS avec les seules bibliothèques de l’archive et la passerelle. [Archive testée](https://plugins.jetbrains.com/files/7160/1197529/camelcaseplugin-3.0.14.zip), SHA-256 `191b2864823fb07e4a9452c82ba57056c042a309e9e3359187eb9f06f808c0b3`.

Les six essais vérifient le texte et les deux extrémités de la sélection. Ils couvrent les conversions de `helloWorld` en `hello_world`, de `HelloWorld` en `helloWorld`, de `hello_world` en `hello world` en sélection normale, inversée ou entourée de texte, et de `foo_bar` en `foo bar` avec le curseur seul au décalage 3. La fenêtre de réglages et la persistance de la configuration restent à vérifier.
