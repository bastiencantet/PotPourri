# Déclarations de dépendances facultatives

L’inventaire distingue les exigences du descripteur, les dépendances facultatives et les modules de contenu au chargement facultatif. Pour un élément `depends` legacy, il conserve le nom du fragment `config-file`. Le test de résolution vérifie que les entrées facultatives restent visibles dans cet inventaire et ne deviennent pas des exigences du plan de chargement obligatoire.

| Archive épinglée | Déclarations relevées |
|---|---|
| Live Edit `7007-1207115.zip` | `com.intellij.jsp` avec `live-edit-jsp.xml`, `com.intellij.plugins.watcher` avec `live-edit-file-watcher.xml`, `com.jetbrains.plugins.webDeployment` avec `live-edit-web-deployment.xml` |
| Karma `7287-1207493.zip` | Modules de contenu `intellij.javascript.karma.coverage` et `intellij.javascript.karma.debug` |
| Docker `7724-1231788.zip` et Kubernetes `10485-1227288.zip` | Aucune déclaration facultative de ces catégories dans les descripteurs locaux examinés |

```sh
cargo run --locked --example inspect_dependencies -- --describe "$archive"
cargo test --locked --test contributions
```

Le même sélecteur traite les actions et les fenêtres. La JVM lit le plan transmis et vérifie que les actions d’une fenêtre n’incluent que les contributions facultatives actives. Un module de contenu facultatif participe aux contributions quand ses exigences sont fournies par le plugin et ses modules locaux actifs. Le test vérifie l’activation de deux modules internes liés entre eux et l’absence d’une intégration dont le fournisseur externe manque. Les exigences de cette intégration restent dans le rapport du module et le chargement du plugin racine continue.

Le lecteur statique relève 23 exigences pour le module de couverture Karma et 28 pour le module de débogage, dont `module:intellij.javascript.coverage` et `module:intellij.javascript.debugger.backend`. Le catalogue conserve ces exigences sous `optional-content-requires`. Les deux modules restent inactifs dans le plan local. Le plan de fenêtres peut aussi activer un module facultatif avec un fournisseur externe déjà sélectionné et copié pour une dépendance obligatoire. Le test met une troisième archive à disposition et vérifie que ses contributions restent absentes puisque le plan ne la sélectionne pas. Le même plan active les fragments legacy `config-file` déclarés à la racine quand leur fournisseur et leurs propres exigences sont présents. Un test ouvre la fenêtre avec et sans le fournisseur, vérifie la présence de l’action puis clique sur celle-ci dans la JVM qui dispose du fournisseur. Un fragment hors de `META-INF` et un fragment aux exigences manquantes restent inactifs. Le plan de fenêtres accepte aussi les fournisseurs uniquement facultatifs sélectionnés par l’appelant parmi ceux annoncés par les archives présentes. Le test ouvre la même fenêtre avec les mêmes archives candidates. Sans sélection, l’action reste absente. Avec la sélection du fournisseur, le plan copie son archive, expose l’action et l’exécute dans la JVM. Le test Rust vérifie aussi le fournisseur absent et le refus d’une exigence qui ne figure pas dans le descripteur. Les actions autonomes utilisent également le plan commun. La fixture masque les actions de module et de fragment legacy sans ce plan. Avec le fournisseur sélectionné, elle expose les contributions et exécute une action qui lit une ressource de son archive copiée, après remplacement du fichier installé. Le scénario graphique depuis le magasin Jzedi reste à vérifier.
