# Captures horodatées (plan de secours de la soutenance)

Prises le 30/11/2026 depuis la session du navigateur de l'équipe (aucun identifiant saisi ni lu par l'outil de capture),
zoom 125 %. Horodatage en **UTC** dans le nom : `<id>-<objet>-<AAAAMMJJ>-<HHMM>.png`. Vérifiées : aucun mot de passe,
jeton ni clé visible (Jenkins masque les identifiants en `****`).

| Fichier | Contenu | Diapositive |
|---------|---------|-------------|
| `E10-alert-down-firing-20261130-0119.png` | Prometheus : PetclinicDown en état firing (application à 0 réplique, 01:17-01:19 UTC) | 8 |
| `E10-grafana-down-20261130-0119.png` | Grafana pendant le même test : Availability DOWN, 1 alerte active | 8 |
| `E02-stage-view-20261130-0058.png` | Stage View du build v4.2.0 #1, 14 stages verts | 4 |
| `E04-junit-report-20261130-0057.png` | Rapport JUnit v4.2.0 #1 : 108 tests (98 unitaires + 10 intégration), 0 échec | 5 |
| `E05-blocking-failure-20261130-0058.png` | demo/failing-test : rouge à Unit tests, stages suivants sautés | 5 |
| `E06-sonar-gate-history-20261130-0057.png` | SonarQube : historique avec un Quality Gate Failed (29/11, 22:10) | 6 |
| `E06-sonar-gate-passed-20261130-0057.png` | SonarQube : Quality Gate Passed, couverture 95,8 % | 6 |
| `E02-incident-main4-main5-20261130-0058.png` | Job main : #4 rouge à Push image, #5 vert | 7 |
| `E07-nexus-releases-20261130-0057.png` | Nexus maven-releases : 4.0.0, 4.1.0, 4.2.0 | 6 |
| `E08-registry-tags-20261130-0057.png` | Nexus docker-hosted : tags de l'image, dont 4.2.0 | 6 |
| `E09-get-pods-svc-20261130-0101.png` | kubectl get pods,svc -n petclinic : pods Running (sortie réelle, mise en forme terminal) | 3 |
| `E09-smoke-tests-log-20261130-0057.png` | Smoke tests 5/5 dans le log du build v4.2.0 #1 | 6 |
| `E10-alert-firing-20261130-0110.png` | Prometheus : PetclinicHighErrorRate en état firing (trafic sur /oups) | — |
| `E10-grafana-dashboard-20261130-0110.png` | Grafana pendant le test d'alerte 5xx : 46,9 %, 1 alerte active | — |
| `E11-dependency-check-report-20261130-0057.png` | Rapport OWASP Dependency-Check v4.2.0 #1 : 0 dépendance vulnérable | 6 |
| `E11-trivy-log-20261130-0101.png` | Trivy v4.2.0 #1 : 0 HIGH / CRITICAL (image et jars) | 6 |

Journaux et exports associés : `../backup/` (Console Output de `main` #5 et `v4.2.0` #1, sortie des smoke tests,
export JSON du tableau de bord Grafana).

Test PetclinicDown : `kubectl scale deployment/petclinic --replicas=0` à 01:17:28 UTC, alerte firing à 01:19:00, retour à
1 réplique à 01:19:34, rollout terminé et smoke tests 5/5 juste après.
