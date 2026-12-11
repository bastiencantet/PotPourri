# Appliquer le YAML d’une ConfigMap jetable

Le scénario `configmap-apply` utilise le plugin Kubernetes 252.28539.170 et l’instantané en mémoire attaché à sa fenêtre. Il choisit le contexte `test-only` et le namespace `fixture-space`. Il vérifie qu’aucune commande Apply n’a été lancée avant la sélection explicite de l’action.

Le faux `kubectl` accepte seulement la copie temporaire de l’instantané, et exige les octets approuvés pour chaque révision. Le test exige dans les contrôles du plugin les réponses **created** et **configured** dans le simulateur. Il vérifie aussi la disparition de chaque copie temporaire et constate que le fichier sur disque conserve son contenu témoin. Le code est dans PotPourri `e3e5f0c`. Le JAR extrait du build 43 a pour SHA-256 `ea949f78190316f8ba3c6b16a222182f8b59db9937516af9bfce7f2e544083e4`.

Dans la VM K3s jetable, le script invité précrée la ConfigMap `fixture-config`. Le compte lecteur reçoit uniquement les permissions supplémentaires `get` et `patch` sur ce nom dans le namespace du banc. Le script exige le refus de créer et de supprimer des ConfigMaps, de modifier un autre nom et de modifier dans un autre namespace. Le rejeu exige un nonce du namespace jetable et vérifie aussi le HTTP 403 pour le patch d’une autre ConfigMap.

Les deux clics **Apply** transmettent la copie temporaire à un faux client limité au banc. Le pilote traduit les deux intentions approuvées en requêtes PATCH vers le seul objet autorisé, puis vérifie la valeur, l’UID commun et le changement de révision avec une requête de lecture. Le plugin affiche **configured** deux fois et les deux copies temporaires disparaissent. Le script invité observe la dernière valeur, supprime le namespace de test et la VM s’arrête. Ce premier essai réel couvre la modification de la ressource précréée.

La variante création démarre sans ConfigMap. La règle d’admission refuse toute création par le compte lecteur sauf `fixture-space/fixture-config`. Un essai à blanc confirme le refus HTTP 403 pour l’autre nom. Le premier clic **Apply** produit une requête POST vers le seul nom autorisé et le second produit un PATCH avec le même UID et la révision courante. Le plugin affiche **created** puis **configured**. Le pilote lit les données après chaque requête, vérifie le changement de révision et contrôle que le fichier sur disque conserve son contenu témoin. Le script invité supprime le namespace, la règle d’admission et sa liaison. La VM s’arrête.

```sh
script/test-kubernetes-plugin-mac "$KUBERNETES_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" \
  "$RUNTIME" "$OPENJ9_HOME" "$YAML_JAR" --scenario configmap-apply
```

Pour la variante sur K3s jetable, ajouter `--disposable-guest-port "$PORT" --guest-apply-proof "$PROOF"`. Lancer le script invité avec `--apply-configmap "$PROOF"` pour deux modifications. Pour la création suivie d’une modification, lancer le script invité avec `--create-configmap "$PROOF"` et ajouter `--create-guest-configmap` au rejeu.
