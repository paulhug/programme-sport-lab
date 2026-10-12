# Contrat de raccord — boucle sportive de bout en bout (SportLoop) pour Cursor

> `SportLoop.run(...)` (`engine-core/src/main/kotlin/com/programmesport/SportLoop.kt`,
> lab `mistral/sport-hardening-2027`) — assemblage des moteurs existants, AUCUN nouveau
> moteur. Ce document dit à Cursor exactement quoi afficher et quoi ne pas inventer.

## Entrées (fournies par l'hôte Android)

| Paramètre | Type | Rôle |
| --- | --- | --- |
| `pack` | `Pack` | `ContentPack.load()` (déjà le vôtre) |
| `input` | `Input` | activités/goals/pain/equipment/settings du journal réel |
| `tests` | `List<TestResult>` | tests standardisés enregistrés |
| `zone` | `ZoneId` | fuseau de l'utilisateur |
| `turns` | `Int` (1..60) | nombre de tours de boucle à simuler/exécuter |
| `startNow` | `Long` | maintenant (ms) |
| `interruptAt` / `abortAt` / `correctLoadTo` / `restDays` | optionnels | interruptions, abandons, corrections de charge, jours de repos déclarés |

## Sorties — exactement ce dont l'interface a besoin

`LoopReport` :
- **`goals`** — objectifs de la boucle.
- **`turns[]`** — un par tour :
  - `proposed[]` : `CoachTrajectory` (séances avec `goals` servis, `reasons`, priorité/intensité/stabilité distinctes) ;
  - `executed?` : `sessionId`, `planId`, `stage` (dont `ABORTED`), `doneSets`/`plannedSets`/`completion?` (null = non calculable, jamais 0 inventé), `corrections`, `interruptions`, `deviationFr?` (écart DIT) ;
  - `qualities` : états de qualité réévalués après enregistrement (`Engine.replay`) ;
  - `decisions[]` : `SportDecisions.SessionDecision` — causes par dose, nombres, preuves, `inputsDigest` (péremption) ;
  - `loadAdvices[]` : `LoadAdvice` (charge conseillée pour la prochaine prescription, `changed=false` = conserver, avec `reason` fondé) ;
  - `unknowns[]` : données manquantes/incertaines DITES (test ancien, jour de repos, aucune séance compatible).
- **`summaryFr[]`** — phrases prêtes à l'affichage (aucune dette, comptes exacts).
- **`nextPrescriptionView()`** — le dernier tour : la vue « prochaine séance ».

## Ce que l'écran doit faire / ne pas faire

- AFFICHER prévu (`proposed`), réalisé (`executed`), inconnu (`unknowns`) — jamais confondus ;
- l'`ABORTED` est un état final : afficher « abandonnée », ne pas proposer de rattrapage (le moteur n'en crée pas) ;
- `completion == null` : dire « non calculable », ne pas afficher 0 % ;
- les `reasons`/`deviationFr`/`summaryFr` sont prêts en français — ne pas les réécrire ;
- aucune règle sportive dans le composable : tout est calculé dans `SportLoop`/moteurs.

## Ce qui reste à Cursor (raccord Android uniquement)

1. Construire `Input` depuis le journal réel (déjà le cas dans l'app existante — réutiliser).
2. Appeler `SportLoop.run` sur le fil principal hors rendu (recommandé) puis rendre `LoopReport`.
3. Boutons d'action utilisateur → paramètres `interruptAt`/`abortAt`/`correctLoadTo`/`restDays` : la séquence d'`Action` du réducteur reste interne au moteur.

## Fixtures et contre-tests disponibles

`SportLoopTest` (lab) — 11 scénarios JVM : parcours nominal 4 tours multi-objectifs,
interrompu, abandonné, correction (convention : uniquement charges externes), jour de
repos, test ancien, import tardif, objectif archivé, natation/club, digest de
péremption, vue interface. Données 100 % synthétiques.
