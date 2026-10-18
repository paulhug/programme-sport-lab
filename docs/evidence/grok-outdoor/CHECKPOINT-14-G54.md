# CHECKPOINT 14 — G54, roadbook outdoor

18 octobre 2026. Branche `grok/g54-roadbook`. Dépôt `paulhug/programme-sport-lab`.

Parent : `f2ab17333200aee5ec53be4f768bc667519a2c9a` (G53, PR #18). Code : `39244b14e31d2845e54781d7bdc16d57bf0b566e`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G53.

## Mission

À partir d'un itinéraire déjà calculé ou importé, tenir un roadbook : étapes, pause, ravitaillement déclaré, contrôle, arrivée. Distances sur le tracé, relief qualifié, horaires seulement quand l'allure est déclarée et adaptée. Pendant la sortie, comparer au guidage déjà produit, sans confirmer une étape sur un saut. Pas un second moteur. Pas un journal d'activité.

## Produit

- `Roadbook` nomme des points sur une `RunningRoute` ou un `CoursePlan`. L'itinéraire d'origine n'est pas modifié.
- Un point hors tracé est signalé. Aucun raccord à vol d'oiseau. Une annotation n'est pas une ressource vérifiée.
- `RoadbookSheet` donne distance, cumul, dénivelé, temps, pause, heure prévue, lumière astronomique et cartes locales, chacun avec ses limites.
- Une vitesse de vélo n'est pas une durée de marche. Une allure sur le plat n'est pas une durée de montagne.
- `RoadbookFollow` confirme une étape seulement sur un franchissement continu (`MEASURED`, ou `STILL` / `ANCHOR` d'au plus 25 m). `GAP`, `JUMP` et `DISCONTINUOUS` ne posent pas d'heure constatée.
- `resume.json` peut garder cet état (identifiants, distances, heures). Pas de latitude. Un ancien fichier n'invente rien.
- `CONTRACT_VERSION` reste 9. `OutdoorFacade` n'est pas modifié.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/Roadbook.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/privacy/PrivacyDefaults.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/RoadbookTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/privacy/PrivacyDefaultsTest.kt`
- `docs/grok/G54-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026.

| Classe | Résultat | XML |
| --- | --- | --- |
| `RoadbookTest` | 4/4, 0 échec | `2026-10-18T14:16:03.372Z` |
| `CourseCuesTest` | 9/9, 0 échec | `2026-10-18T14:16:02.819Z` |
| `PrivacyDefaultsTest` | 3/3, 0 échec | `2026-10-18T14:16:03.579Z` |
| `LiveGuidanceTest` | 14/14, 0 échec | `2026-10-18T14:13:47.684Z` |

`LiveGuidance.kt` n'a pas changé après 14:13 UTC. Le passage de 14:16 UTC rejoue le roadbook, les annonces et la reprise. Polylignes et horloges synthétiques. Aucune réponse IGN ou BRouter. Aucune trace de terrain.

## Tests non exécutés

Suite complète du labo, Robolectric, instrumentation, émulateur, Galaxy. Aucune de ces absences n'est une validation.

## Risques

Un span déjà `MEASURED` confirme l'étape : la précision du fix n'est pas relue. Un pas discontinu laisse l'étape non confirmée. Sans relief justifié, aucune durée de marche n'est publiée. Sans tuile, la géométrie sur l'appareil n'est pas une carte. Le roadbook prévu n'est pas dans `resume.json` : l'application doit le garder avec l'itinéraire.

## Prêt pour Work

Oui pour le raccord `docs/grok/G54-WORK.md`, sur cette branche seulement. Codex affiche la fiche et observe la progression. Bloqué pour toute APK.
