# Filtres Docker dans Services

Le plugin épinglé `7724-1231788.zip` contribue le groupe Docker aux options de Services. Le banc ouvre **View options → Docker → Stopped Containers** et vérifie que la première bascule masque `fixture-stopped` tout en conservant `fixture-app`. La seconde bascule restaure le conteneur arrêté. Les deux états de départ sont renvoyés par la socket Unix simulée. La déconnexion retire les deux conteneurs de la vue, puis la fenêtre se rouvre dans la même JVM.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario filters
```

Avec le pont extrait du paquet build 32, le test ouvre aussi **Images**. Il exige l’image `fixture-image:stable` et l’image sans tag `sha256:dddddddddddd` issues de `images/json`. La bascule **Untagged Images** masque et restaure l’image sans tag. L’image taguée reste visible. **Dev Containers** masque et restaure la branche correspondante et laisse **Images** visible. Le test de cette dernière bascule porte sur la branche vide du banc. La création et le cycle Compose restent à vérifier.

Le pont extrait du ZIP build 35 passe de nouveau ce parcours, la lecture des journaux, la reconnexion après un refus du moteur et la fermeture du flux de journaux à la déconnexion. Les quatre tests utilisent la socket Unix simulée du banc jetable.
