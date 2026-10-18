# CHECKPOINT 12 — G52, mouvement mesuré du guidage

18 octobre 2026. Branche `grok/g52-mesures-guidage`. Dépôt `paulhug/programme-sport-lab`.

Parent : `417dac210f0ab40a269198387213b499179598a6` (G51, PR #14). Code : `7a6c6a5d6bce6cee08cdf79b7284545da443955f`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G51, ni G50, ni G47 `6b4558fb3452009b042eed250b8682d6d39f1955`.

## Mission

Le temps et la distance qui servent à l'arrivée ne doivent plus absorber une immobilité non démontrée, ni une distance retrouvée après un silence. Une allure prévue reste une autre source. Si les deux manquent, l'arrivée reste inconnue.

## Produit

- `GuidanceMotion` tient la lecture. `LiveGuidance` l'appelle. Le curseur `along` n'est pas devenu un second enregistreur.
- `Update.motion` expose le span, la distance retrouvée non mesurée et le motif.
- `hold` est la pause demandée. L'arrêt détecté n'attend plus 60 s pour cesser de compter.
- `restore` casse l'ancre. L'instantané ajoute `recoveredUnmeasuredM` et `gapCount`, défaut 0.
- `OutdoorUse.guidanceArrival` relit cette mesure. `ActivityRecorder` et `CourseFollow` ne sont pas réécrits.
- `CONTRACT_VERSION` reste 9.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/nav/GuidanceMotion.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/nav/LiveGuidance.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/privacy/PrivacyDefaults.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/nav/GuidanceMotionTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/nav/LiveGuidanceMotionTest.kt`
- `docs/grok/G52-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026, 13:06 UTC. Le commentaire de `STALL_RESET_S` a été repris ensuite, sans changement de calcul.

| Classe | Résultat | XML |
| --- | --- | --- |
| `GuidanceMotionTest` | 8/8, 0 échec | `2026-10-18T13:06:40.262Z` |
| `LiveGuidanceMotionTest` | 9/9, 0 échec | `2026-10-18T13:06:40.323Z` |
| `LiveGuidanceTest` | 14/14, 0 échec | `2026-10-18T13:06:40.883Z` |
| `LocationIntakeTest` | 5/5, 0 échec | `2026-10-18T13:06:41.867Z` |
| `PrivacyDefaultsTest` | 3/3, 0 échec | `2026-10-18T13:06:41.897Z` |

Les itinéraires et les horloges sont synthétiques. Aucune réponse IGN ou BRouter. Aucune trace de terrain.

## Tests non exécutés

Suite complète du labo, Robolectric, instrumentation, émulateur, Galaxy, MapLibre. Aucune de ces absences n'est une validation.

## Risques

Un arrêt plus court que 8 s peut rester dans le seau du déplacement qui suit. Le pas qui chevauche une reprise n'est pas mesuré. Le plafond 30 m/s n'est pas une allure de marche. L'enregistreur ne ré-ancre toujours pas après un `GAP` : ce n'est pas ce lot.

## Prêt pour Work

Oui pour le raccord `docs/grok/G52-WORK.md`, sur cette branche seulement. Bloqué pour toute APK.
