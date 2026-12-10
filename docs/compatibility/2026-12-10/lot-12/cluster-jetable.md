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

La console série comporte les marqueurs `JZEDI K3S OFFLINE_SANDBOX_IMAGE_IMPORTED`, `JZEDI K3S CONFIGMAP_CREATE_PATCH_DELETE_VERIFIED`, `JZEDI K3S RESOURCE_AND_POD_LOG_VERIFIED` et `JZEDI K3S CREATE_PATCH_DELETE_VERIFIED`. Ces opérations passent par le client Kubernetes de l’invité. Le parcours du plugin est vérifié séparément avec l’API de test sur loopback.

Sources des binaires et images. [Guide K3s hors ligne](https://docs.k3s.io/installation/airgap), [images Ubuntu Noble ARM64](https://cloud-images.ubuntu.com/noble/current/).
