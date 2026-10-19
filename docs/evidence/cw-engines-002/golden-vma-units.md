> **Consolidation canonique (`grokbot3/sport-canonical-consolidation`)** : la formule Cooper ci-dessous vit désormais dans
> `CooperEstimate` (estimation seule) ; `RunTrainingZones` suit Android (aucune zone depuis un Cooper, dernier palier
> Léger entièrement réussi). Voir `golden-cooper-policy.md`.

# CW-ENGINES-002 — correction (g) : unité de la VMA, justification des écarts golden

Correctif : `93669d6` (RunTrainingZones). Base : `6a21b22`.

## Défaut
- **Léger.** `ShuttleBenchmark.speed(palier)` rend des **km/h** (8 + 0,5 × palier). Deux autres usages du moteur le confirment : `ShuttleBenchmark.count` (speed × 60 / 72 navettes de 20 m par minute) et `RunningPrograms` (3600 / speed = s/km). RunTrainingZones l'utilisait comme des **m/s**.
- **Cooper.** `d × 105 / 12 000` donnait 22,75 m/s pour 2600 m, alors que la vitesse moyenne réelle est de 3,61 m/s.

## Formules retenues (sources)
- **Léger (unité seule).** VMA = vitesse du palier en km/h ÷ 3,6. Source : Léger L., Mercier D., Gadoury C., Lambert J., « The multistage 20 metre shuttle run test for aerobic fitness », *J Sports Sci* 6(2):93–101, 1988, doi:10.1080/02640418808729800 (« speed = 8 + 0.5 stage no. », km/h). La règle du palier retenu est inchangée.
- **Cooper.** Deux étapes publiées, puis conversion d'unité :
  - VO2max = (d − 504,9) / 44,73. Source : Cooper K.H., « A means of assessing maximal oxygen intake », *JAMA* 203(3):201–204, 1968.
  - VMA (km/h) = VO2max / 3,5, puis ÷ 3,6 pour obtenir des m/s. Source : Léger L., Mercier D., « Gross energy cost of horizontal treadmill and track running », *Sports Med* 1:270–277, 1984, doi:10.2165/00007256-198401040-00003. Ce rapport est valide de 8 à 25 km/h, soit environ 1760 à 4400 m au Cooper.
  - **Décision à confirmer.** L'ancien code citait une « relation d'Astrand ×105 » introuvable et fausse en unités ; j'ai choisi la chaîne standard publiée. Une distance ≤ 504,9 m ne donne aucune VMA.
- Les zones (60–105 % de la VMA) sont inchangées. Aucune autre règle physiologique n'est modifiée.

## Exemples avant → après (s/km)

| Référence | Endurance | Tempo | Seuil | VMA |
|---|---|---|---|---|
| Léger palier 6 (11 km/h) | 126–152 → 455–545 | 111–126 → 399–455 | 99–111 → 356–399 | 87–99 → 312–356 |
| Léger palier 10 (13 km/h) | 107–128 → 385–462 | 94–107 → 338–385 | 84–94 → 301–338 | 73–84 → 264–301 |
| Cooper 2600 m (VMA 13,38 km/h) | 61–73 → 374–448 | 54–61 → 328–374 | 48–54 → 292–328 | 42–48 → 256–292 |

## Golden
- **Base historique.** `golden-base-e6723468.txt.gz` n'est pas modifiée.
- **Enregistrement dédié.** Les 160 scénarios modifiés sont enregistrés dans `golden-vma-units-after.txt.gz`, avec la commande `CWENGINES_RECORD_VMA=true gradle :engine-core:test --tests '*CwEngines002GoldenTest'`.
- **Contrôles du test, scénario par scénario :**
  - (a) l'historique corrigé et l'enregistrement sont identiques une fois neutralisées les seules allures (`paceLow/paceHigh`, fenêtre « m:ss/km … km/h ») et la mention « m/s du palier » ;
  - (b) la sortie réelle est exactement égale à l'enregistrement ;
  - (c) tous les autres scénarios restent strictement égaux à l'historique corrigé.
- **Nombre réel.** 2314 scénarios, **160 modifiés**, 2154 inchangés octet pour octet. Les 160 sont tous des demandes de course tempo, seuil, fractionnés ou VMA (`propose/…/run-*` et `run/…`) dans les 8 contextes munis d'un Luc Léger.
- **Comptes de `golden-deltas.txt`.** `unchanged` passe de 1963 à 1813 (−150), car 10 des 160 scénarios portaient déjà une correction a–f. Les corrections a/b/c/d/f gardent leurs comptes.

## Preuve d'exclusivité (`vma_justify.py`, détail dans `golden-vma-units-scenarios.txt`)
- **Méthode.** Le script compare les sorties sérialisées de la matrice avant (`6a21b22`) et après le correctif.
- **468 lignes modifiées, toutes expliquées :**
  - 342 lignes portent seulement l'unité du palier (« 11.0 m/s » → « 11.0 km/h ») ;
  - 126 lignes d'étape portent des allures. Chacune est recalculée de façon indépendante : même zone avec VMA = 11,0 lue en m/s avant, puis 11,0 / 3,6 m/s après.
- Aucun ajout ni retrait de ligne, aucun autre champ modifié.

## Limites
- Le fixture `S.leger()` (palier 6, 11 km/h) avec une allure facile déclarée de 390 s/km (6:30/km) donne une zone tempo (6:39–7:35/km) plus lente que l'allure facile. C'est une incohérence du fixture, dite dans `RunSessionsOnDemandTest`, qui n'est corrigée par aucune règle.
- Défaut de libellé préexistant, non traité : « /km/km » dans `PaceWindow.labelFr`.

## Dépôt principal `paulhug/programme-sport` (constat, rien n'y est modifié)
- **`main`.** Pas de `RunTrainingZones.kt`, donc le défaut n'y est pas présent.
- **27 branches sur 148 portent `RunTrainingZones`.** Ce sont les branches Codex Android (`codex/convergence-android-sport54-experience-20261018`, `codex/health-backfill-v2-20261019`, …) et les branches `grok/qualif-codex-pr105…pr107` et `work/substantial-convergence-20261017`.
- **Les 27 sont déjà corrigées côté Léger.** Commit `15a15423` (paulhug, 2026-10-17 20:36 heure de Paris) : `kmh / 3.6`.
- **Divergences avec ce correctif, à arbitrer :**
  - **Léger.** Android retient le dernier palier *entièrement* réussi (palier − 1 si la dernière navette manque). Le laboratoire garde sa règle actuelle ; ce correctif ne change que l'unité.
  - **Cooper.** Android renvoie `null` (« No qualified Cooper-to-VMA conversion ») : aucune zone depuis un Cooper. Le laboratoire applique désormais Cooper 1968 + Léger & Mercier 1984 (décision à confirmer).
