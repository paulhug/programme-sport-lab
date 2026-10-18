# CW-ENGINES-002 — Causes et décisions typées des moteurs Sport « à la demande »

Livré par Grok Bot 3 sur `grokbot3/cw-engines-002-typed-reasons` (PR brouillon #30, tête `4b0b6e1`, base `e6723468`, HEAD de PR #24).
Architecture canonique retenue : `SportReasons` + `StepPrescriptions`. La variante `SportFacts`
(`grok/cw-engines-002-faits`, `0dc52a1`) n'est pas retenue ; son historique GitHub n'est pas supprimé.

Réception (`grok/cw-engines-002-reception`, rejouée sur `4b0b6e1`, sans reprendre le chantier des codes rares de la PR #32) :
le fait « VMA absente ou inutilisable » est ajouté sur `facts.reference` du code existant `RUN_REFERENCE_MISSING`
(pas un second moteur, pas de phrase nouvelle). Ce complément de fiabilité n'est pas un prérequis des PR Android #106 et #107.
Demande : CV-MOTEURS-1 (`CONVERGENCE-EXPERIENCE-20261018.md` §3.8) et CW-ENGINES-002 (`CLAUDE-WORK-RELAYS.md`),
`paulhug/programme-sport@06429c10` (branche `claude/youthful-faraday-jfif52`).

## 1. Principe : double écriture, aucune décision changée

Chaque phrase historique (refus, avis, ajustement) est écrite **avec** une raison typée `SportReasons.Reason`, et
`Reason.legacyText` est exactement cette phrase. Les anciennes API (`build`, `propose`) délèguent aux nouvelles
(`explain`, `proposeExplained`) et rendent `…report` / `…proposal` : signatures et chaînes conservées, mêmes
décisions. Pendant le portage Android, l'application peut lire l'une ou l'autre. Les preuves sont au §6.

## 2. Types et API (module `engine-core`, package `com.programmesport`)

| API | Retour | Contenu |
|---|---|---|
| `SessionOnDemand.proposeExplained(pack, input, now, request, tests)` | `SessionOnDemand.ExplainedProposal` | `proposal` (= `propose`), `refusals`, `notices`, `intents`, `prescriptions` |
| `RunSessionsOnDemand.explain(pack, input, tests, now, kind, budget)` | `RunSessionsOnDemand.Explained` | `report` (= `build`), `refusals`, `notices`, `intents`, `prescriptions` |
| `MultisportOnDemand.explain(pack, input, now, kind, budget, equipment, sessionType)` | `MultisportOnDemand.Explained` | idem |
| `HyroxPrograms.explain(pack, input, now, goalId)` | `HyroxPrograms.Explained` | idem + `eligibility` |
| `HyroxPrograms.eligibility(pack, input, goalId)` | `Eligibility` | `eligible`, `goalId`, `goalQuality`, `hybridGoal`, `qualitiesOpeningFormat` |
| `HyroxChain.of(report \| explained \| plan)` | `HyroxChain.Chain?` | phases, transitions (forme `ChainedPlan`) |
| `RunSessionsOnDemand.longRunGate(input, now)` | `LongRunGate` | `open`, `reference` (id, date, provenance, verdict, continuité), `admissibleSeconds`, `requiredSeconds` |
| `MultisportOnDemand.volumeReference(activity, sport)` | `VolumeReference` | `COUNTED` / `DURATION_REJECTED` / `OTHER_SPORT` |
| `CoachRecovery.occurrences(pack, input, goal, now)` / `relevance(...)` | `Occurrence` / `Relevance` | `COUNTED` / `PRACTICED_NOT_COUNTED` / `NOT_RELEVANT` |
| `SessionDurations.compare(plan)` | `Comparison` | `engineMinutes` (Coach), `presentedSeconds/Minutes` (portage `PlanDurations`), `deltaMinutes` |

`SportReasons.Reason(engine, code, legacyText, facts, alternative)` ; `kind` = `REFUSAL | GUIDANCE | ADJUSTMENT | INFORMATION`.
`Facts` : champs nullables **unités dans le nom** (`requestedMinutes`, `referenceSeconds`, `carriedKg`,
`paceSecondsPerKm`, `vmaMetersPerSecond`, `percent`, `gapDays`…), `reference` (`kind`, `id`, `at` en ms epoch UTC,
`provenance: Origin`, `admissibility`, `continuityDemonstrated`), `load: Load` (convention du modèle), `detail`
(diagnostic seulement, jamais affiché). **Inconnu = `null`** : aucun champ n'est rempli par défaut.
`Alternative(action, minutes?, sport?, runKind?)` : action proposée, avec ses paramètres réels.

`StepPrescriptions.Prescription` par étape : `role` (WARMUP, WORK, RUN_SEGMENT, STATION, CORE, MOBILITY, COOLDOWN),
`effort` (VERY_EASY … HARD, UNKNOWN si aucune intention moteur), `workType`, `dose` (CONTINUOUS_DURATION,
TIMED_SETS, REPETITIONS, DISTANCE), `sets`, `reps`, `seconds`, `distanceM`, `perSide`, `restSeconds`, `tempo`, `rir`,
`pace` (`low`/`high` s/km, `basis` DECLARED_EASY_PACE | DEFAULT_PRUDENT_PACE | LEGER_TEST | COOPER_ESTIMATE, `basisAt`,
`zone`), `load` (`convention` dont BODYWEIGHT explicite, `unit` = « kg » seulement si une masse est chiffrée, `known`,
`basis` REFERENCE_EXPOSURE | CONFIRMED_EQUIPMENT | PROGRESSION | CATALOGUE | UNKNOWN_TO_CHOOSE | NOT_APPLICABLE),
`carried` (charge portée du ruck : `kg`, `basis` FROM_REFERENCE | UNKNOWN, `referenceId`, `maxBodyweightPercent`), `fromEngine`.

Table des codes **observés** sur la matrice (genre, moteurs, occurrences, actions, faits renseignés) :
`docs/evidence/cw-engines-002/code-table.md`. Elle est générée par `CwEngines002TypedTest`, sans saisie à la main.

## 3. Contrat d'intégration Codex (Android)

1. Appeler `proposeExplained` (ou `explain`) **à la place** de `propose`/`build` : `proposal`/`report` est
   identique octet pour octet à l'ancien retour (hors corrections §5). On migre écran par écran, sans casser l'existant.
2. Décider sur `code` / `kind` / `alternative.action`, **jamais** sur `legacyText` (texte susceptible d'être reformulé).
3. `refusals` et `proposal.blockers` sont de même longueur et dans le même ordre ; il en va de même pour `notices`.
   Un plan non nul ⇒ `refusals` vide.
4. `intents` est indexé par `Step.id` du plan final. `prescriptions` couvre toutes les étapes, dans l'ordre du plan.
5. Dates : `Long` ms epoch UTC. L'application convertit en Europe/Paris pour l'affichage.
6. Types non `@Serializable` : ils sont lus en mémoire, aucun stockage n'est requis. Pour les persister, ajouter la
   sérialisation dans un lot dédié.
7. `LoadKind.EQUIPMENT_UNKNOWN` (lab, checkpoint 46) : **déjà présent** dans la convergence Android
   (`paulhug/programme-sport` PR #106, tête `82461af4`). Il figure dans `domain-model/.../Model.kt` et ses branches de
   présentation sont dans `experience-2027/.../TrainingPrescription.kt` (« Charge inconnue · à saisir après
   réalisation »). **Aucun correctif n'est demandé à Codex.** L'écart ne concernait que l'ancienne copie
   `claude/youthful-faraday-jfif52@06429c10`, antérieure à ce raccord.

## 4. Contrat de présentation Claude (Experience)

| Code | Action proposée (`alternative.action`) | Données à montrer (faits) |
|---|---|---|
| `INVALID_DURATION` | — (corriger la durée) | `requestedMinutes`, bornes `minMinutes`–`maxMinutes` |
| `CONTRADICTORY_EQUIPMENT_REQUEST` | — (choisir « sans matériel » OU « salle ») | — |
| `DISCIPLINE_EXCLUDED_TODAY` | `CHOOSE_OTHER_DISCIPLINE` | `sport`, `sports` |
| `SESSION_ALREADY_ACTIVE` / `PROPOSAL_DECLINED_TODAY` | `RESUME_OR_STOP_SESSION` / — | — (deux causes distinctes, une seule phrase historique) |
| `RED_FLAG_PAIN` | `CONSULT_PROFESSIONAL` | `painIds` |
| `PAIN_ZONE_BLOCKS_DISCIPLINE` | — | `painIds`, `bodyZones`, `stepId`/`exerciseId` |
| `RESTRICTION_NO_RUN_OR_IMPACT` | — | `painIds` |
| `DISCIPLINE_PAUSED` | `REACTIVATE_DISCIPLINE` | `sport` |
| `EQUIPMENT_NOT_CONFIRMED` / `POOL_NOT_CONFIRMED` | `CONFIRM_EQUIPMENT_FOR_SESSION` / `CONFIRM_SUPERVISED_POOL` | `equipmentIds` |
| `BUDGET_TOO_SHORT` | `REQUEST_AT_LEAST_MINUTES` (`minutes`) | `budgetMinutes`, `requiredMinutes` |
| `NO_MAIN_EXERCISE_LEFT` | `REQUEST_MOBILITY` | — |
| `CLIMBING_NOT_PRESCRIBABLE` / `SWIM_INTERVALS_UNSUPPORTED` | `RECORD_FREE_PRACTICE` | `sport`, `multisportKind` |
| `RUN_REFERENCE_MISSING` + `GUIDANCE_TAKE_RUN_TEST` | `TAKE_RUN_TEST` | `maxAgeDays`, `runKind`, `reference` |
| `GUIDANCE_EASY_RUN_AVAILABLE` | `SWITCH_TO_EASY_RUN` (`runKind` = EASY) | — |
| `LONG_RUN_NO_BASE` / `LONG_RUN_BASE_TOO_SHORT` | `BUILD_EASY_RUN_BASE` | `referenceSeconds`, `requiredSeconds`, `reference` (date, provenance) |
| `HYROX_GOAL_REQUIRED` | `CREATE_HYROX_GOAL` | — |
| `EASY_PACE_MISSING` / `EASY_PACE_DEFAULT` | `SET_EASY_PACE` | `paceSecondsPerKm` (défaut dit comme tel) |
| `LOAD_UNKNOWN_EQUIPMENT` | — (« à choisir », jamais 0 kg) | `equipmentIds`, `rir` |
| `LOAD_FROM_REFERENCE` | — | `load` (convention), `reference` (activité, date) |
| `CARRIED_LOAD_UNKNOWN` / `…_FROM_REFERENCE` | `ENTER_CARRIED_LOAD_AT_END` | `maxCarriedBodyweightPercent` / `carriedKg` + `reference` |
| `DURATION_BELOW_BUDGET` | — | `estimatedMinutes`, `budgetMinutes` |

Les autres codes, et ceux qui ne sont pas observés sur la matrice, sont décrits dans `SportReasons.Code`.
**Le moteur ne fournit aucun libellé nouveau** : titres de phase, métriques et notes d'enchaînement (`ChainedPhase.titleFr`,
`metricFr`, `chainedNoteFr`) sont rédigés par Experience à partir des faits ci-dessus.

### HYROX → `ChainedPlan` (D1)
`HyroxChain.of(...)` lit le plan **déjà validé** par `HyroxPrograms`, sans seconde composition :

- une phase d'échauffement ;
- une phase par course (`sportKey = "run"`, `pace` avec base `DECLARED_EASY_PACE`) ;
- une phase par station (`sportKey = "hyrox"`, `exerciseId`) ;
- une phase de retour au calme.

Les transitions relient les phases du bloc principal, avec **`plannedSeconds = null`** : le moteur ne prescrit pas de
durée de transition. Les invariants sont ceux de `ChainedPlan`. Le test les vérifie contre une copie verbatim de
`ChainedSession.kt` (`engine-core/src/test/.../experience/training/ChainedSession.kt`).
Correspondance : `ChainedPhase(id, order, sportKey, titleFr = <Experience>, stepIds)`,
`ChainedTransition(fromId, toId, plannedSeconds, basisFr = basis)`.

### HYROX à la demande : quand est-ce possible ?
La règle existante est exposée et testée, pas changée. Il faut un objectif **actif** dont la qualité est transférée par le
sport `hyrox` du pack : aujourd'hui `hybrid`, `aerobic` et `legs`. **Un objectif aérobie ouvre donc aussi le format** ;
`eligibility.hybridGoal` permet à Experience de dire si c'est un objectif HYROX proprement dit. Sans objectif éligible, le
refus porte le code `HYROX_GOAL_REQUIRED` et l'action `CREATE_HYROX_GOAL`. La voie `SessionOnDemand` (`SessionKind.HYROX`)
suit exactement la même éligibilité.

## 5. Défauts métier démontrés et corrigés (seuls écarts au golden)

Ces écarts sont nommés dans `CwEngines002GoldenTest.Corrections` : tout autre écart fait échouer le test. Les comptes
réels sont dans `docs/evidence/cw-engines-002/golden-deltas.txt`.

| # | Défaut | Correction | Scénarios touchés |
|---|---|---|---|
| a | « Aucun template de référence… » ajouté **après** une cause réelle (refus multisport, HYROX sans objectif, escalade…) | émis seulement si aucune cause n'a été dite | 129 |
| b | Demande « sans matériel » + « salle équipée » affichée comme « Durée demandée invalide » | phrase propre « Demande contradictoire… » (code `CONTRADICTORY_EQUIPMENT_REQUEST`) | 26 |
| c | « la demande à la demande » | « la séance à la demande » | 102 |
| d | anglicisme « sac à dos comfortable » | « confortable » | 80 |
| f | Course typée : la même restriction répétée une fois par étape (×4) | dédoublonnée | 14 |

Libellés **a–f** : Claude reste propriétaire de la formulation finale. Les phrases b et c sont des corrections minimales,
pas une rédaction Experience. Le point §9 « non strictes déclarées » (`FirstAssessment`, hors des 4 moteurs, test
existant `FirstTrainingTest`) **n'est pas modifié** ; il est laissé à Claude.

## 6. Cohérence sportive (D) : règles exposées, aucune modifiée

- **Randonnée vs marche** : seule une activité `walk` à durée admissible est une référence de volume de marche.
  `hike`, absent du pack, est `OTHER_SPORT` : ce n'est pas une référence, et la marche reste « volume prudent ».
  CoachRecovery inclut `hike` dans les sports à preuve de durée, mais aucune qualité du pack ne la rend pertinente.
  Recommandation à Experience : intituler la discipline « Marche » ou « Marche / randonnée » sans laisser entendre qu'une
  randonnée saisie compte.
- **Continuité déclarée** : `longRunGate` ouvre la sortie longue si la **dernière course admissible** dure ≥ 2400 s
  admissibles. Aucune fenêtre de récence, aucune exigence de provenance : une course manuelle `CONTINUOUS` et une course
  importée `PAR_DEFAULT` de 45 min l'ouvrent toutes deux. `PAUSES_DECLARED` sans durée active n'est pas admissible.
  `reference.provenance`, `reference.admissibility` et `continuityDemonstrated` sont exposés pour que l'application
  **dise** sur quoi repose l'ouverture. `continuityDemonstrated == true` seulement si la continuité est mesurée
  (durée active et `CONTINUOUS`). Une continuité seulement déclarée (`CONTINUOUS` sans durée active) et une durée
  écoulée `PAR_DEFAULT` ouvrent aussi : les deux ont `continuityDemonstrated == false` et `ADMITTED_ELAPSED_VOLUME`.
  Ce qui les distingue reste `Activity.effortContinuity`, déjà porté par l'activité ; il n'est pas recopié sur
  `Reference`. La porte n'est ni durcie ni assouplie. Exiger une continuité démontrée serait une décision
  physiologique : elle n'est pas prise ici.
- **VMA absente ou inutilisable** : un seul code, `RUN_REFERENCE_MISSING`, et la même phrase historique.
  `facts.reference == null` signifie qu'aucun Luc Léger ni Cooper n'existe. Une `reference` non nulle
  (`LEGER_TEST` ou `COOPER_ESTIMATE`, avec `id` et `at`) signifie qu'un test de ces protocoles existe mais que
  `RunTrainingZones.applicable` le rejette (périmé, incomplet ou non standardisé). Aucune vitesse n'est inventée.
  L'action reste `TAKE_RUN_TEST`. La même référence est portée par `GUIDANCE_TAKE_RUN_TEST`. La matrice n'a pas
  de test périmé : le fait est prouvé par `CwEngines002ContractsTest`, pas par le décompte de couverture.
- **Occurrence vs dose en reprise** : `CoachRecovery.relevance` distingue `PRACTICED_NOT_COUNTED` (pratiquée et
  pertinente, mais durée rejetée par Sport 50) de `COUNTED`. La décision `review` est inchangée : le test vérifie sur toute
  la matrice que la dernière occurrence `COUNTED` est exactement `lastRelevantAt`.
- **Durées** : `Coach.estimateMinutes` (4 s/rép., 600 s/km, sans installation, arrondi supérieur) décide des refus.
  `PlanDurations` d'Experience (3,5 s/rép. ou tempo, 360 s/km, installation 60/30 s, arrondi au plus proche) affiche.
  `SessionDurations.compare` expose les deux et leur écart. Adopter l'une pour l'autre déplacerait des refus « budget
  insuffisant » : c'est une décision produit, qui n'est pas prise ici.

## 7. Limites restantes

- Sur 77 codes, 19 ne sont pas produits par la matrice (voir `unused` dans `code-coverage.txt`) : chemins rares
  (substitution de douleur, progression de station HYROX, Cooper, chevauchement anatomique…). Leur comportement
  historique est couvert par les tests existants, mais leurs faits typés ne sont pas vérifiés scénario par scénario.
- Pas d'effort chiffré (RPE, fréquence cardiaque) : `effort` est une catégorie lue des règles existantes (drapeau `hard`,
  zone, type) ; aucun seuil nouveau.
- Types non sérialisés ; pas d'intégration Android (Codex) ni de libellés Experience (Claude) dans cette PR.
- `ChainedSession.kt` (D1) existe sur `claude/youthful-faraday-jfif52@06429c10`, mais pas sur la tête de la PR #106
  (`82461af4`). L'adaptateur `HyroxChain` attend donc que Codex reçoive ce type.
- Modules `map-v2`, `route-safety-v2` et `route-export-v2` : échecs **préexistants** et identiques à la base (11/15,
  1/8, 12/12, `NoSuchElementException`), dans des modules non touchés.
