# HANDOFF — EXTENSION FAMILLES 7, 9, 10, 13 — `mistral/sport-extended-2027`

> Mistral SPORT — extension des moteurs métiers. Base : `mistral/sport-2027` @ 881530f
> (checkpoint 39, PR #4, livraison familles 1-5 — NON MODIFIÉE).

## Ce qui est développé (terminé côté code)

- **Famille 13 — `SportHistory`** (`engine-core/src/main/kotlin/com/programmesport/SportHistory.kt`) :
  journal/statistiques par sport et global, volumes hebdomadaires (lundi local, fuseau),
  tonnage/séries/répétitions de travail, records personnels sur faits validés (poids du
  corps exclu des records de charge), progression par exercice (E1RM prudent d'`Analytics.e1rm`,
  tendance honnête < 3 points = non établie), comparaison de périodes (null sans fait),
  prévu/réalisé, détection de données incomplètes DITES, déduplication des imports via
  `ActivityFusion` (aucun double comptage Samsung Health), annulées/futures exclues,
  recalcul permanent sur l'état courant (corrections rétroactives/suppressions suivies).
- **Famille 10 — `TrainingCalendar`** : ordonnanceur multi-objectifs (séances fixes
  club/course = vraies charges), arbitrage de conflit (le fixe gagne, le mobile est décalé
  ET expliqué), jours de repos déclarés préservés, périodes indisponibles, verdicts de
  semaine avec alerte surcharge (≥ 4 difficiles), report préservant l'identité,
  re-planification de séances manquées sans doublon ni rattrapage forcé, inconnu ≠ refusé.
- **Famille 7 — `RecoveryAdvisor`** : charge 7 j/28 j + rapport aigu/chronique (null si
  historique < 60 min), signaux physiologiques optionnels (sommeil/FC repos/VFC/poids)
  avec états AVAILABLE/STALE et absences DITES, fatigue/courbatures déclaratives 0-10,
  recommandations KEEP/REDUCE/REST_DAY/SUSPEND_AND_MEDICAL toujours explicables (faits +
  suggestion + confiance), douleur redFlag = suspension + avis médical (AUCUN diagnostic),
  fonctionne sans aucune montre.
- **Famille 9 (extension) — `LiveSessionResume`** : reprise idempotente par rejeu d'actions
  (ordre canonique, doublons ignorés, actions étrangères rejetées avec raison), résumé
  prévu/réalisé par étape avec écarts dits, tonnage chargé uniquement, provenance et
  prescription d'origine (`initialPlan`) conservées. `SessionReducer` inchangé.

## Tests

- Suites ÉCRITES : `SportHistoryTest` (13), `TrainingCalendarTest` (12),
  `RecoveryAdvisorTest` (12), `LiveSessionSupportTest` (10), `FamiliesCrossTest` (6)
  — 53 scénarios couvrant les exigences du mandat (historique vide/volumineux, doublons,
  corrections rétroactives, fuseaux, objectifs multiples, conflits, reports, repos,
  surcharge, re-planification répétée, absence de données physio, fatigue élevée,
  activités rapprochées, données contradictoires, redémarrage simulé, validation répétée,
  exercice sauté, fin de séance, cohérence inter-familles, non-régression 1-5).
- **Tests NON exécutés dans cette session** : le sandbox n'a ni JDK ni Gradle et ne
  permet aucune installation (pas de root, pas de réseau). À rejouer :
  `./gradlew :engine-core:test` — baseline cp39 : 1 245 tests, 0 échec. Aucun test
  historique modifié ni supprimé ; aucun fichier famille 1-5 touché.

## Contrats prêts

- `docs/contracts/EXTENSION-FAMILLES-7-9-10-13.md` : entrées/sorties/modèles/erreurs/
  garanties d'identité/provenance/persistance attendue par famille + matrice de
  compatibilité 1-13.

## Intégration Android : NON EFFECTUÉE (périmètre Mistral Android / Cursor)

- Aucune surface Compose, aucun service, aucune notification — les moteurs sont purs.
- Points de raccord : `SportHistory.report(Input, now, zone)` pour les écrans stats ;
  `TrainingCalendar.schedule/postpone/replanMissed` pour le calendrier ;
  `RecoveryAdvisor.review(...)` pour l'accueil récupération ; `LiveSessionResume.resume`
  après rotation/process death et `.summary` pour le bilan.
- Samsung Health : par contrat `HealthImport`/`ActivityFusion` existants (Work) — la
  déduplication est garantie en entrée de la famille 13.

## Anomalies et limitations restantes

1. Tests JVM à exécuter hors sandbox (voir ci-dessus) — seul écart vérifiable restant.
2. `TrainingCalendar` : la « progression de charge sur plusieurs semaines » reste portée
   par les moteurs de programmes (famille 5) — le calendrier ordonne et arbitre, il ne
   génère pas de charges (conformité : aucune valeur inventée).
3. Famille 7 : pas d'estimation de « fraîcheur » chiffrée agrégée (choix : jamais
   transformer des estimations en score pseudo-scientifique) — les signaux restent
   distincts et cités.
4. `SportHistory` : la détection de doublons d'activités importées s'appuie sur
   `ActivityFusion` ; si Work évolue sur la fusion, le rapport suit automatiquement.
5. Sérialisation versionnée : les sorties sont des data classes non `@Serializable`
   (documents de lecture) — si Work veut les persister, demander une version `@Serializable`
   avant tout stockage.

## Prochaines étapes

1. Work/Cursor : rejouer `./gradlew :engine-core:test` sur cette branche.
2. Qualification croisée avec l'assemblage Android en cours.
3. Si vert : PR dédiée prête pour revue (brouillon, jamais fusionnée automatiquement).
