# Jzedi et PotPourri · feuille de route des plugins IntelliJ

## Plan de livraison du 10 décembre 2026

**Prochaine démonstration attendue** — Installer depuis le Marketplace une archive Docker intacte sur un Mac de test, configurer un serveur, voir ses conteneurs, ouvrir les journaux, se déconnecter et rouvrir Jzedi. Répéter avec le plugin Kubernetes sur un cluster jetable. Les clients natifs de Jzedi servent de comparaison. Seuls les appels et les écrans produits par le plugin comptent pour sa compatibilité.

**Deux objectifs distincts.** Pour livrer la première version stable de la passerelle, les deux parcours ci-dessus, le cycle de vie du store et tous les scénarios annoncés comme pris en charge doivent passer sur le paquet distribué. Pour terminer la campagne des 100 plugins, chaque version doit ensuite avoir un bilan par fonctionnalité et des preuves consultables. Un bilan complet peut encore contenir des incompatibilités. La cible de compatibilité intégrale reste ouverte tant qu’une fonctionnalité requise échoue, reste partielle ou n’a pas pu être essayée.

### Tableau de bord

| Mesure | Dernière preuve | Condition de clôture |
|---|---|---|
| Distributions | [IDEA Community 252](compatibility/2026-12-10/lot-6/idea-ce-252.md) et [WebStorm 253](compatibility/2026-12-10/lot-6/webstorm-253.csv), respectivement 95 et 98 des 102 classes localisées | Inventaire et visibilité vérifiés sur les builds IDEA et WebStorm visés, écarts par produit publiés |
| Runtime | Le catalogue inclut JNA, Ktor, les modules facultatifs pour les réglages et tâches distantes et le dispatcher Kotlin Swing épinglé. Deux chargeurs testés avec la même version de Jackson | Résolution avant exécution, conflits, mise à jour et retrait validés sur deux versions distinctes |
| Docker et Kubernetes | [123 actions](compatibility/2026-12-10/lot-7/actions.csv) et [2 arbres](compatibility/2026-12-10/lot-7/windows.csv). [Connexion Docker, onglets et événements](compatibility/2026-12-10/lot-8/services.md). Connexion Docker et chargement de la configuration Kubernetes reproduits. Le formulaire Docker applique une adresse et retrouve le conteneur après connexion. Le formulaire Kubernetes actualise la branche de contexte. | Résultat attendu vérifié pour chaque action dans un contexte valide, erreurs et annulation incluses |
| Marketplace | [100 versions suivies](compatibility/2026-12-10/suivi-100.csv), 39 avec essai Java lors du relevé initial | 100 bilans documentés. Publier séparément le nombre de plugins complets, partiels, bloqués et non testés |
| Paquet IDE local | Paquet local 0.1.19 build 53, binaire Jzedi `1bd6232d9b`, pont PotPourri `8907234` et licence incluse. Signature ad hoc et JAR embarqué vérifiés | Installation propre, mise à jour depuis la version précédente et retour arrière sur le paquet signé |

### Travail immédiat en parallèle

| Responsable technique | Travail à prendre | Première preuve à joindre |
|---|---|---|
| Runtime Rust et Java | Compléter les contrôles du tableau de bord après le DSL et examiner le rechargement des bibliothèques natives | Afficher les détails et journaux du conteneur témoin, fermer puis rouvrir le plugin. Rejouer Connect sur un moteur jetable |
| Interface GPUI et Swing | Relier NamedConfigurable, ShowSettingsUtil, notifications et progression à une vraie fenêtre de réglages | Le banc valide la réouverture des réglages dans la même session. Vérifier la persistance après redémarrage et l’interface GPUI |
| Modèle de projet | Valider les corrections PSI YAML dans Jzedi et relier le document à la sélection dans Services | Comparer un manifeste à une ressource fictive, corriger une erreur, annuler puis vérifier les plages de texte |
| Hôte de fenêtres | Acheminer les événements vers GPUI dès leur arrivée, sans dépendre d’un clic Refresh | Deux projets simultanés, branche dépliée conservée, erreur visible une seule fois, aucune commande rejouée |
| Banc de tests | Construire les contextes et les résultats attendus du [registre des actions](compatibility/2026-12-10/suivi-actions.csv) | Pour chaque classe, conserver l’essai sur texte, ajouter un cas activé et un cas désactivé avec leur preuve |

Au lot 6, les 20 erreurs techniques couvraient quatre appels au PSI YAML, quatre à CounterUsagesCollector, deux à ShowSettingsUtil et dix autres signatures. Vérifier si les appels statistiques sont facultatifs sans envoyer de télémétrie. Pour les 94 refus de sélection, fournir selon l’action un répertoire, un éditeur, un serveur, un conteneur ou une ressource du cluster. Pour les neuf retours sans effet sur le texte, observer aussi l’arbre, les filtres, les dialogues, les événements et les requêtes. Un changement de diagnostic ne clôt aucune ligne.

### Ordre des lots jusqu’à la livraison

Les lots 6 et 7 ont une première implémentation. Les lots 8 et 9 peuvent avancer en parallèle avec eux. Le détail de ces quatre lots suit ce tableau. Les numéros indiquent l’ordre des validations, sans imposer que les équipes s’attendent pour commencer.

| Lot | Dépend de | À livrer et à démontrer |
|---|---|---|
| 10 · Cycle de vie complet | 6–9 | Installer, mettre à jour, désactiver, réactiver et supprimer une extension avec dépendance obligatoire et optionnelle. Vérifier deux projets et deux versions incompatibles, les permissions après mise à jour, la libération des chargeurs et la reprise après arrêt brutal. |
| 11 · Services Docker | 7, 8, 10 | Via le plugin, ajouter et modifier une configuration, connecter, lister images et conteneurs, lire détails et logs, filtrer, démarrer puis arrêter une ressource créée pour le test. Tester moteur indisponible, annulation et reconnexion. Comparer l’état réel avec l’écran, nettoyer la ressource. |
| 12 · Services Kubernetes | 7, 8, 10 | Via le plugin, choisir un contexte et un namespace, déplier les charges de travail, lire les logs, comparer le YAML et suivre les événements. Sur cluster jetable, créer, modifier puis supprimer uniquement la ressource de test. Vérifier refus, délai dépassé et absence de fuite entre contextes. |
| 13 · API transversales | 6–8 | Services application/projet/module, stockage de réglages, fichiers virtuels, index et références, inspections et correctifs, complétion, modèles, refactorings, commandes avec annulation, VCS, exécution et débogage. Pour chaque famille, vérifier un plugin témoin et un cas indépendant, puis désactivation à chaud. |
| 14 · Extensions spécialisées | 10, 13 | Tester thèmes et langues, actions d’éditeur, outils de projet, plugins de langage et frameworks, puis intégrations distantes, vues web et composants natifs. Rapporter séparément les prérequis de compte, licence, OS ou service externe. Tester hors ligne et après reconnexion quand applicable. |
| 15 · Campagne complète | 10–14 | Rejouer les 100 versions figées et leurs parcours documentés. Conserver un deuxième classement actualisé séparé. Pour toute nouvelle erreur commune, ajouter un test minimal au pont puis rejouer les plugins concernés et les témoins Zed. |
| 16 · Version candidate | 9–12 et périmètre revendiqué des lots 13–15 | Exécuter les contrôles de livraison ci-dessous sur l’application empaquetée. Bloquer la diffusion en cas de perte de données, mélange des projets, plantage reproductible ou régression d’une capacité annoncée. |
| 17 · Stable et maintenance | 16 | Distribuer l’application, les empreintes, les notes de version, la matrice et la procédure de retour arrière. Vérifier l’installation depuis le canal public. À chaque mise à jour de Zed, du JDK, du pont ou d’un plugin, recalculer les écarts et rejouer les scénarios affectés avant promotion. |

### Reprise après les validations locales du 10 décembre

Le paquet local Jzedi 0.1.19 build 53 embarque Jzedi `1bd6232d9b` et PotPourri `8907234`. L’architecture ARM64, la signature ad hoc, la licence du pont et le lanceur passent après extraction. Le JAR exact valide la suite Java, le rendu des barres de progression et leurs mises à jour, les détails et journaux Docker, les commandes Compose sur sélection, deux contextes Kubernetes, le second événement dans la table Services et la comparaison YAML dans le banc simulé. Les vingt fermetures GraphQL et Jupyter laissent zéro chargeur après chaque première collecte. Le retour hors ligne 52 → 53 → 52 après SIGKILL préserve les réglages, le fichier témoin et deux bases SQLite. L’empreinte SHA-256 du ZIP est `9634ba32d35c2f80fa0ed5527b18bcd7e3f4eb3926beafb155461003353bfb0b`, celle du JAR est `a48cf4bf1e724fec275cbf38ddd0fe5a13a8490c7ed2339f720a1da7374be63c`.

Le paquet local Jzedi 0.1.19 build 52 embarque Jzedi `429667e007` et PotPourri `ac73ea2`. Le binaire ARM64 complet passe le contrôle après reconstruction, puis la signature ad hoc, la licence du pont et le lanceur passent après extraction. Le JAR exact valide la suite Java, les détails et journaux Docker, les commandes Compose sur sélection, deux contextes Kubernetes, le second événement dans la table Services et la comparaison YAML dans le banc simulé. Après dix fermetures, les séries GraphQL et Jupyter se terminent sans chargeur. La quatrième fermeture GraphQL montre une rétention transitoire. Le retour hors ligne 51 → 52 → 51 après SIGKILL préserve les réglages, le fichier témoin et deux bases SQLite. Le build intègre le plafonnement de la progression à 99 % avant validation de l’archive de mise à jour. L’empreinte SHA-256 du ZIP est `5f3602d44d568c4cfbea3d9956e788c9715dc124382c52a86c91037223013303`, celle du JAR est `85e1bbbaf6649952c01531cf5e4a56094c2e2997f995cc2850197a40cb2c4bbc`.

Le paquet local Jzedi 0.1.19 build 51 embarque Jzedi `40d750eced` et PotPourri `6b520b9`. Après extraction, l’architecture ARM64, la signature ad hoc, la licence du pont et le lanceur passent les contrôles. Le JAR extrait passe la suite Java, la sélection Compose sur la socket simulée et la réception de deux événements dans la table Services sur l’API Kubernetes simulée. Les dix fermetures GraphQL et les dix fermetures Jupyter libèrent chaque fois leur chargeur. Les autres rejeux sur le JAR empaqueté couvrent les réglages, les détails, les journaux et la reconnexion Docker, puis l’isolation de deux contextes, la comparaison et l’application YAML Kubernetes sur les simulateurs. Le rejeu hors ligne 50 → 51 → 50 après SIGKILL préserve les réglages, le fichier témoin et l’intégrité des deux bases SQLite. L’empreinte SHA-256 du ZIP est `d9282f78b3f66a71dd75adfb946f3f4f050181b0b62dfc222c3ef552ce619a2f`, celle du JAR est `322256a484c80cffac846b2ef1e6f2eefc146df1b71cd40166aa6323ff86a607`.

Le paquet local Jzedi 0.1.19 build 50 embarque Jzedi `5ba10df70f` et PotPourri `2468ca2`. Le contrôle du binaire ARM64 et du ZIP signé ad hoc passe après reconstruction. Le JAR extrait passe la suite Java, la sélection du projet et du service Compose sur socket simulée, et la réception de deux événements dans la table Kubernetes simulée. La source PotPourri passe 82 tests Rust. Le test natif Jzedi sur deux projets factices valide la fermeture du panneau concerné lorsque la confiance est retirée. Le retour 49 → 50 → 49 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 du ZIP est `7ecad3069c7860ddde5568de8a979d4a96b81e8652357e5c21be383072198e60`, celle du JAR est `f307be854131c893a90b7a1e9ae915076ab86228fcf4558d76f0a1d858c9687f`.

Le paquet local Jzedi 0.1.19 build 49 embarque Jzedi `775966c553` et PotPourri `475f3d1`. Après extraction, la signature ad hoc ARM64, la licence du pont et le lanceur passent la vérification. Le JAR embarqué passe la suite Java et le test de sélection et d’annulation GraphQL. Trois passages mesurent dix plugins confinés avec une empreinte physique cumulée médiane de 776,8 Mio. Le retour 48 → 49 → 48 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 du ZIP est `c7be6f75e8548d3327922b36d32945e8b2b746f6b38d15dd74c981aba214391d`, celle du JAR est `0efbda49a47965c2cec49f08102a5d98b642d350e1de77ff9acf1b5de4d29b85`.

Le paquet local Jzedi 0.1.19 build 48 embarque Jzedi `9e0a5a5e30` et PotPourri `05f3888`. La vérification après extraction couvre la signature ad hoc ARM64, la licence du pont et le lanceur. Le JAR embarqué passe la suite Java et affiche l’écran d’attente de Jupyter Variables dans le banc isolé, sans diagnostic JVM. Les 82 tests Rust passent sur les sources du pont. Le retour 47 → 48 → 47 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 du ZIP est `4478429169f13e24c1251b2350a7e00f1b29ce0e9f546f924a81931ff9ed687e`, celle du JAR est `afd0fbeee8917c0219d36e039ca8ca5ecc6c336c4a8f4f2931a22dc0163e6d04`.

Le paquet local Jzedi 0.1.19 build 47 embarque Jzedi `f1593d73bd` et PotPourri `efdd29d`. Après extraction, le paquet ARM64 passe la vérification de signature ad hoc, de licence et de lancement. Le JAR embarqué passe la suite Java et l’initialisation, le rafraîchissement et la fermeture du carnet Translation avec les JAR SQLite compacts dans un profil jetable. Une sonde du worker Rust atteint aussi l’état actif et rafraîchit le carnet avec le dossier privé du worker. Les 82 tests Rust du pont passent. Le retour 46 → 47 → 46 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 du ZIP est `12ba93483e7effd969fdc0b5daa32c3e4c50c1dde45e9e47663d60cee1e79a71`, celle du JAR est `d306986db571f09a555737237598f3c6b00499e0820c9f04ee9ea22d27f33a7b`. L’automatisation graphique n’a pas pu rattacher le processus lancé dans le profil isolé. Les interactions GPUI du paquet restent à vérifier.

Le paquet local Jzedi 0.1.19 build 46 embarque Jzedi `c8ea0a05a3` et PotPourri `400a84d`. La signature ad hoc ARM64, la licence du pont et le lanceur sont vérifiés après extraction. Le rejeu Java du carnet utilise les deux JAR SQLite compacts déjà installés dans le banc. Le retour 45 → 46 → 45 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `13fdaaa223ab62a2276d32148fb59fe6fa1e7b4a08017a88e63548302bb18d44`.

Le paquet local Jzedi 0.1.19 build 45 embarque Jzedi `a7eb3a30dc` et PotPourri `b8e59be`. Le ZIP ARM64 et la signature ad hoc passent les contrôles après extraction. Le pont exact ouvre et rafraîchit le carnet Translation hors ligne, vérifie le cycle complet de la ConfigMap dans K3s jetable et passe la suite Java. Le retour 44 → 45 → 44 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `8bf0aa6689e4e396ad2b26ce3917a07ba3e3c88820a2ac0b0933897ccf56d5b6`.

Le paquet local Jzedi 0.1.19 build 44 embarque Jzedi `380b36e4a0` et PotPourri `d6766fd`. La signature ad hoc ARM64 et la licence du pont sont vérifiées après extraction. Le JAR extrait ouvre la fenêtre GraphQL hors ligne et passe la suite Java de cette révision. Le retour 43 → 44 → 43 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte est `43acc9bf3e2957baedc59a1b964fbe01ed9d13625701eb81e882d77219bc71b4`.

Le paquet local Jzedi 0.1.19 build 43 embarque Jzedi `c0430501b1` et PotPourri `e3e5f0c`. La signature ad hoc ARM64 et la licence du pont sont vérifiées après extraction. Le JAR extrait passe l’inspection du Dev Container sur socket simulée et dans la VM Docker Linux jetable, la création et la modification simulées d’une ConfigMap et les deux variantes K3s jetables pour cette ConfigMap. La première modifie deux fois un objet précréé et la seconde le crée puis le modifie. Le retour 42 → 43 → 42 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte est `dff1c21aa4d1ab367154c5635df84fc95da30dd7c6eb3b045789869f1f708c15`.

Le paquet local Jzedi 0.1.19 build 42 embarque Jzedi `f3bce5f43a` et PotPourri `5f53739`. La signature ad hoc ARM64 et la licence du pont sont vérifiées après extraction. Le JAR embarqué passe la comparaison Kubernetes sur le simulateur et K3s jetable, puis la suite Java. L’empreinte SHA-256 du paquet est `c5228c34ce9ae49f4a69329fe4657c32306fc4b6106454ce348be50fbb6218ab`.

Le paquet local Jzedi 0.1.19 build 41 embarque Jzedi `86653a179e` et PotPourri `dc26380`. Le JAR extrait affiche l’arbre Compose et les détails sur la socket simulée et dans la VM Docker Linux jetable en lecture seule. La VM supprime le conteneur témoin et s’arrête. Le retour 40 → 41 → 40 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `96727f42e438a000ef161ca0c5283e12d310f81001f90c1b4863e7ffb466329e`.

Le paquet local Jzedi 0.1.19 build 40 embarque Jzedi `a979dae833` et PotPourri `2003c05`. Le JAR extrait affiche cinq fenêtres Flutter sans SDK avec Dart épinglé, vérifie le cycle des règles CheckStyle, la reconnexion après le refus Kubernetes et la temporisation du faux proxy. Le retour 39 → 40 → 39 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `a82749cfc17d3ff63aa5410ecba136318fad4d7eb903d06bee9da0c9115e9efe`.

Le paquet local Jzedi 0.1.19 build 39 embarque Jzedi `7417e1c62d` et PotPourri `2623a1e`. La signature ad hoc ARM64 et la licence du pont sont vérifiées après extraction. Le JAR extrait passe les quatre états de détection des règles CheckStyle dans un projet jetable et l’ouverture de Flutter Inspector. Le retour 38 → 39 → 38 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `adfa129324b69743e48ae45d37a288d4bfda61b1d07538394aae6d68fa451559`.

Le paquet local Jzedi 0.1.19 build 38 embarque Jzedi `810e93778a` et PotPourri `54bd289`. La signature ad hoc ARM64 et la licence du pont sont vérifiées après extraction. Le JAR extrait affiche l’écran vide de Flutter Inspector, vérifie les bascules de Dart, applique les réglages Docker sur la socket simulée et rejoue la confirmation Kubernetes sur l’API simulée. Le retour 37 → 38 → 37 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `b63287246fa420495b637cbd83db9ce5fb0797a5ce34f0920b295e198d9e78e8`.

Le paquet local Jzedi 0.1.19 build 37 embarque Jzedi `13f9a507ea` et PotPourri `6716647`. Les contrôles après extraction vérifient la signature ad hoc ARM64 et la licence PotPourri. Le JAR extrait passe l’ouverture de Dart Analysis et ses deux bascules dans le banc isolé. Le rejeu hors ligne 36 → 37 → 36 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. L’empreinte SHA-256 est `96932e337ec1b5580d80dd9a232206cfaee1ae0db768c989736817a51c0323d2`.

Le paquet local Jzedi 0.1.19 build 36 embarque Jzedi `8107388698` et PotPourri `900e39a`. Le rejeu hors ligne 35 → 36 → 35 après SIGKILL préserve les réglages et l’intégrité des bases SQLite globale et stable. Le JAR extrait du ZIP signé passe les réglages Docker sur la socket Unix simulée et la suppression du pod Kubernetes dans le banc simulé puis dans une VM K3s jetable. Le compte du cluster peut supprimer seulement le pod témoin. Les 76 tests Rust et la suite de fixtures Java du pont passent. L’empreinte SHA-256 du ZIP est `f15af523c0ae871ef73e0e625e9cd9fc552c28bc494e9ba7f94044a2e78ac83b`.

Le paquet local Jzedi 0.1.19 build 35 embarque Jzedi `378509db3e` et PotPourri `7b6fd91`. Le rejeu hors ligne 34 → 35 → 34 après SIGKILL préserve les réglages et l’intégrité des deux bases SQLite. Le JAR extrait du ZIP signé a reçu le second événement dans la table Services sur le cluster K3s jetable, avec le compte en lecture seule. La VM a supprimé le namespace témoin puis s’est arrêtée. Les 76 tests Rust du pont passent avec les scénarios JVM activés. L’empreinte SHA-256 du ZIP est `9dc97add5a876086c162a6b4203d3cbcde4dd20c97c73dd1827556f601315229`.

Le paquet local Jzedi 0.1.19 build 34 reprend le binaire Jzedi `1ddcec595d` et le pont PotPourri `50bd919`. La licence du pont est vérifiée dans le ZIP et le rejeu hors ligne 33 → 34 → 33 après SIGKILL préserve les réglages et les bases SQLite. Le build 33 passe 75 tests Rust, dont les fixtures JVM, et le retour 32 → 33 → 32. Le paquet build 32 embarque Jzedi `26503d2cdf` et PotPourri `192e69f`. Le rejeu hors ligne 31 → 32 → 31 après SIGKILL préserve les réglages et l’intégrité des bases SQLite globale et stable. Le pont extrait du paquet passe les journaux du pod et la connexion de deux contextes dans le banc Kubernetes. Le build 31 a vérifié la confirmation de suppression sur Docker Linux jetable et les 72 tests Rust du pont avec les scénarios JVM explicitement activés.

| Lots | État vérifié | Prochaine preuve |
|---|---|---|
| 6–7 | Comparaisons statiques IDEA Community 252, WebStorm 253, [IDEA 262 et WebStorm 252](compatibility/2026-12-10/lot-6/idea-262-webstorm-252.md), signatures JVM exactes, deux versions de Jackson Core en chargeurs séparés, refus des dépendances circulaires et inventaire des [déclarations facultatives](compatibility/2026-12-10/lot-6/declarations-facultatives.md) | Le plan commun active les modules facultatifs dont les exigences sont internes. Une fenêtre peut aussi charger un fournisseur installé uniquement facultatif après sélection explicite. Le test JVM vérifie l’absence de l’action avant sélection puis son exécution après sélection. Une action autonome lit aussi son fournisseur dans une archive copiée après remplacement du fichier installé. Une fixture en JVM partagée ouvre trois fenêtres simultanées. Deux demandent chacune une version différente du fournisseur facultatif. La troisième ne reçoit aucun fournisseur. La fixture vérifie le contenu de chaque fenêtre et que la deuxième reste utilisable après fermeture de la première. Vérifier le choix dans le Marketplace graphique et les parcours d’actions des plugins épinglés. |
| 8 | Onglets, dialogues synchrones, texte Unicode, événements projet et sortie de console indépendante. La déconnexion Docker ferme le flux de journaux encore ouvert dans le banc. Le banc Kubernetes vérifie Annuler puis Appliquer dans les réglages et observe le nouveau mode d’événements. La [fixture de l’éditeur](compatibility/2026-12-10/lot-8/services.md#contexte-de-léditeur-dans-services) vérifie deux instantanés distincts dans une JVM partagée | Vérifier les réglages à l’écran dans Jzedi, les interactions clavier, le partage depuis la palette et la conservation des valeurs après redémarrage. |
| 9 | [Trois passages avec dix plugins chargés](compatibility/2026-12-10/lot-9/empreintes-services.md#dix-plugins-chargés-sur-macos-arm64--build-52) sur le build 52, 776,4 Mio d’empreinte physique cumulée médiane. Le relevé inclut les temps jusqu’aux points de contrôle, le CPU et l’espace du banc. Le relevé à huit plugins du build 45 donnait 645,7 Mio. Le relevé à sept plugins du build 39 donnait 582,8 Mio. Le relevé à six plugins du build 37 donnait 545,5 Mio. Relevés par processus, du tas et des compteurs natifs. Dix fermetures CheckStyle, GraphQL et Jupyter par série instrumentée. Le correctif Swing libère le premier chargeur Jupyter qui restait référencé | Les compteurs après collecte montrent une hausse du tas utilisé, des réservations stables et une légère baisse des compteurs de classes. Attribuer le reste de la hausse physique et répéter avec les JVM lancées par l’IDE. Fixer les budgets sur ces mesures. |
| 10 | Jzedi `9d89beb` enregistre l’activation et remplace les archives Java avec publication atomique. Trois tests natifs d’extensions_ui ont vérifié les anciens reçus, la désactivation, le remplacement et la reprise après interruption. Un test sur deux projets factices retire la confiance à l’un et vérifie que seul son panneau se ferme | Rejouer l’installation, la désactivation et la mise à jour sur deux projets puis mesurer la libération des chargeurs. |
| 11 | Docker affiche les valeurs d’environnement, de ports et de montage issues de l’inspection, puis le journal témoin, se déconnecte et se rouvre dans la même JVM. Le [scénario d’indisponibilité](compatibility/2026-12-10/lot-11/indisponibilite.md) vérifie l’erreur 503 visible dans Services puis la reconnexion dans la même session après rétablissement du moteur simulé | Les [filtres Docker](compatibility/2026-12-10/lot-11/filtres.md) masquent et restaurent le conteneur arrêté, l’image sans tag et la branche Dev Containers du banc. Les boutons Start Container et Stop Container démarrent et arrêtent le conteneur du moteur jetable. La fermeture du flux de journaux à la déconnexion est vérifiée sur la socket de test. La confirmation de suppression ne transmet aucune requête après Non. Oui supprime le conteneur jetable. Le [formulaire de connexion](compatibility/2026-12-10/lot-8/services.md#formulaire-de-connexion-docker) atteint le sémaphore de coroutines après les ajouts du formulaire maître-détail. Le [banc Compose](compatibility/2026-12-10/lot-11/filtres.md#arbre-compose-et-détails-du-conteneur) affiche le projet, le service et le conteneur, puis lit ses détails sur le moteur simulé. Le même parcours de lecture passe avec le [moteur Docker de la VM jetable](compatibility/2026-12-10/lot-11/moteur-jetable.md#arbre-compose-en-lecture-seule). Le [client Compose dans la VM](compatibility/2026-12-10/lot-11/moteur-jetable.md#cycle-du-client-compose-dans-la-vm) crée, recrée, arrête puis retire le conteneur que le plugin inspecte. Le [Dev Container actif](compatibility/2026-12-10/lot-11/moteur-jetable.md#inspection-dun-dev-container-actif) apparaît dans le plugin et son inspection passe sur le moteur jetable. Le paquet 51 affiche les commandes Compose du projet et du service et désactive Start pour le service déjà démarré. Le déploiement depuis le plugin et l’ouverture du projet distant restent à vérifier. Le plugin lit aussi les détails et les journaux depuis le [moteur Linux jetable](compatibility/2026-12-10/lot-11/moteur-jetable.md), qui a exécuté un cycle complet depuis son client. |
| 12 | Kubeconfig fictif, connexion sur loopback, sélection du namespace, détails du pod, lecture puis fermeture de ses onglets de journaux, de manifeste YAML et d’événements du namespace dans Services avec le runtime Ktor épinglé | La réouverture du journal affiche le deuxième événement créé sur K3s. Il reste absent dans la vue laissée ouverte pendant 35 s. Le banc relie [deux contextes simultanés à deux API simulées distinctes](compatibility/2026-12-10/lot-12/deux-contextes.md), avec un namespace propre à chacun. Déconnecter le second conserve la connexion du premier. Le [refus HTTP 403](compatibility/2026-12-10/lot-12/deux-contextes.md#refus-daccès-de-lapi-et-reconnexion) est affiché avant rétablissement de la connexion sur l’API simulée dans la même JVM. Si le faux proxy sort avant d’annoncer un port, le plugin rend de nouveau le bouton de connexion après environ 80 secondes et la tentative suivante passe. La [table Services reçoit le second événement en direct](compatibility/2026-12-10/lot-12/cluster-jetable.md#événements-en-direct-dans-la-table-services) sur l’API simulée et sur K3s jetable. La [comparaison YAML avec le pod simulé puis avec K3s](compatibility/2026-12-10/lot-12/comparaison-yaml.md) vérifie le contexte explicite, l’instantané, le manifeste distant et la conservation du fichier sur disque. Le JAR extrait du build 42 vérifie aussi l’UID attribué par le serveur. Vérifier la mise à jour du journal de l’éditeur et les autres charges. Le [cluster K3s jetable](compatibility/2026-12-10/lot-12/cluster-jetable.md) a exécuté le cycle complet de la ConfigMap et du pod, y compris les journaux et la suppression du namespace, depuis son client. Le plugin a aussi lu les détails et le journal du pod sur ce cluster avec un compte en lecture seule. Les bancs simulé et K3s valident l’annulation et la suppression du pod depuis le plugin. Le [scénario Apply](compatibility/2026-12-10/lot-12/application-yaml.md) vérifie la création et la modification dans le simulateur, puis deux modifications de la même ConfigMap sur K3s. Une seconde variante part de l’objet absent et passe la création puis la modification sur ce cluster avec refus d’un autre nom et nettoyage. Le cycle complet dans K3s jetable part de la ConfigMap absente, la crée, la modifie puis la supprime depuis sa ligne dans Services. Le banc vérifie l’annulation sans requête, l’UID dans la précondition de suppression, le retour 404 et le retrait de la ligne. |
| 13–14 | Fixtures du PSI YAML, du VFS, des événements de projet et de la console. Conversion hors ligne des quatre variantes de [One Dark Theme](compatibility/2026-12-10/lot-14/one-dark.md). Ouverture et bascules vérifiées pour [Key Promoter X et PlantUML](compatibility/2026-12-10/lot-14/fenetres-hors-ligne.md). Le [carnet Translation](compatibility/2026-12-10/lot-14/fenetres-hors-ligne.md#carnet-translation-hors-ligne) initialise sa base SQLite jetable, affiche le tableau et accepte son rafraîchissement hors ligne. CheckStyle ouvre Scan et bascule le filtre des avertissements | Dart Analysis ouvre sa fenêtre et permet de basculer le regroupement et la navigation automatique. Flutter Inspector ouvre l’écran sans application. Les fixtures vérifient la progression modale et asynchrone, l’annulation et la fermeture. Vérifier le rendu du thème dans Jzedi, les statistiques de Key Promoter X, le rendu des diagrammes, l’ajout d’un mot au carnet et les analyses CheckStyle et Dart sur des projets de test. La détection des règles CheckStyle passe dans un projet jetable avec quatre états vérifiés. La sonde reconstruite sur le JAR 53 affiche la violation de la règle locale et valide le cas conforme. Le modèle de projet et le nettoyage à la fermeture restent à intégrer. Les deux racines de même nom restent distinctes dans la JVM partagée. Les fixtures du cache PSI vérifient le partage par projet et l’invalidation sur modification. Le registre de bibliothèques expose les racines locales par projet et invalide ce cache. Deux projets avec le même chemin de fichier conservent chacun leur document PSI. La fixture de comparaison affiche deux instantanés en lecture seule dans la fenêtre du projet qui a demandé la comparaison. Le [rejeu GraphQL](compatibility/2026-12-10/lot-15/rejeu-statique.md#rejeux-ciblés-du-11-décembre) ouvre les deux onglets. La redécouverte dans un projet jetable passe la mise à jour des notifications d’éditeur et conserve l’état d’attente. L’ajout de configuration ouvre le sélecteur de projet et l’annulation passe. La confirmation atteint la création VFS du fichier de configuration. Le rejeu Flutter qui charge Dart affiche les quatre invites de configuration du SDK. Les scénarios avec un vrai SDK et une application restent ouverts. Prendre ensuite un plugin témoin par famille. |
| 15 | [100 archives épinglées vérifiées par empreinte](compatibility/2026-12-10/lot-15/rejeu-statique.md#rejeu-statique-avec-le-pont-du-build-53) avec le pont du build 53, trois lectures de classes partielles | Rejouer les parcours des plugins dans les environnements requis. Garder un classement courant distinct. |
| 16–17 | Paquet local ARM64 build 53 vérifié avec signature ad hoc et licence du pont. Rejeu hors ligne 52 → 53 → 52 après arrêt brutal, avec conservation des réglages et des bases SQLite | Valider l’interface et la signature de distribution. La diffusion externe requiert une nouvelle demande. |

### Comment terminer la campagne des 100

Le registre conserve les motifs du classement initial. Les 57 archives avec déclarations se répartissent en 39 essayées et 18 sans essai Java lors du premier passage. Pour les 19 sans entrée reconnue, commencer par les modules et points d’extension déclaratifs. Pour les 16 hors budget, mesurer la lecture en flux et les plafonds avant toute augmentation. Traiter séparément le thème, l’erreur de lecture et la longueur incohérente. Les cinq entrées écartées par le filtre tarifaire restent visibles, avec essais seulement quand l’accès nécessaire est disponible.

Le [relevé des huit plugins actifs sur le build 45](compatibility/2026-12-10/lot-9/empreintes-services.md#huit-plugins-actifs-sur-macos-arm64--build-45) donne 645,7 Mio d’empreintes physiques additionnées en médiane sur trois passages. Translation rejoint les sept plugins précédents après initialisation et rafraîchissement du carnet. Les trois passages suivants chargent dix plugins dans le banc. La mesure du lancement depuis l’interface reste ouverte.

Le rejeu statique hors ligne préserve le classement figé et vérifie l’empreinte des fichiers disponibles. Il produit son propre rapport. Le premier passage couvre Docker et Kubernetes. Le [rejeu étendu](compatibility/2026-12-10/lot-15/rejeu-statique.md) vérifie les empreintes des 100 archives épinglées. La lecture des classes reste partielle pour trois archives. Les parcours d’exécution restent à démontrer.

```sh
script/audit-marketplace --reference docs/compatibility/2026-12-10 \
  --archive-dir "$archives" --output "$report"
```

Chaque ligne du suivi contient la prochaine vérification. Pour la clôturer, reporter la version de Jzedi et du pont, le build de référence, l’environnement, les fonctionnalités attendues, le résultat et un lien vers un rapport reproductible. Joindre un test ou une capture pour chaque résultat visible. Garder les anciennes preuves quand une version change. Un plugin ne devient complet qu’après validation de toutes les fonctions recensées, y compris les échecs attendus et la réouverture. Un refus justifié clôt l’analyse de la limite et reste compté parmi les blocages.

### Contrôles de livraison dans Jzedi

- **Intégrité de l’éditeur.** Tester édition concurrente, plusieurs fichiers, UTF-16, annulation et rétablissement, fermeture pendant une tâche et récupération après arrêt du worker. Refuser une modification calculée sur une ancienne révision.
- **Rendu et interactions.** Comparer captures de référence et écran Jzedi en clair et sombre, petite et grande fenêtre, clavier seul et souris. Vérifier focus, défilement, infobulles, menus, dialogues, messages d’erreur et accessibilité.
- **Coût réel.** Sur le même Mac et le même projet, relever démarrage, temps jusqu’à interaction, latence, mémoire physique cumulée et résiduelle, CPU au repos et disque. Mesurer aussi Jzedi sans plugin Java. Publier les écarts et fixer les budgets sur ces mesures avant la première candidate. Aucune JVM de plugin au repos avant la première utilisation.
- **Distribution.** Vérifier les droits de redistribution, les licences et notices, les empreintes, la signature et la notarisation du paquet macOS. Tester téléchargement interrompu, paquet invalide, installation hors ligne avec cache, migration des réglages et retour à la version précédente sans perte.
- **Suivi.** Conserver ensemble build, révision du pont, catalogue, rapports, captures et problèmes ouverts. Les contrôles natifs Docker et Kubernetes ainsi que ceux des extensions Zed restent distincts des résultats IntelliJ.

## Détail technique des lots 6 à 9

**Objectif** — Recenser tout ce qu’une version précise d’IntelliJ IDEA ou de WebStorm met à disposition des plugins. Pour chaque dépendance, savoir qui la fournit, dans quelle version, comment la charger et comment vérifier son comportement. Jzedi doit pouvoir expliquer avant installation ce qui fonctionnera, ce qui manque et ce qui reste à tester.

Le [lot 5](#lot-5) laisse 20 erreurs techniques sur 123 actions, 94 sélections inadaptées et 9 retours sans effet observable sur le texte. Dans le [relevé initial](compatibility/2026-12-10/actions.csv), 299 des 472 actions signalaient une classe introuvable. Ces campagnes couvrent des périmètres différents. Le clic Docker Connect, lancé séparément, montre aussi pourquoi il faut suivre les erreurs après le retour de l’interface.

### Lot 6 · inventaire par produit et version

1. **Figer les références.** Commencer par les branches 252 et 262 rencontrées dans les essais. Pour chaque produit disponible, relever édition, numéro de build complet, OS, architecture et runtime Java. Conserver séparément les écarts entre IDEA et WebStorm, y compris les modules absents d’une édition. Marquer toute distribution non examinée.
2. **Inventorier sans exécuter.** Lire les métadonnées produit, les JAR de la plateforme, les modules, les plugins préinstallés, leurs descripteurs et dépendances optionnelles. Inclure les ressources, services Java, bibliothèques natives et composants propres au runtime JetBrains. Distinguer une classe présente sur disque d’une classe accessible depuis le plugin.
3. **Construire le catalogue.** Pour chaque fournisseur, enregistrer origine, version, empreinte SHA-256, licence, droit de redistribution vérifié ou en attente, dépendances transitives et symboles exposés. Indexer aussi les signatures de méthodes et champs. Signaler les doublons, les versions inconnues et les classes regroupées dans un même JAR.
4. **Croiser avec les 100 archives.** Lire les descripteurs et les références du bytecode, puis compléter par les diagnostics réels, y compris réflexion et tâches asynchrones. Classer les lacunes par nombre de plugins distincts touchés et par parcours bloqué. Une référence statique seule ne prouve pas qu’une fonctionnalité est indispensable.

**Livrables** — Un manifeste reproductible par build, un rapport des différences entre produits et une matrice plugin × dépendance. Chaque artefact observé doit avoir un statut explicite, y compris « inconnu » ou « non redistribuable ». Vérifier que deux lectures de la même distribution produisent le même manifeste. Publier les métadonnées autorisées uniquement.

### Lot 7 · résolution commune aux actions et aux fenêtres

Aujourd’hui, `src/bridge.rs` connaît huit JAR facultatifs vérifiés par empreinte, dont Kotlin, les coroutines et Guava. Les actions utilisent un chemin de classes assemblé au lancement. `WindowPool` crée un chargeur par fenêtre. Faire produire à Rust un même plan de chargement pour le Marketplace, les actions et les fenêtres, puis en vérifier l’application côté Java.

| Besoin observé | Fournisseur à rechercher | Preuve attendue |
|---|---|---|
| Jackson, Gson, SnakeYAML | Bibliothèque tierce compatible déjà fournie par le plugin ou issue du catalogue approuvé | Lire et réécrire un document, puis rejouer le parcours qui réclamait la classe |
| Kotlin, coroutines, types partagés du pont | Socle commun versionné | Même identité de type entre hôte et plugin, retour sur Swing et annulation à la fermeture |
| YAML PSI, Dart, Maven | Module ou plugin dépendant déclaré, avec ses services | Résoudre un fichier du projet et vérifier les opérations utilisées par le plugin |
| Settings, notifications, actions, progression | API IntelliJ reliée à un service Jzedi | Vérifier affichage, validation, annulation et effet réel |
| Composant natif ou API spécifique au runtime JetBrains | Fournisseur compatible avec la plateforme ou fonctionnalité indisponible | Diagnostic précis sur Mac Intel et Apple Silicon, sans charger de binaire incompatible |

- Résoudre les dépendances obligatoires et optionnelles, les modules et leurs versions. Détecter cycles, conflits et fournisseurs absents. Désactiver uniquement les contributions qui dépendent d’un module facultatif manquant.
- Garder les types du pont communs. Donner à chaque plugin son propre chargeur et l’accès aux dépendances déclarées. Préserver ses bibliothèques privées compatibles, le chargeur de contexte et les ressources de `ServiceLoader`. Séparer l’état des projets et des fenêtres. Un chargeur Java ne remplace pas l’isolation d’un processus.
- Verrouiller le résultat par empreinte du plugin, profil produit, version du pont et plateforme. Réutiliser les fichiers identiques sur disque. Installer les éléments nécessaires à la demande depuis des sources approuvées, avec vérification avant activation, mode hors ligne, mise à jour atomique et retour à la version précédente. Ne jamais télécharger un JAR arbitraire à partir d’un nom de classe.
- Tester deux plugins exigeant des versions incompatibles de la même bibliothèque, deux fenêtres du même plugin et deux projets. Vérifier le retrait pendant une session, le redémarrage hors ligne, les empreintes invalides et le retour arrière.

**Premier parcours vertical** — Jackson. Identifier les versions compatibles de `jackson-core`, `jackson-annotations` et `jackson-databind`, puis les éventuels modules supplémentaires réellement demandés. Vérifier la sérialisation avec un plugin de test indépendant. Rejouer Connect sur un serveur simulé autorisé, attendre la fin de la tâche, contrôler la requête reçue, l’état affiché puis la déconnexion. Tester aussi le refus et le délai dépassé. Aucun traitement spécifique à Docker dans le résolveur.

### Lot 8 · services et interface de la plateforme

| Chantier parallèle | Première validation de bout en bout |
|---|---|
| Paramètres et formulaires Swing | Ouvrir un `Configurable` via `ShowSettingsUtil`, modifier un champ, annuler, appliquer puis rouvrir. Vérifier la persistance et l’isolation entre projets. |
| Documents, fichiers et PSI | Fournir un véritable modèle YAML avec plages de texte, erreurs et invalidation après édition. Tester plusieurs documents, l’annulation et la sauvegarde via Jzedi. Un parseur YAML seul ne fournit pas `YAMLFile`. |
| Services et tâches | Suivre les événements, la sélection, la progression, les erreurs différées et l’annulation. Fermer puis rouvrir sans abonnements en double ni tâche orpheline. |
| Extensions et rendu | Relier menus, raccourcis, icônes, thèmes, traductions, arbres et barres d’outils aux contributions déclarées. Vérifier clavier, focus, états désactivés et rendu dans Jzedi. |
| Autres API | Prioriser indexation, VFS, exécution, VCS et notifications selon la matrice. Identifier séparément la télémétrie facultative, sans émettre de données ni simuler un succès métier. |

### Lot 9 · installation, performances et mises à jour

- **Marketplace.** Afficher par fonctionnalité les dépendances trouvées, la taille supplémentaire, les incompatibilités et les essais réalisés. Distinguer « résolu », « chargé », « affiché » et « parcours validé ». Conserver le premier symbole manquant, le fournisseur attendu et la version réellement chargée dans un diagnostic exportable.
- **Mémoire.** Mesurer Jzedi seul, puis avec JVM et avec 1, 5 et 10 plugins compatibles. Relever temps de démarrage, première ouverture, mémoire physique combinée, tas, mémoire hors tas et espace disque. Répéter trois fois à froid et dix cycles de fermeture. Comparer à configuration identique avant d’accepter une régression. Le plafond de 48 Mio du tas ne mesure pas la consommation totale.
- **Livraison.** À chaque changement du pont, du catalogue, de Zed ou du build JetBrains de référence, comparer les manifestes et rejouer le classement figé. Ajouter des sélections réalistes pour les 94 actions bloquées par le contexte. Tester les extensions Zed, la mise à jour et le retour arrière sur Mac. Garder les scénarios Docker et Kubernetes isolés des environnements de travail.

**Ordre de démarrage** — L’inventaire et le diagnostic asynchrone peuvent avancer en parallèle avec les formulaires et le PSI YAML. Valider Jackson sur le résolveur commun avant d’étendre le catalogue par familles. Un parcours est acquis uniquement lorsque l’effet attendu est vérifié dans Jzedi.

Références JetBrains sur les [dépendances de plugins](https://plugins.jetbrains.com/docs/intellij/plugin-dependencies.html), les [chargeurs de classes](https://plugins.jetbrains.com/docs/intellij/plugin-class-loaders.html) et les [dépendances de plateforme et plugins intégrés](https://plugins.jetbrains.com/docs/intellij/intellij-platform-gradle-plugin-dependencies-extension.html).

## Point de départ du 10 décembre 2026

[Classement figé](compatibility/2026-12-10/snapshot.json) · [100 archives](compatibility/2026-12-10/plugins.csv) · [472 actions](compatibility/2026-12-10/actions.csv) · [23 fenêtres](compatibility/2026-12-10/windows.csv)

PotPourri 321a000 et Jzedi b21cfe3. Sur 100 archives, 57 déclarent des contributions, 52 passent la préparation des bibliothèques et 39 ont un essai Java. Les 32 modifications de texte proviennent de StringManipulation. Seule la vue Services de Docker renvoie des contrôles. Aucun parcours complet validé.

OpenJ9 25 avec 48 Mio de tas maximum. Sur trois passages des fenêtres, l’empreinte physique médiane de la JVM mesurée avec vmmap passe de 17,4 à 50,0 Mio, avec un pic médian de 54,1 Mio. Les actions tournent en JVM isolée sur un document synthétique. Le réseau et les commandes externes sont désactivés.

## Lot 1 · travaux parallèles

| Session | Travail | Critère de sortie |
|---|---|---|
| Archives Rust | Extraire les JAR en flux, borner la taille unitaire, le cumul et le nombre de fichiers | Tester un JAR de 85,2 Mio, les dépassements et le nettoyage. Vérifier séparément les lecteurs du store et des fenêtres. |
| Actions | ToggleAction, état sélectionné, actualisation, changement d’état | Deux bascules restaurent l’état initial. Vérifier les présentations indépendantes et les actions désactivées. |
| Swing | JBLabel et SimpleToolWindowPanel | Vérifier le remplacement du contenu et de la barre d’outils, puis les six fenêtres Flutter et Dart Analysis. |
| VCS | AbstractVcs et contexte projet | Vérifier l’identité par projet et les appels utilisables sur données synthétiques, sans lancer de commande externe. |
| Intégration | Métadonnées ToolWindow et comparaison du benchmark | Tester les titres dynamiques, l’aide et l’isolation des fenêtres. Rejouer les mêmes classes et relever le prochain blocage. |

## Lot 2 · après intégration du lot 1

1. **Archives et dépendances.** Aligner les budgets entre catalogue, extraction, actions et fenêtres. Tester une installation depuis une archive intacte, puis retrait et mise à jour. Signaler chaque dépendance manquante. Préserver les contrôles de taille et les restrictions de distribution.
2. **Interface.** Relier les titres de la JVM aux boutons de Jzedi. Traiter les listes, arbres, zones de texte et onglets d’après les erreurs restantes. Vérifier la sélection, le focus, les clics, la fermeture puis la réouverture.
3. **Éditeur et PSI.** Tester fichier vide, curseur seul, sélection multiple et caractères hors BMP. Comparer les résultats attendus, l’annulation et la restauration. Distinguer une action indisponible d’une API absente.
4. **Services et cycle de vie.** Vérifier les services par projet, les tâches asynchrones, la libération des chargeurs et l’arrêt des tâches à la fermeture. Tester deux projets simultanés.

## Lot 3 · validation dans Jzedi

- Docker et Kubernetes servent de scénarios de validation. Passer par les extensions génériques du store et de Services. Vérifier l’affichage, la sélection, le détail, les journaux et le rafraîchissement sur des environnements de test dédiés, en lecture seule.
- Mesurer Jzedi seul, JVM seule et ensemble sur le même projet. Faire trois démarrages à froid et dix cycles d’ouverture et fermeture. Relever médiane, pic et mémoire résiduelle. Documenter les écarts avec le nombre de fenêtres effectivement ouvertes.
- Vérifier le paquet macOS, la mise à jour de PotPourri dans Jzedi et la non-régression des extensions Zed avant diffusion.

## Règles de comparaison

Conserver le classement, les versions et les empreintes des archives. Comparer les essais par identifiant de plugin et classe ou fenêtre, jamais par le seul nombre de succès. Présenter les nouveaux essais séparément. Une erreur qui change indique un nouveau diagnostic. Une réponse de la JVM ne valide ni le rendu dans Jzedi ni le comportement métier. Ne déclarer un parcours validé qu’avec son résultat attendu et une preuve reproductible.

## Contrôle du lot 1

La préparation des JAR est commune aux actions et aux fenêtres. Elle écrit dans un dossier temporaire, avec 128 Mio par bibliothèque, 256 Mio cumulés et 128 bibliothèques au maximum, dépendances comprises pour les fenêtres. Le filtre du catalogue et le lecteur de contributions restent distincts. Les 57 archives de la campagne Java ont été vérifiées par SHA-256. Les 43 autres conservent leur classement initial sans nouvel essai.

Le pont prend désormais en charge les états de ToggleAction, les titres et identifiants d’aide des fenêtres, JBLabel, SimpleToolWindowPanel et des associations VCS en mémoire. Les styles Swing, le défilement et les opérations sur des dépôts réels restent à valider.

La vue Services de Kubernetes renvoie les lignes « Refresh » et « Kubernetes ». Docker conserve ses contrôles. Aucun serveur n’a été interrogé. Les six fenêtres Flutter dépassent les premiers appels Swing, puis rencontrent notamment DartSdk, Task.Backgroundable et PluginManagerCore. Pull Requests atteint ActionUtil et Endpoints atteint EndpointsProjectModel.

### Vérification locale

Depuis la racine du dépôt, exécuter `script/test`, puis `script/test-service-scopes <répertoire-Kotlin> <java.jar>` avec le pont compilé. Pour examiner les déclarations sans exécuter les plugins, utiliser `cargo run --locked --example window_inventory -- <archive>`. Pour comparer les deux jeux de mesures enregistrés, exécuter la commande suivante.

```sh
script/compare-plugin-runs docs/compatibility/2026-12-10 docs/compatibility/2026-12-10/lot-1
```

Le comparateur utilise l’identifiant Marketplace, la mise à jour, le SHA-256, le type d’essai et le nom de classe ou de fenêtre. Il compare les observations enregistrées sans lancer de code tiers.

### Résultats du premier passage intégré

[Archives rejouées](compatibility/2026-12-10/lot-1/plugins.csv) · [Actions](compatibility/2026-12-10/lot-1/actions.csv) · [Fenêtres](compatibility/2026-12-10/lot-1/windows.csv) · [Écarts](compatibility/2026-12-10/lot-1/changes.csv)

| Mesure | Référence | Lot 1 |
|---|---:|---:|
| Archives avec bibliothèques préparées | 52 | 56 |
| Plugins avec au moins un essai Java | 39 | 43 |
| Actions essayées | 472 | 501 |
| Modifications de texte | 32 | 31 |
| Fenêtres renvoyant des contrôles | 1 sur 23 | 2 sur 27 |
| Empreinte finale médiane de la JVM partagée | 50,0 Mio | 51,5 Mio |
| Pic médian sur trois passages | 54,1 Mio | 55,6 Mio |

Quatre actions PlantUML passent d’une erreur à une réponse sans effet sur le texte. Leur état dans l’interface reste à vérifier. Les 29 nouvelles actions échouent. La seule modification de texte perdue est ShuffleLinesAction. Sur 12 répétitions supplémentaires, cette permutation aléatoire modifie le document 8 fois et conserve le texte 4 fois. Les deux lignes identiques rendent le décompte variable.

Les 501 actions produisent 378 erreurs, 83 réponses sans effet observable, 31 modifications, 7 annulations, une réponse de sélection et une demande de panneau. Les 27 fenêtres donnent les mêmes statuts en mode isolé et partagé. Les 25 fenêtres en erreur restent ouvertes au diagnostic. Terraform and HCL dépasse toujours la limite unitaire avec une bibliothèque de 305 121 868 octets.

Validation locale du pont avec les 54 tests de la suite standard et les tests Java ciblés. Les essais Marketplace ont utilisé le protocole Java en environnement isolé. L’intégration graphique dans la distribution macOS reste à effectuer.

## Lot 2 · modules, contexte et contrôles Swing

[Archives et versions](compatibility/2026-12-10/lot-2/plugins.csv) · [Actions](compatibility/2026-12-10/lot-2/actions.csv) · [Fenêtres](compatibility/2026-12-10/lot-2/windows.csv) · [Écarts avec le lot 1](compatibility/2026-12-10/lot-2/changes.csv)

Les quatre sessions ont partagé leurs contrats de données et leurs résultats. Le test croisé vérifie que le promoteur et l’action lisent la même clé de composant dans un contexte synthétique. Le test éditeur vérifie séparément les clés effectivement disponibles. Les clés d’interface sans producteur restent nulles.

- Les déclarations locales des modules XML sont lues en complément du descripteur principal. Le lecteur déduplique les identifiants et exclut les modules exigeant le frontend distant. La présence d’une classe ne garantit pas la résolution de ses dépendances.
- Le pont expose ActionPromoter, DumbAwareToggleAction, PlatformDataKeys, PlatformCoreDataKeys et l’accès Kotlin à DataKey. Le test des promoteurs ne valide pas le routage des raccourcis dans Jzedi.
- JBList, JBTextArea et Tree utilisent les modèles Swing. La fenêtre de test couvre la sélection, le dépliage et le rejet d’un clic périmé. Les lignes interactives utilisent les boutons du protocole existant. Les zones de texte modifiables et le déplacement visuel des fenêtres ne sont pas validés. La position demandée par un plugin est conservée dans son hôte Java.

### Résultats du 10 décembre 2026

Les 57 archives de la campagne Java ont été revérifiées par empreinte. Les 43 autres n’ont pas été rejouées. Sur 56 plugins sollicités, 1 056 classes d’actions sont testées contre 501 auparavant. Les 555 nouveaux essais donnent 547 erreurs et 8 réponses sans effet observable. Sur les 501 essais communs, quatre erreurs deviennent des réponses sans effet et les autres statuts sont conservés.

Le total comprend 921 erreurs ou indisponibilités, 95 réponses sans effet sur le texte, 31 modifications, 7 annulations, une réponse de sélection et une demande de panneau. Les résultats incluent la reprise ciblée des 71 actions arrêtées sur DataKey.Companion après correction. Cinq reviennent sans effet et 66 rencontrent une autre erreur. Les autres essais et la mémoire correspondent au passage précédant ce dernier correctif.

Les 27 fenêtres donnent les mêmes statuts en JVM isolée et partagée. Seules les vues Services de Docker et Kubernetes renvoient des contrôles. Sur trois passages, les empreintes physiques finales de la JVM sont 54,7, 52,4 et 56,8 Mio, pour un pic médian de 58,8 Mio. La mesure porte sur le processus Java pendant des tests concurrents, hors IDE. Aucune connexion externe.

### Prochains travaux issus des mesures

1. Vérifier ServiceViewActionUtils dans un contexte de sélection Services. Sur 61 actions Docker, 60 échouent, dont 30 sur cette classe, et une revient sans effet.
2. Traiter ArrayUtil et LightVirtualFile. Les 62 actions Kubernetes échouent sur le document de test, dont 26 sur ArrayUtil et 10 sur LightVirtualFile.
3. Vérifier JBSplitter, NamedScopesHolder, Alarm et les constructeurs de fenêtres avec injection de dépendances. Comparer les erreurs de Key Promoter X, CheckStyle, PlantUML et Dart Analysis.
4. Rejouer les fenêtres dans la distribution macOS et contrôler les interactions avec des services de test dédiés.

Pour reproduire la comparaison des résultats enregistrés, lancer `script/compare-plugin-runs docs/compatibility/2026-12-10/lot-1 docs/compatibility/2026-12-10/lot-2`.

## Lot 3 · sélection de services et actions Docker et Kubernetes

[Comparaison des 123 actions avec le lot 2](compatibility/2026-12-10/lot-3/actions.csv) · [Fenêtres isolées et partagées](compatibility/2026-12-10/lot-3/windows.csv)

Le pont Java lit les groupes d’actions des modules déclarés, en complément du descripteur principal. La barre d’actions du descripteur reçoit la sélection métier, les contributeurs, le projet, la fenêtre et les données du fournisseur. Le test synthétique sélectionne deux services, rejette les clics obsolètes et vérifie que les détails restent lisibles quand la barre échoue. La gestion des actions distantes se limite aux métadonnées. Les fichiers virtuels légers restent en mémoire, sans notification VFS.

Les essais reprennent les versions et empreintes des rangs 9 et 25 du lot 2. Le document fictif reste identique. Pour être comparables, les réponses indisponibles pour la sélection restent marquées comme erreurs dans le CSV.

| Diagnostic sur les 123 classes | Lot 2 | Lot 3 |
|---|---:|---:|
| Classe introuvable | 100 | 24 |
| Méthode introuvable | 17 | 6 |
| Action indisponible pour la sélection | 2 | 86 |
| Autre erreur | 3 | 3 |
| Retour sans effet observable | 1 | 4 |

Docker comporte 47 indisponibilités, 13 autres erreurs et un retour sans effet. Kubernetes comporte 39 indisponibilités, 20 autres erreurs et trois retours sans effet. Aucun succès métier ne peut être déduit du document fictif.

Les deux fenêtres renvoient des contrôles en JVM isolée et partagée. Dans un essai de navigation distinct sans réseau, la sélection, le dépliage et le rafraîchissement des racines Docker, Docker Registries et Kubernetes aboutissent à des listes vides. Aucun bouton métier supplémentaire observé à la racine Docker. Le contributeur de suggestions Kubernetes intégré à Docker reste bloqué sur PluginManager. Aucune connexion au moteur ni au cluster.

Prochaine étape, fournir le registre des plugins chargés à chaque fenêtre, puis tester une sélection de conteneur et de ressource Kubernetes dans des environnements dédiés en lecture seule. Distinguer les commandes indisponibles faute de sélection de celles qui échouent à l’exécution.

## Lot 4 · registre des plugins et configuration de session

[Comparaison des 123 actions avec le lot 3](compatibility/2026-12-10/lot-4/actions.csv) · [Fenêtres en JVM isolée et partagée](compatibility/2026-12-10/lot-4/windows.csv)

Le registre expose les descripteurs des plugins montés sur le chemin de classes du travailleur. Il ne consulte pas les installations du Mac. Deux chargeurs d’une JVM partagée conservent des inventaires indépendants. Les actions isolées reçoivent désormais les déclarations d’extensions et de services avant l’initialisation de leur classe. Les types de serveurs sont résolus à la demande. Les libellés de barre d’outils utilisent aussi les fichiers de messages des modules.

| Essais sur le même document | Docker | Kubernetes |
|---|---:|---:|
| Actions testées | 61 | 62 |
| Indisponibles pour la sélection | 50 | 41 |
| Autres erreurs | 5 | 18 |
| Retour sans effet sur le texte | 6 | 3 |

Les trois actions de filtre Docker atteignent maintenant leur registre backend. Cinq erreurs Docker deviennent des retours sans modification observable. Ce test n’évalue pas l’effet des filtres sur les conteneurs.

### Navigation avec les archives du Marketplace

Les quatre branches Docker, Docker Registries, suggestion Kubernetes et Kubernetes supportent la sélection, le dépliage et le rafraîchissement sans erreur dans le banc isolé. Le plugin Docker ajoute une configuration temporaire, la conserve au rafraîchissement puis la retire. La sélection du serveur produit trois commandes actives (Connect, Edit Configuration et Delete Connections) et une commande inactive (Pull Image…). Les libellés ont été vérifiés dans la sortie du pont. Aucune commande de connexion ou de suppression du plugin n’a été déclenchée.

Les tests distincts du client natif Jzedi utilisent des serveurs HTTP locaux simulés. Ils vérifient les opérations Docker de démarrage, redémarrage, arrêt et rafraîchissement ainsi que les contextes, espaces de noms, charges de travail et journaux Kubernetes. Aucun accès du plugin au moteur Docker du Mac ni au cluster de staging. Les étapes suivantes sont la validation graphique dans Jzedi, les actions sur une ressource de test et le traitement des API PSI manquantes.

<a id="lot-5"></a>

## Lot 5 · documents, coroutines et événements de Services

Le pont associe le fichier virtuel au document et au PSI du même projet. Les actions de création par modèle peuvent vérifier la sélection. La création effective reste à raccorder à Jzedi. La sauvegarde refuse explicitement les modifications en mémoire quand aucune écriture disque n’est disponible. Les coroutines peuvent reprendre sur le thread Swing et attendre les résultats de tâches. Les événements de Services transportent le type, la cible, le contributeur et le parent éventuel.

### Mesure du 10 décembre 2026

Les [123 actions](compatibility/2026-12-10/lot-5/actions.csv) sont appariées par rang et classe au lot 4. Les deux [fenêtres Services](compatibility/2026-12-10/lot-5/windows.csv) produisent un arbre dans le pont, en processus séparés et en processus partagé. Le rendu graphique dans Jzedi reste à vérifier.

| Même sélection de texte | Docker | Kubernetes |
|---|---:|---:|
| Actions testées | 61 | 62 |
| Indisponibles pour la sélection | 52 | 42 |
| Autres erreurs | 3 | 17 |
| Retour sans effet sur le texte | 6 | 3 |

Les erreurs techniques passent de 23 à 20. Les actions de création Dockerfile, Compose et Kubernetes atteignent désormais le contrôle de sélection. Aucun succès fonctionnel supplémentaire n’est établi. Quatre parcours attendent encore le PSI YAML, dont Apply, Compare et Delete.

### Clics du plugin Docker en environnement isolé

Sur une configuration éphémère, Connect renvoie immédiatement un arbre puis échoue en arrière-plan sur Jackson ObjectMapper. Edit Configuration attend ShowSettingsUtil. Les essais bloquent les accès au moteur du Mac et au cluster. Le prochain essai devra vérifier les erreurs asynchrones après chaque clic, charger les dépendances Jackson compatibles et tester une ressource YAML isolée avant toute opération réelle.

## Premier bilan des lots 6 et 7 · 10 décembre 2026

### Inventaire et correspondances

Deux lectures locales de WebStorm 2025.3.1.1 pour macOS ARM64 (WS-253.29346.242) donnent le même manifeste, empreinte SHA-256 `225e77f7158f8ceb8b1db3b42ab466a338f859a92dcef519e33b81b98e076060`. Sur 743 JAR, 458 se trouvent sous plugins et 285 ailleurs. On compte 740 empreintes distinctes. Les branches 252 et 262 et les distributions IDEA restent à inventorier.

Dans le [relevé initial](compatibility/2026-12-10/actions.csv), 299 actions ont signalé 102 classes distinctes introuvables. La [matrice WebStorm](compatibility/2026-12-10/lot-6/webstorm-253.csv) retrouve 98 classes dans les archives, associées à 269 de ces actions. Trois classes ont plusieurs fournisseurs possibles. L’outil vérifie les empreintes et cherche les entrées de classes ordinaires à la racine des JAR. Il ne résout pas les variantes multi-release, la visibilité entre modules, les signatures ni la redistribution.

Pour reproduire la mesure depuis la racine du dépôt, définir WEBSTORM_APP sur le paquet macOS installé.

```sh
script/inventory-intellij "$WEBSTORM_APP" --output manifest.json
script/map-intellij-classes "$WEBSTORM_APP/Contents" manifest.json docs/compatibility/2026-12-10/actions.csv > providers.csv
python3 tests/test_inventory_intellij.py
python3 tests/test_map_intellij_classes.py
```

Le mode `--members` vérifie maintenant les signatures JVM effectivement déclarées dans les JAR du manifeste, avec leurs indicateurs d’accès. Le CSV d’entrée contient les colonnes `class,kind,name,descriptor`. Le résultat distingue une déclaration exacte, une classe sans cette déclaration et une classe absente. Le mode `--member-ancestors` relève les déclarations exactes dans les superclasses et interfaces, avec l’origine et les indicateurs d’accès. Le test vérifie l’interface et la superclasse réparties dans des JAR distincts, un membre privé, un constructeur et une ascendance incomplète. La sélection du membre applicable par la JVM, les variantes multi-release et la visibilité entre chargeurs restent ouvertes.

```sh
script/map-intellij-classes "$WEBSTORM_APP/Contents" manifest.json requests.csv --members > members.csv
```

### Dépendances et événements asynchrones

Le [catalogue](../src/bridge/runtime.tsv) alimente désormais l’installateur macOS, les actions et les fenêtres. Il contient huit bibliothèques de base, trois bibliothèques indépendantes et la famille Jackson. Les bibliothèques de repli suivent celles du plugin. Jackson est facultatif et ses trois fichiers doivent être présents ensemble. Deux chargeurs séparés ont chacun lu et réécrit du JSON avec la même version. Le cas de deux versions incompatibles et celui d’une famille partiellement embarquée dans un plugin restent à valider.

Sur le vrai plugin Docker en environnement isolé, Connect dépasse ObjectMapper, puis BooleanUtils après ajout de Commons Lang. Le premier échec asynchrone associé au chargeur apparaît au rafraîchissement suivant dans la fenêtre concernée. Le blocage observé est désormais `com.sun.jna.LastErrorException`. Avant de proposer JNA, valider son composant natif, son architecture et ses conditions d’exécution dans un banc dédié. Edit Configuration attend toujours ShowSettingsUtil. Aucune connexion au moteur du Mac ni au cluster.

Les [123 actions](compatibility/2026-12-10/lot-6/actions.csv) conservent leurs diagnostics du lot 5, dont 20 erreurs techniques. Les deux [fenêtres](compatibility/2026-12-10/lot-6/windows.csv) produisent leurs arbres en JVM partagée et isolée. Le clic Connect constitue un essai séparé. Le chargement à la demande par analyse des besoins et la validation graphique restent à faire.

## Lot 7 · premier parcours de connexion Docker, 10 décembre 2026

Le [test Docker sur Mac](../script/test-docker-plugin-mac) utilise l’archive Marketplace 262.13037.25 épinglée par empreinte. Il copie OpenJ9 et les bibliothèques vérifiées dans un dossier temporaire. Le worker isolé peut joindre uniquement la socket Unix du moteur simulé. Le plugin demande la version, les conteneurs et leurs détails. Le test vérifie l’état Connected, le nœud fixture-app sous Containers, la commande Disconnect, l’état Disconnected, la disparition du nœud et le retrait de la configuration de session.

Cette preuve concerne l’arbre transmis par le pont. Le test ne valide ni le rendu GPUI, ni les journaux, ni un moteur de travail. Le flux d’événements simulé renvoie 503. Le plugin signale encore l’absence de ContentManagerImpl pendant le parcours. Edit Configuration attend MasterDetailsComponent. Le pont sait ouvrir un formulaire simple, appliquer, corriger une erreur et annuler. Il refuse l’application quand des champs ne sont pas représentables. La reprise synchrone d’un appel qui attend le résultat du dialogue reste à traiter.

### Rejouer le test

Sur macOS Apple Silicon, fournir l’archive ZIP épinglée, l’exécutable window_inventory construit par Cargo, le host.jar du pont, le dossier des 17 JAR du catalogue et le dossier Home d’OpenJ9 25. Le test ne télécharge rien. Son processus dédié utilise JNA indépendamment du réglage de l’IDE.

```sh
cargo build --locked --example window_inventory
script/test-docker-plugin-mac "$DOCKER_PLUGIN_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" --scenario connection
```

JNA 5.19.1 reste facultative. L’installateur standard l’exclut. L’option `--jna-only` installe ses deux JAR. La variable `POTPOURRI_ENABLE_JNA=1` au lancement active leur mise à disposition pour les plugins de ce processus. JNA permet d’exécuter du code natif. Réserver cette option aux archives de confiance. La présence d’une JVM séparée ne constitue pas un bac à sable. Le test dédié a vérifié la taille des pointeurs avec OpenJ9 et Temurin 25 sur ARM64. Le binaire Intel n’a pas été exécuté.

### Résultats comparables

Les [123 actions](compatibility/2026-12-10/lot-7/actions.csv) ont été rejouées sur le même texte, hors ligne et sans JNA. On relève 95 refus de sélection, 19 erreurs techniques et 9 retours sans effet sur le texte. SyncComposeFileWithServiceView atteint le contrôle de sélection. Les [deux fenêtres](compatibility/2026-12-10/lot-7/windows.csv) produisent leurs arbres. Le PSI YAML expose les documents et valeurs de premier niveau à partir des nœuds transmis par l’éditeur. Il reste à réanalyser après modification, valider les actions sur de vrais manifestes et tester un cluster jetable.
