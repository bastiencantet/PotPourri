# IntelliJ IDEA Community 252.28539.166

L’inventaire d’IntelliJ IDEA Community 2025.2.6.5 pour macOS ARM64 contient 718 JAR et aucun chemin ignoré. Deux lectures indépendantes de la distribution produisent le même [manifeste](idea-ce-252-manifest.json). Son SHA-256 est `c8929700f66036e7c163e462d8c586ef508582e0f14bd65981e4e0a991de1e50`.

Le [relevé IDEA](idea-ce-252.csv) localise 95 des 102 classes signalées par les actions du relevé initial. [WebStorm 253](webstorm-253.csv) en localise 98 sur les mêmes demandes. `org.jetbrains.idea.maven.utils.actions.MavenActionUtil` apparaît seulement dans le relevé IDEA. `ContainerActionBase`, `HttpRequestFileType`, `GatewayUI` et `HostDeployContext` apparaissent seulement dans le relevé WebStorm. Les variantes de produit, build et modules préinstallés peuvent expliquer ces écarts. La visibilité des classes par le chargeur d’un plugin reste à vérifier.

Les [huit signatures recherchées](idea-ce-252-members.csv) pour les parcours Docker et Kubernetes sont déclarées dans `lib/app-client.jar`. Le relevé conserve les descripteurs JVM et les indicateurs d’accès. Le [relevé complémentaire IDEA 262 et WebStorm 252](idea-262-webstorm-252.md) reprend les mêmes demandes.

```sh
script/inventory-intellij "$idea_app" --output manifest.json
script/map-intellij-classes "$idea_app/Contents" manifest.json docs/compatibility/2026-12-10/actions.csv
script/map-intellij-classes "$idea_app/Contents" manifest.json docs/compatibility/2026-12-10/lot-6/idea-ce-252-members.csv --members
```
