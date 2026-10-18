# CHECKPOINT 17 — longs itinéraires GPX

18 octobre 2026. Branche `grok/gpx-long-itineraires`. Dépôt `paulhug/programme-sport-lab`.

Parent : `e379c81b06930a497d12fdc0135ce8e94c62d17e` (docs de la préparation, PR #23). Code : `96b19e682a1d72d366498f6c8321f33e27567ee5`. Ce SHA n'hérite d'aucun verdict et ne remplace pas la préparation ni G55. Ce n'est pas un cycle G56.

## Mission

Vérifier qu'un itinéraire long s'exporte, se découpe aux limites réelles de `GpxImport`, puis se réimporte sans géométrie inventée et sans devenir une activité réalisée. Corriger deux défauts : un segment sans tracé qui décalait les transitions, et un allègement dont l'écart et l'échec n'étaient pas honnêtes. Ne pas créer un second générateur là où `MultisportGpx`, `writeParts`, `GpxSalvage` et `GpxReceivedTimes` suffisent.

## Produit

- `GpxFormatAdapt.exchange` et `OutdoorFacade.exportLong`. Découpage sans perte d'abord. Allègement seulement si un segment dépasse 20 000 points, et seulement comme proposition. L'objet reçu n'est pas modifié. `CONTRACT_VERSION` reste 9.
- `MultisportGpx` écrit `programme-sport-sans-trace` dans la description. `read` remet un segment vide, `GeometryOrigin.NONE`, source « Segment annoncé sans tracé ». `GpxImport.parse` ne voit toujours que les traces écrites.
- Écart plan et écart vertical linéaires le long de la sous-suite conservée. Si 2 000 m d'écart ne suffisent pas, `withinLimit` est faux et l'original est gardé.
- `GpxSalvage` n'est pas réécrit : son GPX minimal ne conserve pas les marqueurs multisport.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/multisport/MultisportGpx.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/multisport/GpxFormatAdapt.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/pipeline/OutdoorPipeline.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outdoor/OutdoorFacade.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/messages/OutdoorMessage.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/multisport/LongGpxChainTest.kt`
- `docs/grok/GPX-LONG.md`
- `docs/grok/MESSAGES-CLAUDE.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026, vers 17:37 UTC, sur l'arbre devenu le SHA de code ci-dessus. Les horodatages XML ont été lus avant qu'une invocation Gradle suivante n'efface `build/test-results`.

| Classe | Résultat | XML |
| --- | --- | --- |
| `MessagesContractTest` | 3/3, 0 échec | `2026-10-18T17:37:26.910Z` |
| `CrossEngineChainTest` | 2/2, 0 échec | `2026-10-18T17:37:27.090Z` |
| `GpxFormatAdaptTest` | 4/4, 0 échec | `2026-10-18T17:37:27.832Z` |
| `LongGpxChainTest` | 6/6, 0 échec | `2026-10-18T17:37:29.130Z` |
| `MultisportPropertyTest` | 5/5, 0 échec | `2026-10-18T17:37:33.382Z` |
| `MultisportTest` | 9/9, 0 échec | `2026-10-18T17:37:40.034Z` |
| `OutdoorFacadeContractTest` | 7/7, 0 échec | `2026-10-18T17:37:40.262Z` |
| `PipelineExportAdaptationTest` | 2/2, 0 échec | `2026-10-18T17:37:41.940Z` |
| `GpxPartsIdentityReviewTest` | 1/1, 0 échec | `2026-10-18T17:37:59.309Z` |

`LongGpxChainTest` : boucle BRouter 6 555 points, 210 354 m annoncés par le fournisseur, environ 209 985 m par `RouteMath`, GPX 395 632 octets, 128 ms. Répétition ×4 : 26 220 points, 1 582 261 octets, 2 parties, 513 ms. 64 segments synthétiques : 41 ms. Droite sinus synthétique 25 000 → 18 161 points, 2 443 ms. Ligne synthétique 50 000 → 2 points, 431 ms. La sonde `MultisportPlaceProbeTest` a été alignée sur le segment vide restauré ; elle n'a pas été exécutée (ce n'est pas la JVM du lab). Pas la suite complète. Pas de Robolectric. Pas d'instrumentation. Pas d'émulateur. Pas d'appareil. Pas d'APK.
