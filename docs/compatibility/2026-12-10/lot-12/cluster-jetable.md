# Opérations vérifiées sur un cluster K3s jetable

Le 10 décembre 2026, K3s `v1.34.3+k3s1` a démarré dans une VM QEMU ARM64 sous Ubuntu Noble. Le binaire K3s et l’archive des images locales ont été comparés au manifeste SHA-256 du projet. La VM utilise un disque différentiel et le réseau QEMU restreint, sans transfert de ports. Le kubeconfig est créé dans l’invité pour cet essai.

| Contrôle exécuté depuis la VM | Résultat |
|---|---|
| Lire `/readyz` puis le nœud `jzedi-k3s-fixture` | L’API répond `ok` et le seul nœud est présent. |
| Vérifier le chargement de l’image de sandbox | Le runtime a importé `rancher/mirrored-pause:3.6` depuis l’archive locale. |
| Créer, modifier puis supprimer la ConfigMap `services-proof` | La clé `state` passe de `created` à `modified`. Après suppression, `kubectl get --ignore-not-found -o name` renvoie une sortie vide. |
| Démarrer le pod `services-proof` et lire son journal | Le pod devient `Ready`. Le client lit exactement `fixture-pod-vm-log`. |
| Supprimer le pod, son compte de service et le namespace | Le nettoyage termine et l’absence du namespace `jzedi-throwaway` est confirmée. |
| Arrêter l’invité | L’arrêt est confirmé par `reboot: Power down`. |

Le pod utilise le réseau de l’invité, sans dépendance au réseau de pods, et cible explicitement le seul nœud de la VM. L’archive présente sur le média sous `images.zst` est copiée dans le répertoire d’import K3s avec le suffixe `.tar.zst`. Le premier média conservait le nom court dans ce répertoire. Le runtime ignorait alors l’archive et essayait de récupérer l’image de sandbox sur un registre, auquel le réseau restreint ne donne aucun accès. Le [script de validation exécuté dans la VM](verify-k3s.sh) vérifie que l’image est importée avant de créer le pod.

La console série comporte les marqueurs `JZEDI K3S OFFLINE_SANDBOX_IMAGE_IMPORTED`, `JZEDI K3S CONFIGMAP_CREATE_PATCH_DELETE_VERIFIED`, `JZEDI K3S RESOURCE_AND_POD_LOG_VERIFIED` et `JZEDI K3S CREATE_PATCH_DELETE_VERIFIED`. Ces opérations passent par le client Kubernetes de l’invité.

## Parcours Plugin avec le cluster jetable

Un [second script invité](verify-k3s-plugin-reader.sh) crée `fixture-space` et le pod `fixture-worker`, puis démarre un proxy Kubernetes utilisant un compte en lecture seule. La VM conserve le kubeconfig et le jeton. L’essai confirme l’autorisation des journaux et le refus de suppression des pods avant d’ouvrir l’unique port transféré, lié à `127.0.0.1` sur le Mac. Aucun autre port ni service de travail n’est exposé au worker.

Le scénario `pod-logs` du plugin 252.28539.170 a sélectionné ce namespace, affiché le pod apparu depuis la surveillance réelle, lu son nom et sa phase puis affiché et fermé le journal `fixture-pod-log-line`. Le faux `kubectl` du banc fournit le contexte et indique le port de la VM. Sa commande de liste de pods rend une liste vide. La ligne de journal provient de la VM. La VM a ensuite supprimé son namespace et s’est arrêtée.

Le module Jackson Dataformat YAML 2.23.0 a été chargé avec Jackson et SnakeYAML dans le chargeur privé pour lire les propriétés du pod réel. La commande `script/install-kotlin-mac --jackson-yaml` vérifie les empreintes des dépendances correspondantes. Le scénario utilise `script/test-kubernetes-plugin-mac … --scenario pod-logs --disposable-guest-port "$port"` avec le port du proxy de cette VM. [Artefact Maven Central](https://repo.maven.apache.org/maven2/com/fasterxml/jackson/dataformat/jackson-dataformat-yaml/2.23.0/).

La création et la modification depuis l’interface du plugin restent à valider avec un compte dédié à une ressource jetable.

Sources des binaires et images. [Guide K3s hors ligne](https://docs.k3s.io/installation/airgap), [images Ubuntu Noble ARM64](https://cloud-images.ubuntu.com/noble/current/).


## Réouverture du journal après publication d’un événement

Dans une VM distincte, le scénario invité `verify-k3s-plugin-reader.sh --publish-events` ajoute le droit de lecture des événements au compte du plugin. Il publie un premier événement, puis un second après l’ouverture du journal dans Services. Le compte du plugin demeure en lecture seule. La création passe par le client administrateur de l’invité et le namespace est supprimé à la fin.

Le premier essai observe le premier événement dans le journal ouvert. Le deuxième événement est confirmé par l’API du cluster et reste absent de la vue après 35 secondes. Dans un second essai, le test attend que le deuxième événement soit accessible en lecture, ferme le journal, le rouvre, vérifie la présence de l’événement puis ferme de nouveau l’onglet. Cette vérification passe avec le pont Java extrait du build 28. L’actualisation en continu reste ouverte.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario events-reopen --disposable-guest-port "$PORT"
```


## Événements en direct dans la table Services

Le scénario `events-live-table` choisit **In services** dans les réglages, vérifie le premier événement dans la table du plugin et attend le second par le mécanisme de notification du pont. Le test ne clique ni sur **Refresh** ni sur une commande de réouverture. Sur l’API simulée, la deuxième ligne est émise uniquement sur la réponse `watch=true`, après que le banc a observé la première. Le banc a aussi rejoué le scénario sur une VM K3s jetable. Le compte du plugin est en lecture seule. La VM publie le second événement, supprime le pod puis le namespace de test et s’arrête.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario events-live-table
# For the read-only API of a prepared disposable K3s guest, append --disposable-guest-port "$PORT".
```

Le rejeu avec le JAR extrait du ZIP ARM64 du build 35 a réussi sur l’API simulée et sur le cluster jetable. Le JAR a pour SHA-256 `200cf19bfeea31445f234f72924b6ca9dc683519490d4d2263ad5dac6733cfa9`. La console série du cluster a confirmé `LATER_EVENT_PUBLISHED`, `LIVE_REPLAY_NAMESPACE_REMOVED` et `reboot: Power down`. Le test a attendu que la table contienne le second événement avant de fermer Services.

La progression en direct est vérifiée dans la table. Le journal de l’éditeur ouvert automatiquement est vide dans le banc simulé. Après fermeture de cet onglet et clic sur **Open Logs Tab**, le journal affiche de nouveau l’événement témoin. La mise à jour continue de ce journal reste ouverte.

### Rejeu du journal maintenu ouvert

Sur PotPourri `05f3888`, le scénario `events-live-editor` affiche le premier événement et attend le second sans fermer le journal ni cliquer sur Refresh. Sur K3s jetable, l’API confirme la publication du second événement. Le texte de l’onglet reste inchangé pendant les 20 secondes suivantes. La VM supprime le namespace de test et s’arrête. Le simulateur reproduit le délai dépassé après avoir transmis le second événement sur la surveillance. Un instantané direct du même onglet ne contient pas non plus le second événement. Le banc conserve une commande séparée pour ce diagnostic. Le scénario `events-live-table` continue à passer avec le JAR exact du build 48.

```sh
script/test-kubernetes-plugin-mac "$KUBE_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario events-live-editor
```

Le prototype de viewport détaché atteint le calcul de position et le défilement Swing. Le prototype laisse également expirer l’attente du second événement. La prochaine vérification doit suivre l’ouverture de la surveillance propre au journal après la première mise en page, indépendamment de la surveillance de la table Services.

## Confirmation de suppression dans le banc simulé

Le scénario `pod-delete` sélectionne le pod `fixture-worker` dans le namespace simulé `fixture-space`. Le dialogue affiche les deux noms et propose **Delete** et **Cancel**. **Cancel** conserve le pod et le journal des appels ne contient aucune commande de suppression. Après **Delete**, le banc exige exactement une invocation `delete pod fixture-worker --namespace=fixture-space` sur son faux `kubectl`. Le simulateur envoie ensuite l’événement de suppression, le pod disparaît de Services et la notification affiche la réponse de la commande. Le test utilise un port loopback éphémère. Le banc n’autorise ni un autre exécutable ni une suppression dans un autre namespace.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario pod-delete
```

## Suppression du seul pod autorisé dans une VM K3s jetable

Le rejeu du build 36 suit le même dialogue sur le cluster K3s de la VM. L’invité crée un rôle qui autorise la suppression du seul pod `fixture-space/fixture-worker`. Il vérifie que le compte peut supprimer ce pod et que la suppression d’un autre pod, la suppression dans le namespace par défaut et la création de pods sont refusées. Une valeur aléatoire ajoutée au namespace permet au banc de vérifier l’identité du cluster avant la première demande. La passerelle de test relaie la commande exacte du faux `kubectl` vers l’unique API loopback, après confirmation. La requête contient l’UID lu avant le test comme précondition.

Le test du JAR extrait du ZIP build 36 confirme l’absence de commande après **Cancel**, une commande après **Delete**, une réponse API 404 après la suppression, le retrait du pod dans la fenêtre et le retour visible de la commande. L’invité confirme l’absence de son pod, supprime le namespace et s’arrête. Le compte reste en lecture seule pour les autres ressources.

```sh
# In the disposable guest seed, pass --delete-pod followed by the same random 32-digit hex proof.
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$YAML_ZIP" \
  --scenario pod-delete --disposable-guest-port "$PORT" --guest-delete-proof "$PROOF"
```

Le profil d’essai comprend Ktor, les modules Jackson épinglés, SnakeYAML et Jackson Dataformat YAML. Le premier rejeu a signalé l’absence de Jackson Dataformat YAML avant le dialogue. Le deuxième a rencontré un pod évincé par la VM après son passage à Ready. La vérification de suppression exige l’identité et les détails du pod, dont la phase peut changer.
