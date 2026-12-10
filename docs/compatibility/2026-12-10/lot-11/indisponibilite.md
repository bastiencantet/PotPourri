# Moteur Docker indisponible dans Services

Le 10 décembre 2026, le plugin Docker 262.13037.25 a été rejoué avec le pont PotPourri `c453eb8` embarqué dans Jzedi `f8e4385`. Le profil et la socket Unix du moteur simulé sont jetables. Le worker est confiné et son accès réseau est limité à cette socket.

Le scénario `script/test-docker-plugin-mac --scenario unavailable` demande une connexion. La socket rejette la requête `_ping` avec le statut 503. Le test exige que le message du moteur soit visible dans les détails de Services, que Connect soit de nouveau disponible et que le conteneur témoin soit absent. La fermeture de la session doit réussir.

Le scénario `--scenario logs` réussit avec un moteur disponible dans un nouveau banc. Dans le banc d’indisponibilité, après rétablissement de la socket, un second clic sur Connect n’a déclenché aucune requête. La reconnexion de la session existante reste à corriger et à rejouer.
