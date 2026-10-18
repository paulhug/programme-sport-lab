# CHECKPOINT 15 — G55, chaîne Outdoor

18 octobre 2026. Branche `grok/g55-chaine-outdoor`. Dépôt `paulhug/programme-sport-lab`.

Parent : `a03e62d5bb04054580f9790a4f2f6f0029dd4d64` (docs G54). Code : `75a1eb37b8032c044db966cd24b950c5d2c8ac8d`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G54.

## Mission

Relier le suivi déjà produit — guidage, annonces, roadbook — sans second GPS, sans second calculateur et sans second journal. Le journal produit reste celui d'Android. Le laboratoire fournit l'adaptateur portable et le scénario sur une géométrie IGN conservée.

## Produit

- `OutdoorFollow` ouvre un seul `LiveGuidance`. `CourseCues` et `RoadbookFollow` lisent ses mises à jour.
- `onFix` ne crée pas d'échantillon. La session d'enregistrement reste `OutdoorUse.Session`.
- `summary()` lit l'enregistreur déjà tenu, comme la session Android. Ce n'est pas un magasin de plus.
- `OutdoorFacade.openFollow` refuse une fiche ou un instantané qui ne correspond plus. `CONTRACT_VERSION` reste 9.
- `resume.json` reprend guidage, annonces et roadbook confirmé, sans latitude.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorFollow.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outdoor/OutdoorFacade.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutdoorChainTest.kt`
- `docs/grok/G55-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026.

| Classe | Résultat | XML |
| --- | --- | --- |
| `OutdoorChainTest` | 1/1, 0 échec | `2026-10-18T15:13:49.725Z` |
| `RoadbookTest` | 4/4, 0 échec | `2026-10-18T15:13:50.281Z` |
| `CourseCuesTest` | 9/9, 0 échec | `2026-10-18T15:13:49.319Z` |
| `PrivacyDefaultsTest` | 3/3, 0 échec | `2026-10-18T15:13:50.362Z` |
| `OutingTest` | 15/15, 0 échec | `2026-10-18T15:13:50.220Z` |

`OutdoorChainTest` rejoue les corps IGN Guillestre → Ceillac du 12 octobre 2026. L'horloge n'est pas une heure de passage. Les autres classes restent sur leurs jeux déjà tenus. Pas la suite complète. Pas d'appareil. Pas d'APK.
