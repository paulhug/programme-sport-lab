# CONTRAT SPORT 50 — DURÉE ACTIVE, PAUSES ET RÉFÉRENCES ADMISSIBLES

Réponse à `docs/contracts/OUTDOOR-JOURNAL-WORK-20261018.md` : la durée totale
départ→arrêt peut inclure des pauses ; les intervalles GPS de déplacement ne
prouvent pas une durée d'effort continue. Ce contrat, rétrocompatible, distingue
explicitement les notions et définit l'admissibilité des sorties comme
références — sans jamais transformer une sortie avec pause en course continue
démontrée, ni inventer une vitesse, puissance, distance, charge ou performance.

## 1. Le modèle (domain-model) — deux champs optionnels en FIN de `Activity`

```kotlin
Activity(
    ..., duration = ...,           // TEMPS ÉCOULÉ départ→arrêt (inchangé, pauses comprises)
    activeDuration = 2700L?,        // SPORT 50 : durée d'EFFET mesurée (secondes), pauses exclues
    effortContinuity = EffortContinuity.PAUSES_DECLARED,  // continuité documentée
)
```

- `activeDuration` : secondes d'effort **effectivement mesurées** par la source
  (somme des intervalles GPS de déplacement mesurés, ou mesure temps réel).
  Null = non documenté.
- `EffortContinuity` :
  - `PAR_DEFAULT` — non documenté (défaut ; comportement historique exact) ;
  - `CONTINUOUS` — la source atteste un effort sans interruption notable ;
  - `PAUSES_DECLARED` — pauses volontaires présentes ;
  - `DATA_GAPS` — périodes sans données : AUCUN effort continu ne peut être conclu.
- **Placement en fin de constructeur : tous les appels positionnels existants
  d'Android restent valides sans changement.**

## 2. Le moteur (engine-core) — `ActiveDuration` (module pur)

`ActiveDuration.verdict(activity)` rend un `Verdict` explicite :
`elapsedSeconds`, `activeSeconds`, `continuity`, `admissibility`,
`admissibleSeconds`, `continuousEffortDemonstrated`, `reason` (affichable).

`Admissibility` :
- `ADMITTED_CONTINUOUS` — durée active mesurée + continuité attestée : référence
  complète ;
- `ADMITTED_EFFORT_VOLUME` — durée active mesurée, pauses déclarées : le VOLUME
  d'effort est admissible, l'allure se calcule sur la durée ACTIVE, mais la
  continuité n'est PAS prétendue (« N'EST PAS une course continue démontrée ») ;
- `ADMITTED_ELAPSED_VOLUME` — durée écoulée admissible en volume (rétrocompatible) ;
- `REJECTED` — inadmissible (pause sans durée active pour la course, périodes
  sans données, donnée incohérente) : exclusion DITE, jamais corrigée.

### Règles par discipline
- **Course** : l'endurance continue exige un effort continu —
  pauses sans durée active → REJET ; pauses avec durée active → volume d'effort
  uniquement ; `demonstratesContinuousRun()` ne vaut QUE sur CONTINUOUS + durée
  active mesurée.
- **Marche / randonnée / ruck** : pauses naturelles — durée active prime ;
  sans elle, durée écoulée admissible en volume, continuité non prétendue ;
  la charge démontrée du ruck exige une durée admissible ≥ 30 min.
- **Vélo** : arrêts naturels — durée active prime, sinon durée écoulée en volume.
- **Natation** : durée active prime (intervalles naturels), sinon écoulée en
  volume prudent ; aucune distance inventée.
- **Incohérence** (active > écoulée × 1,05) : REJET, jamais corrigé.

## 3. Ce que le moteur fait désormais (déjà branché, testé)

- `EnduranceProgress` : l'allure se calcule sur la durée ADMISSIBLE — une sortie
  admise avec pauses ne gonfle plus l'allure avec du temps de pause ; une sortie
  rejetée ne nourrit aucune référence.
- `RunSessionsOnDemand` (sortie longue, course facile) : la base démontrée utilise
  la durée admissible — 60 min écoulées dont 20 de pauses = base 40 min.
- `MultisportOnDemand` (marche, vélo, natation, ruck) : volumes démontrés sur la
  durée admissible ; sorties rejetées → repli prudent DIT.
- Toutes les garanties 48/49B conservées (allures chiffrées sourcées, séances
  complètes, charges typées) — régression complète verte.

## 4. Ce que Work doit fournir (raccord Outdoor)

Pour chaque sortie enregistrée (GPS ou temps réel), renseigner si possible :
1. `activeDuration` : somme des intervalles de déplacement **réellement mesurés** ;
2. `effortContinuity` :
   - pauses volontaires explicites de l'utilisateur → `PAUSES_DECLARED` ;
   - interruptions signalées / trous de trace → `DATA_GAPS` ;
   - enregistrement fluide sans arrêt notable et fiable → `CONTINUOUS`
     (**attestation de la source, pas un guess** ; en cas de doute :
     `PAR_DEFAULT` reste le comportement historique sûr) ;
   - rien de mesurable → laisser `PAR_DEFAULT`.
- Un chrono de pause connu mais sans mesure d'effort ne doit PAS être converti en
  durée active : laisser `activeDuration = null` et `PAUSES_DECLARED` — le moteur
  rejettera honnêtement la sortie des références de course continue.

## 5. Ce que le moteur ne fait JAMAIS

- Une sortie avec pause ne devient jamais une course continue démontrée.
- Aucune vitesse vélo, puissance, distance de natation, charge de sac ni
  performance VMA n'est inventée ou extrapolée.
- Une donnée incohérente n'est jamais corrigée silencieusement : elle est rejetée
  avec sa raison.

## Tests — 1489 exécutés, 0 échec

`ActiveDurationTest` (15 cas limites) : verdicts par configuration, rejet des
pauses sans mesure pour la course, DATA_GAPS rejetés partout, incohérence
rejetée, rétrocompatibilité PAR_DEFAULT exacte, sortie longue bornée sur durée
active (et refusée sur temps écoulé gonflé), allure EnduranceProgress sur durée
active, volumes multisport sur durée active, rejets sans gonflement, charge ruck
sous condition de durée admissible, natation, comportement historique intact.
