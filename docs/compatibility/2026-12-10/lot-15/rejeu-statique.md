# Rejeu statique des archives Marketplace épinglées

Le [rapport du 10 décembre 2026](rejeu-statique-79.csv) couvre les 100 lignes du classement. Pour 79 versions, le banc a lu une archive dont l’empreinte correspond au relevé initial. Il s’agit des 57 archives déclaratives, des 19 sans entrée reconnue et des trois cas de thème, d’erreur du lecteur et de longueur incohérente. L’analyse Terraform et HCL reste partielle à cause du plafond de lecture. Les 16 archives au-dessus du seuil du Marketplace Jzedi et les cinq entrées écartées par le filtre tarifaire restent à rejouer.

Pour ces 79 versions, le nombre cumulé de références absentes dans le pont passe de 35 503 à 32 532. Une référence trouvée sur le chemin de classes ne démontre ni l’accessibilité depuis tous les chargeurs ni la compatibilité du comportement. Ce passage analyse les archives comme des données. Les résultats d’exécution restent dans le registre des actions et les rapports par scénario.

Les [points d’extension des 19 archives sans entrée](points-sans-entree.csv) donnent les premiers cas pour le lot 14. VSCode Keymap déclare un jeu de raccourcis et le pack de langue chinoise un bundle de traduction. Ini, Toml et Gherkin déclarent une intégration de langage. Le prochain passage doit vérifier ces familles dans Jzedi et compléter la prise en charge selon le contrat de chaque point d’extension.

```sh
script/audit-marketplace --reference docs/compatibility/2026-12-10 \\
  --archive-dir "$archives" --output "$report"
```

## Mesure du lecteur sur deux archives au-dessus du seuil

Le lecteur conserve jusqu’à 1 Mio par JAR imbriqué en mémoire et utilise un fichier temporaire au-delà. Les archives épinglées Java et HTTP Client ont été vérifiées par empreinte. Les sorties de l’analyse sont identiques sur les trois passages de chaque variante.

| Archive | RSS maximal médian avant | RSS maximal médian avec fichier temporaire | Durée médiane avant | Durée médiane avec fichier temporaire |
|---|---:|---:|---:|---:|
| Java 263.8311.190 | 152,55 Mio | 83,91 Mio | 6,12 s | 6,32 s |
| HTTP Client 252.28539.166 | 293,67 Mio | 81,39 Mio | 5,76 s | 8,94 s |

Cette mesure concerne l’analyse statique sur macOS ARM64. Le périmètre d’installation dans Jzedi reste à valider pour les archives de cette taille.
