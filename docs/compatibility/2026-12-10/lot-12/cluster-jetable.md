# Opérations vérifiées sur un cluster K3s jetable

Le 10 décembre 2026, K3s `v1.34.3+k3s1` a démarré dans une VM QEMU ARM64 sous Ubuntu Noble. Le binaire K3s et l’archive des images locales ont été comparés au manifeste SHA-256 du projet. La VM utilise un disque différentiel et le réseau QEMU restreint, sans transfert de ports. Le kubeconfig est créé dans l’invité pour cet essai.

| Contrôle exécuté depuis la VM | Résultat |
|---|---|
| Attendre `/readyz` puis le nœud `jzedi-k3s-fixture` | L’API répond `ok` et le nœud passe `Ready`. |
| Créer puis lire la ConfigMap `services-proof` dans `jzedi-throwaway` | La clé `state` vaut `created`. |
| Modifier puis relire la ConfigMap | La clé `state` vaut `modified`. |
| Supprimer puis vérifier l’absence de la ConfigMap | `kubectl get --ignore-not-found -o name` renvoie une sortie vide. |
| Créer le pod et attendre son démarrage | L’API accepte le pod. L’attente dépasse 55 secondes. L’API et la socket containerd refusent ensuite les connexions. Les logs du pod et la suppression du namespace restent à vérifier. |
| Arrêter l’invité | L’arrêt est confirmé par `reboot: Power down`. |

La console série comporte les marqueurs `JZEDI K3S API_READY` et `JZEDI K3S CONFIGMAP_CREATE_PATCH_DELETE_VERIFIED`. Ces opérations passent par le client Kubernetes de l’invité. Le parcours du plugin est vérifié séparément avec l’API de test sur loopback.

Sources des binaires et images. [Guide K3s hors ligne](https://docs.k3s.io/installation/airgap), [images Ubuntu Noble ARM64](https://cloud-images.ubuntu.com/noble/current/).
