# Contrat de portage Android — SportPlanner : jours privilégiés par l'historique réalisé (P2)

Auteur : Grok Bot 2. Branche laboratoire : `grokbot2/sportplanner-preferred-days`.
Base : `grokbot2/sportplanner-horizon-past-slots` @ `242401a9d71365a77a285488b99072c724b1c2f3` (PR #28, elle-même sur #27).

## 0. Priorité et indépendance

**P2. Ce travail ne doit pas bloquer la réception Android de #27 (changement d'heure, P1) ni de #28.** Ces deux PR s'intègrent
sans lui. Il s'empile sur #28 et ne modifie aucun de leurs fichiers : `CivilInstant.kt`, les 25 tests DST et les 14 tests de #28
ont un diff vide, et la politique des heures inexistantes ou ambiguës ne change pas.

## 1. Fichiers

| Fichier | Changement |
|---|---|
| `engine-core/.../SportPlanner.kt` | `preferredDays` implémenté. Nouveau `DayPreference`, nouveau champ `ProposedSession.dayPreference: DayPreference? = null`, seuils en constantes publiques |
| `engine-core/.../CoachRecovery.kt` | `relevant(pack, activity, goal)` passe de `private` à `internal`, sans changement de logique : une seule règle de pertinence objectif ↔ activité |
| `engine-core/src/test/.../SportPlannerPreferredDaysTest.kt` | 18 tests : les 10 scénarios du propriétaire, S1 à S10 (sous-cas a/b/c), plus X1 et X2 (API antérieure) |
| `engine-core/src/test/.../SportPlannerPreferredDaysEvidenceTest.kt` | 11 tests : données structurées, seuils, honnêteté, non-persistance |

Aucune structure persistée n'est modifiée (`domain-model` : diff vide). **La préférence est calculée, jamais persistée.**
`ProposedSession` est une classe en mémoire, et le champ ajouté a une valeur par défaut : le binding existant compile tel quel.

## 2. Données réutilisées (aucun second système)

- Activités : `Input.activities` du journal courant. La réduction du journal (`Journal.visible` côté labo,
  `SportJournalSnapshot.fromCurrent` côté Android) applique déjà les corrections (valeur actuelle) et retire les suppressions.
- Pertinence : `CoachRecovery.relevant`, la règle du Coach. Elle couvre la cible d'exercice, le protocole de course et la qualité du pack,
  et écarte les sorties à durée rejetée par `ActiveDuration` (GPX ou sortie sans preuve d'effort).
- Filtres ajoutés dans le planificateur, tous sur des champs canoniques existants :
  - `state == COMPLETED` et `at <= nowAt` ;
  - `reviewState == VERIFIED` ;
  - `conflicts` vide ;
  - aucune source `Origin.ESTIMATED`.
- Aucun lien activité ↔ objectif n'est inventé. Aucune reprise, aucun classement et aucun Coach parallèle ne sont introduits.

## 3. Seuils (constantes `SportPlanner.PREFERENCE_*`)

| Seuil | Valeur | Raison |
|---|---|---|
| Fenêtre | 42 jours glissants | 6 semaines : assez pour voir une habitude hebdomadaire se répéter, assez court pour refléter le présent |
| Séances minimum | 4 dates civiles distinctes | Jamais une séance isolée. Deux séances le même jour comptent une fois |
| Par jour de semaine | ≥ 3 dates (donc 3 semaines distinctes) | Reproductible, pas un hasard sur une ou deux semaines |
| Part | ≥ 1/3 des séances de la fenêtre | Représentatif : au plus 3 jours privilégiés, jamais un jour marginal |
| Récence | dernière séance pertinente ≤ 21 jours, et au moins une séance de ce jour de semaine ≤ 21 jours | Après une longue interruption : pas de préférence, pas de dette, pas de reconstruction |

Le jour de semaine est celui du **lieu de la séance** (`Activity.zone`, ou le fuseau des réglages si la zone est invalide). Les dates
privilégiées de l'horizon sont des jours civils du fuseau des réglages.

## 4. Ce que la préférence ne contourne jamais

Elle ne fait que **choisir parmi les créneaux libres déjà calculés**, avec la logique de sélection préexistante :
- elle respecte les cours du club et les engagements, les fenêtres déclarées, les créneaux passés (#28), la règle d'une séance par jour et
  par plan, et les heures inexistantes ou ambiguës (#27) ;
- elle ne crée aucune séance supplémentaire (une proposition au plus par objectif) ;
- un refus du Coach reste un refus : discipline non choisie ou bloqueurs de `SessionOnDemand` ;
- si aucun créneau n'est libre un jour privilégié, le premier créneau compatible est retenu, exactement comme avant.

## 5. Explication (formulation finale : Claude Experience)

- `ProposedSession.dayPreference` n'est **non nul que si la préférence a réellement déterminé le jour**. Il contient :
  `weekdays`, `sessionsByWeekday`, `relevantSessions`, `windowDays`, `windowStart`, `windowEnd`, `lastRelevantAt`,
  `evidenceActivityIds` et `dates`.
- Sinon, il vaut `null`, et le texte reste « créneau libre en dehors de vos engagements ». Aucune mention d'historique.
- Le texte `reason` ajoute alors un fait, par exemple « 6 séances pertinentes réalisées le mardi sur les 42 derniers jours ». L'Experience
  doit s'appuyer sur les **données structurées**, pas analyser ce texte.

## 5 bis. Raison de refus « créneaux passés » (correctif révélé par S10)

Quand aucun créneau ne reste parce que les créneaux de l'horizon sont déjà passés (filtre de #28), `discarded` contient désormais :
« Objectif X : aucun créneau libre restant dans l'horizon pour une séance complémentaire — les créneaux de vos fenêtres horaires sont déjà
passés ou couverts par vos engagements ; élargissez l'horizon ou les fenêtres. » Le message historique (« les engagements et vos fenêtres
horaires couvrent les disponibilités ») est conservé quand aucun créneau passé n'a été écarté. Aucune donnée structurée ne change.

## 6. À faire côté Android (après #27 et #28)

1. Porter les deux fichiers moteur et les deux fichiers de test.
2. Optionnel : transporter `dayPreference` dans `ProposedSession2027`. Sans cela, rien ne casse (valeur par défaut `null`).
3. Ne rien écrire dans le journal : la préférence est recalculée à chaque plan.

## 7. Limites

- Préférence au **jour**, pas à l'heure : sur le jour privilégié, on prend le premier créneau libre de la fenêtre.
- `StructuredAvailability` (budgets par jour de semaine) n'est pas branchée sur SportPlanner aujourd'hui. La préférence ne peut donc
  pas l'enfreindre, mais elle ne la consulte pas non plus. Brancher ces budgets est un sujet distinct.
- Seuils prudents, choisis sans données réelles d'utilisateurs. Ce sont des constantes, à réviser après observation.
- JVM seulement : rien n'a été exécuté sur Android, Robolectric ni appareil.
