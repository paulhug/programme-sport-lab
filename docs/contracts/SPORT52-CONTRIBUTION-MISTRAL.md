# CONTRAT SPORT 52 — COHÉRENCE DE LA CHARGE ET DE LA FATIGUE AVEC SPORT 50/51

`Engine.contribution` (activités sans séries) réutilise le verdict de durée
active de Sport 50 (`ActiveDuration`) — l'unique système de qualification,
jamais un second concurrent. Conséquences vérifiables :

## 1. Durée qui alimente la dose et la fatigue
- **ADMIS** (CONTINUOUS / EFFORT_VOLUME / ELAPSED_VOLUME) : la durée
  ADMISSIBLE — la durée d'effort mesurée prime sur le temps écoulé.
  Cas déterministe : 60 min écoulées dont 20 de pauses avec 40 min mesurées
  contribuent EXACTEMENT comme une vraie sortie de 40 min (dose et fatigue
  identiques à l'identique près), strictement moins qu'une vraie 60 min.
- **REJETÉ** (DATA_GAPS, incohérence, pauses sans mesure pour la course) :
  une mesure insuffisante n'est PAS une preuve d'absence d'effort — la fatigue
  nulle certaine serait une invention dans l'autre sens. Réponse prudente et
  explicite : dose minimale plafonnée (≤ 0,25) fondée UNIQUEMENT sur le RPE
  DÉCLARÉ (effort ressenti réel) quand un temps écoulé documenté atteste que
  l'activité a eu lieu ; sans RPE ou sans durée documentée, dose nulle — aucune
  information fiable ne justifie plus, aucun temps non qualifiable n'entre.
- **Rétrocompatibilité** : PAR_DEFAULT sans durée active = temps écoulé,
  comportement historique exact (vérifié au centième près).

## 2. Ce qui ne change pas
- **Séries réalisées** (musculation, séances multisport) : contribution
  démontrée par les séries, inchangée — les règles d'endurance ne s'y appliquent pas.
- **Engine.replay** : la mécanique (décroissance, déduplication par id) est
  inchangée ; seules les données qui l'alimentent deviennent honnêtes — la
  fatigue cumulée reflète les efforts démontrés (60/20/40 fatigue comme une
  vraie 40 min ; une sortie non qualifiable ne crée pas plus de fatigue qu'une
  sortie continue démontrée plus courte).
- **Coach, espacement des séances difficiles, QualityReview** : mêmes règles,
  mêmes seuils — alimentés par des états de qualité désormais fondés sur
  l'effort réellement démontré.

## 3. Vérification (tests exécutés — 1507, 0 échec)
`ContributionCoherenceTest` (11 contre-épreuves) : cas 60/20/40 (contribution
identique à une vraie 40 min, inférieure à une 60 min), DATA_GAPS (strictement
moins qu'une continue, jamais zéro certain avec RPE, zéro sans information
fiable), rétrocompatibilité historique exacte, séries préservées, replay (fatigue
démontrée, pas de gonflement), espacement difficile selon l'effort démontré,
déduplication par id, natation. Régression complète verte : les garanties
Sport 48 à 51 (allures chiffrées sourcées, charges explicites, séances
complètes, aucun résultat inventé) sont intactes.

## 4. Note pour Codex
Aucune signature ne change : la correction est interne à `Engine.contribution`.
Les appelants (replay, Coach, restrictions) reçoivent des doses cohérentes avec
Sport 50/51 sans modification de leur côté.
