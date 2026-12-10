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

Le chargement conditionnel de ces fragments et modules reste à valider avec les dépendances présentes et absentes.
