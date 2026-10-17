# Matrice de clôture Outdoor (Grok) — 11/10/2026, ~21:10 Paris

Niveaux : 1 = JVM exécuté ; 3 = Robolectric exécuté (SDK 34 + 36) ; I = instrumenté **compilé seulement** ; W = qualifié par
Work sur JVM isolée contre ses classes (commentaires PR #3). Aucun niveau 4–7 (émulateur, appareil, Galaxy, intégré) n'est revendiqué.

| Exigence | Code (lab) | Tests | Preuve |
|---|---|---|---|
| Recherche / identification de lieux | `place/PlaceSearch`, `OsmGeocoding`, `PlaceMerge`, `GeoNamesIndex` (tas + projeté), `WorldPlaceSearch`, `OsmAddressPack`, `PlacementFlow` | PlaceSearchTest, PlaceSearchAdversarialTest, OsmGeocodingTest, GeoNamesIndexTest, GeoNamesMappedIndexTest, WorldPlaceSearchTest, OsmAddressPackTest, OsmAddressReviewTest, RouteGeographyFindingsTest | 1, 3 (GeoNamesProbeTest, WorldPlaceSearchProbeTest, OsmGeocodingProbeTest, OsmAddressProbeTest) ; W (15 JUnit lot L) |
| Itinéraires / géométrie / topologie | `topology/IgnOsmMatcher`, `OsmTagChecks`, `OsmEvidencePlacement`, `compare/RouteComparison`, `multisport/*` | IgnOsmMatcherTest, IgnOsmMatcherScaleTest, OsmTagChecksTest, RouteComparisonTest, MultisportTest, MultisportPlannerTest, CrossEngineChainTest, MultisportPropertyTest | 1, 3 (MultisportPlannerProbeTest, MultisportPlaceProbeTest) |
| Boucles / allers-retours / repassages | `track/TrackAlignment` ; correctif `map-v2/RouteProfile` (aller-retour) | TrackAlignmentTest (9), RouteProfileOutAndBackTest | 1, 3 (RobustTracksProbeTest) |
| Alignement GPS | `track/TrackAlignment` (+ heures facultatives v3), `GpxReceivedTimes` | TrackAlignmentTest, GpxReceivedTimesTest, WorkCounterexamplesTest CE1 | 1, 3 ; W (CE1) |
| Écarts de distance | `track/DistanceExplain`, `relief/ElevationQuality` | DistanceExplainTest, ElevationQualityTest | 1, 3 |
| Import GPX / récupération | `GpxImport` (wpt), `track/GpxSalvage`, `TrackAnomalies`, `multisport/GpxFormatAdapt` | GpxAdversarialTest, GpxWaypointImportTest, GpxSalvageTest, TrackAnomaliesTest, GpxFormatAdaptTest, GpxPartsIdentityReviewTest | 1, 3 (OutdoorProbeTest, RobustTracksProbeTest) |
| Stockage / index / intégrité | `place/PlaceIndexStore` (manifeste typé, confinement, liens refusés, interruptions), `GeoNamesIndex.map` | PlaceIndexStoreTest, PlaceIndexStoreSecurityTest (6), GeoStoreRedTest (3, **rouges sur 241a983**, verts après) | 1, 3 (PlaceIndexStoreProbeTest) |
| Hors ligne | `OfflineCoverage`, `offline/OfflineCorridor` (plan + mise à jour) | OfflineCoverageTest, OfflineCorridorTest, OfflineCorridorUpdateTest | 1, 3 |
| Contrats Work | `outdoor/OutdoorFacade` **v3**, `docs/grok/CONTRACT-WORK-OUTDOOR.md`, `probe/RouteHostContractTest`, `CancellablePipeline`, `AndroidGpxFiles` | OutdoorFacadeContractTest (7), RouteHostContractTest | 1, 3, I |
| Performance longues distances | pipeline 210 km, alignement 210 km, index 47 Mo | voir « Bancs » | 1 (JVM hôte), 3 (ANDROID-PROBE.md) |
| Entrées hostiles | DTD/entités, UTF-8, coordonnées, tailles, noms, chemins de manifeste, liens | GpxAdversarialTest, GpxSalvageTest, PlaceIndexStoreSecurityTest, MultisportPropertyTest | 1, 3 |
| Soleil (Mistral, corrigé CE4) | `SunlightWindows` | SunlightWindowsTest, SunlightWindowsReviewTest, SunlightNightDepartureTest | 1 ; W |

## Défauts corrigés dans ce lot (rouge → vert)
- GEO-STORE-01 `manifest.json={}` → NullPointerException : lecture typée `readManifest()`, schéma/format vérifiés, install refusée sans écraser.
- GEO-STORE-02 entrée incomplète masquant un pack sain : validation par entrée, `Health.INVALID_ENTRY`, autres packs et attributions conservés, entrée invalide recopiée telle quelle.
- GEO-STORE-03 `pack=../../outside` → suppression hors magasin : nom/version revalidés à la lecture, chemin canonique strictement sous `root/packs/<pack>/`, liens symboliques refusés (dossier et fichier), suppression confinée aux `.gnx`.
Preuve rouge : `GeoStoreRedTest` exécuté sur le fichier de `241a983` → 3 échecs ; sur le correctif → 3 succès.

## Bancs reproductibles (JVM hôte ; commandes depuis la racine, JDK 17)
| Mesure | Commande | Sortie |
|---|---|---|
| Budgets façade (import/analyse 20 000 pts, run52) | `gradle :osm-topology-lab:test --tests '*OutdoorFacadeContractTest*' -i` | lignes `BUDGET` |
| Alignement 210 km | `gradle :osm-topology-lab:test --tests '*TrackAlignmentTest*' -i` | ligne `ALIGN` |
| Index GeoNames tas vs projeté | `gradle :osm-topology-lab:test --tests '*GeoNamesBench*' -i` (dumps sous `~/data/geonames`, sinon ignoré) | lignes `GNBENCH`, `GNBENCH-MAP` |
| Scénarios 210 km | `gradle :osm-topology-lab:test --tests '*PlanningScenariosTest*' -i` | lignes `SCENARIO` |
| Android (Robolectric) | `JAVA_HOME=~/tools/jdk21 gradle -Porg.gradle.java.installations.paths=$HOME/tools/jdk17,$HOME/tools/jdk21 :outdoor-android-probe:testDebugUnitTest -i` | lignes `PROBE` |

## Dépendances externes (hors Grok)
Adoption/raccord Android, persistance, publication : Work. Heures GPS reçues (sidecar) : décision Work (proposition réversible v3,
voir CONTRACT §10). Validation ART/appareil/Galaxy : Work + propriétaire. Présentation : Claude. Aucune famille 6.
