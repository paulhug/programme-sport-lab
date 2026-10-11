# Grok Bot — Programme Outdoor 2027 : journal d'ingénierie

Branche : `grok/outdoor-2027`. Session du 11 octobre 2026 (Europe/Paris).

## 1. Environnement et build (mesuré)
- Hôte : box Linux de Grok Bot. Paquet APT `openjdk-17` indisponible → JDK **Temurin 17.0.20.1** (tarball Adoptium) installé dans le répertoire utilisateur.
- Gradle **9.6.0** officiel téléchargé ; SHA-256 vérifié = `bbaeb2fe…a01`, identique à `gradle/wrapper/gradle-wrapper.properties`. Wrapper JAR toujours absent (limite connue de `docs/BUILD-LAB.md`).
- Commande : `gradle --dependency-verification=strict :domain-model:test :content:test :engine-core:test :map-v2:test :route-safety-v2:test :route-export-v2:test`
  → **BUILD SUCCESSFUL, 1165 tests, 0 échec** (base `a588f00`, avant mes changements), ~1 min 31 s à froid.
- Il s'agit de tests JVM uniquement. Aucune instrumentation Android, aucun GPS/MapLibre Galaxy, aucune APK.

## 2. Défauts caractérisés (preuves par test)
| # | Où | Défaut | Preuve |
|---|----|--------|--------|
| D1 | `engine-core/RouteProfile.slopes` | ignore toute paire < 20 m : sur une trace dense (pas de 5 m) **aucune pente** n'est mesurée (`pairs = 0`) ; liste plate, sans notion de tronçon. | `GradeSectionsTest` (premier cas) |
| D2 | `route-export-v2` `GpxExporter.esc` / GeoJSON `str` | une demi-paire UTF-16 isolée dans un nom devenait un `?` silencieux à l'encodage UTF-8. | `RouteExportTest.loneUtf16SurrogatesAreDroppedNotTurnedIntoQuestionMarks` |

`RouteProfile.slopes` d'engine-core n'est **pas** modifié (module Work, comportement existant testé) ; la correction proposée vit dans `map-v2`.

## 3. Réalisations
### `map-v2/.../GradeSections.kt` (nouveau, s'appuie sur `RouteProfile`/`RouteIndex` existants)
Pentes localisées par fenêtre glissante explicite (`windowM` = 100 m, seuil 15 %, trou max 250 m, paramétrables) :
- jamais de fenêtre à travers une jonction de tronçons ni un trou d'échantillonnage ; les portions sans mesure sont des `Gap` typés (tronçon sans relief, trou, avant/après échantillons, suite trop courte) ;
- section raide = union des seules fenêtres raides de même sens : une rampe de 100 m ne contamine pas la suite ;
- montée et descente distinctes ; `coverage` et `partial` exposent la couverture réelle ;
- c'est une pente moyenne entre échantillons cartographiques, **pas** une pente maximale du terrain ni un verdict de praticabilité (aucun nouveau verdict ROUTE-SAFETY-V2).

Tests (`GradeSectionsTest`, 8 cas synthétiques + trek public réel) : trace dense, bruit ±1 m, montée/descente, tronçon sans relief entre deux tronçons (pas de pente fictive ~100 %), trou d'échantillonnage, antiméridien (179,99°) et Greenwich, trek public run52 sans altitude (0 pente inventée), banc 20 000 points / 200 km.

### Banc (hôte JVM, non représentatif d'un Galaxy)
`20 000 points / 200 km` : construction `RouteProfile` ≈ 470 ms, `GradeSections.analyse` ≈ 22 ms (mesure unique, JIT froid).

### `route-export-v2` : demi-paires UTF-16 retirées (GPX et GeoJSON), cohérent avec le retrait existant des caractères interdits XML 1.0.

## 4. Notice de portage Work
- `GradeSections` est pur Kotlin, dépend seulement de `map-v2`. Entrée : `RouteProfile(RouteIndex(route))`.
- Toute présentation (ruban, couleurs, seuils affichés) relève de **Claude** ; le seuil 15 % est un paramètre technique, pas une recommandation.
- Remplacer `engine-core RouteProfile.slopes` par cette analyse est une décision Work.

## 5. Incertitudes / à valider
- Pertinence des paramètres (fenêtre, seuil) pour marche/course/vélo : à arbitrer par Claude/Work.
- Aucune donnée d'altitude réelle sur le trek run52 du labo : pas de validation terrain possible ici.

## 6. Jalon 2 (11/10/2026, ~13 h Paris)
Suite complète (7 modules, dont le nouveau `osm-topology-lab`), `--dependency-verification=strict`, `cleanTest` : **1188 tests, 0 échec**.

### 6.1 Topologie OSM compilée dans le labo — module `osm-topology-lab`
- `docs/source/platform/OsmTopologyEvidence.kt` (copie Work `103205be`) est **compilé tel quel** via `sourceSets` (aucune copie, aucun octet modifié ; `RouteController`/`RouteService` restent hors build).
- `OsmEvidencePlacement` : raccord prévu par CW-OUTDOOR-004 vers `EvidenceSources.Placed(OSM)`. `positional` seulement si chaîne prouvée par nœuds partagés + longueurs connues + somme à 3 % du tronçon ; sinon refus typé (`TOPOLOGY_NOT_PROVEN`, `MISSING_LENGTH`, `LENGTH_MISMATCH`, `EMPTY`) et faits conservés pour le résumé. Aucun verdict nouveau ; les noms de rue ne sont pas transmis.
- Fixture **réelle** : Ceillac, API OSM 0.6 `/map` (une requête, 11/10/2026), © contributeurs OSM, **ODbL 1.0** ; empreintes, script de conversion déterministe et portée dans `osm-topology-lab/src/test/resources/osm/README.md`. Overpass a répondu 504/500 à trois essais espacés : pas d'insistance.
- 5 tests : chaîne réelle Via Alpina R133 (5 voies, sens imposés) prouvée ; sens oublié / voie absente ; coordonnées identiques sans nœud commun = non prouvé ; nœud partagé à deux positions = conflit ; placement + passage dans `SegmentConfidence`.
- **Constats pour Claude/Work** : (a) les rues de la chaîne ont `sidewalk=no` mais `SegmentRules` les rend `LIKELY_SUITABLE` à pied (règle existante `osm_road`, tag trottoir non exploité) ; (b) le libellé `EvidenceSource.OSM` dit « via BRouter », inexact pour une source OSM directe. Pas modifiés ici (décisions de règles/UX).

### 6.2 Import GPX des `<wpt>` — `engine-core/GpxImport.kt` (modification Work candidate)
- Les `<wpt>` (avant ou après la trace) deviennent des `RouteWaypoint` `gpx-wpt-N`, dans l'ordre du fichier, nom (≤ 240) et altitude reçus, **sans liaison** au tracé. Rattachés seulement s'il y a une seule trace et ≤ 16 points (limite `RouteWaypointEdits`) ; sinon une note le dit. Un fichier de `<wpt>` seuls reste refusé.
- Tests : `GpxWaypointImportTest` (3) ; `RouteExportTest.waypointsSurviveExportAndReimportInOrderWithoutFakeLinks` (aller-retour export → import → export du trek public : étapes, ordre, coordonnées 1e-7, aucun `<time>`).

### 6.3 Géométrie périmée après édition des étapes — `engine-core/RouteFreshness.kt` (nouveau)
- `compare/check` : ADDED, REMOVED, MOVED (> 5 m, seuil doublon de `RouteItinerary`), REORDERED, ORIGIN_MOVED, SHAPE/TRAVEL_CHANGED ; RENAMED n'est pas périmé. Trace importée : signalée, `recalculable = false`, géométrie intacte.
- `fingerprint` (SHA-256 canonique, sans libellés) et `publishable` : barrière de contenu complémentaire au jeton `generation` de `RouteController` (résultat arrivé après édition, annulation, ordre d'arrivée désordonné).
- Tests `RouteFreshnessTest` (5).
- **Portage Work** : appeler `publishable` dans `RouteController.results` avant publication, et `check` avant l'export / l'affichage d'un tracé sauvegardé. Texte `noticeFr` à valider par Claude.

## 7. Point de reprise
Exploiter `sidewalk`/`maxspeed` dans les règles (décision Claude) ; relief réel licite (RGE ALTI) pour valider `GradeSections` ; corpus Queyras/vélo 200 km ; branchement IGN↔OSM (identité jamais par proximité).
