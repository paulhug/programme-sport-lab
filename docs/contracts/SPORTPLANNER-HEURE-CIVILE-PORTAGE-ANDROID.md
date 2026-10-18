# Contrat de portage Android — SportPlanner, heure civile et changements d'heure (P1)

Auteur : Grok Bot 2 (instance indépendante de Grok Bot 1). Branche laboratoire : `grokbot2/sportplanner-dst-fix`.
Base : `vibe/free-run-goals-ef47ff` @ `e6723468d2a4f09cd6f97594fe8530c761b0877b` (PR #24, dernière source Sport).
Destinataire : Codex (PR Android #106, `codex/convergence-android-sport54-experience-20261018`).

## 1. Ce que la livraison remplace

Le garde temporaire de `SportPlanningBinding.input` (refus `DST_REFUSAL` dès qu'un horaire d'occurrence diverge
de l'heure déclarée, ou qu'un créneau est proposé un jour qui ne dure pas 24 h) existait parce que le moteur
calculait `minuit + minutes`. **Cette livraison corrige le calcul lui-même. Une fois ce SHA porté et le vrai calcul
qualifié côté Android, elle remplace ce garde de refus** : les jours de changement d'heure ne doivent plus être refusés.
On garde seulement un contrôle d'invariant (§4), qui ne doit jamais se déclencher.

## 2. Fichiers à porter (moteur pur, `engine-core`)

| Fichier | Nature |
|---|---|
| `engine-core/src/main/kotlin/com/programmesport/CivilInstant.kt` | **nouveau** : conversion commune date civile + heure locale + fuseau → instant |
| `engine-core/src/main/kotlin/com/programmesport/SportPlanner.kt` | modifié : occurrences, déplacements, créneaux, chevauchements, horizon |
| `engine-core/src/test/kotlin/com/programmesport/SportPlannerDstTest.kt` | nouveau : 17 contre-épreuves (API antérieure uniquement) |
| `engine-core/src/test/kotlin/com/programmesport/SportPlannerCivilTimePolicyTest.kt` | nouveau : 8 tests de politique (nouvelle API) |

Le `SportPlanner.kt` Android à `cd425a95…` est **octet pour octet identique** à la base laboratoire : le portage est une copie.
`Model.kt` n'est pas modifié. **Aucune structure persistée ne change** (`SportEngagement`, `EngagementException` :
mêmes champs, mêmes sémantiques). Pas de migration.

## 3. API publique (classes en mémoire, non sérialisées)

- `SportPlanner.FreeSlot` : **nouveau champ obligatoire `startAt: Long`**, l'instant réel du créneau. `dayAt` reste le premier
  instant du jour civil (fuseau des réglages), `startMinute` l'heure civile affichée, `minutes` la durée **réelle** disponible.
  → Le code Android ne doit plus jamais calculer `dayAt + startMinute * 60_000`. `FreeSlot2027` doit transporter `startAt`
  (ou l'adaptateur doit utiliser `slot.startAt` pour tout instant). Seul le binding construit ces objets : il compile si
  on lui ajoute le champ, et il ne construit pas `FreeSlot`.
- `SportPlanner.Plan` : nouveau champ `unresolved: List<UnresolvedOccurrence> = emptyList()` (valeur par défaut, donc
  compatible avec les appels existants).
- `SportPlanner.UnresolvedOccurrence` : une occurrence dont l'heure civile n'est pas un instant unique. Champs : `subject`
  (`ORIGIN` / `MOVE_TARGET`), `issue` (`NONEXISTENT` / `AMBIGUOUS`), `localDate`, `localStartMinute`, `zoneId`,
  `candidateStarts` (deux instants si l'heure est ambiguë, aucun si elle est inexistante), `resolvedOriginStartAt` /
  `resolvedMovedStartAt`, `blockedFrom` / `blockedUntil`, `reason` (texte affichable, repris aussi dans `discarded`).
- `EngagementOccurrence` est inchangée : `startAt` = **occurrence d'origine** (instant réel de l'heure déclarée ce
  jour-là), `movedTo` = **déplacement effectif** (instant réel de `movedStartMinute` au jour civil `movedDay`, dans le
  fuseau de l'engagement).

## 4. Invariants que l'adaptateur peut vérifier (garde conservé en contrôle)

Pour toute `o` de `plan.occurrences`, avec `z = ZoneId.of(engagement.zoneId)` :
1. `Instant(o.startAt).atZone(z)` affiche `engagement.startMinute`.
2. Si `o.movedTo != null`, `Instant(o.movedTo.startAt).atZone(z)` affiche `exception.movedStartMinute ?: engagement.startMinute`.
Pour tout `p` de `plan.proposals`, avec `u = fuseau des réglages` :
3. `Instant(p.slot.startAt).atZone(u)` affiche `p.slot.startMinute`, et sa date civile est celle de `p.slot.dayAt`.
4. **Supprimer** la condition « le jour dure 24 h » : sur un jour de 23 h ou 25 h, un créneau exact est légitime.

Ces quatre invariants sont exécutés dans le laboratoire sur 31 jours traversant chaque transition, avec Paris, New York,
Auckland, un déplacement et une heure de nuit (`every placed time equals its declared local hour across both transitions`).
Le garde peut rester en place comme contrôle : avec ce moteur, il ne doit jamais refuser. S'il refuse, c'est une régression.

`PlanningDstBoundaryTest` (Android) doit évoluer, comme le prévoit le relais : le cours ponctuel du 25/10/2026 à 18:00
(1080 min) doit produire une occurrence à **18:00 Europe/Paris** (`2026-10-25T17:00:00Z`), au lieu de `DST_REFUSAL`.
Ajouter les cas du 28/03/2027 (18:00 → `2027-03-28T16:00:00Z`), un déplacement, et un créneau proposé.

## 5. Politique des heures inexistantes et ambiguës (ne jamais inventer)

- **Heure inexistante** (saut de printemps, par exemple 28/03/2027 de 02:00 à 02:59 à Paris) : aucune `EngagementOccurrence` n'est
  produite. Une `UnresolvedOccurrence(NONEXISTENT)` est émise avec un motif dans `discarded`, et aucun instant de
  remplacement n'est proposé (ni 01:xx, ni 03:xx).
- **Heure ambiguë** (recul d'automne, par exemple 25/10/2026 de 02:00 à 02:59 à Paris) : aucune des deux lectures n'est choisie.
  Une `UnresolvedOccurrence(AMBIGUOUS)` est émise avec les **deux** instants réels (`candidateStarts`). L'utilisateur choisit.
- **Occupation conservatrice** : l'intervalle `[blockedFrom, blockedUntil)`, qui couvre toutes les lectures plus la durée, est
  retiré des créneaux libres, pour ne jamais proposer une séance par-dessus un cours peut-être réel. Une occurrence annulée
  n'occupe rien. Une origine déplacée n'occupe rien ; sa cible occupe (règle historique).
- **Déplacement** : si seule la cible est non résolue, l'origine exacte est donnée (`resolvedOriginStartAt`). Si seule l'origine
  l'est, la cible exacte est donnée (`resolvedMovedStartAt`) et occupe son créneau. Dans les deux cas, aucune
  `EngagementOccurrence` n'est exposée, pour ne jamais présenter une origine ou un déplacement inventés.
- **Créneaux libres** : un début de créneau inexistant ou ambigu n'est pas proposé, et c'est dit dans `discarded`. Une fin de
  fenêtre ambiguë prend la première occurrence (fenêtre la plus courte). Une fin de fenêtre inexistante prend l'instant du saut.
- **UI Android** : afficher `reason`, et proposer le choix entre les deux `candidateStarts` (ou une correction de l'heure).
  Aucune écriture automatique : la persistance d'un choix est une décision produit qui sort de ce correctif.

## 6. Fuseaux et horizon

- Chaque heure d'engagement est évaluée dans **son** fuseau (`SportEngagement.zoneId`). Les fenêtres de disponibilité sont
  évaluées dans le fuseau des réglages (`Settings.timeZoneId`, UTC à défaut, comme avant).
- L'horizon est défini par les **jours civils de l'utilisateur**, de minuit aujourd'hui à minuit dans `horizonDays` jours, en instants
  réels. Une occurrence d'un autre fuseau est retenue si son instant tombe dans l'horizon, même si sa date locale diffère
  (exemple : un club à Auckland le lundi 26/10 à 08:00 = dimanche 25/10 à 20:00 à Paris). Avant le correctif, elle était perdue, et une
  occurrence déjà passée hors horizon était exposée.
- Les durées (cours, séances, créneaux) sont des **durées écoulées**. Un cours de 90 min dure 90 min réelles, même s'il traverse
  une transition.

## 7. Comportement historique

Sur un jour ordinaire, dans un même fuseau, `CivilInstant` donne exactement `minuit + minutes`. Les 13 tests
`SportPlannerTest` d'origine et toute la suite JVM restent verts (1464 tests sur la base, puis 1489 après, 0 échec). Un seul
changement de comportement sur un jour ordinaire, voulu et testé : les conflits utilisent l'occurrence **effective**
(`movedTo ?: origine`). Un cours déplacé n'est plus signalé en conflit sur le créneau qu'il a quitté, et il l'est sur son
nouveau créneau.

## 8. Limites connues (non traitées ici)

- Une occurrence d'origine hors horizon dont le déplacement tombe dans l'horizon n'est pas remontée (comportement antérieur).
- Les créneaux libres du jour courant déjà passés ne sont pas filtrés par `nowAt` (comportement antérieur, sans lien avec le
  changement d'heure).
- `ZoneId.of` sur un `zoneId` invalide lève toujours une `DateTimeException` (comportement antérieur).
- Les règles de fuseau sont celles de la tzdb du JDK d'exécution. Sur Android, c'est la tzdb de l'appareil (ART). Les transitions
  2026/2027 de l'UE, des États-Unis et de la Nouvelle-Zélande sont stables, mais une mise à jour de la tzdb est hors de notre contrôle.
- Pas d'exécution Android, Robolectric ni sur appareil dans ce laboratoire : ce sont des preuves JVM seulement.
