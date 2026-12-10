# Filtres Docker dans Services

Le plugin épinglé `7724-1231788.zip` contribue le groupe Docker aux options de Services. Le banc ouvre **View options → Docker → Stopped Containers** et vérifie que la première bascule masque `fixture-stopped` tout en conservant `fixture-app`. La seconde bascule restaure le conteneur arrêté. Les deux états de départ sont renvoyés par la socket Unix simulée. La déconnexion retire les deux conteneurs de la vue, puis la fenêtre se rouvre dans la même JVM.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario filters
```

Avec le pont extrait du paquet build 32, le test ouvre aussi **Images**. Il exige l’image `fixture-image:stable` et l’image sans tag `sha256:dddddddddddd` issues de `images/json`. La bascule **Untagged Images** masque et restaure l’image sans tag. L’image taguée reste visible. **Dev Containers** masque et restaure la branche correspondante et laisse **Images** visible. Le test de cette dernière bascule porte sur la branche vide du banc. La création et le cycle Compose restent à vérifier.

Le pont extrait du ZIP build 35 passe de nouveau ce parcours, la lecture des journaux, la reconnexion après un refus du moteur et la fermeture du flux de journaux à la déconnexion. Les quatre tests utilisent la socket Unix simulée du banc jetable.

## Fournisseur repéré pour Compose

Le module Maven JetBrains `com.jetbrains.intellij.platform:clouds:262.12573.28` contient `com.intellij.platform.clouds.CloudsBundle` et ses ressources `messages/CloudsBundle.properties`. Le JAR Maven a pour SHA-256 `7acbc213863dc776ba6d8623ddc2c3bcef8fc25d03da65d77f4e6928b157b53c`. Le [manifeste IDEA 262](../lot-6/idea-262-manifest.json) enregistre le module produit sous `plugins/platform-execution-serviceView-plugin/lib/modules/intellij.platform.clouds.jar` avec l’empreinte `9e294809b6aad9f86f5619bb12eb35847869bab0e661fedc371b0648ffa6401a`. Le module Maven est une piste pour le prochain rejeu sur des ressources et un moteur jetables. Le cycle Compose reste à vérifier. [Artefact JetBrains](https://www.jetbrains.com/intellij-repository/releases/com/jetbrains/intellij/platform/clouds/262.12573.28/clouds-262.12573.28.pom).


## Arbre Compose et détails du conteneur

Le scénario `compose-tree` charge un fichier Compose dans une racine projet jetable. Le moteur simulé renvoie les étiquettes de projet, de service, de version, de répertoire et de fichier Compose. Services affiche **fixture-stack**. Son dépliage révèle **fixture-web**, puis le conteneur **fixture-app**. Le test exige la vraie réponse d’inspection et les valeurs d’environnement, de ports et de montage affichées dans Dashboard. Il vérifie ensuite la déconnexion. Il ne demande aucune mutation au moteur.

La JVM charge les modules JetBrains `clouds` et `remote-servers-impl` vérifiés par le catalogue `platform-clouds`. Le second fournit `CloudNotifier`. L’option `script/install-kotlin-mac --platform-clouds` installe aussi le groupe `platform-coroutines`. Les artefacts restent facultatifs. Le scénario vérifie la lecture de l’arbre. Le déploiement, l’arrêt et la suppression d’une application Compose sur moteur jetable restent ouverts.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario compose-tree
```
