# Contrat géographique pour Mistral (sport) — candidat, sans coaching

Ce que l'Outdoor fournit à la planification sportive, et ce qu'il ne fournit PAS. Source : `MultisportPlanner.Plan`,
`Multisport.Report`, `OutdoorPipeline.Report`. Aucune allure, aucune charge, aucune recommandation d'entraînement.

## Phases (segments ordonnés)
| Champ | Sens | Inconnu possible |
|---|---|---|
| `segmentId`, `position`, `discipline` | ordre et discipline (nage eau libre, vélo, course, marche, pagaie, libre) | non |
| `lengthM` | longueur MESURÉE sur la géométrie | null si pas de géométrie |
| `declaredDistanceM` | distance annoncée (organisateur/fichier) — jamais substituée à la mesure | oui |
| `ascentM` / `descentM` | D+/D- (hystérésis 3 m), source citée (`sources`) | null si relief partiel ou sans objet (eau) |
| `origin` | ROUTED (IGN/BRouter) · IMPORTED · MANUAL · NONE | — |
| `provenance` | fournisseur, empreinte de la demande et de la réponse brute | null si manuel sans source |
| `state` (planificateur) | ROUTED, REUSED, KEPT_*, WATER_TRACE_MISSING, NO_REQUEST, UNREACHABLE, UNSUPPORTED, FAILED | — |

## Transitions
`T1…Tn`, emplacement choisi (peut différer de la fin du segment précédent ET du début du suivant : `gapBeforeM`,
`gapAfterM` mesurés). Durée = **seulement** si saisie par la personne (`userDurationS`) ; jamais estimée.

## Incertitude
- `report.complete` faux dès qu'il manque une géométrie, qu'une lacune > 50 m existe ou qu'un calcul a échoué.
- Durées : uniquement via les règles existantes `RouteDuration` (null si relief inconnu en trail/marche) ; aucune
  durée multisport totale n'est produite par l'Outdoor.
- Nage : `NO_WATER_SAFETY_GUARANTEE` toujours présent ; jamais calculée sur routes/sentiers.
- Tout résultat porte un jeton : un calcul tardif (`publishable == false`) ne doit jamais alimenter un plan.

## Ce que Mistral ne doit pas déduire
Une distance déclarée n'est pas une distance mesurée ; un D+ null n'est pas un parcours plat ; une transition sans
durée n'a pas une durée nulle ; un segment UNREACHABLE n'a pas de géométrie, même si une ancienne existait.
