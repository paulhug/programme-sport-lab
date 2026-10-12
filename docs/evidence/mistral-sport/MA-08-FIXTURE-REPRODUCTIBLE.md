# MA-08 — dépendance run52-public-trek rendue reproductible

**Date :** 12 octobre 2026 · **Branche :** `mistral/sport-hardening-2027` · **Lot concerné :** map-v2 / route-export-v2 / route-safety-v2 (moteur sportif — le trek public réel alimente les tests de carte, d'export et de sécurité).

## Anomalie

`PublicTrek.kt` (map-v2, route-export-v2) et `SafetyReport.kt`/`SegmentConfidenceTest.kt`
(route-safety-v2) lisent la fixture `connectors/src/test/resources/run52-public-trek` par
**remontée de répertoire depuis `user.dir`** — ressource locale implicite vivant hors de
leurs modules et hors de la branche de cette session. Sur `mistral/sport-hardening-2027`,
**9 tests MapEngineTest** échouaient (`NoSuchElementException` à `PublicTrek.kt:25`),
plus les tests export/safety concernés : la dépendance n'était ni reproductible ni déclarée.

## Correction (sans fusion prématurée, sans copie sans droits)

1. **Import à l'identique** des 7 fichiers depuis `origin/grok/outdoor-2027`
   (commit `a588f00`, paru sous le nom « Vibe Nuage Agent », propriétaire Grok — lecture
   seule de sa branche, aucune écriture dessus) dans
   `connectors/src/test/resources/run52-public-trek/` de **ma seule branche**.
2. **Droits vérifiés** : réponses IGN Géoportail sous **Licence Ouverte 2.0 (Etalab)** —
   réutilisation libre avec paternité ; itinéraire de cols publics, aucune donnée
   personnelle. Mention et reproduction du contrôle dans
   `connectors/src/test/resources/run52-public-trek/PROVENANCE.md`.
3. **Intégrité prouvée** : les 5 `leg-*.json` recalculés SHA-256 **identiques** au
   manifest `downloads.json` livré avec la fixture (492c6a95…, 92c56d30…, e7d7c301…,
   7849417b…, 430086d9… — 332 276 octets au total).
4. **Dépendance déclarée** : la PROVENANCE cite les sources de vérité alternatives
   (`git show origin/grok/outdoor-2027:…` et `cursor/android-convergence-2027` sur le
   dépôt principal) — Cursor n'a aucune fusion à faire pour retrouver la donnée.

## Preuves d'exécution (environnement propre, la fixture vient du seul arbre Git)

Commande : `./gradlew :map-v2:test :route-export-v2:test :route-safety-v2:test
:engine-core:test :domain-model:test :content:test` (JDK Temurin 17.0.9+9, Gradle 9.6.0,
`--no-daemon`, aucune ressource réseau — la fixture est relue depuis l'arbre de travail).

**Résultat : 1 549 tests exécutés, 0 échec** — dont les 9 MapEngineTest
précédemment rouges (« le trek public réel — cinq tronçons, distances de RouteMath et
d'IGN », « relief absent — aucune altitude inventée », « style V2 », etc.), les suites
export et safety, et la non-régression complète du moteur (engine-core 1 415,
domain-model 96, content 3).

## Statut

Corrigé côté Mistral Lab ; qualification indépendante du nouveau SHA demandée à
Mistral Audit (aucune clôture autodéclarée de MA-08).
