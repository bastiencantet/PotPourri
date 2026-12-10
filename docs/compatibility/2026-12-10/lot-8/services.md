# Lot 8 · onglets et événements de Services

## Résultats du 10 décembre 2026

| Parcours | Environnement et résultat |
|---|---|
| Onglets du pont | Le test `service_tabs_select_replace_and_dispose_content` sélectionne le second onglet, vérifie le remplacement de son composant après l’événement, ferme et dispose l’onglet puis vérifie la sélection de repli. |
| Événements de Services | Le test `service_events_preserve_selection_and_stay_in_their_window` utilise deux projets dans la même JVM. Un événement ajoute puis retire un service sans action Refresh. La branche reste dépliée, la sélection est conservée pendant l’ajout et retirée lorsque le service sélectionné disparaît. Le second projet ne reçoit pas le changement. |
| Diagnostic Java | `WindowAsyncErrorsTest` vérifie le signalement au bon hôte d’une exception capturée et journalisée par le plugin, puis la consommation unique du signal. Lors de l’essai Docker, le diagnostic auparavant limité à la sortie d’erreur arrive dans la réponse affichable du pont. |
| Docker 262.13037.25 · connexion | macOS ARM64, OpenJ9 25, archive Marketplace intacte et socket Unix simulée. La version, le ping et les conteneurs sont demandés au simulateur. `fixture-app` est visible. La déconnexion retire le nœud, la configuration est supprimée et la fenêtre peut être rouverte dans la même JVM. |
| Docker 262.13037.25 · détails et journaux | La sélection de `fixture-app` franchit `ContentManagerImpl` et échoue à l’initialisation du tableau de bord sur `com.intellij.ui.dsl.gridLayout.UnscaledGapsKt`. Le test complet échoue. La surface Dashboard, le contenu de l’inspection et la lecture du journal restent à valider. |
| Kubernetes 252.28539.170 · configuration | macOS ARM64, OpenJ9 25, archive Marketplace intacte et module YAML épinglé. Le faux `kubectl` reçoit `config view --raw`. Une fois la réponse autorisée, le plugin applique la configuration et ajoute la branche d’attente sans clic Refresh. La fermeture arrête l’observateur de configuration. |
| Kubernetes 252.28539.170 · contexte | Le test complet échoue. Le nœud du contexte `test-only` ne remplace pas le nœud d’attente. Les namespaces, charges de travail et journaux restent à vérifier. |

Les tests d’onglets et d’événements utilisent des fixtures locales. Les preuves Docker et Kubernetes utilisent les contrôles des plugins via le protocole de PotPourri. La validation graphique dans Jzedi et les parcours sur une infrastructure jetable restent ouverts.

## Reproduction

Compiler le pont et l’exemple `window_inventory`, puis prendre le fichier `java.jar` produit par cette compilation. Le script vérifie l’empreinte de l’archive et des dépendances du catalogue, lance le plugin dans une JVM confinée et ne donne à cette JVM accès qu’à la socket Unix du simulateur.

```sh
cargo build --locked --example window_inventory
script/test-docker-plugin-mac "$archive" "$inventory" "$host" "$runtime" "$openj9_home" --scenario connection
script/test-docker-plugin-mac "$archive" "$inventory" "$host" "$runtime" "$openj9_home"
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar" --scenario config
script/test-kubernetes-plugin-mac "$kube_archive" "$inventory" "$host" "$runtime" "$openj9_home" "$yaml_jar"
cargo test --locked --test editor service_ -- --include-ignored
script/test-service-scopes "$runtime" "$host"
```

Le scénario par défaut exige la donnée de l’inspection dans le tableau de bord, le contenu du journal dans l’onglet Log et les deux requêtes correspondantes dans le simulateur. Le scénario `details` s’arrête après l’inspection et vérifie aussi la déconnexion.

Le scénario Kubernetes par défaut exige l’apparition du contexte fictif. Le scénario `config` valide la commande, la réponse et la mise à jour de la branche Services. Le profil de la JVM interdit le réseau et autorise uniquement le binaire `kubectl` qui lit la configuration de la fixture.

## Non-régression et mesures

Les 63 tests Rust locaux passent, ainsi que les 5 tests Python de l’inventaire et la suite Java de compatibilité. Les vérifications Java incluent le cycle de vie des réglages, le snapshot YAML et deux chargeurs Jackson de la même version. Le scénario des versions concurrentes reste ouvert.

Sur la fenêtre Counter de démonstration, `script/benchmark-window` rapporte pour le profil PotPourri sous Temurin 25 une médiane de 128,81 ms jusqu’à la première réponse, 57,88 Mio de RSS et 78,67 µs par clic, avec un p95 de 128,88 µs. Cinq JVM par profil sont mesurées après un passage d’échauffement. Le benchmark porte sur la JVM de la fixture. La mesure combinée de Jzedi et de 1, 5 ou 10 plugins reste ouverte.
