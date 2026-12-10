# Docker Engine Linux dans une VM jetable

Le banc a démarré Docker Engine 27.5.1 dans un invité Ubuntu ARM64 séparé. QEMU n’a redirigé aucun port, le mode réseau restreint a isolé l’invité et le conteneur témoin a utilisé le mode `none`. Le client exécuté dans la VM a ciblé explicitement `unix:///run/jzedi-docker/docker.sock`.

La fixture BusyBox chargée hors ligne a été créée pour cette exécution. Le client observe son état actif, relit la variable `JZEDI_PROOF=fixture` par inspection et vérifie la ligne `fixture-docker-vm-log`. Il arrête puis supprime le conteneur et vérifie que la liste n’affiche plus son nom. L’invité s’éteint à la fin de l’essai.

L’empreinte locale du moteur statique est `e6b53725a73763ab3f988c73f8772eaed429754c1a579db5ff11f21990fd1817`. L’image BusyBox provient de l’archive K3s ARM64 1.34.3+k3s1 vérifiée avec son manifeste SHA-256. [Distribution des binaires Docker](https://docs.docker.com/engine/install/binaries/).

Le [scénario du plugin dans Services](../lot-8/services.md) couvre les détails, les journaux et la déconnexion sur la socket simulée du banc. Le rejeu des opérations mutantes depuis l’interface du plugin vers le moteur jetable reste ouvert.
