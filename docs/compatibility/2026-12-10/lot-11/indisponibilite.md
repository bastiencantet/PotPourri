# Moteur Docker indisponible dans Services

Le 10 décembre 2026, le plugin Docker 262.13037.25 a été rejoué avec le pont PotPourri `c453eb8` embarqué dans Jzedi `f8e4385`. Le profil et la socket Unix du moteur simulé sont jetables. Le worker est confiné et son accès réseau est limité à cette socket.

Le scénario `script/test-docker-plugin-mac --scenario unavailable` demande une connexion. La socket rejette la requête `_ping` avec le statut 503. Le test exige que le message du moteur soit visible dans les détails de Services, que Connect soit de nouveau disponible et que le conteneur témoin soit absent. La fermeture de la session doit réussir.

Le scénario `--scenario logs` réussit avec un moteur disponible dans un nouveau banc. Le premier essai de reprise ne déclenchait aucune requête après le refus. Le scénario `--scenario reconnect` a ensuite rejoué le refus puis un second clic dans la même session, après rétablissement du moteur simulé. Il exige un nouveau ping réussi, les données de connexion, la présence du conteneur témoin et la fermeture propre. La tâche de connexion en échec ne met plus fin aux autres tâches de la fenêtre.
