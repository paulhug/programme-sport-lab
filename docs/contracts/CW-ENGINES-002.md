# CW-ENGINES-002 — sorties typées des moteurs sportifs

Contrat de raccord pour l'Experience (Claude) et l'intégration Android (Codex).
Branche Sport de référence : `vibe/free-run-goals-ef47ff` @ `e672346`.
Ce document ne change aucune politique. Il dit comment lire ce que les moteurs posent déjà.

## 1. Où lire

| Sortie | Objet | Champ ajouté |
| --- | --- | --- |
| Séance à la demande | `SessionOnDemandProposal` | `facts: SportFacts.Sheet` |
| Course à la demande | `RunSessionsOnDemand.Report` | `facts` |
| Marche, ruck, vélo, natation | `MultisportOnDemand.Report` | `facts` |
| Hyrox | `HyroxPrograms.Report` | `facts` |

`blockers` et `notices` restent les phrases françaises historiques, inchangées.
Une proposition est refusée si et seulement si `blockers` est non vide, comme avant.
`facts` ne remplace pas cette règle.

`SportDecisions` (CW-ENGINES-001) reste la décision de dose. `SportFacts` couvre le refus, l'ajustement de durée, la lecture d'étape et l'enchaînement HYROX. Rien n'est déduit d'une phrase.

## 2. Refus

`SportFacts.Refusal` : `code`, `legacyText`, nombres réellement connus (`requestedMinutes`, `admissibleMinutes`, `factor`, `referenceAt`, `referenceId`, `carriedKg`), `remedy`.

`SportFacts.action(refusal)` retourne le remède. Il ne lit pas `legacyText`.
Deux phrases identiques peuvent porter deux codes. Deux phrases différentes peuvent porter le même code. Modifier la phrase ne change ni le code ni le comportement.

| Code | Remède quand il existe | Fait |
| --- | --- | --- |
| `VMA_ABSENT` | `TAKE_LUC_LEGER_OR_COOPER` | aucun test Luc Léger ou Cooper |
| `VMA_UNUSABLE` | `TAKE_LUC_LEGER_OR_COOPER` | un test existe, hors fenêtre ou non admissible ; `referenceId` / `referenceAt` |
| `PAIN_OR_RESTRICTION` | parfois `CHOOSE_OTHER_DISCIPLINE` | douleur ou règle déjà dans le journal |
| `EQUIPMENT_ABSENT` | `CONFIRM_EQUIPMENT` | le matériel exigé n'est pas confirmé |
| `POOL_UNCONFIRMED` | `CONFIRM_SUPERVISED_POOL` | bassin surveillé non confirmé |
| `DURATION_TOO_SHORT` | `ASK_LONGER_BUDGET` | budget demandé et minimum d'une séance complète |
| `SESSION_LIVE` | `FINISH_OR_INTERRUPT_LIVE` | séance en direct |
| `SESSION_DECLINED_TODAY` | aucun | jour déjà refusé ; la phrase est la même que `SESSION_LIVE` |
| `INTENSITY_NOT_JUSTIFIED` | `CHOOSE_OTHER_DISCIPLINE` | intensité sans référence (fractionné natation) |
| `PROGRESSION_INCOMPATIBLE` | parfois `CHOOSE_OTHER_DISCIPLINE` ou `LENGTHEN_EASY_RUN` via `ENDURANCE_BASE_MISSING` | le contexte ne porte pas l'exercice ou la progression |
| `GOAL_REQUIRED` | `CREATE_HYBRID_GOAL` | HYROX sans objectif hybride actif |
| `ENDURANCE_BASE_MISSING` | `LENGTHEN_EASY_RUN` | sortie longue sans base continue |
| `PACE_MISSING` | `RECORD_EASY_PACE` | allure facile absente là où le moteur la refuse déjà |
| `SPORT_PAUSED` | aucun | discipline en pause |
| `CATALOGUE_GAP` | aucun | fiche absente (escalade, allure natation) |
| `REQUEST_INVALID` | parfois `CHOOSE_OTHER_DISCIPLINE` | demande hors bornes ou qui s'exclut |
| `SAFETY_REJECTED` | aucun | erreur de sécurité du validateur, texte conservé |

`EQUIPMENT_UNKNOWN` est dans l'énumération et **n'est pas émis**. Un identifiant hors catalogue n'annule pas la séance : il est listé dans `Sheet.unknownEquipmentIds` et la notice historique reste. Le moteur ne l'invente pas et ne le mobilise pas. Ne pas transformer cette liste en refus de séance.

## 3. Durée

`DurationAdjustment`, posé par le moteur au moment où il borne le travail :

- `requestedMinutes` : budget demandé ;
- `mainWorkSeconds` : durée de travail principal retenue, en secondes ; null si la séance est refusée avant ;
- `engineMinutes` : `Coach.estimateMinutes` du plan, ou de la séance complète impossible ; ce n'est pas `PlanDurations` ;
- `cause` : `PRUDENT_WITHOUT_HISTORY`, `DEMONSTRATED_FACTOR`, `BUDGET_CAP`, `INSUFFICIENT_FOR_COMPLETE_SESSION`, `CATALOGUE_AND_RESTRICTIONS` ;
- `factor`, `referenceId`, `referenceAt`, `referenceOrigin` : seulement s'ils existent (`Origin` de la première source de l'activité de référence) ;
- `limitation` : `PRUDENT_START`, `DEMONSTRATED_LEVEL`, `BUDGET`, `CATALOGUE`, `UNKNOWN_CARRIED_WEIGHT`, sinon `NONE` ;
- `needsOneTimeConfirmation` : vrai pour un ruck dont le poids porté n'est pas connu ; `carriedKg` reste null, jamais 0.

Exemple réel, sans lire la notice : une marche demandée 45 minutes, sans historique, a `mainWorkSeconds = 1800` et `cause = PRUDENT_WITHOUT_HISTORY`.

`PlanDurations` / `PlanDurationPresentation` (CW-TRAINING-006, dépôt produit) reste la durée d'affichage. Ce chantier ne la recalcule pas et n'invente pas d'allure de 6:00/km pour la remplir.

## 4. Étapes

`StepReading` recopie le `Step` : rôle (`WARMUP`, `WORK` pour `MAIN`, `COOLDOWN`, `MOBILITY`, `CORE`), séries, répétitions, secondes, distance, repos, charge (`kind`, `kg`, équipement, élastique, tare), RIR, tempo, allures, `hard`.

Le repos prescrit est le repos de l'étape, pas une phase « récupération » inventée.
Une allure ou une charge absente reste null.

## 5. HYROX et séances composées

Politique inchangée : `SportFacts.HYROX_ON_DEMAND = REQUIRES_ACTIVE_HYBRID_GOAL`.
Sans objectif hybride actif, `plan` est null, `hyroxWithoutGoal` est vrai, le bloqueur historique est exactement :

`Définissez un objectif actif de qualité hybride (course + force alternées).`

Aucun second moteur. `SportFacts.hyroxSession(plan)` est un adaptateur pur vers `MultisportContract.MultisportSession` (le contrat déjà partagé avec les bricks) :

- phases = étapes `MAIN` déjà écrites, dans l'ordre ;
- course → discipline `run`, le reste → `strength` ;
- `paceSecondsPerKm` = `paceLow` déjà prescrit, et seulement pour la course ;
- transitions sans durée (`plannedSeconds` null) : le repos de station reste sur le `Step` ;
- échauffement et retour au calme (mobilité, gainage compris) restent hors des phases ;
- null si le plan n'est pas une alternance d'au moins deux disciplines.

`BrickPrograms` n'est pas réécrit. Le même adaptateur sait lire un plan du même gabarit (`sport = hyrox`, travail principal contigu).

## 6. Ce qui n'a pas bougé

- `Coach.build` et la trajectoire unique ;
- `CoachRecovery.review` (aucun crédit, aucune dette) ; `account` ne fait que dire si une sortie compte déjà ;
- `SportPlanner` et les changements d'heure : hors de ce chantier ;
- aucune performance, charge ou allure ajoutée pour remplir un champ.

## 7. Limites

- `EQUIPMENT_UNKNOWN` n'est pas un refus de séance aujourd'hui.
- `referenceOrigin` est l'origine de la première source de l'activité, pas une provenance reconstruite s'il y en a plusieurs.
- La durée d'affichage Experience n'est pas sur la feuille : la prendre dans `PlanDurations` côté produit.
- Les moteurs qui ne passent pas encore par `SportFacts.Draft` (course programmée `RunningPrograms`, préhension) gardent leurs phrases. Ne pas les deviner.
