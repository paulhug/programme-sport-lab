# Contrat de réception — consolidation canonique Sport (SportReasons / StepPrescriptions)

Branche : `grokbot3/sport-canonical-consolidation` (dépôt `paulhug/programme-sport-lab`), empilée sur #34
(`grokbot3/cw-engines-002-vma-units`, `f9a7f20`) ← #32 (`6a21b22`) ← #30 (`4b0b6e1`) ← #24 (`e6723468`).
Jumelle produit : `paulhug/programme-sport` branche `grokbot3/sport-canonical-port` (depuis #106 `82461af4`).

## 1. Ce qui est canonique
- `SportReasons` (codes typés, faits, références, alternatives ; `legacyText` = chaîne historique exacte),
  `StepPrescriptions`, `HyroxChain`, `SessionDurations`, `CooperEstimate`, `RunTrainingZones`, `HyroxPrograms` :
  **octet pour octet identiques** au laboratoire et au portage Android (vérifié par `diff`).
- `SportFacts` n'est **pas** le candidat canonique et n'est pas introduit.

## 2. Ce que la consolidation rassemble
| Source | HEAD vérifié | Reçu |
|---|---|---|
| #30 typed reasons | `4b0b6e1d` | intégral (base de la pile) |
| #32 rare codes | `6a21b22b` | intégral : restriction Hyrox course/échauffement/retour, filtre poids du corps tous blocs, 15 tests |
| #34 VMA units | `f9a7f205` | correction d'unité km/h→m/s (gardée) ; **formule Cooper déplacée** vers `CooperEstimate` (voir §3) |
| Grok `grok/cw-engines-002-reception` | `3a281437` | cherry-pick propre (`438c2cf`) : référence liée Léger/Cooper sur `RUN_REFERENCE_MISSING` / `GUIDANCE_TAKE_RUN_TEST` |
| #24 free-run goals | `e6723468` | déjà la base : `RunningGoals.realizedObservations` + série `realized:run` |

## 3. VMA : mesure, estimation, politique de prescription (séparées)
- **Mesure (Luc Léger)** : `RunTrainingZones` = fichier Android `15a15423` repris tel quel. km/h (8 + 0,5 × palier,
  Léger et al. 1988) ÷ 3,6 → m/s ; VMA = **dernier palier entièrement réussi** (navette = `ShuttleBenchmark.count`,
  sinon palier − 1 ; aucun palier réussi → aucune VMA).
- **Estimation (Cooper)** : `CooperEstimate.estimate(d)` — VO2max = (d − 504,9)/44,73 (Cooper 1968), VMA km/h =
  VO2max/3,5 (Léger & Mercier 1984), domaine 8–25 km/h (`withinValidity`). **Non branchée** sur la prescription.
- **Politique** : `RunTrainingZones.fromCooper` = `null` ; `applicable()` ne dérive aucune zone d'un Cooper
  (décision produit). Un Cooper enregistré reste un **vrai résultat de test** (objectifs, records, comparaisons) et
  apparaît comme `Reference(COOPER_ESTIMATE, id, at)` sur le refus. `RUN_ZONES_FROM_COOPER_ESTIMATE` reste déclaré
  mais devient inatteignable (contre-épreuve `RunZonesFromCooperEstimateIsUnreachableByProductPolicy`).

## 4. Golden (base historique `e6723468` inchangée)
Corrections nommées, mesurées (`docs/evidence/cw-engines-002/golden-deltas.txt`) :
`scenarios=2314 unchanged=1543 a=129 b=26 c=102 d=80 f=14 g=160 h=270`.
- (g) ré-enregistrée (mêmes 160 clés) : seule la base du palier change, aucune allure.
- (h) 270 scénarios : deux phrases Cooper → textes Android exacts. Détail : `golden-cooper-policy.md`.

## 5. Codes ajoutés (présents des deux côtés, émis côté Android)
- `LOAD_REFERENCE_NOT_CONFIRMED` (INFORMATION) : charge d'une exposition antérieure non confirmée dans le matériel
  du jour (`LoadKind.EQUIPMENT_UNKNOWN`, existant ; aucun doublon créé).
- `SESSION_TYPE_NOT_APPLICABLE` (REFUSAL) : `HILLY_WALK` hors marche/ruck (validation Android ; chaîne Android conservée).

## 6. Divergences de modèle connues (non résolues ici)
- Android `domain-model` : `ActivityState` à 7 états (lab : 3), `ActivityFacts`, `Activity.corrected`, réglages
  de guidage/fuseau, batterie/engagements déplacés dans `SportPlanningModel.kt`, libellé `EQUIPMENT_UNKNOWN` différent.
- Règles Android plus strictes, gardées dans le portage, **pas** dans le laboratoire : porte de sortie longue
  (effort continu démontré, VERIFIED, ≤ 28 j ; la continuité déclarée/PAR_DEFAULT n'ouvre plus la porte), ruck
  démontré (dernière sortie dont charge ET durée sont démontrées), garde VERIFIED/conflits de `CoachRecovery`,
  `ActiveDuration.admissibleSeconds` (VERIFIED, sans conflit). Aligner le laboratoire = décision produit.

## 7. Réception
- Lab : `gradle :engine-core:test` → 157 classes, 1509 tests, 0 échec (JDK 17, Gradle 9.6.0).
- Aucune modification de `SportPlanner.kt`, de `main`, des PR #27–29 ni des branches d'autres agents.
- Libellés : (c)/(d) restent appliqués au laboratoire ; **non portés** côté Android (wording = Claude).
