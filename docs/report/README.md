# Rapport technique

Le rapport final est le PDF [livrables/Rapport_technique_PetClinic_DevOps.pdf](../../livrables/Rapport_technique_PetClinic_DevOps.pdf),
présenté avec la soutenance dans [livrables/](../../livrables/).

Ce dossier contient ses sources :

| Fichier | Rôle |
|---------|------|
| `rapport/rapport.html` | texte du rapport |
| `rapport/rapport.css` | mise en page A4 |
| `rapport/charts.py` | graphiques SVG générés à partir des données du projet |
| `rapport/img/` | captures et graphiques |
| `rapport/build.py` | génération du PDF |

Pour régénérer le PDF (Google Chrome ou Microsoft Edge, Python avec PyMuPDF) :

```
python docs/report/rapport/charts.py
python docs/report/rapport/build.py
```
