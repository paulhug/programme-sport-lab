# CHECKPOINT 52 — COHÉRENCE DE LA CHARGE ET DE LA FATIGUE AVEC SPORT 50/51

Défaut corrigé : `Engine.contribution` utilisait `Activity.duration` brut pour
la dose et la fatigue des activités sans séries — une sortie de 60 min dont
20 de pauses contribuait comme 60 min d'effort ; une activité non admissible
pouvait influencer `Engine.replay` malgré les refus de Sport 50/51.

## SHA et périmètre
- Base : `064650597465907c6feab989bff59f2fe30bce9e` (Sport 51 vérifié).
- Branche indépendante `vibe/contribution-fatiigue-52-ef47ff`. Sport 48 à 51
  non retouchés (régression verte complète), aucune interface Android modifiée.

## Correctif
`Engine.contribution` (branche sans séries) consulte désormais le verdict
`ActiveDuration` (réutilisé, pas recréé) :
- **durée admissible** pour les sorties admises (durée d'effort mesurée en
  priorité — 60/20/40 contribue comme une vraie 40 min) ;
- **réponse prudente** pour les sorties rejetées : une mesure insuffisante
  n'est pas une preuve d'absence d'effort — dose minimale plafonnée fondée sur
  le RPE déclaré quand un temps écoulé atteste l'existence de l'activité ;
  zéro sans information fiable (jamais le temps non qualifiable, jamais une
  fatigue nulle certaine inventée) ;
- **rétrocompatibilité exacte** : PAR_DEFAULT garde le comportement historique
  au centième près (test de non-régression sur les valeurs) ;
- **séries préservées** : la contribution démontrée par les séries réalisées
  (musculation, multisport) est inchangée.

## Conséquences vérifiées
- `Engine.replay` : fatigue cumulée fondée sur l'effort démontré (60/20/40
  fatigue comme une vraie 40 min ; DATA_GAPS ne gonfle pas la fatigue au-delà
  d'une sortie continue démontrée plus courte) ;
- espacement des étapes difficiles et décisions du Coach : mêmes règles et
  seuils, alimentés par des états honnêtes ;
- doublons : déduplication par id inchangée ; corrections de phases : sans
  effet de bord (Sport 51).

## Tests — 1507 exécutés, 0 échec
`ContributionCoherenceTest` (11 contre-épreuves) + régression complète
(`:engine-core:test :domain-model:test :content:test`). L'invariant historique
« sans durée documentée, dose nulle » est explicitement rétabli et testé.

## Limites
- La dose prudente des sorties rejetées est un PLAFOND conservateur (≤ 0,25,
  RPE seul) : elle ne restaure pas la pleine contribution — seule une mesure
  d'effort admissible le permet.
- Les sports reconnus par le catalogue sont couverts par la même règle générique
  (la liste des sports d'endurance de la contre-épreuve CoachRecovery reste
  explicite, cf. Sport 51).
