# Script de soutenance — équipe SurryFEX (15 min + 5 min de questions)

Deck : « Soutenance DevOps — Spring PetClinic » (8 diapositives). Version présentée : tag `v4.2.0`, commit `edd9894`.

## Répartition

| Temps | Séquence (consignes) | Diapos | Parle | Manipule |
|-------|----------------------|--------|-------|----------|
| 0:00 – 3:00 | 1. Présentation | 1 – 3 | **Youssef** | Iheb (diapos) |
| 3:00 – 7:00 | 2. CI et tests, échec bloquant | 4 – 5 | **Jasser** | Youssef (Jenkins) |
| 7:00 – 10:00 | 3. Qualité et livraison | 6 | **Iheb** | Jasser (SonarQube, Nexus, Jenkins) |
| 10:00 – 13:00 | 4. Déploiement + incidents | démo, 7 | **Youssef** | Iheb (terminal, navigateur) |
| 13:00 – 15:00 | 5. Supervision et conclusion | démo, 8 | **Jasser** | Youssef (Grafana, Prometheus) |
| 15:00 – 20:00 | Questions du jury | — | chacun sur sa partie | — |

Chaque membre parle sur au moins une séquence et manipule sur une autre. **Iheb tient le temps** : il fait signe à 2:30, 6:30, 9:30, 12:30 et 14:30.

## Avant de passer (30 min avant le créneau)

1. Docker Desktop démarré, puis `docker compose -f infra/docker-compose.yml up -d` et `bash infra/minikube/setup.sh`.
2. Vérifier : `minikube -p petclinic kubectl -- --context petclinic get pods -A` → tout en `Running`.
3. Ouvrir les port-forwards (une fenêtre PowerShell chacun) :
   - `minikube -p petclinic kubectl -- --context petclinic -n petclinic port-forward svc/petclinic 18080:80`
   - `minikube -p petclinic kubectl -- --context petclinic -n monitoring port-forward svc/grafana 13000:3000`
   - `minikube -p petclinic kubectl -- --context petclinic -n monitoring port-forward svc/prometheus 19090:9090`
4. Onglets ouverts dans cet ordre, déjà connectés : deck · Jenkins (job `spring-petclinic`) · SonarQube · Nexus · application `localhost:18080` · Grafana · Prometheus `localhost:19090/alerts`.
5. Terminal prêt, commandes dans l’historique (flèche haut) :
   `minikube -p petclinic kubectl -- --context petclinic get pods,svc -n petclinic`
   `minikube -p petclinic kubectl -- --context petclinic -n petclinic rollout history deployment/petclinic`
6. Plan de secours ouvert dans l’explorateur : `docs/evidence/screenshots/` et `docs/evidence/backup/`.
7. Aucun secret à l’écran : pas de `infra/.env` ouvert, pas de terminal avec des variables affichées.

---

## Séquence 1 — Présentation (0:00 – 3:00) · Youssef parle, Iheb fait défiler

**Au tout début (Youssef, 10 s) :** dans Jenkins, cliquer **Build Now** sur `main` (il tourne pendant la présentation) et sur `demo/failing-test` (il sera rouge pour la séquence 2). Revenir au deck.

**Diapo 1 — Industrialiser Spring PetClinic (40 s)**
> « Bonjour, nous sommes l’équipe SurryFEX : Jasser Fattouhi, Iheb Ben Massaoud et moi, Youssef Ben Chaouacha, encadrés par Mme Samia Ben Ismail. Nous présentons la version figée v4.2.0, commit edd9894. Notre idée : comme un animal à la clinique, chaque version passe une visite médicale complète — tests, qualité, sécurité — avant d’être admise en production. »

**Diapo 2 — L’application d’origine (60 s)**
> « Nous sommes partis de Spring PetClinic, une application Java 17 / Spring Boot 4.2 de gestion de clinique vétérinaire. Le tag baseline-upstream marque l’état reçu : tout ce qui suit est notre travail. À l’arrivée, il n’y avait ni CI, ni Quality Gate, ni artéfact versionné, ni déploiement reproductible, ni supervision, ni scan de sécurité. Et SonarQube nous a révélé une vraie faille : les formulaires étaient liés directement aux entités JPA, une affectation de masse que nous avons corrigée et prouvée par un test. »

**Diapo 3 — L’architecture cible (80 s)**
> « De gauche à droite : un push sur GitHub déclenche Jenkins par webhook, relayé par smee.io vers notre poste. Jenkins fait analyser le code par SonarQube, publie le jar et l’image dans Nexus, puis déploie sur Minikube : l’application et MySQL avec un volume persistant, et à côté Prometheus et Grafana. Le terminal montre l’état réel : deux pods Running. Côté Git : feature vers develop vers main, toujours par pull request avec une approbation, et une release est un tag vX.Y.Z. »
>
> Transition : « Jasser va vous montrer le pipeline et nos tests. »

---

## Séquence 2 — CI et tests (3:00 – 7:00) · Jasser parle, Youssef manipule Jenkins

**Diapo 4 — Le pipeline Jenkins (90 s)**
> « Le Jenkinsfile est déclaratif, dans un job Multibranch. Les 14 stages suivent l’ordre imposé, et un échec arrête tout ce qui suit. On les lit en quatre phases : intégration, qui bloque si le build ou un test échoue ; qualité, qui bloque si le Quality Gate n’est pas OK ou si une dépendance a une CVSS ≥ 7 ; livraison, qui bloque sur une vulnérabilité HIGH ou CRITICAL dans l’image ; et déploiement, où des smoke tests en échec déclenchent un rollback automatique. La publication et le déploiement ne tournent que sur main et sur les tags. »

*Youssef :* basculer sur Jenkins, ouvrir le build de `main` lancé au début → **Stage View** : montrer les stages déjà verts et celui en cours.

**Diapo 5 — Trois niveaux de tests (60 s)**
> « 98 tests unitaires avec JUnit 5 et Mockito, dont 9 cas d’erreur ; 10 tests d’intégration sur un vrai MySQL démarré par Testcontainers ; 5 smoke tests après chaque déploiement. La couverture JaCoCo est de 95,8 % pour un gate à 60 %. »

**Démo échec bloquant (90 s)**
*Youssef :* ouvrir le job `demo/failing-test` → Stage View rouge.
> « Cette branche contient un seul commit qui casse un test unitaire. Le stage Unit tests est rouge, et tous les stages suivants sont ignorés : rien n’est analysé, publié ni déployé. »

*Youssef :* cliquer sur le build → **Tests** → le test en échec (message attendu / obtenu). Puis le build vert de `v4.2.0` → **Tests** : 108 tests, 0 échec.
> Transition : « Iheb va vous montrer la qualité et la livraison. »

---

## Séquence 3 — Qualité et livraison (7:00 – 10:00) · Iheb parle, Jasser manipule

**Diapo 6 — Exigences ↔ preuves (40 s)**
> « Les douze exigences E01 à E12 sont faites, chacune avec sa preuve dans docs/EVIDENCE.md. En bas, trois preuves que je vais vous montrer en direct. »

**SonarQube (50 s)** — *Jasser :* onglet SonarQube, projet spring-petclinic, onglet Overall Code, puis Activity.
> « Le Quality Gate est passé : couverture 95,8 %, notes A en sécurité et fiabilité, zéro nouvelle anomalie tolérée. Et il a vraiment bloqué : dans l’historique, un passage Failed le 29 novembre, que nous avons corrigé avant de fusionner. »

**Nexus (40 s)** — *Jasser :* Nexus, Browse → `maven-releases` → spring-petclinic ; puis `docker-hosted` → tags.
> « Les releases 4.0.0, 4.1.0 et 4.2.0 sont publiées par le pipeline, et une version publiée ne peut plus être écrasée. L’image Docker est taguée avec la version exacte, jamais seulement latest. »

**Scans de sécurité (50 s)** — *Jasser :* Jenkins, build `v4.2.0` #1 → **OWASP Dependency-Check** ; puis Console Output, recherche « Report Summary ».
> « Dependency-Check bloque à CVSS 7 : zéro dépendance vulnérable, et une seule exception, un faux positif revu, avec un responsable et une date d’expiration. Trivy bloque sur HIGH ou CRITICAL : zéro dans l’image et dans le jar. Les quatre CVE MEDIUM d’Alpine sont suivies comme risque résiduel. »
> Transition : « Youssef va vous montrer le déploiement. »

---

## Séquence 4 — Déploiement (10:00 – 13:00) · Youssef parle, Iheb manipule

**Démarrer l’alerte d’abord (Iheb, 10 s)** — dans une fenêtre PowerShell à part, pour la séquence 5 :
`1..300 | % { curl.exe -s -o NUL http://localhost:18080/oups; curl.exe -s -o NUL http://localhost:18080/; Start-Sleep -Milliseconds 400 }`

**Pods et services (40 s)** — *Iheb :* terminal, `get pods,svc -n petclinic`, puis `rollout history`.
> « L’application et MySQL tournent sur Minikube : deux pods Running, l’application en NodePort 30080, MySQL en ClusterIP avec son volume. L’historique des révisions montre chaque déploiement avec le build Jenkins et la version : la révision 11 est la release 4.2.0. »

**Application (40 s)** — *Iheb :* navigateur `localhost:18080` → Find Owners → « Davis » → une fiche.
> « L’application fonctionne : recherche d’un propriétaire, sa fiche, ses animaux et ses visites. »

**Smoke tests et rollback (30 s)** — *Iheb :* Jenkins, build de `main` lancé au début → Console Output → les lignes PASS (ou la capture `E09-smoke-tests-log`).
> « Après chaque déploiement, cinq smoke tests : santé, readiness avec la base, recherche de propriétaires, vétérinaires et commit déployé. Si l’un échoue, Jenkins revient automatiquement à la version précédente avec rollout undo. »

**Diapo 7 — Trois incidents réels (60 s)**
> « Trois incidents réels, et aucun animal blessé. Le plus parlant : pendant la release 4.2.0, le build main #4 a échoué au push de l’image, parce que Docker Desktop avait perdu le transfert de ports de Nexus. Nous avons redémarré Nexus en suivant notre runbook, et le build #5 était vert six minutes plus tard. La leçon : un échec avant Push image ne déploie jamais rien. »
> Transition : « Jasser termine avec la supervision. »

---

## Séquence 5 — Supervision et conclusion (13:00 – 15:00) · Jasser parle, Youssef manipule

**Grafana (40 s)** — *Youssef :* onglet Grafana, tableau de bord « Spring PetClinic », 15 dernières minutes.
> « L’application expose ses métriques sur /actuator/prometheus. Le tableau de bord montre la disponibilité, le trafic, la latence p50 / p95 / p99, la mémoire et le CPU. Le taux d’erreurs 5xx monte en ce moment, à cause du trafic lancé tout à l’heure sur la page d’erreur. »

**Alerte (30 s)** — *Youssef :* onglet Prometheus → Alerts.
> « PetclinicHighErrorRate passe en firing : plus de 5 % d’erreurs pendant une minute. Nous avons aussi testé PetclinicDown, l’application à zéro réplique : déclenchée, puis résolue au retour. »

**Diapo 8 — Merci ! (50 s)**
> « En résumé : une chaîne complète du push au déploiement supervisé, la release 4.2.0 avec ses 14 stages verts, et les douze exigences prouvées. Nos limites : tout tourne sur un seul poste, pas encore de gitleaks dans le pipeline, et le registre est en HTTP. La suite : Helm puis Argo CD, Alertmanager et TLS. Merci de votre attention, nous sommes prêts pour vos questions. »

*Après la séquence :* arrêter le trafic d’erreur (Ctrl+C dans sa fenêtre).

---

## Questions du jury — ce que chacun défend

| Membre | Un choix à défendre | Un incident résolu |
|--------|---------------------|--------------------|
| Youssef | Minikube + Nexus comme registre plutôt que Docker Hub (tout local, droits unifiés, compte de lecture seule pour Kubernetes) | main #4 : ports Nexus perdus par Docker Desktop, redémarrage, #5 vert en 6 min |
| Jasser | Testcontainers MySQL plutôt que H2 pour l’intégration (mêmes requêtes qu’en production) | tests d’intégration « verts » sans s’exécuter : `test-compile` et `-DfailIfNoTests=true` |
| Iheb | Seuil HIGH/CRITICAL (CVSS ≥ 7) bloquant, MEDIUM suivis : sinon l’équipe contourne le contrôle | CVE-2022-31691 : faux positif sur devtools, exception revue avec responsable et expiration |

Questions probables : pourquoi `abortPipeline` sur le Quality Gate ; comment les secrets arrivent dans Kubernetes (identifiants Jenkins → Secrets créés par `deploy.sh`, jamais dans Git) ; que se passe-t-il si les smoke tests échouent (rollback automatique) ; comment restaurer la base (`scripts/restore-db.sh`, testé après perte totale).

## Plan de secours

Si un outil ne répond pas : le dire tout de suite, montrer la capture correspondante et continuer (jamais plus d’une minute de réparation).

| Séquence | Capture de secours (`docs/evidence/screenshots/`) |
|----------|----------------------------------------------------|
| 2 | `E02-stage-view-…`, `E05-blocking-failure-…`, `E04-junit-report-…` |
| 3 | `E06-sonar-gate-passed-…`, `E06-sonar-gate-history-…`, `E07-nexus-releases-…`, `E08-registry-tags-…`, `E11-dependency-check-report-…`, `E11-trivy-log-…` |
| 4 | `E09-get-pods-svc-…`, `E09-smoke-tests-log-…`, `E02-incident-main4-main5-…` |
| 5 | `E10-grafana-down-…`, `E10-alert-down-firing-…` (ou `E10-alert-firing-…`) |

Logs complets : `docs/evidence/backup/` (Console Output de `main` #5 et `v4.2.0` #1, smoke tests, export JSON du tableau de bord).
