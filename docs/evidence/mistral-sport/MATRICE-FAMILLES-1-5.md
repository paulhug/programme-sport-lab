# Matrice différentielle — Familles 1 à 5 (Mistral, Sport Intelligence 2027)

Référentiel : `INVENTAIRE-FONCTIONNEL-EXPERIENCE-2027.md` (Work `433c5db`). HEAD de départ : `4fdfc50`.
Légende : ✅ complète et éprouvée · ◐ existante mais incomplète · ✗ absente · ⛞ bloquée par dépendance externe.

## Famille 1 — Coach intelligent et personnalisation

| Exigence | État | Code | Tests | Lacune | Priorité |
| --- | --- | --- | --- | --- | --- |
| Objectifs multiples | ✅ | `GoalPrograms`, `Coach.build` (arbitrages, notices), `CoachPeriodization` | `CoachTrajectoryFamiliesTest` (6), `GoalLifecycleTest`, `LongitudinalRobustnessTest` | — | — |
| Échéances et disponibilités | ◐ | `GoalDates`, `Settings.availability`, `coachMaxMinutes` | couverts partiellement | disponibilités par jour/semaine non modélisées | P2 |
| Adaptation : fatigue, douleurs, reprise | ✅ | `CoachRecovery` (paliers 70/80/90), `Engine.stepSafetyErrors`, red flags | `ProgressionStatesTest`, scénario D | — | — |
| Profil sportif | ✅ | `AthleteProfile` (déclaratif par discipline ; inconnu ≠ supposition ; voulu ≠ dette) | `AthleteProfileTest` (5) | âge transporté, jamais interprété ; niveau = formulation, jamais intensité | — (corrigé cp37) |
| Explication des décisions | ✅ | `SportDecisions` (+`stepId`), `ProgressionStates`, `SportDecisionJson`, fixtures | `SportDecisionsTest` (9), `SportDecisionJsonTest` (7), `FixtureGenerationTest` (3) | — | — |
| Simulation / projection | ✅ | `ScenarioSimulation` (diff avant/après, projection conditionnelle) | tests cp30 | — | — (corrigé) |
| Assistant conversationnel | ◐ | `AssistantTurnPlanner`, `AthleteContext`, `AssistantIntake` (confirmation avant écriture) | tests hérités assistant | contrats déjà présents ; aucune nouvelle capacité moteur requise | P3 |
| Stagnation | ✅ | `ProgressionStates.detectStagnation` (comparable, direction, identité/date) | `ProgressionStatesTest` (10) | — | — |

## Famille 2 — Course à pied et sélections

| Exigence | État | Code | Tests | Lacune | Priorité |
| --- | --- | --- | --- | --- | --- |
| Luc Léger, Cooper, 5–42 km | ✅ | `RunningGoals.protocols` (8), `ShuttleBenchmark` (protocole versionné), pack tests | `RunningProgramsTest` (hérités), `ShuttleBenchmark` | distances libres ✅ (`customProtocol`) | — |
| Allures chiffrées (toute portion courue) | ✅ | `RunningPrograms` + `RunSessions` (échauffement, intervalles, récupérations, retour au calme chiffrés par zones) | `RunTrainingZonesTest` | — | — (corrigé) |
| Types de séances : seuil, tempo, fractionné court/long, VMA, côtes, sorties longues | ✅ | `RunSessions` + `RunTrainingZones` (zones test-fondées) | `RunTrainingZonesTest` (13) | côtes refusées sans relief (donnée GEO) | — (ligne corrigée : datait du HEAD 4fdfc50) |
| VMA | ✅ | `RunTrainingZones.fromTest` (Luc Léger palier complet ; Cooper → Astrand DIT estimation) | `RunTrainingZonesTest` | — | — (corrigé) |
| Zones FC | ✗ | — | — | pas de modèle moteur ; dépend de données capteur (Work) — heuristique d'affichage à définir seulement avec référence FC déclarée | P3 (_gchandle Work) |
| Tests : planification, enregistrement, recalcul | ✅ | `BenchmarkEngine` (planification, spacing, validité), `Recalibration`, `GoalProgress` | `BenchmarkTest`, `Recalibration` hérités | — | — |
| Progression / stagnation | ✅ | `ProgressionStates` + correction Work J | `ProgressionStatesTest` | — | — |
| Sélections (tractions, pompes, gainage, chaise, grip, portage, marches) | ◐ | tests `pushup_max`, `pushup_120`, `pullup_max`, `dips_max`, `hang_max`, `plank_120` au pack ; exercices `ruck`, `suitcase`, `step_up`… | `GripProgramsTest`, etc. | **barèmes institutionnels non intégrés** (nécessite source/version officielle — propriétaire) ; chaise/marches avec charge = présentes comme exercices, pas comme épreuves standardisées | ⛞ (source) + P2 |
| Conversions km/h (tapis) | ✅ | `RunTrainingZones.paceWindow` (km/h par fenêtre) | `RunTrainingZonesTest` | — | — (corrigé) |

## Famille 3 — Musculation, force et calisthenics

| Exigence | État | Code | Tests | Lacune | Priorité |
| --- | --- | --- | --- | --- | --- |
| Machines, charges libres, haltères, barres, kettlebells, poulies | ✅ | pack : 45 équipements, 202 exercices, `LoadKind` (PAIRE « par main », BAR_TOTAL « barre comprise », MACHINE « affichés », ADDED_UNKNOWN_TARE, BODYWEIGHT_PLUS) | `Validator`, `RouteTerrainTest` | — | — |
| Charges/RIR/tempo/repos/séries | ✅ | `Step` + `Validator.stepErrors` ; `WorkReference` (technique + marge exigées) | hérités + `MultisportJournalTest` | — | — |
| Progression des charges | ✅ | `Progression.advise` (un palier, 2 réussites comparables, `maxLoadJump` 10 %, restriction → aucune hausse) | `PrescriptionPlanningTest` hérités, `HyroxProgramsTest` | — | — |
| Poids du corps, grip, calisthenics | ✅ | `GripPrograms` (test-fondé), stations HYROX poids du corps, progressions +2 bornées | `GripProgramsTest` (10) | tractions **lestées** : `BODYWEIGHT_PLUS` existe mais pas de générateur dédié — couvert par `Progression` si lest enregistré | P3 |
| Plateaux | ✅ | `ProgressionStates.detectStagnation` + `PlateauResponse.deload` (90 % proposé, jamais imposé) | `ProgressionStatesTest`, `PlateauResponseTest` | — | — (corrigé cp34) |
| Échauffements/étirements | ✅ | blocs WARMUP/MOBILITY/COOLDOWN dans tous les générateurs ; fiche technique complète par exercice (202) | tous les tests de plans | montée en charge spécifique : `SpecificWarmup` existe | — |
| Alternatives | ✅ | `PlateauResponse.substitution` + exposition Coach | `PlateauResponseTest` | seule paire du pack (pullup→low_row) hors templates MAIN : raccord silencieux documenté | — (corrigé cp34/36) |

## Famille 4 — HYROX et hybride

| Exigence | État | Code | Tests | Lacune | Priorité |
| --- | --- | --- | --- | --- | --- |
| Enchaînement course/stations | ✅ | `HyroxPrograms` (alternance réelle, anatomique, doses reprises, progression charges + répétitions bornées) | `HyroxProgramsTest` (17) | — | — |
| 8 stations | ✅ | pack : `skierg`, `sled_push`, `sled_pull`, `burpee`, `rower`, `farmer`, `wall_ball` + `reverse_lunge`/`step_up` (proches sandbag lunges) | validator | `sandbag` absent du pack (aucun équipement) — substitution non inventée | P3 (pack) |
| Simulations complètes / temps de transition | ◐ | `BrickPrograms` (enchaînements, transitions fondées/inconnues), `MultisportContract` | `MultisportContractTest` (35) | simulation complète HYROX (8 stations + 8 km) non générée ; temps par station non modélisés (aucun standard officiel au pack — ne pas inventer) | ⛞ (standards officiels = source propriétaire) |
| Fatigue / préparation hybride | ✅ | pré-fatigue déclarée (>60 min → endurance seule), `AnatomicalLoad`, `Coach.build` arbitrage | scénario D, longitudinaux | — | — |
| Préparations débutant/intermédiaire/avancé/compétition | ◐ | `HyroxPrograms` adapte par historique d'exposition et reprise | — | pas de niveaux explicites nommés — l'adaptation est par expositions réelles (plus honnête), à confirmer avec Claude pour l'habillage | P3 |

## Famille 5 — Multisport et disciplines combinées

| Exigence | État | Code | Tests | Lacune | Priorité |
| --- | --- | --- | --- | --- | --- |
| Natation, vélo, course | ✅ | pack 1.7.0 `swim_freestyle` (bassin surveillé uniquement), `bike_easy`, `run` | `MultisportContractTest` (eau libre éprouvée) | natation min/100 m : protocole test natation absent (ne pas inventer) | ⛞ (pack) |
| Triathlon, duathlon, swimrun, bike-and-run, personnalisé | ✅ | `BrickPrograms` + `LongDistanceCalibration` (Ironman par discipline, raccord Coach) | `MultisportContractTest` (35), `LongDistanceCalibrationTest` (6) | — | — (corrigé cp34/35) |
| Transitions, métriques par phase | ✅ | `MultisportContract` (adjacence stricte, bornes, mesuré vs annoncé), `BikeReferences` (vitesse fondée), `MultisportProgress` | `MultisportContractTest`, `BikeReferencesTest` (7) | — | — |
| Identité de phases répétées | ✅ | correction Work J : `stepId` stable, rattachement par `Step.id` | `SportDecisionsTest` | — | — |
| Historique/progression par discipline | ✅ | `MultisportProgress` + flux standard `GoalProgress.series` (`discipline:*`) | `MultisportProgressTest` (10) | — | — |
| Clubs / sports externes | ◐ | `Input.activities` (tout sport enregistré compte via `Engine.replay`), disponibilités | — | sports de combat : aucune métrique spécifique au pack — les activités libres restent enregistrées, pas de prescription dédiée (aucun inventaire d'exercices combat = ne pas inventer) | ⛞ (pack) |

## Résumé des priorités moteur (P0 → P2)

- **P2 — F1/F3** : disponibilités structurées (cp32), déchargement plateau (cp34), substitution par douleur (cp34/36), profil déclaratif (cp37 `AthleteProfile`) — tous livrés.
- **P3 restants** : lesté dédié, niveaux HYROX nommés, `sandbag` pack, barèmes institutionnels (source externe requise). Calibrage Ironman livré cp34/35.

Lane construction : les lignes P0/P1/P2 datées du HEAD 4fdfc50 sont résolues sur le HEAD actuel ; vérifier chaque ligne contre le code avant tout nouveau travail (la matrice doit suivre le HEAD, pas l’inverse).
