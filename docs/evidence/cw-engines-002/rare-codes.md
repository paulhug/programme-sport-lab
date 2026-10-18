# CW-ENGINES-002 — les 19 codes non exercés par la matrice golden

Base : `4b0b6e1` (PR #30, `grokbot3/cw-engines-002-typed-reasons`). Branche : `grokbot3/cw-engines-002-rare-codes`.

## Verdict SportReasons / SportFacts

Aucun verdict Grok publié n'a été trouvé.
- Recherche dans les PR, branches et docs de `paulhug/programme-sport` (144 branches) et `paulhug/programme-sport-lab` (34 branches).
- Deux branches liées existent sans PR : `grok/cw-engines-002-faits` (`0dc52a1`, SportFacts) et `grok/cw-engines-002-reception` (`5dfa3ce`). Cette dernière est construite sur `02fe9a6`, donc sur SportReasons.

Conséquence : ce lot n'étend aucune API.
- Aucun nouveau code, aucun nouveau champ.
- Les scénarios sont des entrées de moteur pures (activités, douleurs, matériel, tests, réglages, pack) : ils sont portables vers l'architecture retenue.

## Classement (lu dans le code, confirmé sur le moteur réel)

| Code | Classe | Justification | Test |
|---|---|---|---|
| SESSION_EQUIPMENT_NONE_IN_CATALOG | atteignable | sélection de séance sans aucun id du catalogue (SOD:335) | `SessionEquipmentNoneInCatalogAndFocusNotCovered` |
| FOCUS_NOT_COVERED | atteignable | focus PULL avec matériel effectif vide (SOD:419) | idem |
| BODYWEIGHT_ONLY_STEP_REMOVED | atteignable | « sans matériel » + tractions dans l'historique (SOD:1062) | `CwEngines002BodyweightOnlyWarmupTest` |
| BODYWEIGHT_ONLY_CONFLICT | atteignable | charge connue non poids du corps (squat aux haltères confirmés) ; avant correctif, aussi via l'échauffement scap_pull orphelin (défaut 2) | `BodyweightOnlyConflictFromAWeightedHistoryLoad` |
| HARD_STEP_REMOVED_FOR_RECOVERY | atteignable | objectif poussée, dernière exposition il y a 10 j (« Reprise prudente ») | `HardStepRemovedForRecovery` |
| PAIN_STEP_REMOVED_REPLACEMENT_LOAD_UNKNOWN | atteignable | douleur poignet : pullup → low_row (câble), charge à reconstruire | `PainStepRemovedBecauseTheDirectReplacementLoadIsUnknown` |
| ANATOMICAL_LOAD_HIGH | atteignable | SkiErg difficile il y a 6 h (épaule, poignet ≥ 1,0) sans fatigue poussée/tirage, puis séance avec pompes/tractions difficiles. Une charge sur le même motif est masquée par SAFETY_REFUSAL (« Espacement ou fatigue »), et les séances à focus n'ont pas d'étape difficile. | `AnatomicalLoadHighWhen…` |
| STATION_EXCLUDED | atteignable | douleur zone sur une station (Hyrox:316) | `StationExcludedAndNoStationCompatible` |
| NO_STATION_COMPATIBLE | atteignable | toutes les stations écartées (Hyrox:320) | idem |
| RUN_ZONES_FROM_COOPER_ESTIMATE | atteignable | Cooper valide (standardisé, ≤ 28 j) sans Luc Léger | `RunZonesFromCooperEstimate` |
| STATION_DOSE_FROM_REFERENCE | atteignable | exposition complète avec prescription d'origine (WorkReference.issues vide) | `StationDoseFromReferenceAndRepsProgression` |
| STATION_REPS_PROGRESSION | atteignable | deux expositions complètes comparables réussies avec la marge | idem |
| RECOVERY_REDUCES_HYBRID | sous conditions | visible seulement si la séance réduite échoue (ex. reprise à 10 j + aucune station possible) ; sinon c'est HYBRID_VOLUME_CAPPED qui porte la cause | `RecoveryReducesHybridIs…` |
| PLAN_INVALID | sous conditions | réglage invalide `easyPace = 0` → « Allure manquante » (Run:291, Hyrox:353). Désormais aussi : course hybride dans une zone douloureuse (défaut 1). | `PlanInvalidOnlyWith…`, `CwEngines002HybridPainSafetyTest` |
| NO_TEMPLATE | sous conditions | seulement avec un pack privé de foundation ou mobility ; le pack livré les contient | `NoTemplateOnlyWith…` |
| RECOVERY_EXPLANATION | inaccessible | condition `returnPercent < 70` ; CoachRecovery ne rend que 70/80/90/100/null (→ 100) | contre-épreuve `RecoveryExplanationIsUnreachable…` (balayage 0–120 j × 0–3 reprises) |
| STATION_LOAD_PROGRESSION | inaccessible | selectStations n'admet qu'une valeur unique (`values.singleOrNull() ?: minKg`). Une valeur unique n'a pas de palier suivant ; une plage reste « bornes sans paliers » ; deux valeurs ne donnent aucune station. La règle Progression progresserait avec 20 → 22 kg. | contre-épreuve `StationLoadProgressionIsUnreachable…` |
| RUN_KIND_NOT_PRESCRIBABLE | inaccessible (défensif) | n'est émis que si GUIDANCE est le seul bloqueur ; un refus du moteur course porte toujours sa cause | contre-épreuve sur toute la matrice de contextes × types × 30/60 min |
| PAIN_SUBSTITUTION | inaccessible avec le catalogue actuel | substitution comparable = poids du corps → remplaçant sans matériel hors zones douloureuses. Aucun remplaçant direct ne l'est (push : mêmes zones ; pull → low_row câble ; grip/run : aucun autre). | contre-épreuve catalogue + moteur ; échouera dès qu'un tel remplaçant sera ajouté |

« Non testable sans capacité extérieure » : aucun des 19 codes.

## Défauts démontrés

1. **Sécurité, corrigé (`97e733c`).** Hybride + douleur « zone » au genou : HyroxPrograms écartait les stations mais prescrivait les segments de course, l'échauffement et le retour au calme courus, alors que le moteur course refuse la course pour la même douleur.
   - Correctif : la même règle `Engine.stepSafetyErrors` s'applique aux étapes non-stations.
   - Course touchée : refus PLAN_INVALID (phrase existante).
   - Étape d'échauffement ou de retour au calme touchée : retirée avec PAIN_STEP_REMOVED (phrase existante).
   - Coach.build est couvert.
2. **Cohérence, corrigé (`12fb5cc`).** « Sans matériel » + tractions dans l'historique : la séance était refusée (BODYWEIGHT_ONLY_CONFLICT sur scap_pull) alors qu'une séance au poids du corps est faisable.
   - Cause : seul le bloc MAIN était filtré.
   - Correctif : en mode sans matériel, toutes les étapes passent le filtre.
3. **Sécurité, NON corrigé (décision requise).** Unité de la VMA : RunTrainingZones lit `ShuttleBenchmark.speed` (km/h) comme des m/s, et le Cooper `d × 105 / 12 000` donne 22,75 m/s pour 2600 m.
   - Le moteur prescrit du fractionné à 87–99 s/km (Léger palier 6) et 42–48 s/km (Cooper 2600 m).
   - Reproduction : `CwEngines002VmaUnitsDefectTest` (@Ignore, rouge si activé).
   - Corriger déplacerait 160 scénarios golden et l'attente de RunTrainingZonesTest ; le golden ne doit être ni réenregistré ni assoupli.
   - Absent des branches `main` des deux dépôts.

Le golden est inchangé : 2314 scénarios, mêmes corrections a/b/c/d/f, mêmes comptes.
