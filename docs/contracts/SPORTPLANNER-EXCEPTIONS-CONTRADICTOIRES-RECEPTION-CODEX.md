# SportPlanner — exceptions contradictoires : contrat de réception (Codex) — **P2**

> **P2 — ne retarde ni la qualification de Codex par Oki ni la prochaine bêta.** Aucun changement Android requis.

## 1. Constats
- Le modèle `EngagementException(id, day, kind, movedStartMinute, movedDay)` ne porte **ni horodatage ni révision**. L'ordre de la liste n'est pas contractuel. Le moteur ne peut donc pas savoir quelle exception exprime la dernière volonté, et **ne la devine pas**.
- Base #31 : `cancelled = any(CANCELLED)` et `moved = firstOrNull(MOVED)`. Conséquences :
  - une occurrence peut être à la fois annulée et déplacée ;
  - deux déplacements donnent la victoire silencieuse au premier de la liste ;
  - des séances peuvent être posées sur des créneaux dont la disponibilité n'est pas établie.
- Android (lecture seule de la tête de #106, `82461af4`) :
  - `SportJournalValidation.engagement` exige des `id` **et des `day` distincts**. Il est appliqué à l'écriture (`saveSportEngagement`, `changeSportEngagement`, `replaceSportEngagements`), à `Journal.validate` et à `restore(Backup)`.
  - Les intentions `CancelOn`, `MoveOn` et `RestoreOn` remplacent l'exception du jour (`filterNot { it.day == day } + …`).
  - **Sur ce chemin, aucune contradiction ne peut être enregistrée ni restaurée** : une sauvegarde qui en contient est refusée en entier.
  - La correction du moteur est donc une défense en profondeur pour les autres appelants : le laboratoire, des données produites hors validation, une évolution future.
- Le laboratoire n'a **aucun chemin de sauvegarde/restauration des engagements**. C7 rejoue l'aller-retour JSON `Codec`.

## 2. Règle appliquée (moteur)
- Exceptions d'un même jour d'origine regroupées par sens :
  - annulation ;
  - ou déplacement `(jour cible, heure cible)`, avec `movedDay` null = même jour et `movedStartMinute` null = même heure, comme avant.
  - Les doublons identiques (ids différents) forment **une seule** lecture, sans changement de comportement.
- Plus d'une lecture = contradiction :
  - l'occurrence n'apparaît **pas** dans `Plan.occurrences` ;
  - elle apparaît dans `Plan.contradictions`, une sortie calculée **non persistée** : lectures candidates, ids, cibles et problème DST éventuel ;
  - l'origine **et** chaque cible sont retirées des créneaux libres, avec l'intervalle d'incertitude `CivilInstant` pour une heure inexistante ou ambiguë ;
  - la raison figure dans `Plan.discarded`.
- Aucune exception n'est supprimée ni réécrite. Aucune activité n'est créée. La sémantique « annulation seule » et « déplacement seul » est inchangée.
- Une origine hors horizon dont une cible tombe dans l'horizon est signalée **une fois**.
- Correction par les actions existantes : rétablir la date (`RestoreOn`), puis annuler **ou** déplacer.

## 3. Réception côté Android (si/quand #31 et suivantes sont portées)
- Rien d'obligatoire : la validation Android empêche déjà ces états.
- Si l'Experience veut afficher le cas, utiliser `Plan.contradictions[*].reason` ou `Plan.discarded`, tels quels.
- Le contrôle DST du binding (`engagement.exceptions.single { … }` sur `occurrence.movedTo`) reste sûr : une occurrence contradictoire n'est jamais exposée avec un `movedTo`.
- `Plan.contradictions` a une valeur par défaut (`emptyList()`) : les appels existants compilent sans changement.

## 4. Décision du propriétaire
1. **Blocage de l'origine en cas « annulé + déplacé ».** Dans les deux lectures, l'origine serait libre. Elle est néanmoins bloquée, conformément à la consigne de bloquer les deux créneaux candidats.
   - Option a : garder ce blocage, conservateur (comportement actuel de la PR).
   - Option b : libérer l'origine dans ce seul cas.
2. **Garantie #28 révisée.** Le test #28 « duplicate moved exceptions for one origin produce a single occurrence » figeait « la première exception MOVED fait foi ». Son assertion est révisée sur cette branche : contradiction unique, aucun doublon.
3. **Ordre des modifications.** Faut-il un jour un ordre fiable ? Il faudrait alors un horodatage ou une révision par exception, donc un changement de modèle persistant. Ce n'est pas proposé ici, faute de besoin démontré : Android l'évite à la source.
