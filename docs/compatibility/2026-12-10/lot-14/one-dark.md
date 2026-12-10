# Conversion de One Dark Theme 6.2.5

L’archive Marketplace `11938-1091393.zip` correspond à la référence figée et à l’empreinte SHA-256 `46d9548d0844e3e27a9056ae54d055835e0ba2bcd88380b7f422ce915a399afb`. PotPourri convertit les quatre thèmes déclarés hors ligne en lisant les ressources du descripteur. Le test ouvre le JSON produit et vérifie, pour chaque variante, le nom, l’apparence sombre et les couleurs de fond et de texte de l’éditeur.

| Variante | Propriétés de style produites |
|---|---:|
| One Dark | 25 |
| One Dark Islands | 24 |
| One Dark Vivid | 25 |
| One Dark Vivid Islands | 24 |

```sh
POTPOURRI_ONE_DARK_ARCHIVE=/path/to/11938-1091393.zip \
  cargo test --locked --test pinned_theme -- --ignored --nocapture
```

La comparaison graphique dans Jzedi reste ouverte. Cette archive déclare quatre variantes sombres. Un autre thème épinglé est nécessaire pour valider l’import d’une variante claire.
