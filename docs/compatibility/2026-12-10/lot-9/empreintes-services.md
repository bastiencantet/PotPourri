# Empreintes du banc Services sur macOS ARM64

Trois passages utilisent un nouveau profil hors ligne de Jzedi `9d89beb`. Le relevé commence une seconde après le journal de démarrage et la création de la base globale. Le banc ouvre ensuite le journal Docker et le pod Kubernetes avant de relever chaque processus avec `ps` et `vmmap -summary`. Docker 262.13037.25 utilise la socket Unix simulée. Kubernetes 252.28539.170 utilise le serveur HTTP jetable sur loopback et le faux `kubectl`. Les deux JVM OpenJ9 25 disposent chacune d’un tas de 48 Mio. Les tests de parcours se terminent après les mesures.

| Processus vivants | RSS médian cumulé | Somme médiane des empreintes physiques | Valeurs extrêmes de la somme physique |
|---|---:|---:|---:|
| Jzedi | 271,25 Mio | 172,8 Mio | 30,9–172,9 Mio |
| Jzedi et la JVM Docker | 409,18 Mio | 272,2 Mio | 272,2–287,2 Mio |
| Jzedi et les deux JVM | 502,92 Mio | 360,5 Mio | 360,2–362,0 Mio |

Le [relevé par processus](empreintes-services.csv) additionne les valeurs des outils système. Les JVM sont pilotées par le banc, séparément de Jzedi. La somme peut compter plusieurs fois des pages partagées. Le relevé couvre des parcours simultanés avec deux plugins. Les mesures d’une JVM gérée par l’IDE, de cinq et dix plugins hétérogènes, du tas et des cycles de fermeture restent ouvertes.
