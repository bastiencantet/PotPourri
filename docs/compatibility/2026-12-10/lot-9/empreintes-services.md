# Empreintes du banc Services sur macOS ARM64

Trois passages utilisent un nouveau profil hors ligne de Jzedi `9d89beb`. Le relevé commence une seconde après le journal de démarrage et la création de la base globale. Le banc ouvre ensuite le journal Docker et le pod Kubernetes avant de relever chaque processus avec `ps` et `vmmap -summary`. Docker 262.13037.25 utilise la socket Unix simulée. Kubernetes 252.28539.170 utilise le serveur HTTP jetable sur loopback et le faux `kubectl`. Les deux JVM OpenJ9 25 disposent chacune d’un tas de 48 Mio. Les tests de parcours se terminent après les mesures.

| Processus vivants | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| Jzedi | 271,25 Mio | 172,8 Mio | 30,9–172,9 Mio |
| Jzedi et la JVM Docker | 409,18 Mio | 272,2 Mio | 272,2–287,2 Mio |
| Jzedi et les deux JVM | 502,92 Mio | 360,5 Mio | 360,2–362,0 Mio |

Le [relevé par processus](empreintes-services.csv) additionne les valeurs des outils système. Les JVM sont pilotées par le banc, séparément de Jzedi. La somme peut compter plusieurs fois des pages partagées. Le relevé couvre des parcours simultanés avec deux plugins. Les mesures d’une JVM gérée par l’IDE, de cinq et dix plugins hétérogènes, du tas et des cycles de fermeture restent ouvertes.


## Trois plugins actifs avec le build 28

Trois nouveaux profils ont lancé Jzedi `e384bd16fe` avec PotPourri `91e5a76`. Les workers confinés utilisent le pont extrait du binaire. Les points de mesure successifs sont le journal Docker visible sur la socket simulée, le pod Kubernetes visible sur l’API simulée et le bouton de mise en veille de Key Promoter X coché. Le banc a ensuite laissé les trois scénarios achever leurs vérifications.

| Processus vivants | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| Jzedi | 269,53 Mio | 172,4 Mio | 41,1–172,4 Mio |
| Jzedi et la JVM Docker | 409,59 Mio | 272,8 Mio | 272,7–294,5 Mio |
| Jzedi, Docker et Kubernetes | 515,63 Mio | 361,9 Mio | 361,3–383,6 Mio |
| Jzedi, Docker, Kubernetes et Key Promoter X | 547,89 Mio | 403,8 Mio | 403,5–425,5 Mio |

Le [relevé détaillé](empreintes-services-build28.csv) comporte 12 points. Les mesures portent sur des JVM pilotées par le banc. Les valeurs au démarrage montrent l’effet du moment où la fenêtre graphique finit de se charger. Les mesures à cinq et dix plugins restent à effectuer.


## Tas OpenJ9 avec le build 29

Le banc a refait trois passages avec Jzedi `ed4ac2ba68` et PotPourri `9093ca1`. Une fois les trois parcours témoins actifs, chaque JVM reçoit `SIGQUIT`. OpenJ9 produit un diagnostic Java local dans le profil jetable grâce à `-Xdump:java:events=user,file=...`. Les champs `1STHEAPINUSE` et `1STHEAPTOTAL` fournissent les octets du tas utilisé et engagé. Les neuf valeurs brutes sont conservées dans le [relevé du tas](heap-build29.csv).

| Plugin actif | Tas utilisé médian | Tas engagé médian |
|---|---:|---:|
| Docker | 28,65 Mio | 35,31 Mio |
| Kubernetes | 16,98 Mio | 19,12 Mio |
| Key Promoter X | 5,96 Mio | 9,12 Mio |

Les relevés sont des instantanés au point d’interaction prévu. L’attribution de la mémoire native et les cycles de fermeture restent à mesurer.


## Quatre plugins actifs avec le build 31

Le banc ajoute PlantUML, avec le menu de réglages ouvert, après le journal de Docker, la vue du pod Kubernetes et le bouton de mise en veille de Key Promoter X. Le test PlantUML effectue ensuite sa bascule de réglage et les quatre parcours se terminent. Trois profils vierges lancent Jzedi `57473c0a51` avec le pont Java embarqué de PotPourri `421dfaa`. Les quatre JVM sont pilotées séparément par le banc.

| Plugins actifs | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| 0 | 284,61 Mio | 172,2 Mio | 43,1–172,5 Mio |
| 1 | 450,15 Mio | 273,0 Mio | 272,3–297,2 Mio |
| 2 | 587,43 Mio | 361,3 Mio | 361,1–384,7 Mio |
| 3 | 639,47 Mio | 404,6 Mio | 403,8–426,7 Mio |
| 4 | 683,83 Mio | 454,7 Mio | 452,7–477,7 Mio |

Les [15 relevés de processus](empreintes-services-build31.csv) couvrent les étapes de démarrage et d’ouverture. Les [12 relevés du tas](heap-build31.csv) sont pris au dernier point, avec les quatre fenêtres actives. Les médianes de tas utilisé sont de 28,90 Mio pour Docker, 17,02 Mio pour Kubernetes, 6,46 Mio pour Key Promoter X et 8,23 Mio pour PlantUML.


## Cinq plugins actifs et fermetures avec le build 33

Le banc lance Jzedi `1ddcec595d` sur trois profils vierges. Les cinq JVM confinées utilisent le pont extrait du paquet build 33, issu de PotPourri `50bd919`. Les mêmes quatre parcours servent de repères. Le cinquième worker ouvre l’onglet Scan de CheckStyle et désactive **Display Warnings** avant le relevé. Tous les parcours reprennent après le relevé et terminent leurs vérifications. Le test CheckStyle porte sur la fenêtre et le filtre, et l’analyse de fichiers reste ouverte.

| Plugins actifs | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| 0 | 282,55 Mio | 171,6 Mio | 44,0–171,7 Mio |
| 1 | 449,99 Mio | 272,0 Mio | 271,9–275,0 Mio |
| 2 | 587,73 Mio | 360,8 Mio | 360,6–360,9 Mio |
| 3 | 633,81 Mio | 404,5 Mio | 403,3–405,5 Mio |
| 4 | 709,49 Mio | 453,4 Mio | 452,9–454,3 Mio |
| 5 | 753,94 Mio | 509,1 Mio | 507,0–509,7 Mio |

Le [relevé détaillé](empreintes-services-build33.csv) compte dix-huit points. Le [relevé du tas](heap-build33.csv) donne des médianes de 29,80 Mio pour Docker, 16,39 Mio pour Kubernetes, 6,34 Mio pour Key Promoter X, 8,73 Mio pour PlantUML et 9,48 Mio pour CheckStyle. Les [compteurs OpenJ9](native-build33.csv) donnent les octets comptabilisés par le runtime pour le tas réservé, les classes, les threads et le JIT. Ces catégories peuvent comprendre de la mémoire virtuelle réservée. Les valeurs d’empreinte physique proviennent de `vmmap`.

Sur dix ouvertures et fermetures CheckStyle dans la même JVM, le filtre revient chaque fois à son état de départ. L’empreinte 250 ms après la fermeture passe de 54,8 à 68,3 Mio. Dans un second passage avec une sonde Java qui garde des références faibles et demande une collecte après chaque fermeture, les dix chargeurs observés sont collectés. Le [relevé des fermetures](fermetures-checkstyle-build33.csv) conserve les deux passages. L’évolution de l’empreinte reste à attribuer par catégorie et à reproduire avec d’autres plugins.

Le [banc macOS](banc-build33/) utilise le même résolveur de dépendances épinglées que les tests des plugins. Docker et Kubernetes vont uniquement vers leur socket ou port de test. `LAB` contient `data/7724-1231788.zip`, `data/10485-1227288.zip`, `lab/runtime`, `lab/runtime-ktor` et `jackson-catalogue.Q3AhKm` préparés pour les essais précédents. `HOST_JAR` est le pont extrait du binaire utilisé. Lancer depuis PotPourri avec OpenJ9 25 et les trois archives d’extensions épinglées.

```sh
BENCH=docs/compatibility/2026-12-10/lot-9/banc-build33
python3 -B "$BENCH/measure.py" "$JZEDI" "$PWD" "$BENCH/worker.py" "$LAB" "$WINDOW_INVENTORY" \
  "$OPENJ9_HOME" "$YAML_ZIP" "$HOST_JAR" "$KEY_PROMOTER_ZIP" "$PLANTUML_ZIP" "$CHECKSTYLE_ZIP"
python3 -B "$BENCH/close-cycle.py" "$PWD" "$CHECKSTYLE_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME"
mkdir -p "$PROBE_CLASSES"
javac --release 17 -cp "$HOST_JAR" -d "$PROBE_CLASSES" "$BENCH/MeasuredWindowPool.java"
jar cf "$PROBE_JAR" -C "$PROBE_CLASSES" .
python3 -B "$BENCH/close-cycle.py" "$PWD" "$CHECKSTYLE_ZIP" "$WINDOW_INVENTORY" "$HOST_JAR" "$RUNTIME" "$OPENJ9_HOME" "$PROBE_JAR"
```

## Rejeu des cinq plugins sur le build 36

Le même banc lance Jzedi `8107388698` sur trois profils vierges. Les cinq workers isolés utilisent le JAR extrait du ZIP build 36, produit par PotPourri `900e39a`. Les cinq scénarios terminent. Le profil de mesure garde les mêmes fenêtres et runtime que le build 33.

| Plugins actifs | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| 0 | 284,69 Mio | 172,7 Mio | 43,8–173,4 Mio |
| 1 | 450,35 Mio | 273,6 Mio | 272,6–275,7 Mio |
| 2 | 520,98 Mio | 361,8 Mio | 361,7–362,5 Mio |
| 3 | 591,67 Mio | 403,9 Mio | 403,3–404,3 Mio |
| 4 | 668,45 Mio | 453,9 Mio | 453,1–454,8 Mio |
| 5 | 655,29 Mio | 508,2 Mio | 508,0–510,2 Mio |

Les [empreintes par processus](empreintes-services-build36.csv), le [tas OpenJ9](heap-build36.csv) et les [compteurs du runtime](native-build36.csv) conservent les trois passages. À cinq plugins, la somme physique médiane passe de 509,1 à 508,2 Mio. Les RSS cumulés des trois passages build 36 sont de 640,50, 758,80 et 655,29 Mio. Les cinq JVM sont pilotées par le banc. La mesure de dix plugins hétérogènes et des JVM gérées par l’interface de Jzedi reste ouverte.

Pour nommer les relevés OpenJ9 sans remplacer les fichiers du build 33, préfixer la commande de mesure ci-dessus par `POTPOURRI_PERF_BUILD=36` et fournir le binaire et le JAR du build 36.

## Six plugins actifs avec le build 37

Le banc ajoute Dart Analysis après l’ouverture des cinq autres fenêtres, puis attend que la bascule **Group by Severity** ait été désactivée. Les trois profils vierges lancent l’exécutable de développement de Jzedi issu de `13f9a507ea`. Le pont Java des six workers est extrait du paquet build 37 et provient de PotPourri `6716647`. Les six scénarios terminent leurs vérifications après le relevé.

| Plugins actifs | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| 0 | 271,25 Mio | 172,9 Mio | 42,1–173,3 Mio |
| 1 | 449,99 Mio | 274,1 Mio | 273,2–276,1 Mio |
| 2 | 555,18 Mio | 363,0 Mio | 361,7–365,2 Mio |
| 3 | 615,98 Mio | 404,3 Mio | 403,4–404,9 Mio |
| 4 | 666,64 Mio | 453,8 Mio | 452,9–454,9 Mio |
| 5 | 744,72 Mio | 508,9 Mio | 507,8–509,3 Mio |
| 6 | 797,97 Mio | 545,5 Mio | 545,1–545,7 Mio |

Les [empreintes par processus](empreintes-services-build37.csv) conservent 21 points de mesure. Le [tas OpenJ9](heap-build37.csv) et les [compteurs du runtime](native-build37.csv) conservent 18 échantillons chacun. Les workers sont pilotés par le banc. La mesure de dix plugins hétérogènes et des JVM gérées par l’interface de Jzedi reste ouverte.

Pour activer Dart Analysis, préfixer la commande de mesure par `POTPOURRI_PERF_BUILD=37 POTPOURRI_PERF_DART_ARCHIVE="$DART_ZIP"` et fournir l’exécutable correspondant ainsi que le JAR extrait du build 37.

## Sept plugins actifs avec le build 39

Le banc ajoute Flutter Inspector après les six autres extensions. Le septième relevé exige l’écran **No running applications**. Les trois profils vierges lancent l’exécutable de développement Jzedi `7417e1c62d`. Les sept JVM confinées chargent le JAR extrait du ZIP build 39, issu de PotPourri `2623a1e`. Les sept scénarios terminent leurs vérifications après le relevé.

| Plugins actifs | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| 0 | 276,03 Mio | 172,5 Mio | 41,3–172,6 Mio |
| 1 | 450,92 Mio | 273,3 Mio | 272,9–275,3 Mio |
| 2 | 524,91 Mio | 362,5 Mio | 361,7–364,3 Mio |
| 3 | 603,41 Mio | 404,5 Mio | 404,4–405,8 Mio |
| 4 | 670,80 Mio | 454,5 Mio | 454,4–455,7 Mio |
| 5 | 707,28 Mio | 510,2 Mio | 509,2–510,6 Mio |
| 6 | 683,02 Mio | 546,6 Mio | 546,4–547,7 Mio |
| 7 | 662,81 Mio | 582,8 Mio | 582,2–584,3 Mio |

Les [empreintes par processus](empreintes-services-build39.csv) conservent 24 points, le [tas OpenJ9](heap-build39.csv) et les [compteurs du runtime](native-build39.csv) en conservent 21 chacun. Le banc pilote encore les sept JVM. La mesure de dix plugins et des JVM gérées par l’interface de Jzedi reste ouverte.

Pour reproduire le relevé, préfixer la commande de mesure par `POTPOURRI_PERF_BUILD=39 POTPOURRI_PERF_DART_ARCHIVE="$DART_ZIP" POTPOURRI_PERF_FLUTTER_ARCHIVE="$FLUTTER_ZIP"` et fournir l’exécutable correspondant ainsi que le JAR du build 39.


## Huit plugins actifs sur macOS ARM64 · build 45

Trois démarrages du ZIP build 45 signés localement utilisent le JAR exact extrait du paquet, le banc OpenJ9 et des profils jetables. Le huitième plugin, Translation, atteint le tableau du carnet et exécute **Refresh** avant le point de mesure. Le banc observe aussi Docker, Kubernetes, Key Promoter X, PlantUML, CheckStyle, Dart et Flutter Inspector. Les workers tiers sont confinés et pilotés séparément par le banc.

| Plugins actifs | RSS total médian | Empreintes physiques additionnées, médiane | Min.–max. |
|---:|---:|---:|---:|
| 0 | 284,48 Mio | 172,9 Mio | 44,8–173,3 Mio |
| 1 | 452,72 Mio | 273,9 Mio | 273,6–275,9 Mio |
| 2 | 584,80 Mio | 362,9 Mio | 362,4–363,0 Mio |
| 3 | 639,10 Mio | 405,4 Mio | 404,4–406,8 Mio |
| 4 | 689,58 Mio | 456,3 Mio | 455,2–456,6 Mio |
| 5 | 769,37 Mio | 511,4 Mio | 510,9–512,1 Mio |
| 6 | 796,43 Mio | 549,7 Mio | 548,6–550,5 Mio |
| 7 | 840,14 Mio | 587,3 Mio | 585,2–587,6 Mio |
| 8 | 895,04 Mio | 645,7 Mio | 645,0–646,4 Mio |

Le [relevé par processus](empreintes-services-build45.csv) conserve les 27 paliers. Le [relevé du tas](heap-build45.csv) et les [compteurs OpenJ9](native-build45.csv) donnent chacun 24 échantillons. Le palier zéro varie pendant le démarrage de l’IDE. Les huit workers terminent leur scénario après les relevés. Deux plugins hétérogènes supplémentaires et la mesure des JVM ouvertes depuis l’interface de Jzedi restent à vérifier.

Ajouter `POTPOURRI_PERF_TRANSLATION_ARCHIVE="$TRANSLATION_ZIP"`, `POTPOURRI_PERF_TRANSLATION_RUNTIME="$RUNTIME_WITH_JSVG"` et `POTPOURRI_PERF_TRANSLATION_DRIVER="$SQLITE_JDBC_JAR"` à la commande du build 39 pour reproduire le huitième scénario avec le build 45.


## Dix plugins chargés sur macOS ARM64 · build 49

Trois passages utilisent le ZIP Jzedi `775966c553` et le pont exact PotPourri `475f3d1`, SHA-256 `0efbda49a47965c2cec49f08102a5d98b642d350e1de77ff9acf1b5de4d29b85`. Le banc rejoint les huit parcours du build 45 avec GraphQL et Jupyter. GraphQL ouvre le sélecteur, sélectionne un sous-dossier et annule. Jupyter Variables affiche l’écran d’attente sans kernel. Flutter Inspector conserve son écran d’attente sans application. Les JVM sont pilotées séparément de Jzedi. Chaque worker reste ouvert jusqu’au relevé des dix JVM et termine ensuite son scénario.

| Plugins chargés | RSS total médian | Empreintes physiques additionnées, médiane | Min.–max. |
|---:|---:|---:|---:|
| 0 | 256,08 Mio | 125,2 Mio | 33,4–193,5 Mio |
| 1 | 453,37 Mio | 295,0 Mio | 294,3–298,2 Mio |
| 2 | 588,90 Mio | 384,0 Mio | 383,2–384,4 Mio |
| 3 | 611,54 Mio | 426,9 Mio | 425,4–427,3 Mio |
| 4 | 707,97 Mio | 477,8 Mio | 477,1–479,9 Mio |
| 5 | 764,51 Mio | 534,1 Mio | 533,3–537,1 Mio |
| 6 | 809,65 Mio | 572,3 Mio | 571,4–573,7 Mio |
| 7 | 835,64 Mio | 610,3 Mio | 609,1–611,4 Mio |
| 8 | 897,22 Mio | 668,6 Mio | 668,3–670,0 Mio |
| 9 | 970,17 Mio | 725,9 Mio | 725,6–727,5 Mio |
| 10 | 893,35 Mio | 776,8 Mio | 776,1–777,7 Mio |

Le [relevé par processus](empreintes-services-build49.csv) conserve les 33 paliers. Le [relevé du tas](heap-build49.csv) et les [compteurs OpenJ9](native-build49.csv) donnent chacun 30 échantillons. Le banc place les copies des workers sous un répertoire temporaire commun pour le retirer après un arrêt forcé. La mesure des JVM lancées par l’interface et la répétition des fermetures avec plusieurs plugins restent ouvertes.

Ajouter `POTPOURRI_PERF_GRAPHQL_ARCHIVE="$GRAPHQL_ZIP"`, `POTPOURRI_PERF_JUPYTER_ARCHIVE="$JUPYTER_ZIP"` et `POTPOURRI_PERF_WINDOW_RUNTIME="$RUNTIME_WITH_SWING"` aux variables du build 45. Utiliser `POTPOURRI_PERF_BUILD=49` et le ZIP 49 avec son pont exact.


## Fermetures de GraphQL et Jupyter · build 50

La sonde utilise le JAR exact du build 50 et des références faibles aux chargeurs. Chaque série ouvre et ferme dix fenêtres dans une JVM jetable. Le banc exige le panneau GraphQL ou le libellé d’attente Jupyter avant chaque fermeture. [Relevé des fermetures](fermetures-build50.csv)

| Plugin | Empreinte après la première fermeture | Après la dixième | Chargeurs encore référencés après la collecte du dixième passage |
|---|---:|---:|---:|
| GraphQL | 55,7 Mio | 60,0 Mio | 0 |
| Jupyter Variables | 49,7 Mio | 53,7 Mio | 1 |

Le premier chargeur Jupyter reste référencé sur chacun des dix passages. Les neuf suivants sont collectés. Une seconde exécution de chaque série reproduit les nombres de chargeurs. Ce relevé a servi à rechercher la référence au premier chargeur Jupyter.

La sonde `MeasuredWindowPool` et `close-cycle.py` acceptent les scénarios `--fixture graphql` et `--fixture jupyter-variables`. Fournir les archives épinglées, le runtime de leurs rejeux et le JAR exact du build 50.


### Libération du premier chargeur Jupyter

Le tas ASCII du worker jetable contient quatre entrées de registre Swing qui référencent directement le premier chargeur. Le registre est stocké dans l’AppContext et sa clé appartient à `JEditorPane`. Le pont initialise maintenant les éditeurs Swing avec son propre chargeur avant d’ouvrir un plugin. Le rejeu source confirme zéro chargeur restant après chacun des dix cycles Jupyter et des dix cycles GraphQL. L’empreinte au dixième cycle est de 53,4 Mio pour Jupyter et 60,3 Mio pour GraphQL. L’attribution de la mémoire native résiduelle reste ouverte. [Relevé après correction](fermetures-registre-swing.csv)


Le [rejeu sur le JAR empaqueté du build 51](fermetures-build51.csv) confirme zéro chargeur après chacune des vingt fermetures. Au dixième cycle, le worker GraphQL occupe 60,2 Mio et celui de Jupyter 53,9 Mio.


## Dix plugins chargés sur macOS ARM64 · build 51

Trois passages utilisent le ZIP Jzedi `40d750eced` et le JAR empaqueté de PotPourri `6b520b9`. Ils reprennent les dix parcours indépendants du build 49. GraphQL choisit un sous-dossier puis annule, Jupyter Variables n’a pas de kernel et Flutter Inspector n’a pas d’application connectée.

| Plugins chargés | RSS total médian | Empreintes physiques additionnées, médiane | Min.–max. |
|---:|---:|---:|---:|
| 0 | 257,33 Mio | 174,3 Mio | 31,0–194,1 Mio |
| 1 | 453,24 Mio | 295,0 Mio | 289,0–295,6 Mio |
| 2 | 592,80 Mio | 384,6 Mio | 384,4–387,8 Mio |
| 3 | 653,11 Mio | 427,4 Mio | 426,7–428,3 Mio |
| 4 | 743,78 Mio | 479,0 Mio | 477,2–479,6 Mio |
| 5 | 769,41 Mio | 533,8 Mio | 532,8–534,5 Mio |
| 6 | 818,22 Mio | 571,7 Mio | 570,6–572,6 Mio |
| 7 | 843,19 Mio | 609,8 Mio | 608,6–610,2 Mio |
| 8 | 904,11 Mio | 669,2 Mio | 667,3–669,7 Mio |
| 9 | 994,48 Mio | 726,6 Mio | 724,7–727,6 Mio |
| 10 | 1028,80 Mio | 777,9 Mio | 775,7–778,3 Mio |

Le [relevé par processus](empreintes-services-build51.csv) conserve les 33 paliers. Les [tas](heap-build51.csv) et [compteurs OpenJ9](native-build51.csv) couvrent chacun les 30 JVM. L’empreinte physique cumulée reste entre 775,7 et 778,3 Mio avec l’IDE et les dix workers. La mesure du RSS varie avec la résidence des pages.

Les [temps jusqu’au point de contrôle](points-de-mesure-build51.csv) mesurent les étapes du banc depuis le lancement de chaque processus. Jzedi atteint le journal de démarrage et crée sa première base en 0,537 s en médiane (0,484 à 1,673 s). Les médianes de Docker et Kubernetes atteignent 4,377 s et 5,989 s, installation temporaire des copies comprise. Ces temps mesurent l’atteinte du point de contrôle du banc. La première interaction à l’écran, le lancement des JVM par l’IDE, le CPU au repos et l’espace disque restent à mesurer.

Pour reproduire, reprendre la commande du build 49 avec `POTPOURRI_PERF_BUILD=51`, le ZIP 51 et le JAR exact qu’il contient.


### Compteurs après fermeture sur le build 51

Un passage instrumenté par plugin relève les compteurs après collecte et l’empreinte physique aux fermetures 1 et 10. GraphQL passe de 56,3 à 61,2 Mio d’empreinte physique, avec 1,11 Mio de tas utilisé supplémentaire. Jupyter passe de 49,0 à 54,1 Mio, avec 1,87 Mio de tas utilisé supplémentaire. Les compteurs de classes diminuent légèrement sur les deux passages. La réservation du tas et le cache de code JIT restent stables. Les réservations OpenJ9 et l’empreinte physique suivent des méthodes distinctes. Ces compteurs étayent une hausse du tas utilisé et laissent une partie de la hausse physique à attribuer. [Compteurs des fermetures 1 et 10](native-fermetures-build51.csv)

Ajouter `--native` à la commande de la sonde de fermeture avec OpenJ9 et le JAR empaqueté du build 51.


## Fermetures sur le build 52

Le [rejeu sur le pont empaqueté](fermetures-build52.csv) confirme zéro chargeur après les dix fermetures Jupyter. GraphQL retient un chargeur à la première collecte du quatrième cycle des deux séries initiales. Le chargeur est absent au cycle suivant. Dans la troisième série, le chargeur du troisième cycle disparaît après 350 ms et une deuxième collecte, sans rouvrir de fenêtre. Les trois séries GraphQL se terminent avec zéro chargeur. Ajouter `--retry-retained` à la commande de la sonde pour reproduire le rejeu avec collecte rapprochée.


## Dix plugins chargés sur macOS ARM64 · build 52

Trois passages utilisent le ZIP Jzedi `429667e007` et le JAR empaqueté de PotPourri `ac73ea2`. Les dix parcours et les limites sont ceux du build 51. Le banc conserve les workers pendant les mesures et attend ensuite que chaque scénario termine son parcours. Deux tentatives initiales ont expiré sur le délai de coordination du banc Docker. Le passage complet porte ce délai à trois minutes.

| Plugins chargés | RSS total médian | Empreintes physiques additionnées, médiane | Min.–max. |
|---:|---:|---:|---:|
| 0 | 246,45 Mio | 175,0 Mio | 45,3–194,0 Mio |
| 1 | 452,70 Mio | 294,3 Mio | 294,2–294,5 Mio |
| 2 | 591,28 Mio | 384,4 Mio | 384,0–386,1 Mio |
| 3 | 679,67 Mio | 426,6 Mio | 426,4–427,7 Mio |
| 4 | 734,56 Mio | 479,7 Mio | 477,9–482,3 Mio |
| 5 | 765,21 Mio | 534,0 Mio | 533,2–534,6 Mio |
| 6 | 799,36 Mio | 572,2 Mio | 571,1–573,6 Mio |
| 7 | 834,00 Mio | 609,1 Mio | 608,6–610,8 Mio |
| 8 | 905,06 Mio | 668,5 Mio | 667,7–668,7 Mio |
| 9 | 990,32 Mio | 725,8 Mio | 724,6–726,7 Mio |
| 10 | 1040,30 Mio | 776,4 Mio | 776,2–776,9 Mio |

Le [relevé par processus](empreintes-services-build52.csv) conserve les 33 paliers. Les [tas](heap-build52.csv) et [compteurs OpenJ9](native-build52.csv) couvrent chacun les 30 JVM. Le banc relève aussi les [temps jusqu’aux points de contrôle](points-de-mesure-build52.csv).

Sur cinq secondes après l’ouverture des dix workers, le CPU cumulé de Jzedi et des workers atteint 2,38 % d’un cœur en médiane (2,18 à 2,58 %). Le dossier jetable du profil et des workers occupe 2,22 Gio en médiane, avec les copies isolées Java et des archives. Le ZIP et l’application extraite sont en dehors de ce dossier. Jzedi seul, mesuré au premier point de contrôle pendant le démarrage du projet, consomme entre 8,38 et 19,55 % d’un cœur. [Relevés du CPU et de l’espace du banc](repos-build52.csv)

Pour ce banc macOS ARM64, utiliser 850 Mio d’empreintes physiques cumulées comme budget provisoire avec dix workers. Le maximum des trois passages du build 52 est de 776,9 Mio. L’ouverture des workers depuis l’interface et le temps jusqu’à une interaction utilisateur restent à mesurer.

Pour reproduire, reprendre la commande du build 49 avec `POTPOURRI_PERF_BUILD=52`, le ZIP 52 et son JAR exact.

Une mesure complémentaire du ZIP 52 démarre un profil neuf hors ligne et attend dix secondes après la création de la première base. Sur les 5,304 secondes suivantes, Jzedi consomme 1,51 % d’un cœur et les sondages de ses descendants à intervalles de 250 ms ne trouvent aucun exécutable enfant. Le dossier du profil occupe 632 Kio. Aucun plugin n’est ouvert pendant cet essai.


## Fermetures sur le build 53

Le [rejeu sur le JAR empaqueté](fermetures-build53.csv) observe zéro chargeur à la première collecte pour les vingt fermetures GraphQL et Jupyter. Au dixième cycle, les empreintes respectifs atteignent 59,9 et 53,6 Mio.
