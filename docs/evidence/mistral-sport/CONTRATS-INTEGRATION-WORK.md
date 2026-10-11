# Contrats d'intégration Work & Claude — moteur SPORT 2027 (Mistral)

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · HEAD au moment du document : `29f5a82` + chantiers en cours.
Document préparé pour l'équipe Work (intégration Android) et Claude (Experience), conformément
à la règle de « dépassement fonctionnel intelligent » : anticiper les données, formats, états
et contre-exemples dont l'intégration aura besoin, sans toucher à leurs branches.

## 1. Ce que le moteur produit aujourd'hui (interfaces stables)

### `Coach.build(pack, input, tests, now, withoutEquipment?)` → `CoachTrajectory`

| Champ | Type | Rôle | Contrat |
| --- | --- | --- | --- |
| `sessions` | `List<TrajectorySession>` | les 4–5 prochains entraînements, ordonnés | révisable à chaque événement du journal ; jamais un calendrier |
| `sessions[].plan` | `Plan` | la séance complète (`steps` bloc par bloc) | chaque `Step` porte dose, charge+convention, repos, tempo, RIR, allure si course, instruction, purpose |
| `sessions[].priority` | `ProgrammingPriority` | HAUTE/MOYENNE/FAIBLE | **priorité de programmation ≠ intensité physique** ; ne jamais fusionner les deux dans l'UI |
| `sessions[].intensity` | `String` | Difficile/Modérée/Facile | dérivée des étapes `hard`/calibration ; indicative |
| `sessions[].stability` | `String` | « Prête à vérifier / Probable / Prévisionnelle » | dit si le créneau peut bouger ; **ce n'est pas une réservation** |
| `sessions[].reasons` | `List<String>` | pourquoi cette séance maintenant | concaténation de `plan.reasons` + arbitrages ; voir §2 pour la typologie |
| `notices` | `List<String>` | propositions manquantes et motifs | préfixées du nom de l'objectif depuis le jalon 5 ; à afficher telles quelles |
| `excluded` | `Map<planId, List<String>>` | pourquoi un template a été écarté | diagnostic, jamais affiché comme échec utilisateur |
| `arbitrations`, `recovery`, `periodization`, `anatomy`, `coverage` | listes typées | arbitrages entre objectifs, étapes de reprise, phases | structures en lecture ; chaque élément porte son `explanation` |

### Générateurs de familles (API identique, appelables seuls)

- `RunningPrograms.build(pack, input, tests, now, goalId?)` → `RunningProgramReport(goal, protocol, plans, blockers, reference)`
- `HyroxPrograms.build(pack, input, now, goalId?)` → `Report(goal, plan, blockers, notes)`
- `GripPrograms.build(pack, input, tests, now, goalId?)` → `Report(goal, plan, blockers, notes)`

`blockers` = propositions manquantes **avec la marche à suivre** (« Renseignez une allure… »,
« Passer le test reste possible… »). `plan == null` + `blockers` non vide est l'état normal
d'un objectif en attente de repère — **ce n'est pas une erreur**.

## 2. Typologie des raisons (pour l'UI « Pourquoi cette séance ? »)

Les `reasons`/`notes` sont des chaînes FR préfixées par origine ; les familles observées :

| Préfixe / motif | Origine | Exemple reproductible |
| --- | --- | --- |
| `Format hybride : … PAS extrapolés` | HyroxPrograms | objectif `hybrid` actif |
| `dose reprise de la dernière exposition complète du DATE` | historique d'exposition | 1 exposition complète de la station (targets + 3 séries faites, technique ok) |
| `dose facile par défaut, aucune référence…` | absence de repère | aucune exposition de la station |
| `X kg au total, barre comprise → Y kg …` | `Progression.advise` | 2 expositions comparables réussies + matériel à paliers (`values`) |
| `Restriction active : aucune hausse proposée` | douleur/restriction | douleur `no_heavy` active |
| `…: volume plafonné à N % …` / `Repères à renouveler` | `CoachRecovery` | gap ≥ 7 j (70/80/90 %) ou ≥ 28 j |
| `Aucune séance à rattraper` | doctrine | partout — **ne jamais rendre ce texte culpabilisant** |
| `Le dernier test est trop ancien (28 jours ou plus)` | référence expirée | test à > 28 j |
| `Échancéance dépassée : modifiez-la…` | échéance passée | `deadline < now` |

Contre-exemples à ne pas afficher comme des réussites : `plan.calibration == true`
(« Repères à construire »), `stability == "Prévisionnelle"`, `excluded` (diagnostic).

## 3. Ce que Work doit fournir depuis Android (aujourd'hui)

`Input` se remplit uniquement avec des données que le produit a déjà :

| Donnée | Source Android | Cas d'absence accepté |
| --- | --- | --- |
| `activities` | journal (séances, séries, corrections) | liste vide → calibration prudente, jamais zéro inventé |
| `goals` | objectifs de l'utilisateur | vide → trajectoire générale sans spécifique |
| `pain` | signalements | vide → aucune restriction supposée |
| `equipment` | inventaire confirmé | non confirmé → stations au poids du corps / blocage barre, dit |
| `settings.easyPace` | préférences | null → course refusée avec raison (« Renseignez une allure… ») |
| `tests` | résultats de tests guidés | vide → spécifique indisponible, historique conservé |
| `sessions` (en cours) | runtime | `live == true` → aucune nouvelle proposition |

Identités et provenance à préserver au portage : `TestResult.attempt == id` pour un résultat
officiel ; `Activity.targets` (prescription d'origine) doit être persisté **avec** l'activité,
sinon une exposition ne peut jamais devenir un repère de travail complet (règle
`WorkReference`) — c'est le point d'intégration le plus important du lot.

## 4. Santé / Samsung Health Connect (contrat métier minimal)

Le moteur ne réclame aucune donnée santé pour proposer une séance. Les observations
importées (poids corporel, sommeil) n'entrent que par :

- `BenchmarkConditions.bodyWeight` (`estimated: Boolean`) pour la comparabilité des tests
  au poids du corps — une valeur **estimée** n'est jamais une mesure ;
- `Observation` (métrique/unité/source) pour les objectifs libres — `Origin.ESTIMATED`
  est exclu des séries comparables (`GoalProgress`).

Cas à éprouver côté Work : import tardif (une activité d'il y a 3 mois arrive aujourd'hui),
correction d'une série déjà comptée, changement d'identité de source. Le moteur recalcule
à partir des observations restantes, sans mémoire des calculs précédents — **aucune
migration nécessaire**, mais l'UI doit s'attendre à ce qu'une proposition change après
une correction (c'est voulu, cf. test `correction d'historique`).

## 5. Performance mesurée (banc JVM, indicatif seulement)

`Coach.build` sur 100 activités + 50 tests : ~0,3–1 s JVM (mesuré par
`LongitudinalRobustnessTest`). **Ce n'est pas une mesure Android** ; à recalibrer sur
appareil. Recommandation de raccord : calcul hors fil principal, une fois par changement du
journal (déjà la doctrine `computed` des contrats Claude). Le coût croît avec le journal ;
si Work observe des journaux de plusieurs années, envisager une fenêtre glissante des
activités pertinentes côté hôte (le moteur ne supprime jamais, il ne voit que ce qu'on lui
donne).

## 6. Scénarios reproductibles livrés comme tests (réutilisables en recette)

| Test | Scénario | Vérifie |
| --- | --- | --- |
| `CoachTrajectoryFamiliesTest` | 3 objectifs (course+hybride+préhension) | horizon commun, notices par objectif |
| `LongitudinalRobustnessTest` | 12 semaines simulées | stabilité, expiration des tests, reprise, correction |
| `HyroxProgramsTest` (15) | stations, doses, progression | y compris `maxLoadJump` et restriction |
| `GripProgramsTest` (10) | préhension | dose fondée sur test daté ou refus |
| `RunningProgramsTest` (hérité) | 8 protocoles | non-régression course |

Total engine-core au checkpoint : **1 060+ tests, 0 échec** (`--dependency-verification=strict`).

## 7. Ce qui reste volontairement absent (arbitrage propriétaire/Claude/Work)

- Aucune UI, aucun libellé définitif : les chaînes du moteur sont des faits, pas des textes
  de produit (Claude décide).
- Aucune persistance, aucun schéma de base : le moteur est sans état.
- Aucune météo/conditions extérieures : jamais consultées, jamais supposées.
- Les seuils (50 % hang, `maxLoadJump` 10 %, paliers 70/80/90 %) : constantes de moteur à
  recalibrer après recette — pas des promesses physiologiques.
