# Inventaires IntelliJ IDEA 262 et WebStorm 252

Les deux images macOS Apple Silicon sont issues du canal JetBrains et ont été comparées à leurs fichiers SHA-256 officiels. Elles ont été montées en lecture seule. Les exécutables, les plugins préinstallés et les runtimes Java sont restés à l’arrêt. Deux lectures indépendantes de chaque distribution ont produit des manifestes identiques octet pour octet.

| Produit | Build | JetBrains Runtime | JAR indexés | Classes repérées sur 102 | Membres déclarés sur 8 |
|---|---|---|---:|---:|---:|
| IntelliJ IDEA 2026.2.5 | IU-262.12573.28 | 25.0.4.1+1-b508.41 | 1 810 | 99 | 8 |
| WebStorm 2025.2.5 | WS-252.28238.10 | 21.0.9+10-b1038.76 | 496 | 98 | 8 |

| Distribution | Manifeste | Relevé des classes | Relevé des membres |
|---|---|---|---|
| IntelliJ IDEA | [JSON](idea-262-manifest.json) | [CSV](idea-262.csv) | [CSV](idea-262-members.csv) |
| WebStorm | [JSON](webstorm-252-manifest.json) | [CSV](webstorm-252.csv) | [CSV](webstorm-252-members.csv) |

Les deux distributions déclarent les huit signatures JVM vérifiées pour les parcours Docker et Kubernetes. `MavenActionUtil` est présent dans IDEA parmi ces deux distributions. `TrustedFiles`, `AnalyticsData` et `DataValue` ne figurent dans aucun des deux index. Les chemins des JAR et leurs empreintes sont utiles pour établir la provenance. La visibilité des classes pour chaque chargeur reste à vérifier. Le framework natif Chromium d’IDEA est répertorié dans les éléments ignorés par le lecteur de JAR.

```sh
script/inventory-intellij "$bundle" --output manifest.json
script/map-intellij-classes "$bundle/Contents" manifest.json docs/compatibility/2026-12-10/actions.csv
script/map-intellij-classes "$bundle/Contents" manifest.json docs/compatibility/2026-12-10/lot-6/idea-ce-252-members.csv --members
```

Empreintes des images vérifiées.

- IntelliJ IDEA `db52c74ed2a997f7790431ce9fc968581208c90ccc42ed834024f6173154c441`. [Version et somme JetBrains](https://youtrack.jetbrains.com/projects/RSRP/articles/IDEA-A-2100662674/IntelliJ-IDEA-2026.2-Latest-Builds).
- WebStorm `729d519244a4be15add4b0963ebf84fb9c3f3f2f7d1eab3ad925ef79fe359773`. [Somme JetBrains](https://download.jetbrains.com/webstorm/WebStorm-2025.2.5-aarch64.dmg.sha256).
