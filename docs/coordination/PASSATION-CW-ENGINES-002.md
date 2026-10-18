# Passation CW-ENGINES-002 → Codex (Android) et Claude (Experience) : réception sélective

Source : `paulhug/programme-sport-lab`, branche `grokbot3/cw-engines-002-typed-reasons`, code testé `02fe9a6d`
(base `e6723468`, PR #24). PR brouillon : **#30** https://github.com/paulhug/programme-sport-lab/pull/30 (base `vibe/free-run-goals-ef47ff`). Rien n'est fusionné. Aucune action n'est
imposée : chacun prend ce qui lui sert.

## À prendre, à laisser
| Élément | Fichier | Codex | Claude |
|---|---|---|---|
| Causes typées (77 codes, faits, alternatives) | `engine-core/.../SportReasons.kt` | prendre : décider sur `code`/`alternative`, jamais sur le texte | prendre : table code → action → faits (contrat §4) |
| API `explain` / `proposeExplained` (anciennes API inchangées) | 4 moteurs | prendre écran par écran ; `build`/`propose` restent valides | — |
| Prescription par étape | `StepPrescriptions.kt` | prendre si l'affichage doit lire rôle/effort/base | prendre pour les libellés (aucun libellé moteur) |
| HYROX → `ChainedPlan` | `HyroxChain.kt` | recevoir `ChainedSession.kt` (absent de #106) puis convertir | écrire `titleFr`/`metricFr` ; transitions = durée inconnue |
| Éligibilité HYROX | `HyroxPrograms.eligibility` | facultatif | dire « objectif HYROX » seulement si `hybridGoal` |
| Deux durées | `SessionDurations.compare` | ne pas mélanger : le moteur décide, Experience affiche | afficher la durée Experience ; ne pas l'opposer à un refus « budget » |
| Points D (marche/randonnée, sortie longue, occurrence/dose) | contrat §6 | lecture seule | formulations (ex. « Marche ») |
| 5 corrections de phrases (a, b, c, d, f) | contrat §5 | aucune action | reformuler librement b et c |

## Rien à faire
- `LoadKind.EQUIPMENT_UNKNOWN` est déjà présent dans #106 (modèle et présentation) : **aucun correctif Codex**.
- Aucune règle physiologique n'a changé. Les décisions ouvertes (continuité de la sortie longue, formule de durée,
  HYROX ouvert par un objectif aérobie ou jambes) sont des choix produit : rien n'est à appliquer.
- Les PR planning #27 et #28 (Grok Bot 2) n'ont pas été touchées.

Références : `docs/contracts/CW-ENGINES-002-TYPED-REASONS.md`, `docs/evidence/cw-engines-002/`,
`docs/coordination/HANDOFF-GROKBOT3-CW-ENGINES-002.md`.

## Complément de réception (pas un prérequis de #106/#107)

Rejoué sur la tête `4b0b6e1` de la PR #30, branche `grok/cw-engines-002-reception`. Seul ajout moteur :
`facts.reference` du code existant `RUN_REFERENCE_MISSING`. Null = aucun Luc Léger ni Cooper. Non null =
test présent mais rejeté par `RunTrainingZones.applicable`, avec son `id`, sa date et son genre
(`LEGER_TEST` ou `COOPER_ESTIMATE`), sans `vmaMetersPerSecond`. Les tests verrouillent aussi l'éligibilité
HYROX réelle : `hybrid`, `aerobic` et `legs` ouvrent le format ; 45 min sur une séance de 56 min reste
`BUDGET_TOO_SHORT`, jamais `HYROX_GOAL_REQUIRED`.

`SportFacts` (`grok/cw-engines-002-faits` @ `0dc52a1`) n'est pas l'architecture à porter. Les codes rares
restent la PR #32. Claude garde les mots visibles ; Codex intègre quand la convergence Android est stable.
