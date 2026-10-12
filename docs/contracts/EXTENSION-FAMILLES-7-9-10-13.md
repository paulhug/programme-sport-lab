# Contrats d'intégration — Extension familles 7, 9, 10, 13 (Mistral SPORT, branche `mistral/sport-extended-2027`)

> Moteurs purs JVM (`engine-core`), aucune dépendance Android, Compose, service système ou
> Samsung Health. Les entrées/sorties sont des modèles du `domain-model` existant.
> Ces moteurs ENRICHISSENT les familles 1-5 : ils ne remplacent ni `Coach`, ni `Progression`,
> ni `SessionReducer`, ni `ActivityFusion`.

## FAMILLE 13 — `SportHistory` (journal, statistiques, progression)

- **Entrées** : `Input` (activités/objectifs), `now: Long`, `zone: ZoneId`, `weeks`, `periodDays`,
  `modifiedCount: (start, end) -> Int` (fourni par la couche journal pour compter les
  `supersedes` par fenêtre — le moteur ne lit pas le journal brut).
- **Sorties** : `SportHistoryReport` — `totalsBySport`/`global` (`Volume` : sessions, minutes,
  km, tonnage, séries/répétitions de travail, `provenance` OBSERVED/DECLARED/CALCULATED/ESTIMATED/PLANNED),
  `records` (records personnels sur faits validés), `disciplineProgress` (E1RM prudent
  `Analytics.e1rm`, tendance honnête), `comparison` (fenêtres consécutives, pourcentage null
  sans fait comparable), `plannedVsActual`, `weeks` (semaines lundi local), `anomalies`,
  `coverage` (données incomplètes DITES, imports, déduplication).
- **Règles** : annulées/futures exclues ; `distinctBy id` ; durée absente = null jamais 0 ;
  imports Samsung Health dédupliqués par `ActivityFusion` (jamais comptés deux fois) ;
  corrections rétroactives = recalcul sur l'état courant (aucun cache) ; suppression =
  aucune contribution résiduelle.
- **Erreurs** : aucune levée sur données manquantes (elles sont dites) ; `require` sur
  paramètres structurants uniquement (`weeks in 1..520`).
- **Persistance attendue** : aucune (moteur pur). Le journal `Entry` reste la source de vérité.
- **Tests** : `SportHistoryTest` (18 scénarios : vide, volumineux 2 000, imports répétés,
  doublons, corrections rétroactives, suppression/restauration, unités/conversions,
  fuseau en frontière de semaine, charge invalide), `FamiliesCrossTest`.

## FAMILLE 10 — `TrainingCalendar` (calendrier et planification)

- **Entrées** : `candidates: List<PlannedSession>` (id stable, goalId, sport, at, minutes,
  hardWork, source — `club`/`course` = séance FIXE et VRAIE charge), `Availability`
  (`minutesByDay` 1-7 sans budget 0, `restDays`, `unavailable` fenêtres), `zone`, `horizonDays`.
- **Sorties** : `CalendarReport` — sessions ordonnées, semaines (`CalendarWeek` avec verdict
  de charge et alerte surcharge ≥ 4 séances difficiles), `changes` (`CalendarChange` :
  UN changement final par séance déplacée — kind `rescheduled`/`unplaced`, raison complète),
  `conflicts` (chaque étape d'arbitrage consignée), `unknowns` (jours non déclarés =
  inconnus, jamais « indisponibles »).
- **Arbitrage de conflit** : la séance FIXE (club/course) gagne ; la mobile est décalée d'un
  jour et la raison est citée. Jamais de suppression silencieuse ; horizon dépassé = séance
  laissée à sa date et dite.
- **Reports** : `postpone(session, toAt)` préserve l'identité (id/goalId/titre) ;
  `replanMissed(planned, completedIds, now, availability, zone)` re-propose une séance
  manquée au premier créneau libre **à partir de `now`** (jamais dans le passé), sans
  doublon, sans « rattrapage » forcé (constat si aucun créneau). Les séances déjà
  réalisées (`completedActivityIds`) et les séances futures ne sont jamais re-proposées.
- **Erreurs** : ids dupliqués refusés ; budget 0 refusé (une absence se déclare via
  `restDays`) ; report vers le passé refusé ; semaine intégralement déclarée sans séance
  (`restDays` 1-7) = refus explicite avec raison (jamais un crash, jamais une suppression).
- **Persistance attendue** : aucune. L'intégrateur écrit éventuellement les propositions
  acceptées comme activités `PLANNED` dans le journal (contrat familles 1-5 inchangé).
- **Tests** : `TrainingCalendarTest` (17 scénarios : fuseaux, disponibilités modifiées, disciplines externes, re-planification répétée, semaine intégralement en repos).

## FAMILLE 7 — `RecoveryAdvisor` (santé, fatigue, récupération)

- **Entrées** : `Input` (activités + `pain`), `PerceivedState` (fatigue/courbatures 0-10,
  zones, `at`), `observations: List<Observation>` (métriques `sleep`/`rhr`/`resting_heart_rate`/
  `hrv`/`weight` — provenance `Source`), `now`, `zone`.
- **Sorties** : `RecoveryReport` — `signals` (`DataState` AVAILABLE/STALE…, âge, énoncé,
  `origin` transportée depuis `Source`, `conflictingValues` = valeurs distinctes du même
  jour conservées et DITES, jamais moyennées),
  `recentLoad` (`TrainingLoadSnapshot` : charge 7 j/28 j, séances difficiles,
  `acuteChronicRatio` null si historique < 60 min), `perceived` (déclaration subjective
  DITE comme telle), `warnings`, `recommendations` (`RecommendationKind` : KEEP,
  REDUCE_VOLUME, REDUCE_INTENSITY, REST_DAY, SUBSTITUTE_EXERCISE, SUSPEND_AND_MEDICAL —
  chaque avis cite `facts` + `suggestion` + `confidence`), `dataHonesty` (absences dites).
- **Règles absolutes** : fonctionne sans AUCUNE donnée connectée ; estimation jamais
  transformée en certitude ; AUCUN diagnostic — douleur `redFlag` = SUSPEND_AND_MEDICAL
  (suspendre l'exercice concerné + avis médical adapté), jamais une « blessure détectée » ;
  données anciennes transportées mais exclues du calcul.
- **Erreurs** : fatigue/courbatures hors 0-10 refusées ; déclaration datée dans le
  futur refusée (jamais réinterprétée) ; `SUSPEND_AND_MEDICAL` est toujours la première
  recommandation lorsqu'une douleur `redFlag` est active.
- **Persistance attendue** : aucune. Samsung Health arrive par contrat (`HealthImport`
  existant) — ce moteur ne fait AUCUN appel connecteur.
- **Tests** : `RecoveryAdvisorTest` (17 scénarios : contradictions, provenance, charge extrême, fenêtres 7/28 j, suspension dominante).

## FAMILLE 9 (extension) — `LiveSessionResume` (résumé + reprise)

- **Entrées** : `resume(seed: Session?, actions: List<Action>, plan: Plan)` — un état
  sérialisé (peut être null) + les actions rejouables ; `summary(s: Session)`.
- **Sorties** : `ResumeOutcome` (session reconstruite, `replayed`, `ignoredDuplicates`,
  `rejected`) ; `RunSummary` (prévu/réalisé par étape `StepOutcome`, écarts DITS,
  tonnage chargé uniquement, corrections, interruptions, `completionPercent` null sans
  séries prévues, `provenance` conservant `initialPlan`) ; `restoredMatchesLive(live,
  restored)` = liste d'écarts de restauration (vide = équivalence exacte).
- **Garanties** : l'identité de la séance vient de l'état sérialisé ou de la première
  action — JAMAIS du plan (rappel : un id dérivé du plan rejette toutes les actions) ;
  idempotence par action (le réducteur ignore un id déjà vu — rejouer deux fois ne change
  rien) ; ordre canonique (at, id) indépendant de l'ordre de liste ;
  action d'une autre séance rejetée avec raison, jamais réinterprétée ; aucune perte
  silencieuse ; aucune écriture.
- **Compatibilité 9 historique** : `SessionReducer`/`LiveSessionEditing`/`SessionTime`
  inchangés — ce module est une couche AU-DESSUS, pas un second réducteur.
- **Tests** : `LiveSessionSupportTest` (16 scénarios : abandon, reprise répétée, actions mélangées, sérialisation/corruption, séance partielle).

## Matrice de compatibilité (familles concernées 1-13)

| Famille | Moteur | Statut extension | Contrats réutilisés | Raccord Android |
|---|---|---|---|---|
| 1 Coach/programmation | `Coach`, `Engine`, `StructuredAvailability` | inchangé | — | Work/Cursor |
| 2 Objectifs | `GoalLifecycle`, `GoalProgress` | inchangé | `Goal` | idem |
| 3 Force/progression | `Progression`, `PlateauResponse`, `WeightedPullups` | inchangé | `SetResult`, `Analytics.e1rm` | idem |
| 4 Séance en direct (9) | `SessionReducer` | étendu SANS modification | `Session`, `Action` | `LiveSessionResume` à raccorder par Mistral Android/Cursor |
| 5 Programmes | `RunningPrograms`, `HyroxPrograms`, `BrickPrograms` | inchangé | `Plan`, `Step` | idem |
| 6 Outdoor | Grok | non touché | — | — |
| 7 Récupération | `RecoveryAdvisor` | NOUVEAU | `Input`, `Pain`, `Observation` | lecture seule, aucun capteur requis |
| 9 Séances en direct | `SessionReducer` + `LiveSessionResume` | extension | `Session`, `Action` | résumé + reprise après rotation/process |
| 10 Calendrier | `TrainingCalendar` | NOUVEAU | `Goal`, disponibilités 1 | propositions PLANNED à écrire par l'intégrateur |
| 13 Journal/stats | `SportHistory` | NOUVEAU | `Input`, `Activity`, `ActivityFusion` | lecture seule du journal |
| Santé connectée | `HealthImport`, `ActivityFusion` (Work) | non touché | `RawActivityObservation` | déduplication garantie en entrée de 13 |

## État d'exécution des tests — session du sandbox

- **Tests JVM NON exécutés dans cette session** : le sandbox ne fournit ni JDK ni Gradle
  (pas de root, pas d'accès réseau pour installer). Les suites sont ÉCRITES et COMPILABLES
  a priori (APIs vérifiées à la main contre le code existant), mais leur passage doit être
  rejoué par Work/Cursor sur un environnement Gradle : `./gradlew :engine-core:test`.
- Baseline de non-régression à comparer : checkpoint 39 (d340c13) — 1 245 tests
  engine-core, 0 échec. Aucun fichier des familles 1-5 n'a été modifié par cette extension
  (vérifié : seuls des fichiers NOUVEAUX dans `engine-core/src/{main,test}` + docs).
