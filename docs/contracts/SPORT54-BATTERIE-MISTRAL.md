# CONTRAT SPORT 54 — BATTERIE D'ÉVALUATION MULTI-ÉPREUVES

Nouvelle capacité : constituer une batterie regroupant plusieurs épreuves
standardisées du pack (sélection, concours, préparation), avec procédure
complète, bilan daté et comparaison ultérieure. Contrat d'intégration Android
destiné à Codex.

## 1. Objets persistables (domain-model, sérialisables)
```kotlin
AssessmentBattery(id, name, items: List<BatteryItem>, status, createdAt, personalTargets)
BatteryItem(id, protocolId /* DU PACK uniquement */, order, restMinutesBefore, target?)
BatteryTarget(protocolId, value /* dans l'UNITÉ DU RÉSULTAT */, lowerIsBetter = null)
BatteryResult(batteryId, itemId, protocolId, result: TestResult /* standardisé */, attemptedAt?)
// Statuts : PLANNED, IN_PROGRESS, COMPLETED, PARTIAL, ABANDONNED
```
Protocoles réellement disponibles (pack) : leger_20m, cooper_720, run_5k→run_42k,
pullup_max, pushup_max, pushup_120, pushup_submax, dips_max, hang_max, plank_120.
**Tout autre id est refusé** (« n'existe pas dans le pack — aucune épreuve inventée »).

## 2. Moteur `AssessmentBatteryEngine.build(pack, input, tests, battery, results, now)`
Pur, déterministe, aucune écriture. Retourne :
- **stages** : procédure ordonnée — par épreuve : briefing (conditions à
  vérifier), préparation (échauffement propre : allure chiffrée JUSTIFIÉE pour
  les courses préparatoires — allure facile déclarée, jamais fabriquée ;
  « POIDS DU CORPS » explicite pour la musculation), blockers (règles EXISTANTES
  de BenchmarkPlanning : douleurs, matériel, références — aucune dérogation ;
  enchaînement de deux efforts maximaux bloqué sans ≥ 4 h de récupération,
  séparation proposée), récupération déclarée ;
- **reviews** : bilan par épreuve — résultat avec protocole/date/conditions/
  provenance conservés, **manquante = ni échec ni résultat nul** (batterie
  partielle), écart à la cible personnelle (dans l'unité du résultat) ;
- **evolutions** : comparaison au MÊME protocole dans l'historique uniquement —
  jamais entre protocoles non comparables, jamais extrapolée ;
- **overall** : bilan explicatif — **aucun score global, aucune moyenne**
  entre performances non comparables.

## 3. Invariants (testés — 1530 tests, 0 échec)
- Batterie interrompue → PARTIAL : les non-effectuées restent manquantes.
- Cibles personnelles distinctes des barèmes institutionnels ; aucun barème
  officiel fabriqué (aucune définition versionnée sourcée n'existe au pack).
- Effort maximal : aucune allure personnelle fabriquée sans référence valide.
- Chaque TestResult reste standardisé (BenchmarkReducer) : aucune seconde vérité.

## 4. Ce que Codex doit faire
1. Persister `AssessmentBattery`/`BatteryResult` ; l'édition (ordre, cibles,
   récupérations) modifie la batterie, pas les résultats passés ;
2. à l'écran batterie : appeler `build(...)` → afficher `stages` (briefing,
   préparation, blockers, récupération) ; le démarrage d'une épreuve reste le
   flux de test standard existant (BenchmarkPlanning/BenchmarkRun) ; à
   l'enregistrement, créer le `BatteryResult` avec le TestResult validé ;
3. à la fin/interruption : statut COMPLETED ou PARTIAL — afficher `reviews`,
   `evolutions`, `overall` tels quels ;
4. pour une comparaison ultérieure : passer l'historique des TestResult dans
   `tests` — le moteur calcule les évolutions du même protocole.

## 5. Correctif Sport 54 (planning) — inclus dans ce lot
Les créneaux libres portent désormais leur durée RÉELLE (jusqu'au prochain
engagement) ; une séance de 45 min ne peut plus jamais chevaucher un engagement
adjacent : le budget est réduit au créneau disponible (≥ 20 min requis, sinon
écart expliqué). Contre-épreuve : `forty five minute session never overlaps an
adjacent engagement` (SportPlannerTest).
