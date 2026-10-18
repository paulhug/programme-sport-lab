# CONTRAT SPORT 53 — PLANNING SPORTIF ADAPTATIF ET ACTIVITÉS EN CLUB

Nouvelle capacité : un planning vivant d'engagements récurrents/ponctuels, avec
exceptions, et un moteur de placement de séances complémentaires. Contrat
d'intégration Android destiné à Codex.

## 1. Objets persistables (domain-model, sérialisables)

```kotlin
SportEngagement(
    id, label, sport,                    // ex. « Arts martiaux », sport libre (club)
    recurrence = RECURRENT | ONE_OFF,
    dayIso = 2,                            // RECURRENT : jour ISO 1..7 (mardi) — PAS une semaine imposée
    dayAt = null,                          // ONE_OFF : date exacte (epoch ms, minuit local)
    startMinute = 18*60+30,                // heure locale du LIEU
    minutes = 90, zoneId = "Europe/Paris", // fuseau IANA du club
    fromAt = null, untilAt = null,         // validité
    status = ACTIVE | SUSPENDED | ENDED,
    exceptions = listOf(                  // exceptions DATÉES
        EngagementException(id, day, CANCELLED),
        EngagementException(id, day, MOVED, movedDay = …, movedStartMinute = …),
    ),
)
Settings.timeZoneId = "Europe/Paris"       // OPTIONNEL, null = UTC historique : fuseau
                                          // de l'UTILISATEUR pour les fenêtres et le planning
```

Cycle de vie : créer → modifier (recurrence, horaires, validité) → suspendre →
annuler pour une date (exception CANCELLED) → déplacer pour une date (MOVED) →
terminer (ENDED). Toutes les opérations sont des écritures applicatives
Côté Android ; le moteur est PUR.

## 2. Invariant fondamental
Un engagement est une CONTRAINTE DE PLANIFICATION, jamais une activité réalisée :
un cours prévu ne crée ni résultat, ni charge mesurée, ni séance terminée. Le
Coach et ses états de qualité restent alimentés uniquement par le journal
(Sport 48-52 inchangés, régression verte complète).

## 3. Moteur `SportPlanner.plan(pack, input, engagements, nowAt, horizonDays, disciplineProvider?)`
- **occurrences** : récurrences hebdomadaires évaluées dans le fuseau de
  l'engagement, ponctuels à leur date, exceptions annulation/déplacement
  appliquées (une occurrence annulée libère son créneau) ;
- **proposals** : séances complémentaires dans les créneaux libres
  (fenêtres Settings.windows, hors engagements actifs) via
  `SessionOnDemand.propose` — prescriptions COMPLÈTES conservées (échauffement,
  exercices, charges typées, allures chiffrées sourcées, séries, récupération,
  retour au calme). Un objectif actif par créneau au plus, sans nombre de
  séances imposé ; chaque proposition porte sa **raison** affichable ;
- **discarded** : chaque écart est DIT (conflit de créneaux chevauchant, aucun
  créneau libre, discipline non servie, bloqueurs du moteur) — jamais silencieux ;
- **trajectoire glissante** : annulation/indisponibilité → nouvelle proposition
  au créneau adapté, JAMAIS de dette de séance ;
- déterministe (deux calculs identiques), pur (aucune écriture).

## 4. Ce que Codex doit faire
1. Persister `SportEngagement` (et ses exceptions) dans le journal applicatif ;
2. renseigner `Settings.timeZoneId` avec le fuseau de l'appareil (recommandé ;
   null garde l'UTC historique) ;
3. appeler `SportPlanner.plan(...)` à l'affichage de l'agenda (et après toute
   modification d'engagement) ; afficher `occurrences` (cours), `proposals`
   (séances avec leur `reason`) et `discarded` (écarts expliqués) ;
4. NE PAS convertir un engagement en activité : la réalisation reste saisie via
   le journal existant (une séance club réalisée est une activité normale).

## 5. Vérification (tests — 1518 exécutés, 0 échec)
`SportPlannerTest` (11 scénarios déterministes) : parcours complet club
mardi/jeudi + natation samedi, séance complémentaire au créneau libre avec
raison et sans chevauchement, annulation datée → recalcul glissant sans dette,
déplacement daté (l'occurrence effective suit), suspension/fin sans occurrence,
ponctuel une seule fois, conflit chevauchant DIT, horizon saturé → écart
expliqué, sans engagement → comportement normal, aucune écriture dans le
journal, déterminisme et conservation des exceptions.
