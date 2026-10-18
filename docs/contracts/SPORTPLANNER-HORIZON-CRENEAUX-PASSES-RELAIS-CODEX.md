# Relais Codex — SportPlanner : déplacements entrant dans l'horizon et créneaux passés

Auteur : Grok Bot 2. Branche laboratoire : `grokbot2/sportplanner-horizon-past-slots`.
Base : `grokbot2/sportplanner-dst-fix` @ `0197fd07f7931dfbc8e5689aa5c4072e7514c7c4` (PR #27).
Traite les limites 1 et 2 du §8 de `SPORTPLANNER-HEURE-CIVILE-PORTAGE-ANDROID.md`, ainsi qu'un défaut lié révélé par les contre-épreuves.

## 0. Indépendance

**La PR #27 (correctif changement d'heure) peut être intégrée seule, indépendamment de ce travail.** Elle est autonome et qualifiée.
Ce travail s'empile dessus et n'en modifie rien : `CivilInstant.kt`, `FreeSlot.startAt`, `Plan.unresolved`, les 25 tests de
#27 et la politique des heures inexistantes ou ambiguës sont identiques (diff vide). L'ordre de portage est donc : #27 d'abord, puis ce
travail, s'il est retenu après sa propre qualification.

## 1. Changements de comportement (un seul fichier : `SportPlanner.kt`)

1. **Origine hors horizon, déplacement dans l'horizon** (semaine précédente, semaine suivante, ou au-delà de la borne des 14 jours) :
   l'occurrence apparaît désormais. Elle est représentée par une `EngagementOccurrence` normale, où `startAt` est l'**origine**
   (hors horizon, gardée comme référence) et `movedTo` le **déplacement effectif**, dans l'horizon. Aucun nouveau type, aucun nouveau champ.
   - Seules les origines que la passe de l'horizon n'a pas retenues sont examinées, donc il n'y a pas de doublon. Si plusieurs exceptions
     MOVED portent sur le même jour d'origine, la première fait foi (même règle qu'avant dans l'horizon).
   - L'engagement doit être ACTIF (suspendu ou terminé : rien n'apparaît). Le jour d'origine doit porter l'engagement (bon jour de semaine,
     ou date du ponctuel) et respecter `fromAt` / `untilAt`.
   - L'appartenance à l'horizon se juge sur l'instant de la cible. Les fuseaux et changements d'heure passent par `CivilInstant`. Une cible
     inexistante ou ambiguë suit la politique de #27 : `UnresolvedOccurrence(MOVE_TARGET)` avec `resolvedOriginStartAt`, sans instant inventé.
   - La cible occupe son créneau et entre dans le contrôle des conflits.
2. **Créneaux passés** : aucune séance complémentaire n'est proposée sur un créneau dont `startAt < nowAt`. **Seules les propositions
   nouvelles sont filtrées** : les occurrences d'engagements déjà passées aujourd'hui, y compris une cible de déplacement plus tôt dans la
   journée, restent dans `plan.occurrences`.
3. **Défaut lié révélé** : quand l'origine est non résolue (ambiguë ou inexistante) et la cible exacte (`resolvedMovedStartAt`), cette cible
   occupe maintenant son créneau et entre dans les conflits. Dans #27, une séance pouvait être proposée par-dessus. `blockedFrom` reste
   `null` pour l'origine (comportement de #27 conservé, une origine déplacée n'occupe rien).

## 2. À faire côté Android

- **Affichage d'une occurrence déplacée** : la placer à `movedTo.startAt`. `startAt` sert de référence d'origine (« déplacé du lundi
  02/11 18:00 »). Ne pas supposer que `startAt` est dans l'horizon : il peut être passé ou au-delà de l'horizon. `plan.occurrences`
  reste trié par `startAt` (origine) ; trier l'agenda par `movedTo?.startAt ?: startAt`.
- Le garde de `SportPlanningBinding` qui cherche l'exception par `single { date(it.day) == date(startAt) }` reste valable : l'exception
  est retrouvée par le jour d'origine.
- Aucune structure persistée ne change. `Model.kt` n'a aucun diff, et il n'y a pas de migration.
- Aucune activité réalisée n'est créée (vérifié par test). Une occurrence reste une contrainte de planification.

## 3. Limites restantes

- Annulation et déplacement le même jour d'origine : la règle historique est conservée (occurrence marquée annulée, mais la cible occupe).
  C'est une donnée contradictoire, à trancher côté produit.
- Le filtre des créneaux passés porte sur le **début** du créneau. Un créneau entamé (15:00 quand il est 15:10) n'est pas raccourci : on
  propose le suivant (15:30).
- JVM seulement : rien n'a été exécuté sur Android, Robolectric ni appareil.
