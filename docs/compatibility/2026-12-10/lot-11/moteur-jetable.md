# Docker Engine Linux dans une VM jetable

Le banc a démarré Docker Engine 27.5.1 dans un invité Ubuntu ARM64 séparé. QEMU n’a redirigé aucun port, le mode réseau restreint a isolé l’invité et le conteneur témoin a utilisé le mode `none`. Le client exécuté dans la VM a ciblé explicitement `unix:///run/jzedi-docker/docker.sock`.

La fixture BusyBox chargée hors ligne a été créée pour cette exécution. Le client observe son état actif, relit la variable `JZEDI_PROOF=fixture` par inspection et vérifie la ligne `fixture-docker-vm-log`. Il arrête puis supprime le conteneur et vérifie que la liste n’affiche plus son nom. L’invité s’éteint à la fin de l’essai.

L’empreinte locale du moteur statique est `e6b53725a73763ab3f988c73f8772eaed429754c1a579db5ff11f21990fd1817`. L’image BusyBox provient de l’archive K3s ARM64 1.34.3+k3s1 vérifiée avec son manifeste SHA-256. [Distribution des binaires Docker](https://docs.docker.com/engine/install/binaries/).

## Rejeu du plugin sur le moteur jetable

Un second invité éphémère a démarré Docker Engine 27.5.1 avec la même image. Le conteneur `fixture-app` tourne sans réseau et écrit `fixture-log-line`. Le serveur HTTP de l’invité refuse les écritures. Il autorise uniquement les lectures nécessaires au scénario et borne la lecture des réponses. Le lancement QEMU conserve `restrict=on` et ajoute une redirection de `127.0.0.1:$PORT` vers le serveur de l’invité. Le worker macOS n’a accès qu’à sa socket Unix privée. Le relais du test vérifie l’identité de l’invité et transmet ces requêtes au port loopback.

Le rejeu passe aussi avec le pont Java extrait du binaire Jzedi `e3bfbcc879` (PotPourri `b2d01d1`). Le journal série de cette VM confirme la suppression du conteneur et l’arrêt de l’invité. Le rejeu utilise l’archive Docker `7724-1231788.zip` vérifiée par empreinte. Il exige l’apparition du conteneur dans Services et des réponses HTTP réussies d’inspection et de lecture du journal pour un identifiant de conteneur du moteur. Il lit `FIXTURE_DETAIL=fixture-detail-value` dans le tableau de bord et `fixture-log-line` dans l’onglet Log, puis vérifie la déconnexion, la disparition du conteneur de l’arbre et la réouverture de la fenêtre dans la même JVM. Les requêtes d’événements Docker en continu et les mutations du moteur restent hors de ce scénario.

Le média cloud-init monte le volume `CIDATA` en lecture seule sur `/mnt/jzedi-seed`. Il contient le moteur (`docker.tgz`), la fixture BusyBox (`fixture.tar`), [le relais en lecture seule](dockerapi.py) et [le scénario lancé dans l’invité](verify-docker-plugin.sh), copié sous `verify-docker.sh`. Le script de l’invité vérifie le refus de `POST`, arrête et supprime le conteneur à la fin de la fenêtre de test. L’invité éphémère s’éteint ensuite via cloud-init.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario logs --disposable-guest-port "$PORT"
```

Le [scénario avec réponses simulées](../lot-8/services.md) couvre aussi les ports et les montages affichés dans les détails. Le [filtre des conteneurs arrêtés](filtres.md) passe dans un scénario dédié.


## Arrêt du conteneur depuis Services

Une autre VM jetable utilise `verify-docker-plugin.sh --allow-fixture-stop`. Le serveur refuse les autres mutations et ne transmet un arrêt que pour l’identifiant complet du conteneur créé dans cet invité. Le test vérifie l’identité du relais et utilise sa socket Unix privée. Le relais garde les connexions HTTP/1.1 qui sont réutilisées par le client Docker.

Le bouton **Stop Container** du plugin épinglé a déclenché une réponse HTTP réussie. Le client interne de la VM a confirmé le passage de `State.Running` à `false`, a supprimé `fixture-app` et a vérifié son absence. Le journal série a confirmé l’arrêt de la VM. L’essai passe avec le pont Java extrait du build 29.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario stop --disposable-guest-port "$PORT"
```

Le démarrage et la suppression sont décrits ci-dessous.


## Fermeture du flux de journaux

Le scénario `--scenario followed-logs` utilise la socket simulée du banc. Le serveur envoie la première ligne dans une réponse HTTP/1.1 en blocs, puis maintient la connexion ouverte. Le test exige que la ligne soit visible, vérifie la fermeture de cette connexion par le client après **Disconnect** et rouvre Services dans la même JVM. La fermeture est observée avant la suppression de la configuration du banc.


## Démarrage du conteneur depuis Services

Le mode invité `--allow-fixture-start` arrête le conteneur témoin avant d’ouvrir le relais. Ce relais n’autorise qu’un démarrage, ciblé par l’identifiant complet du conteneur. **Start Container** produit une réponse HTTP réussie et le client Docker de la VM confirme le passage de `State.Running` à `true`. Le script arrête et retire ensuite le conteneur et le journal série confirme l’arrêt de la VM. L’essai passe avec le pont Java extrait du build 29.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario start --disposable-guest-port "$PORT"
```


## Annulation puis confirmation de la suppression

Le mode invité `--allow-fixture-delete` arrête le conteneur témoin et autorise un `DELETE` uniquement pour son identifiant complet. Le relais fixe `force=false` et `v=false`. Le moteur démarre dans la VM et aucun autre conteneur ne participe à l’essai.

**Delete Container** ouvre une confirmation. Le test répond **Non**, exige que le conteneur reste visible et vérifie l’absence de requête de suppression dans les relevés du relais. Le second clic rouvre la confirmation. Le test répond **Oui**, exige une réponse HTTP réussie et le client Docker dans l’invité confirme l’absence du conteneur avant l’arrêt de la VM.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario delete --disposable-guest-port "$PORT"
```


## Arbre Compose en lecture seule

Le scénario invité `--compose-tree` crée un conteneur avec les étiquettes Compose sur Docker Engine 27.5.1. Le relais reste en lecture seule et refuse l’appel d’arrêt du conteneur. Le pont extrait du paquet build 41 utilise la même socket Unix de test côté macOS. Le plugin affiche le projet **fixture-stack**, le service **fixture-web** et le conteneur **fixture-app**, lit la variable d’environnement issue de l’inspection puis se déconnecte. Le journal de l’invité confirme les étiquettes, la suppression du conteneur par le client de la VM et l’arrêt de la VM. Cette preuve couvre l’affichage et l’inspection. Le déploiement Compose depuis le plugin reste ouvert.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario compose-tree --disposable-guest-port "$PORT"
```

## Cycle du client Compose dans la VM

Le mode invité `--compose-cli` utilise le binaire Linux ARM64 de Docker Compose 2.31.0, vérifié par SHA-256 avant exécution. Le client démarre le projet de test à partir de l’image déjà chargée et sans réseau de conteneur. Une modification de l’environnement suivie d’un deuxième `up` recrée le conteneur. Le test exige deux identifiants distincts et vérifie la variable du nouveau conteneur.

Le plugin Docker du build 41 affiche et inspecte ce conteneur via le relais en lecture seule, qui refuse la mutation témoin. Après le rejeu, la VM exécute `stop` et vérifie l’état arrêté, exécute `down`, vérifie l’absence du conteneur et s’éteint. Le cycle est piloté par le client Compose de la VM. L’action de déploiement depuis le plugin reste ouverte. [Docker Compose 2.31.0](https://github.com/docker/compose/releases/tag/v2.31.0)

## Inspection d’un Dev Container actif

Le mode invité `--devcontainer-inspect` démarre un conteneur témoin sans réseau. Il monte en lecture seule un répertoire jetable qui contient son manifeste. Le script vérifie que le conteneur est actif et que le fichier est lisible à l’intérieur. Le plugin repère la variable `DEVCONTAINER_CONFIG_PATH` renvoyée par l’inspection.

Le plugin intact affiche **fixture-app** sous **Dev Containers** sur la socket simulée, puis sur Docker Engine 27.5.1 dans la VM. L’action **Dashboard** affiche la variable d’environnement du témoin. Le plugin se déconnecte. Le relais refuse la mutation témoin, puis le client de la VM arrête et retire le conteneur et la VM s’éteint. Le JAR exact extrait du build 43 passe les deux variantes. Son SHA-256 est `ea949f78190316f8ba3c6b16a222182f8b59db9937516af9bfce7f2e544083e4`. L’ouverture d’un projet distant et le déploiement d’un Dev Container depuis le plugin restent ouverts.

```sh
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"   --scenario devcontainer-inspect --disposable-guest-port "$PORT"
```


## Sélection du projet et du service Compose

Le pont lit le flux de console en mode texte et résout les icônes des actions depuis leurs descripteurs. Dans le banc simulé, sélectionner **fixture-stack** affiche **Restart**, **Stop**, **Down** et **Console**. Sélectionner **fixture-web** affiche **Stop**, **Delete Service** et **Scale**. Le bouton **Start** du service déjà lancé est désactivé. L’inspection du conteneur témoin et la déconnexion passent à nouveau. Ce scénario vérifie les contrôles et les données de lecture.

```sh
script/test-docker-plugin-mac "$DOCKER_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" \
  --scenario compose-tree --check-compose-selection
```

La contribution **Compose Up** dépend de `FragmentedSettings`. Un essai diagnostique dans une JVM distincte atteint la méthode d’arrêt du plugin. Il s’arrête sur `NotificationDisplayType`, puis sur `LocalTargetPtyOptions` lorsque le banc fournit le premier type. Le prototype de démarrage Dev Container atteint séparément `IjentMachine`. Ces essais n’envoient aucune mutation au moteur.
