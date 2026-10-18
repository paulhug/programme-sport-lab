# SportPlanner — budgets hebdomadaires déclarés : relais Android (Codex) — **P2**

> **P2 — ne retarde ni la qualification de Codex par Oki ni la prochaine bêta.** Rien n'est à porter tant que l'application ne recueille pas de budgets hebdomadaires. Aucune modification Android requise par cette PR.

## 1. Constats de contrat (base #29, 3c0bea3f)
- `StructuredAvailability.WeeklyAvailability(minutesByDay: Map<Int, Int>)` : jours ISO 1..7, minutes > 0, **jour non déclaré = inconnu**. Jusqu'ici, il n'était branché ni dans `SportPlanner` ni dans `SportDirector`. Son seul consommateur est `filterByToday`, utilisé uniquement par `StructuredAvailabilityTest`.
- `StructuredAvailability.dayOfWeek(now)` calcule le jour en **UTC**. Pour un utilisateur à Paris, il diffère du jour civil près de minuit : mardi 00:30 Paris = lundi 23:30 UTC.
  - Décision : **la fonction n'est pas modifiée**, car elle n'a pas d'appelant de production et ses 5 tests restent verts. Elle est documentée comme « à ne pas utiliser pour un placement ».
  - Un overload `dayOfWeek(now, zone)` est ajouté. Le planning utilise le **jour civil du créneau dans le fuseau des réglages**.
  - Pour un usage utilisateur, c'est un défaut avéré. Migrer `filterByToday` relève d'un autre lot, à décider.
- `SessionOnDemand.propose` porte déjà l'adaptation au budget :
  - `reduceToFit` réduit la séance ;
  - « Budget de X minutes insuffisant » refuse honnêtement ;
  - « Durée demandée invalide » s'applique sous 10 min.
  - **Aucune règle de prescription n'est ajoutée ni dupliquée.**
- `Coach` et `CoachRecovery` ne sont pas modifiés.

## 2. API (compatible)
- `SportPlanner.plan(pack, input, engagements, nowAt, horizonDays = 7, weeklyAvailability = null, disciplineProvider = { null })`. Avec `null`, le comportement historique est strictement inchangé (preuve B2). Les appels positionnels existants compilent tels quels.
- `SportDirector.overview(..., horizonDays = 7, weeklyAvailability = null)` transmet les budgets au planning.
- `ProposedSession.declaredDayBudgetMinutes: Int?` vaut le budget déclaré du jour de la séance, ou `null` si ce jour est inconnu. La valeur est calculée, **jamais persistée**.

## 3. Règles
1. Jour du budget = jour civil du créneau (fuseau des réglages). Les changements d'heure suivent `CivilInstant` (#27).
2. Jour déclaré : la demande au moteur vaut `min(budget Coach, créneau libre, budget du jour)`. La séance retenue ne dépasse **jamais** le budget (garde défensive comprise).
3. Si le moteur refuse à ce budget, le planner examine les **autres créneaux admissibles** (autres jours), dans l'ordre jours privilégiés puis les autres, avant de conclure. Le refus final cite les budgets et le refus du moteur.
4. Jour non déclaré : comportement historique (budget Coach, refus moteur = objectif écarté).
5. Engagements, créneaux passés, restrictions et récupération restent prioritaires : le budget ne fait que borner ou écarter.
6. La préférence de jour (#29) ne fait qu'ordonner les candidats. Elle n'est revendiquée (`dayPreference`) que si le jour retenu est privilégié.

## 4. Si Android doit recueillir les budgets (contrat proposé, non implémenté)
Aucun champ persistant n'est ajouté par cette PR, faute de besoin établi. Si le produit le décide, il faut :
- une saisie utilisateur facultative, par jour de semaine, en minutes (entier de 10 à 180, ou « non renseigné ») ;
- **ne jamais** convertir « non renseigné » en 0 ;
- un stockage du choix produit en `Map<Int, Int>` ISO 1..7 ;
- un passage à `SportDirector.overview(..., weeklyAvailability = WeeklyAvailability(map))` ;
- un affichage de `ProposedSession.reason` et de `Plan.discarded` tels quels ;
- aucune conversion de jour en UTC côté Android.
