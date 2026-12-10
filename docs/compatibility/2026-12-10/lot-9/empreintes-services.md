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
