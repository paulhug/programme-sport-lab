# CHECKPOINT 53 — PLANNING SPORTIF ADAPTATIF ET ACTIVITÉS EN CLUB

Nouvelle capacité sportive (pas une correction des durées/fatigue — Sport
50/51/52 acquis et non retouchés) : le moteur possède désormais un véritable
agenda des engagements récurrents et de leurs exceptions.

## SHA et périmètre
- Base : `20fd3f32811781e720c0690100e656cdb42938cc` (Sport 52 vérifié).
- Branche indépendante `vibe/planning-53-ef47ff`.

## Livré
- **Modèle** : `SportEngagement` (récurrent hebdo par jour ISO ou ponctuel,
  heure locale du lieu, fuseau IANA explicite, validité from/until, statut
  ACTIVE/SUSPENDED/ENDED, exceptions datées CANCELLED/MOVED avec nouveau
  jour/heure) + `EngagementException` ; `Settings.timeZoneId` optionnel
  (fuseau de l'utilisateur pour les fenêtres et le planning, null = UTC
  historique exact).
- **Moteur** `SportPlanner` (pur, déterministe) : occurrences par engagement
  dans SON fuseau, exceptions appliquées (annulée = créneau libéré, déplacée =
  occurrence effective au nouveau moment) ; créneaux libres depuis
  Settings.windows hors engagements actifs ; séances complémentaires via
  `SessionOnDemand.propose` (prescriptions complètes 46-49B conservées) pour
  les objectifs actifs (Coach.focusedGoals), une par créneau au plus, chaque
  placement avec sa RAISON, chaque écart DIT (conflits chevauchants, horizon
  saturé, discipline non servie, bloqueurs). Trajectoire glissante : aucune
  dette de séance. Un engagement ne crée JAMAIS de résultat ni de charge
  (invariant testé).
- **Correctif révélé par les tests** : les créneaux étaient évalués en UTC
  contre des engagements en heure locale — décalage de 2 h créant de faux
  créneaux libres ; résolu par le fuseau des réglages (le défaut reste UTC,
  rétrocompatible).

## Tests — 1518 exécutés, 0 échec
`SportPlannerTest` (11 scénarios) : parcours complet du cas représentatif
(arts martiaux mardi/jeudi, natation samedi, musculation/course à répartir),
annulation datée avec recalcul glissant, déplacement, suspension/fin, ponctuel,
fuseaux, conflits dits, horizon saturé, aucune écriture, déterminisme et
conservation. Régression complète : Sport 48 à 52 intacts.

## Contrat Codex
`docs/contracts/SPORT53-PLANNING-MISTRAL.md` — objets persistables, cycle de
vie, appel du planner, invariants, vérification par tests.

## Limites
- L'attribution discipline↔objectif suit la qualité de l'objectif (course,
  mobilité, hybride, force) ; « aerobic » reste non arbitré (plusieurs sports
  possibles) — un `disciplineProvider` explicite permet à l'UI de guider.
- Les jours préférés par l'historique réalisé sont un point d'extension
  réservé (aucune invention actuelle).
- Le planner ne gère pas encore les récurrences multi-semaines (toutes les
  semaines est la seule granularité) : extension naturelle future.
