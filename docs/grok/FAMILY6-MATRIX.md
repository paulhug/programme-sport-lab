# Famille 06 — Outdoor : matrice (Grok, 11/10/2026 ~21:45 Paris)

Source : main `433c5dbd` docs/INVENTAIRE-FONCTIONNEL-EXPERIENCE-2027.md §Famille 06 (lu en lecture seule). Statuts du référentiel :
Prévu → Codé → **Testé moteur** (plafond de ce labo) → Intégré Android → Testé Galaxy → Accepté. Niveaux de preuve : 1 JVM, 3 Robolectric,
I instrumenté compilé seulement, W qualifié par Work sur JVM. Aucun GPS réel, carte réelle ni Galaxy n'est validé ici.

Classes : **OK** = codé + testé moteur ; **PARTIEL** ; **ABSENT** ; **EXT** = bloqué par une décision/donnée externe ; **AND** = reste du raccord Android (Work).

| Exigence | Classe | Code | Preuves | Reste / critère d'acceptation |
|---|---|---|---|---|
| Recherche géographique mondiale | OK + AND | place/PlaceSearch, GeoNamesIndex (mmap), WorldPlaceSearch, OsmGeocoding | WorldPlaceSearchTest, GeoNamesIndexTest, PlaceSearchAdversarialTest ; 1, 3, W | Work : packs installés réels, UI. Critère : même réponse JVM/ART sur le jeu de référence |
| Homonymes / désambiguïsation | OK | PlaceSearch (pays, admin, population, distance), PlaceMerge | PlaceSearchTest (Saint-Martin, Valence…), WorldPlaceSearchTest ; 1, 3 | Critère : homonymes jamais fusionnés, contexte affiché |
| Placement manuel d'un point | OK + AND | PlacementFlow, OsmEvidencePlacement, RouteIndex.locate | PlaceSearchTest/placement, RouteIndexRobustnessTest ; 1, 3 | Work : geste carte |
| Itinéraire créer/éditer/analyser | OK + AND | RouteWaypointEdits (produit), OutdoorPipeline, OutdoorFacade.analyse | PlanningScenariosTest, RouteWaypointEditsTest ; 1, 3 | Work : écrans |
| Course/marche/rando/vélo/multisport | OK | TravelMode, BicycleRoutes, multisport/* | MultisportPlannerTest, CrossEngineChainTest, MultisportPropertyTest ; 1, 3 | — |
| Itinéraires 200 km et plus | OK | pipeline, TrackAlignment, LiveGuidance | PlanningScenariosTest 210 km, TrackAlignmentTest 210 km, LiveGuidanceTest perf 253 km ; 1 | Critère ART : mêmes bancs sur appareil (Work) |
| Boucles multiples / répétitions / aller-retour / croisements | OK | TrackAlignment, LiveGuidance (continuité), RouteProfile | TrackAlignmentTest, LiveGuidanceTest (3 tours, aller-retour, huit), RouteProfileOutAndBackTest ; 1, 3 | — |
| Distances / altitude / D+ / pentes | OK | RouteMath, GradeSections, ElevationQuality | GradeSectionsRealTerrainTest, ElevationQualityTest ; 1 | — |
| Profils d'altitude | OK + AND | map-v2 RouteProfile/RouteIndex | MapEngineTest, RouteProfileOutAndBackTest ; 1 | Work : graphique |
| GPX import/validation/récupération/export | OK | GpxImport, GpxSalvage, RouteExport, GpxFormatAdapt | GpxAdversarialTest, GpxSalvageTest, RouteExportTest ; 1, 3 | — |
| Alignement GPS et comparaison | OK | TrackAlignment (+ heures v3), RouteComparison | TrackAlignmentTest, RouteComparisonTest ; 1, 3 | Heures GPS : EXT (décision Work/propriétaire) |
| Explication des écarts de distance | OK | DistanceExplain | DistanceExplainTest ; 1, 3 | — |
| **Guidage le long de l'itinéraire** (prochaine manœuvre, progression, ETA) | **OK (nouveau G12)** + AND | nav/LiveGuidance | LiveGuidanceTest (13), GuidanceProbeTest ; 1, 3 | Work : position réelle, voix/vibration, écran verrouillé. Critère Galaxy : manœuvre annoncée avant le virage sur parcours réel |
| Détection hors itinéraire (hystérésis) | OK (nouveau) | LiveGuidance | pic isolé, détour soutenu, oscillation, précision médiocre ; 1 | Réglage des seuils sur traces réelles (Work) |
| Retour au départ | OK (nouveau) | LiveGuidance.ReturnToStart | LiveGuidanceTest ; 1 | Itinéraire de retour calculé = routeur (hors périmètre ; vol d'oiseau jamais présenté comme chemin) |
| Parcours interrompu (pause/reprise) | OK (nouveau) | LiveGuidance pause + Snapshot/restore | LiveGuidanceTest, GuidanceProbeTest ; 1, 3 | Work : persistance de l'instantané |
| Cartes hors ligne selon licences | **OK moteur (G13)** + AND | offline/PmTiles, TilePackStore, TileCoverage ; OfflineCorridor ; tilemaker → PMTiles (STUDY-OFFLINE-TILES.md) | PmTilesTest (10, oracle protomaps, fuzz 600, ±180°), TilePackProbeTest ; 1, 3 | Work : style/polices, rendu MapLibre `pmtiles://`, hébergement des packs, mesure sur appareil |
| Perf / mémoire / énergie | OK moteur + AND | budgets façade, GeoNames mmap, SamplingPolicy (proposition) | OutdoorFacadeContractTest BUDGET, LiveGuidanceTest perf, ANDROID-PROBE.md ; 1, 3 | Énergie réelle : mesure Work sur appareil |
| Soleil | OK | SunlightWindows (Mistral, CE4 corrigé) | SunlightNightDepartureTest ; 1, W | — |
| Stockage fiable | OK | PlaceIndexStore (GEO-STORE corrigés) | PlaceIndexStoreSecurityTest ; 1, 3 | Multi-processus : EXT (verrou Work) ; requalification Work en cours |
| Fichiers hostiles | OK | GpxImport/Salvage, PlaceIndexStore | GpxAdversarialTest, PlaceIndexStoreSecurityTest ; 1, 3 | — |
| Vie privée / permissions / licences | **OK moteur (défauts G14, à confirmer)** + EXT | privacy/PrivacyDefaults (heures option B, LocationPolicy, ResumeSnapshotStore 7 j) ; attributions ODbL/GeoNames/OpenMapTiles | PrivacyDefaultsTest (3) ; 1 | Confirmation propriétaire/Work ; interface de consentement Claude |

Aucun élément ABSENT ni PARTIEL côté moteur après G13. Bancs : voir CLOSURE-MATRIX.md (+ `gradle :osm-topology-lab:test --tests '*LiveGuidanceTest*' -i`, ligne `NAV`).

| Style carte et surcouche (G14) | OK (candidat visuel Claude) | docs/grok/maplibre/outdoor-style.json, RouteOverlay, MvtInspect | MapStyleTest (4) ; 1 | Claude : visuel ; Work : polices PBF, rendu |
| Courbes / ombrage | Faisabilité documentée | STUDY-RELIEF-TILES.md | — | Non bloquant ; mesure GLO-30 possible |


> G15 (préqualification) : voir QUALIFICATION-FAMILY6.md. Guidage : ré-accrochage `REJOINED` et demi-tour réel (v7). Magasins : verrou de dossier et temporaires sans suivi de lien.
