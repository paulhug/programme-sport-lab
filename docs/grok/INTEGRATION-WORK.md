# Raccord Work — composants Outdoor du labo (grok/outdoor-2027)

Statut : **candidats testés en JVM hôte uniquement** (aucun essai Android/Galaxy par Grok). Aucune nouvelle dépendance externe ; Kotlin/JVM pur, sans réseau. `RouteController` reste l'autorité : ces composants se branchent à ses points de décision, ils ne le remplacent pas. Exemple exécutable de l'ordre des appels : `osm-topology-lab/.../pipeline/OutdoorPipeline.kt` et ses tests `OutdoorPipelineTest`, `PlanningScenariosTest`.

## 1. Où brancher quoi
| Moment (RouteController / services) | Composant | Module | Effet attendu |
|---|---|---|---|
| Import GPX | `GpxImport` (wpt), `TrackAnomalies`, `GpxReceivedTimes` | engine-core, lab | étapes reçues sans liaison ; points disparates signalés ; heures reçues gardées à part (voir PROPOSAL-GPX-RECEIVED-TIMES.md) |
| Après import | **mode choisi par la personne** | — | `GpxImport` rend une trace en mode par défaut du modèle (`RUN`, course ; corrigé jalon 8 : pas « marche ») : sans mode explicite, une restriction vélo lue dans OSM disparaît (constat jalon 7) |
| Résultat de calcul reçu | `RouteFreshness.publishable(result, currentRequest)` | engine-core | résultat tardif après édition d'étape → non publié (`null`) |
| Profil / pentes | `RouteProfile` (ordre des sources corrigé), `GradeSections`, `ElevationQuality` | map-v2, lab | pentes situées, lacunes jamais recollées, bande D+ selon seuil, artefacts MNT |
| Durée | `RouteDuration` (candidat) | engine-core | trail à relief inconnu → pas de durée ; `ElevationQuality.durationReliable` comme garde supplémentaire |
| Praticabilité OSM | `OsmTopologyEvidence` (copie Work compilée telle quelle) + `OsmEvidencePlacement` + `OsmTagChecks` | lab | positionnel seulement si topologie prouvée ; signalements de tags sans nouveau verdict |
| IGN ↔ OSM | `IgnOsmMatcher` | lab | identité seulement via `ref:FR:BDTOPO` unique et cleabs bien formé |
| Variantes | `RouteComparison` | lab | différences, inconnus, à vérifier ; jamais de choix automatique |
| Avant départ (hors ligne) | `OfflineCoverage.check`, `OfflineCorridor.plan` | engine-core, lab | tracé changé / partiel / non couvert ; > 500 km² découpé en paquets acceptés par `OfflineMapGeometry.area` |
| Export | `route-export-v2` (nom de fichier avec empreinte si non latin) | route-export-v2 | aucune heure de point inventée |

## 2. Changements de comportement à relire (code non Grok modifié en candidat)
- `OfflineCoverage.geometryKey` : **géométrie seule, SHA-256** (avant : mélange avec la demande + `hashCode` 32 bits ; un GPX réimporté identique était « tracé changé »).
- `RouteProfile` : altitudes portées par tous les points préférées à `elevationProfile` sous-échantillonné ; distances exactes sur boucle fermée.
- `RouteDuration` : course trail/côtes à relief inconnu → durée nulle avec raison.
- `GpxImport` : `<wpt>` → `RouteWaypoint` (≤ 16, une seule trace).
- `RouteExport.fileName` : suffixe d'empreinte si lettres non latines perdues.
- `IgnOsmMatcher` : nouveau `Kind.AMBIGUOUS_REFERENCE`.

## 3. Mesures hôte (JDK 17, conteneur Linux ; NE valent PAS mesure Galaxy)
| Banc | Temps hôte |
|---|---|
| Pipeline bout en bout run52 (7,9 km, 2 tronçons, IGN + RGE ALTI) | ~65 ms |
| Pipeline vélo 210 km BRouter (6 555 points) | ~0,7 s |
| `OfflineCorridor` 210 km → 5 paquets | ~45 ms |
| Import GPX 20 000 points + `TrackAnomalies` | ~180 ms |
| `IgnOsmMatcher` 300 étapes × 6 000 voies | ~0,9 s |

## 4. Protocole d'essai Android proposé à Work (non exécuté par Grok)
1. **Mémoire** : import du GPX 20 000 points et pipeline vélo 210 km sur Galaxy ; relever le pic du tas (Android Studio Profiler) et le temps ; seuil d'alerte à fixer par Work.
2. **Cycle de vie** : rotation / mise en arrière-plan pendant calcul et pendant import ; vérifier que `publishable` est consulté avec la demande COURANTE après restauration.
3. **Annulation et résultats tardifs** : éditer une étape pendant un calcul en cours ; le résultat ancien ne doit jamais s'afficher ni s'exporter (contrôle sur `RouteFreshness.fingerprint`).
4. **GPS** : position hors tracé / hors emprise hors ligne → `OfflineCoverage` NOT_COVERED ; aucune affirmation de couverture sans paquet.
5. **MapLibre** : affichage des zones (pentes, restrictions, inconnus) sur un tracé multi-tronçons avec écart de 3,4 m entre tronçons (cas run52 réel) : ne pas relier visuellement.
6. **Antiméridien / haute latitude** : tracé Taveuni (±180°) refusé pour un paquet ; Longyearbyen (78° N) marge en longitude ×4,8.
7. **Fichiers** : partage d'un export au nom japonais/arabe (nom ASCII + empreinte), réimport, géométrie identique.

## 5. Lumière du jour
`SunlightWindows` (Mistral, `b176c31`) conservé tel quel. Matériau de décision : `REVIEW-SUNLIGHTWINDOWS.md` (écart NOAA max 1,02 min sur 16 lieux × 73 jours ; défaut « départ après le coucher » ; mention BSD-2 suncalc à arbitrer). Questions pour Claude/Work : (1) une seule implémentation (`OutdoorPreparation` ou `SunlightWindows`) ; (2) correction du défaut nuit par son propriétaire ; (3) libellés. Aucune implémentation concurrente côté Grok.


## Android (jalon 8)
Adaptateurs candidats dans `outdoor-android-probe/src/main/kotlin/com/programmesport/probe/` : `AndroidGpxFiles` (lecture
ContentResolver bornée, refus ≠ erreur E/S, export atomique) et `CancellablePipeline` (annulation coopérative, jeton de
fraîcheur capturé à la soumission). Contrat hôte : `RouteHostContractTest` (`RouteComputationHost`). Détails et niveaux de
preuve : `ANDROID-PROBE.md`.

## Cycle G3 (11/10/2026) — packs d'index versionnés et limites GPX
- `place/PlaceIndexStore` : répertoire privé de l'app (`filesDir/place-index`), `manifest.json` (format `programme-sport-place-index/1`) = seule vérité ; installation = copie bornée → taille + SHA-256 du catalogue → index réellement chargé → `ATOMIC_MOVE` du fichier puis du manifeste ; garde active + précédente (`rollback`) ; `open()` écarte un pack MISSING/CORRUPT/UNREADABLE et le signale ; `freshness()` = catalogue (fourni par Work : téléchargement, planification, réseau) ou âge des données. Attribution par pack renvoyée avec les index ouverts (CC BY 4.0 GeoNames).
- `WorldPlaceSearch(listOf(index…))` interroge plusieurs packs (base mondiale + pays).
- `multisport/GpxFormatAdapt` : `elevationFromProfile` (relief IGN séparé écrit dans les `<ele>` : échantillon le plus proche vers l'avant, ≤ 30 m, sinon inconnu), `simplify` (Douglas-Peucker jusqu'à 20 000 points, extrémités de tronçons conservées, écart max et D+ avant/après rapportés), `writeParts`/`readParts` (fichiers ≤ 50 traces/20 000 points, `<metadata><keywords>programme-sport-partie=k/n;decalage=o</keywords>` — élément GPX 1.1 standard, transitions frontière conservées, assemblage refusé si partie manquante/double/étrangère).
- **Décision Work** : choisir entre allègement (perte mesurée) et export découpé (sans perte) ; ou relever les limites de `GpxImport` (50/20 000/4 Mo).
