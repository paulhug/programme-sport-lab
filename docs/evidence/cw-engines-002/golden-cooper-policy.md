# Golden — politique VMA Android canonique (corrections g ré-enregistrée et h)

Branche `grokbot3/sport-canonical-consolidation`. Base historique **inchangée**
(`golden-base-e6723468.txt.gz`, 2314 scénarios). Aucune tolérance élargie.

## Décision reçue

RunTrainingZones est repris **tel quel** de programme-sport (commit `15a15423`, présent dans la
convergence #106 `82461af4`) :

| Couche | Avant (#34 `f9a7f20`) | Après (canonique) |
|---|---|---|
| Mesure Léger | km/h ÷ 3,6, palier annoncé | km/h ÷ 3,6, **dernier palier entièrement réussi** |
| Estimation Cooper | dans `fromCooper` | `CooperEstimate.estimate` (séparé, non branché) |
| Prescription | zones depuis Cooper (« estimée ») | **aucune zone depuis un Cooper** (décision produit) |

Un Cooper enregistré reste un vrai résultat de test (objectifs, records, comparaisons) ; il est
seulement exposé comme `Reference(COOPER_ESTIMATE, id, at)` sur `RUN_REFERENCE_MISSING` /
`GUIDANCE_TAKE_RUN_TEST` (réception 3a28143).

## (g) ré-enregistrée — 160 scénarios, mêmes clés

`golden-vma-units-after.txt.gz` ré-enregistré (`CWENGINES_RECORD_VMA=true`). Mesure réelle
de l'écart avec l'enregistrement #34 : 160 scénarios sur 160 changent, **une seule phrase**,
aucune allure :

```
- Zones issues du test Luc Léger (Luc Léger : palier 6, navette 9 (11.0 km/h du palier)).
+ Zones issues du test Luc Léger (Luc Léger : dernier palier entièrement réussi 6 (11.0 km/h)).
```

(dans N| 160 fois, PR| 70, A| 56, R| 56). Le Léger de la matrice est palier 6 navette 9 =
`ShuttleBenchmark.count(6)` : palier 6 entièrement réussi, la VMA (11,0 km/h) et toutes les
allures sont identiques. `vmaNeutral` réécrit « palier N, navette n (v m/s|km/h du palier) » en
« dernier palier entièrement réussi N (v km/h) » en gardant N et v : si le palier retenu
changeait, l'égalité échouerait.

## (h) h-cooper-policy-android — 270 scénarios

Remplacement exact de deux phrases (liste : `golden-cooper-policy-scenarios.txt`) ; les 270
contiennent les deux :

1. `… ; passez un Luc Léger ou un Cooper.` → `… ; passez un Luc Léger complet. La conversion
   Cooper en zones n’est pas qualifiée et ne prescrit aucune allure.`
2. `Voie réellement disponible : passez un test Luc Léger (mesure de palier, prioritaire) ou un
   Cooper (VMA estimée, dite comme telle) …` → `Voie réellement disponible : passez un test Luc
   Léger complet depuis la section Tests ; la conversion Cooper en zones n’est pas qualifiée — …`

Répartition : run/{TEMPO,THRESHOLD,VMA,SHORT_INTERVALS,LONG_INTERVALS} 28 chacun,
propose/run-{…} 26 chacun. Les textes sont ceux d'Android (chaînes existantes du produit, non
réécrites ici — le wording reste à Claude).

Aucun scénario de la matrice ne contient de Cooper valide (contexte `history-cooper-none`) :
aucun plan ne disparaît du golden ; le passage « Cooper → aucune zone » est couvert par
`RunTrainingZonesTest` et `CwEngines002RareCodesTest.RunZonesFromCooperEstimateIsUnreachableByProductPolicy`.

## Compteurs (golden-deltas.txt, mesurés)

scenarios=2314 unchanged=1543 a=129 b=26 c=102 d=80 f=14 g=160 h=270
(1813 → 1543 inchangés : exactement les 270 de h, qui n'en recoupent aucune autre).
