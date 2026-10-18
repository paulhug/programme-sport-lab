# CHECKPOINT 54 — PARCOURS D'ÉVALUATION MULTI-ÉPREUVES ET SIMULATIONS DE SÉLECTION

## SHA et périmètre
- Base : `57d183a5a513b4efc6fd3d8858faa7bbcf7da76e` (Sport 53 vérifié).
- Branche indépendante `vibe/battery-54-ef47ff`. Sport 53 acquis et non
  recommencé ; une seule correction ciblée de fiabilité y est incluse (défaut
  de placement désigné par la mission).

## Correctif ciblé (planning)
Les créneaux libres étaient construits par tranches fixes de 30 min : une séance
de 45 min pouvait chevaucher un engagement adjacent. Corrigé : chaque créneau
porte sa durée RÉELLE disponible (jusqu'au prochain engagement), la séance doit
y tenir entièrement, le budget est réduit au créneau (< 20 min = écart expliqué).
Contre-épreuve dédiée dans SportPlannerTest.

## Nouvelle capacité — batterie multi-épreuves
- **Modèle** : AssessmentBattery / BatteryItem / BatteryTarget / BatteryResult
  (persistables, sérialisables). Protocoles DU PACK uniquement (Léger, Cooper,
  courses chrono 5k→42k, tractions, pompes, dips, suspension, gainage) ; tout
  autre id refusé — aucun protocole inventé, aucune règle officielle fabriquée.
- **Moteur `AssessmentBatteryEngine`** (pur, déterministe) : procédure complète
  par épreuve (briefing avec conditions, préparation — allure chiffrée JUSTIFIÉE
  pour les courses préparatoires depuis l'allure déclarée, jamais fabriquée ;
  POIDS DU CORPS explicite en musculation ; blockers réutilisant les règles
  EXISTANTES de BenchmarkPlanning — douleurs, références, matériel — et le
  blocage de l'enchaînement d'efforts maximaux sans ≥ 4 h, séparation proposée),
  bilan par épreuve (manquante = ni échec ni zéro, écarts aux cibles personnelles
  dans l'unité du résultat), évolutions uniquement au MÊME protocole, overall
  sans score global ni moyenne non comparable.
- **Résultats** : des TestResult standardisés comme tous les autres (aucune
  seconde vérité), avec protocole, date, conditions et provenance conservés.

## Complément ciblé (même branche, même PR)
Deux incohérences vérifiées et corrigées :
1. **Batteries maximales** : `blockersFor` examinait toutes les épreuves
   maximales (futures comprises) — la première épreuve était bloquée à tort.
   Corrigé : seules les épreuves maximales ANTÉRIEURES (order < item.order)
   contraignent ; le champ de récupération est explicitement une CONSIGNE, pas
   une preuve de repos effectué (dit dans le message). Contre-épreuve :
   `first maximal event is never blocked by later events and rest is a
   directive not a proof` (première épreuve libre, la suivante contrainte,
   intervalle ≥ 4 h déclaré → bloqueur levé).
2. **Planning** : la durée libre pouvait dépasser la fin de Settings.windows
   quand l'engagement suivant commençait après la fenêtre. Corrigé : durée
   IMPÉRATIVEMENT bornée à la fin réelle de la fenêtre. Contre-épreuve :
   `free slot duration is capped at the window end even when the next
   engagement starts later` (engagement 23:30, fenêtre 15:00-23:00 : créneau
   22:30 = 30 min, jamais 60).

## Tests — 1532 exécutés, 0 échec
`AssessmentBatteryTest` (11 scénarios) : démonstration complète création →
préparation → exécution (Léger, tractions, gainage) → interruption → bilan
partiel daté → comparaison ultérieure ; allure justifiée vs non fabriquée ;
poids du corps explicite ; manquantes jamais échecs ; cibles et deltas ;
évolution même protocole uniquement ; protocole inconnu refusé ; deux maximaux
bloqués avec séparation ; douleur bloquante ; conservation protocole/date/
conditions/provenance ; comparaison entre batteries. `SportPlannerTest` (+1
contre-épreuve du chevauchement). Régression complète : Sport 48-53 intacts.

## Contrat Codex
`docs/contracts/SPORT54-BATTERIE-MISTRAL.md` — objets, cycle, invariants,
vérification par tests.

## Limites
- Les cibles personnelles s'expriment dans l'UNITÉ DU RÉSULTAT (ex. Léger : total
  de navettes cumulées, pas le palier seul) — documenté, aucune conversion cachée.
- Aucun barème institutionnel : aucune définition fiable versionnée sourcée
  n'existe au pack ; les cibles restent personnelles.
- Le guidage d'une épreuve reste le flux standard existant ; la batterie ne
  duplique pas BenchmarkRun.
