# HANDOFF — EXTENSION FAMILLES 7, 9, 10, 13 — `mistral/sport-extended-2027`

> **Destinataire principal : CURSOR** (responsable des qualifications techniques,
> corrections d'intégration et assemblages Android progressifs). Work termine son chantier
> engagé et n'est plus le destinataire des nouvelles livraisons.
> Mistral SPORT — extension des moteurs métiers. Base : `mistral/sport-2027` @ 881530f
> (checkpoint 39, PR #4, livraison familles 1-5 — NON MODIFIÉE).

## Références exactes

- Dépôt : `paulhug/programme-sport-lab`
- Branche : `mistral/sport-extended-2027`
- PR : #5 (brouillon, vers `main` du lab, jamais fusionnée automatiquement)
- HEAD de la livraison qualité : voir `git log -1` sur la branche (commit de durcissement)

## Fonctionnalités finalisées par famille

- **13 — `SportHistory`** : journal/statistiques par sport et global, volumes hebdomadaires
  (lundi local, fuseau), tonnage/séries/répétitions, records sur faits validés (poids du
  corps exclu des records de charge), progression E1RM prudente avec tendance honnête,
  comparaison de périodes, prévu/réalisé, données incomplètes DITES, déduplication des
  imports via `ActivityFusion` (fusion canonique sur TOUTES les observations — import +
  saisie locale), annulées/futures exclues, recalcul permanent sur l'état courant.
- **10 — `TrainingCalendar`** : ordonnanceur multi-objectifs (club/course = séances FIXES
  et vraies charges), arbitrage de conflit expliqué, jour de repos préservé, périodes
  indisponibles, verdict de semaine avec alerte surcharge, report préservant l'identité,
  re-planification des manquées **à partir de `now`** (jamais dans le passé), séances
  réalisées et futures jamais re-proposées, semaine intégralement en repos = refus
  explicite (jamais un crash).
- **7 — `RecoveryAdvisor`** : charge 7 j/28 j + ratio aigu/chronique (null si < 60 min
  chroniques), signaux physio optionnels avec provenance transportée et contradictions
  conservées (jamais moyennées), fatigue déclarative 0-10 (futur refusé), recommandations
  toujours explicables, `SUSPEND_AND_MEDICAL` dominante sur douleur `redFlag`, aucun
  diagnostic, fonctionne sans montre.
- **9 — `LiveSessionResume`** (extension, `SessionReducer` inchangé) : reprise idempotente
  par rejeu d'actions (identité de séance depuis l'état sérialisé ou la première action —
  JAMAIS du plan), ordre canonique, actions étrangères rejetées avec raison, résumé
  prévu/réalisé avec provenance et `initialPlan`, `restoredMatchesLive` pour l'invariant
  de restauration.

## Inventaire des tests — 78 scénarios, 5 suites

| Suite | Scénarios | Couverture principale |
|---|---|---|
| `SportHistoryTest` | 18 | vide, volumineux 2 000, 3 disciplines, imports dédupliqués, import répété, annulées/futures, corrections rétroactives, suppression/restauration, tonnage, records, progression, manquantes, comparaisons, fuseaux (frontière lundi), unités/conversions, charge invalide, doublons d'id |
| `RecoveryAdvisorTest` | 17 | sans montre, fatigue élevée, surcharge+fatigue, séances rapprochées, données anciennes/disponibles, redFlag, bornes, charge normale, imports/annulées, explicabilité, déterminisme, contradictions, charge extrême, provenance, déclaration future, fenêtres 7/28, suspension dominante |
| `TrainingCalendarTest` | 17 | objectifs multiples, conflit, repos, indisponibilité, surcharge, report, manquée re-proposée, manquée sans créneau, réalisée en avance, ids dupliqués, budget 0, semaine toute en repos, fuseau (jeudi Paris = vendredi Kwajalein), disponibilités modifiées, réalisées préservées, disciplines externes, re-planification répétée |
| `LiveSessionSupportTest` | 16 | redémarrage simulé, idempotence, mauvaise séance, reprise depuis état, ordre canonique, abandon verrouillé, reprise répétée sans duplication, actions mélangées, sérialisation + corruption, séance partielle, actions vides, identité depuis les actions, prévu/réalisé, non terminée, poids du corps, tonnage |
| `FamiliesCrossTest` | 10 | 13→7, 13→10, 7→10, 9→13, non-régression 1-5, invariants (pas de modification rétroactive, prévu ≠ réalisé, pas de calcul fiable sur données insuffisantes), scénario génératif déterministe 2 000 activités (LCG graine 42), fuseau partagé |

## Tests réellement exécutés vs non exécutés — distinction stricte

- **AUCUN test exécuté dans l'environnement Mistral** : le sandbox n'a ni JDK ni Gradle,
  sans accès root ni réseau pour les installer. Aucune prétention d'exécution.
- **Vérifications statiques effectuées** : équilibre accolades/parenthèses (hors chaînes
  et commentaires) sur les 9 fichiers ; unicité des 78 noms de tests ; cohérence des
  signatures vérifiée à la main contre `Model.kt`, `SessionReducer`, `ActivityFusion`,
  `Analytics` ; plan `foundation` lu dans `base-fr.json` (poids du corps uniquement,
  10 étapes) pour les assertions famille 9 ; sémantique fuseau vérifiée (jeudi Paris =
  vendredi Kwajalein pour 23:30+02:00).
- **À exécuter par Cursor** (dynamique) :
  ```
  cd <checkout>
  git checkout mistral/sport-extended-2027
  ./gradlew :engine-core:test --tests "com.programmesport.SportHistoryTest"
  ./gradlew :engine-core:test --tests "com.programmesport.RecoveryAdvisorTest"
  ./gradlew :engine-core:test --tests "com.programmesport.TrainingCalendarTest"
  ./gradlew :engine-core:test --tests "com.programmesport.LiveSessionSupportTest"
  ./gradlew :engine-core:test --tests "com.programmesport.FamiliesCrossTest"
  ./gradlew :engine-core:test        # non-régression complète (baseline cp39 : 1 245 tests)
  ```
- **Dépendances/config nécessaires** : JDK 17 (`kotlin { jvmToolchain(17) }`),
  Gradle wrapper du dépôt, aucun service externe, aucune clé, aucun réseau (le pack de
  contenu est en ressources locales). Les tests 9 nécessitent `ContentPack.load()` (ressource
  `base-fr.json` du module `content`).

## Anomalies corrigées lors du durcissement (audit pré-transfert)

1. **9 — identité de reprise** : `resume(null, …)` dérivait l'id de séance du plan → toutes
   les actions étaient rejetées « mauvaise séance ». L'identité vient désormais de l'état
   sérialisé ou de la première action. Test de régression dédié.
2. **10 — crash semaine toute en repos** : `first {}` sur ensemble vide →
   `NoSuchElementException`. Refus explicite avec raison.
3. **10 — changements bruités** : chaque tentative d'arbitrage émettait un changement
   trompeur. Désormais UN changement final par séance (`rescheduled`/`unplaced`) et les
   étapes d'arbitrage sont consignées dans `conflicts`.
4. **10 — re-proposition dans le passé** : une séance manquée pouvait être re-proposée
   avant `now`. Les candidats partent de `now`.
5. **7 — contradictions silencieuses** : deux mesures distinctes le même jour étaient
   ignorées. Elles sont conservées, affichées et dites (`conflictingValues`), jamais
   moyennées.
6. **7 — provenance absente** : `SignalReading` transporte désormais `origin` depuis
   `Source` (jamais inférée d'un nom de fournisseur).
7. **7 — déclaration future** : un `PerceivedState.at > now` était accepté avec un âge
   négatif. Refusé avec raison.
8. **13 — fusion d'imports partielle** : la déduplication ne fusionnait que les imports
   entre eux ; elle est désormais la fusion canonique d'`ActivityFusion` sur toutes les
   observations (import recouvrant une saisie locale = fusionné, `deduplicatedImports`
   exact).
9. Code mort supprimé (`dayStart`, `weekStartInternal`), chaîne d'énoncé corrigée
   (`$sorness`), paramètre de calcul mort supprimé.

## Risques résiduels

1. **Exécution** : les 78 tests restent à exécuter par Cursor (voir commandes). Une erreur
   de compilation ou d'assertion ne peut pas être exclue formellement sans exécution —
   c'est le seul écart non clos par Mistral.
2. `TrainingCalendar` : la progression de charge multi-semaines reste portée par les
   moteurs de programme (famille 5) — le calendrier ordonne/arbitre, il ne génère pas de
   charges.
3. Famille 7 : pas de score de « fraîcheur » agrégé (choix assumé : ne jamais transformer
   des estimations en certitude).
4. Sorties non `@Serializable` : avant toute persistance côté Android, demander une
   version sérialisée (contrat section 5 du document de contrats).
5. Concurrence : tous les moteurs sont purs et sans état partagé — aucune race par
   construction, mais l'intégrateur ne doit PAS introduire de cache mutable autour.

## Contrats et adaptateurs pour l'assemblage Android

- Document complet : `docs/contracts/EXTENSION-FAMILLES-7-9-10-13.md` — entrées, sorties,
  modèles, erreurs, garanties d'identité, provenance, persistance attendue, matrice de
  compatibilité familles 1-13, points de raccord par écran.
- Aucun adaptateur Android écrit par Mistral (périmètre Cursor) ; les moteurs n'exposent
  que des fonctions pures sur modèles `domain-model`.

## Critère d'arrêt

Couverture des risques principaux jugée satisfaisante : bugs d'audit corrigés avec tests
de régression, invariants fondamentaux couverts (perte silencieuse, doublon après reprise,
modification rétroactive, prévu/réalisé, données insuffisantes, contrats 1-5 inchangés),
scénario génératif déterministe reproductible chez Cursor. Reste ouvert : l'exécution
réelle des suites, qui requiert un environnement Gradle dont Cursor dispose.
