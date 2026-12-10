# Filtre Docker des conteneurs arrêtés

Le plugin épinglé `7724-1231788.zip` contribue le groupe Docker aux options de Services. Le banc ouvre **View options → Docker → Stopped Containers** et vérifie que la première bascule masque `fixture-stopped` tout en conservant `fixture-app`. La seconde bascule restaure le conteneur arrêté. Les deux états de départ sont renvoyés par la socket Unix simulée. La déconnexion retire les deux conteneurs de la vue, puis la fenêtre se rouvre dans la même JVM.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario filters
```

Le test couvre le filtre des conteneurs arrêtés. Les autres filtres et l’annulation des opérations restent à vérifier.
