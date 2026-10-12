# PROGRESSION LONGITUDINALE COURSE (L-ML-08)

**Date :** 13 octobre 2026 · **Base :** `f6b78da` (L-ML-07, aucune réécriture).

## Réponses aux trois questions posées

1. **Plafond 60 min jusqu'à 21 km** : le semi-marathon exige une sortie longue ; le
   plafond 60 min l'interdisait. **Frontière abaissée à 21 km** (protocoles RUN_TIME
   ≥ 21 000 m). 15 km garde le plafond 60 min (non-régression prouvée par test).
2. **« Plus longue démontrée » vs « plus récente »** : le commentaire évoquait la plus
   longue alors que la sélection retenait la plus récente — incohérence réelle.
   Comportement retenu : **base = plus longue sortie facile démontrée dans les 28
   jours** ; la plus récente ne rabaisse jamais un fait plus long. La raison affichée
   nomme désormais les deux faits datés (minutes + jour) quand ils diffèrent.
3. **Dépasser progressivement une capacité réalisée** : le moteur **n'extrapole jamais**.
   La prescription suit exactement le démontré (plafonné au cap 150 min) ; la
   progression vient des FAITS de l'athlète (nouvelles sorties enregistrées), jamais
   d'un pourcentage mécanique. Une prescription non réalisée ne compte jamais comme
   un fait (test 8). Le cap 150 min empêche l'escalade infinie.

## Changements moteur

`RunningPrograms.easyPlan` (`engine-core/src/main/kotlin/com/programmesport/RunningPrograms.kt`) :
- `longGoal` : seuil 21 km (au lieu de 30) ;
- `basis` : `eligible.maxByOrNull { duration }` (plus longue démontrée), `recent` en
  secours ; raison explicite citant les deux sorties datées ;
- cap 150 min conservé, réduction d'échéance (≤ 3 j) conservée, aucun rattrapage.

## Simulations longitudinales (8 tests, `LongitudinalRunningProgressionTest`)

1. Semi 10 semaines : prescription > 60 min dès que le démontré dépasse 60 min ;
   suit le réalisé à ±5 % près, progression réelle, plafond respecté.
2. Marathon 12 semaines depuis 45 min : suivi du réalisé croissant, cap 150 min.
3. Interruption 2 semaines : reprise réduite (fenêtre 28 j glissante), aucune dette.
4. Semaine contrainte (natation + handball + basket + musculation) : la sortie course
   n'est pas gonflée par les autres sports.
5. Échéance ≤ 3 jours : allègement de moitié conservé sur le volume long.
6. Débutant (footing 25 min) : proposition ≤ démontré, aucune extrapolation.
7. `LongDistanceCalibration` : palier unique +10 %, sortie longue ≤ 110 % du démontré.
8. Prescription non enregistrée : jamais comptée comme réalisation.

## Exécution réelle

`./gradlew :domain-model:test :engine-core:test :content:test :map-v2:test :route-safety-v2:test :route-export-v2:test --rerun-tasks`
→ **1 579 tests, 0 échec, 0 erreur** (16 nouveaux/revus : 8 Longitudinal + 8 revus
LongRun, dont le test de frontière 21/15 km ; 1 563 hérités verts).

Module `sport-android-probe` non exécuté (SDK Android absent de l'environnement) —
validation Android/Galaxy reste à la charge de Cursor après qualification.

## Contrats Android (inchangés)

Aucun contrat modifié : les champs de `Plan` (steps, reasons) et de
`RunningProgramReport` sont inchangés. Le contenu des `reasons` est plus précis
(deux faits datés) — affichage existant compatible.

## Statut

**Qualification indépendante en attente.** Ne pas considérer ce lot comme validé
avant contre-vérification Mistral Audit du nouveau SHA.
