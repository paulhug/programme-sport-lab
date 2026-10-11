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

## 7. Jalon 3 (11/10/2026, ~13 h 10–13 h 40 Paris)
Suite complète (7 modules), strict, `cleanTest` : **1212 tests, 0 échec**.

### 7.1 Relief réel — IGN RGE ALTI (Licence Ouverte 2.0)
- Fixture `map-v2/src/test/resources/rge-alti/` : altitudes du service Géoplateforme (`ign_rge_alti_wld`) aux 350 + 271 sommets réels de run52 leg 1–2 (Ceillac → Lac Miroir → Lac Sainte-Anne), 13 requêtes, SHA-256 et README.
- `GradeSectionsRealTerrainTest` (3) : couverture limitée aux tronçons mesurés, autres tronçons inconnus ; 4 sections raides situées ; l'ancien `slopes` n'utilise que 76/349 paires du tronçon 1.
- **Constat à vérifier sur le terrain** : une fenêtre de 100 m atteint 58 % sur le tronçon 1 (~3,1 km après Ceillac). C'est une pente *de géométrie* (altitude du modèle aux sommets IGN) : si le tracé coupe des lacets, elle surestime la pente du sentier. Ni confirmé ni infirmé ici.

### 7.2 Correctifs `map-v2/RouteProfile` révélés par le corpus
- Les altitudes portées par **tous** les points d'un tronçon sont désormais préférées à `elevationProfile` (sous-échantillon de 180 points chez `BicycleRoutes` : ~1,2 km d'écart → couverture de pente 0 % sur 210 km). Couverture passée à 92 %.
- Pour ces points, la distance est la distance cumulée exacte (avant : recherche spatiale, qui plaçait l'arrivée d'une boucle fermée au départ). Profil 210 km : 92 ms → 1 ms. Test de non-régression (boucle fermée).
- **Changement de comportement pour Claude** (ordre des sources de `RouteProfile`).

### 7.3 Corpus Outdoor vérifiable + banc vélo
- `docs/grok/corpus/corpus.tsv` : 12 fichiers publics (IGN run52, IGN bdtopo-pgr Ceillac, BRouter 210 km, RGE ALTI, OSM Ceillac), taille, SHA-256, source, licence, date — vérifiés par test.
- `OutdoorCorpusTest` (4) : manifeste ; Ceillac → Lac Sainte-Anne avec relief réel de bout en bout (7 956 m, D+ 863 m, marche Naismith 205 min via `RouteDuration` existant, trail à 6 min/km → **aucune durée**, GPX→import : 2 tronçons, altitudes conservées, aucun `<time>`) ; itinéraire IGN placé (`positional`), routes **ni bannies ni vertes par principe** (5 302 m `LIKELY_SUITABLE` sur données IGN, 2 100 m incertains) ; banc vélo.
- **Banc vélo 210 km réel** (BRouter public, 6 555 points, JVM hôte, mesure unique, non Galaxy) : parse ≈ 80 ms, index ≈ 8 ms, profil ≈ 1 ms, pentes ≈ 5 ms, preuves BRouter ≈ 20 ms, praticabilité ≈ 440 ms (718 segments), export GPX ≈ 30 ms (431 Kio), import GPX ≈ 45 ms, tas ≈ 90–120 Mio. 8 % sans pente : arêtes > 250 m sans sommet, déclarées trous.
- Limite : la boucle BRouter part de Paris (pas du Queyras) ; sa date de collecte n'est pas documentée dans le labo.

### 7.4 Rapprochement IGN ↔ OSM — `osm-topology-lab/IgnOsmMatcher`
- Identité **uniquement** par référence explicite (un tag OSM portant le `cleabs`). Sinon : candidate géométrique (écart **maximal** ≤ 8 m sur l'étape densifiée à 5 m), ambiguïté, aucune candidate, hors emprise de l'extrait, ou étape dégénérée. Désaccord de catégorie IGN `nature` / OSM `highway` signalé, jamais résolu.
- Données réelles (IGN Ceillac aller simple × OSM Ceillac) : 55 étapes → 46 hors emprise, 4 dégénérées (longueur nulle), 4 candidates, 1 ambiguë, **0 identité**.
- 3 tests.

### 7.5 Couverture hors ligne — `engine-core/OfflineCoverage`
- Pour un `OfflineMapManifest` existant et le tracé courant : couvert pour ce tracé / couvert mais préparé pour un autre tracé / partiel (portions situées par tronçon et distance) / non couvert. Seule l'emprise est vérifiée, et c'est écrit dans la notice.
- Antiméridien : aucune couverture annoncée au-delà de 180°. **Constat** : `OfflineMapGeometry.area` refuse une zone près de 180° (« zone trop étendue ») au lieu de dire que l'antiméridien n'est pas pris en charge.
- 4 tests.

### 7.6 Commit externe sur la branche
`b176c31` (`SunlightWindows`, auteur « Vibe Nuage Agent <vibe@mistral.ai> », co-auteur paulhug, 11:06 UTC) a été poussé sur `grok/outdoor-2027` par un autre agent. Intégré par rebase sans réécriture (pas de force-push) ; ses 9 tests passent. **Non relu en détail par Grok** ; risque de doublon avec `OutdoorPreparation` de Claude (coucher du soleil déjà présent selon OUTDOOR-2027).

## 8. Reste pour Claude / Work (état jalon 3 ; voir aussi §9)
- **Claude** : seuils/affichage de `GradeSections` ; règle `osm_road` vs `sidewalk=no` ; libellé `EvidenceSource.OSM` ; ordre des sources de `RouteProfile` (7.2) ; textes `noticeFr` (fraîcheur, hors ligne) ; doublon éventuel `SunlightWindows`/`OutdoorPreparation`.
- **Work** : porter `GpxImport` (wpt), `RouteFreshness.publishable` dans `RouteController.results`, `OfflineCoverage` avant départ, `OsmTopologyEvidence` + `OsmEvidencePlacement` via `OutdoorConfidence.scene(extra)` ; validation Galaxy (temps, mémoire, GPS, MapLibre) ; `OfflineMapGeometry.area` près de 180°.
- **Terrain** : pente de géométrie vs pente réelle du sentier Ceillac → Lac Miroir ; aucune conclusion de sécurité.
- **Non fait** (hors des données disponibles ou des droits) : comparaison de variantes d'itinéraire avec explication du choix (requiert de nouveaux appels de calcul d'itinéraire IGN/BRouter, non autorisés comme connecteurs), corpus Queyras routier fréquenté (pas de données de trafic licites), vérification au sol.

## 9. Jalon 4 (11/10/2026, ~13 h 30–14 h Paris) — revue Mistral et conception mondiale
Suite complète (7 modules), strict, `cleanTest` : **1223 tests, 0 échec**.

### 9.1 Incident Mistral et revue `SunlightWindows`
- Directive du coordinateur (commentaire 6108524525) appliquée : `b176c31` **conservé, non modifié** ; revue seule. `a588f00` (build lab) est aussi de Mistral. Après `b176c31`, seuls des commits Grok sur la branche ; Mistral publie sur `mistral/sport-2027`.
- `docs/grok/REVIEW-SUNLIGHTWINDOWS.md` + `engine-core/src/test/.../review/` : référence **NOAA indépendante** (domaine public, pas d'une minute) ; 16 lieux mondiaux × 73 jours : écart max **1,02 min** ; jours/nuits polaires et 21 nuits < 1 h concordants ; **défaut** `plan` après le coucher (test `DEFAUT` documentant) ; provenance des valeurs attendues non reproductible ; fragment suncalc.js (BSD-2) ; source `OutdoorPreparation` absente du labo. 5 tests. Résumé posté sur la PR #3.

### 9.2 Fixtures mondiales (hors France)
- 6 extraits **OSM réels** (ODbL, API 0.6, 11/10/2026) : Takao (Japon, noms japonais), Table Mountain (Afrique du Sud, hémisphère sud), Taveuni (Fidji, < 0,01° de l'antiméridien), Tromsø (69,6° N), Greenwich (voies à cheval sur 0°), Lycabette (Grèce, noms grecs). Empreintes dans `osm/world/README.md` et `corpus.tsv` (19 entrées vérifiées).
- Altitudes **SRTM** (NASA, domaine public) via OpenTopoData pour 3 voies ; **Tromsø renvoie `null` (au-delà de 60° N)** : conservé inconnu.
- `WorldFixturesTest` (6) :
  - topologie prouvée par nœuds partagés et placée dans les 6 zones ; accès inconnu sans tag ; aucune interdiction sans tag lu ;
  - Table Mountain : `foot=yes` mais `sac_scale=difficult_alpine_hiking` → `INCOMPATIBLE` à pied par les règles existantes (tags réels, pas de règle nationale) ;
  - noms japonais et grecs conservés par GPX et GeoJSON ; **constat** : le nom de fichier ASCII les perd (« trace-test-essai.gpx », « 1-trace-… »), décision Claude ;
  - Greenwich : longueurs exactes, aucune notation scientifique ;
  - antiméridien : aucune voie OSM ne franchit 180° dans l'extrait ; un tracé synthétique qui le franchit mesure ~1 km ; **limite prouvée** : `OfflineMapGeometry.area` refuse la zone ;
  - relief SRTM : Table Mountain (Blinkwater Ravine) section raide sur ~1,1 km, fenêtre max ~98 % (falaises : artefact SRTM probable, à ne pas présenter comme pente de sentier) ; Takao max ~19 % ; Tromsø 0 m analysé ;
  - une emprise IGN/France ne devient jamais mondiale : toute étape hors emprise est `OUT_OF_COVERAGE`.

### 9.3 Limites géographiques prouvées du code actuel
- `MapBounds`/`OfflineMapGeometry.area` : pas de zone franchissant ±180° ; zone refusée près de 180°.
- `IgnOsmMatcher` : projection équirectangulaire locale, valable à l'échelle d'une étape (centaines de m) ; non validée au pôle ni pour des étapes de plusieurs km.
- `GeoPoint.valid` borne la latitude à ±85° : McMurdo (77,8° S) accepté, pôles exclus.
- `EvidenceSources.ign`, RGE ALTI, BD TOPO : France uniquement. OSM : mondial mais incomplet. SRTM : 60° S – 60° N.
- `GpxExporter.fileName` : ASCII seul (corrigé au jalon 5 par une empreinte, voir §10).

## 10. Jalon 5 (11/10/2026, ~13 h 35–14 h Paris) — défauts possédés, contrôles de tags, variantes, 13 zones
Suite complète (7 modules), strict, `cleanTest` : **1235 tests, 0 échec**.

- **Antiméridien (code du labo)** : `IgnOsmMatcher` calcule désormais les écarts en longitude par le plus court chemin (`GeoWrap`) et accepte une emprise `west > east` (franchissant 180°) ; `OfflineCoverage` n'interpole plus une arête 179,995° → −179,995° en passant par 0° (faux « couvert » possible). 2 tests.
- **Noms de fichier non latins** (`route-export-v2`, candidat) : toujours ASCII (contrat ROUTE-EXPORT-V2 §58) mais, si des lettres non latines sont perdues, suffixe = 6 hex du SHA-256 du nom NFC (« trace-test-essai-98f7c7.gpx ») : deux itinéraires japonais/arabes ne partagent plus le même fichier ; noms latins inchangés. Décision d'affichage : Claude.
- **`OsmTagChecks`** (mandat §3.A) : sens unique contresens par mode (vélo ; marche seulement `oneway:foot`, exceptions `oneway:bicycle=no`/`cycleway=opposite*`), pont/tunnel/gué/escaliers, tags contradictoires (`footway`+`foot=no`, route + `sac_scale` alpin, autoroute + `foot=yes`), `informal`/`discouraged`, accès propre au mode, âge des relevés (`check_date`, `survey:date` ; absent → inconnu). Signale seulement, pas de verdict. Réel : Table Mountain 4/6 voies non officielles ou déconseillées, **0/6 datées**.
- **`RouteComparison`** (mandat §3.B, autrefois « non fait ») : compare des variantes DÉJÀ calculées (aucun appel réseau) ; dit les différences, les inconnus, ce qui est à vérifier sur place ; `recommended` toujours nul ; un dénivelé absent n'est jamais comparé. Réel : Ceillac → Lac Sainte-Anne directe IGN (7 403 m, relief inconnu, 2 101 m sans données) vs par le Lac Miroir (7 956 m, RGE ALTI, 3 064 m de portions raides de géométrie).
- **7 zones OSM de plus** (ODbL, API 0.6) : Hong Kong (chinois), Tongariro (NZ, `bicycle=no` → RESTRICTED à vélo), Rio (Brésil), Yosemite (Mist Trail, 600 marches), Katmandou (devanagari), Amman (arabe RTL), Adak (Aléoutiennes, −176,6°, zone hors ligne acceptée). SRTM pour 4 voies : Mist Trail fenêtre max ~97 % (escaliers), Tongariro ~44 %, Hong Kong ~20 % en descente ; Katmandou (~100 m) plus court que la fenêtre → 0 m analysé, dit. 13 zones, 6 continents ; `corpus.tsv` 27 entrées vérifiées.
- **Constat GPX `<time>`** : `GpxImport` ignore les horodatages reçus (mandat : « temps effectivement reçus ») ; `GeoPoint` n'a pas de champ temps → décision de modèle Work/Claude, non modifié.

## 11. Reste pour Claude / Work (consolidé)
- **Claude** : seuils/affichage `GradeSections` ; libellés `OsmTagChecks` et `RouteComparison` ; nom de fichier avec empreinte ; ordre des sources `RouteProfile` ; textes `noticeFr` ; arbitrage `SunlightWindows`/`OutdoorPreparation` et défaut `plan` de nuit.
- **Work** : portage de `GpxImport` (wpt), `RouteFreshness`, `OfflineCoverage`, `OsmTopologyEvidence`+`OsmEvidencePlacement`+`OsmTagChecks`, `RouteComparison` ; champ temps GPX dans le modèle ; `MapBounds` franchissant 180° ; validation Galaxy (temps, mémoire, GPS, MapLibre).
- **Terrain / données** : pente de géométrie vs réelle ; données de trafic licites inexistantes ; relief au-delà de 60° N (SRTM absent) à trouver sous licence.

## 12. Jalon 6 (11/10/2026, ~14 h–14 h 30 Paris) — contre-épreuves et matrice des exigences
Suite complète, strict, `cleanTest` : **1246 tests, 0 échec**.

- **Fausse identité IGN↔OSM (priorité coordinateur, commentaire PR #3 6108800434) — REPRODUITE puis corrigée.** Avant : toute valeur de tag (`name`, `note`, `ref`…) égale au `cleabs` donnait `identityProven = true`, et deux voies portant la même référence donnaient la première sans ambiguïté. Après : seule la clé `ref:FR:BDTOPO` (taginfo 11/10/2026 : 172 objets, valeurs au format cleabs ; `ref:FR:IGN` 0 usage, `ref:IGN` = repères géodésiques) avec un cleabs bien formé (`[A-Z]{8}[0-9]{16}`) ; référence sur plusieurs voies → `AMBIGUOUS_REFERENCE`, aucune identité. 3 contre-épreuves (7 clés, 7 identifiants mal formés, doublon).
- **`RouteDuration` (candidat, engine-core)** : en course trail/côtes, relief INCONNU → durée à l'allure plate (29 160 s) ; désormais non calculée avec la raison. Course facile inchangée.
- **`TrackAnomalies`** (nouveau, labo) : sauts, doublons, pointes aller-retour, altitudes aberrantes, écarts entre tronçons — situés, jamais réparés ; IGN run52 réel : aucun constat ; antiméridien sans faux saut ; 20 000 points (plafond `GpxImport`) importés et contrôlés en ~180 ms.
- **GPX hostile** (19 cas + DTD/entités) : refus propres ou résultats valides, aucune autre exception. Constats épinglés : nom de 100 000 caractères → fichier refusé entier ; `wpt` imbriqué ignoré ; caractère bidi U+202E conservé dans le nom (affichage : Claude) ; `" 44.0 "` refusé alors que xsd:decimal tolère les espaces (sévère mais sûr).
- **Banc `IgnOsmMatcher`** : 300 étapes × 6 000 voies en ~0,9 s (hôte), résultats exacts.

## 13. Matrice des exigences du mandat (état jalon 6)
Niveaux : JVM = tests hôte exécutés ; aucun test Android/Galaxy n'a été fait par Grok.

| Exigence (mandat) | État | Preuve |
|---|---|---|
| §1 Snapshot exécutable, modules et tests | Fait, JVM | 7 modules, 1246 tests, vérification stricte des dépendances |
| §3.A Proximité ≠ identité ; IGN ≠ OSM | Fait, JVM + données réelles | `IgnOsmMatcher` (+ contre-épreuves jalon 6), `OsmTopologyEvidence` compilé tel quel |
| §3.A Connexions non prouvées, gaps | Fait, JVM | `OsmTopologyEvidenceLabTest`, `OsmEvidencePlacement`, 13 zones |
| §3.A Points disparates | Fait, JVM | `TrackAnomalies` |
| §3.A Sens, pont/tunnel, mode, tags contradictoires, âge | Fait (signalement), JVM | `OsmTagChecks` ; intégration au verdict = Claude |
| §3.A Alignement avec ROUTE-SAFETY-V2 | Fait, JVM | positionnel seulement si topologie prouvée ; aucun nouveau verdict |
| §3.B Distance, dénivelé, portions raides, lacunes | Fait, JVM + RGE ALTI/SRTM | `GradeSections`, `RouteProfile` (correction densité) |
| §3.B Durées selon mode / relief inconnu | Fait (candidat), JVM | `RouteDuration` corrigé ; vélo hors relief = dit dans la note |
| §3.B Lumière du jour | Revu, à arbitrer | `SunlightWindows` (Mistral) conservé ; défaut nuit documenté ; Claude/Work |
| §3.B Variantes expliquées | Fait, JVM + données réelles | `RouteComparison` ; calcul de nouvelles variantes = connecteurs non autorisés |
| §3.C Offline couvrant / périmé / partiel | Fait (pur), JVM | `OfflineCoverage` ; appareil = Work |
| §3.C Recomposition après édition, géométrie périmée | Fait, JVM | `RouteFreshness` ; branchement dans `RouteController` = Work |
| §3.C Cancellation | Non testable ici | `RouteController` (Work) ; garde `publishable` fournie |
| §3.C Décimales xsd, noms XML sûrs | Fait, JVM | tests export, Greenwich, noms non latins + empreinte de fichier |
| §3.C wpt/étapes sans liaison fictive | Fait, JVM | `GpxWaypointImportTest`, aller-retour |
| §3.C Temps reçus préservés | **Partiel** | `GpxImport` ignore `<time>` ; champ absent du modèle → Work/Claude |
| §3.C Aucun faux horodatage à l'export | Fait (existant), JVM | `RouteExportTest` |
| §3.C TCX/FIT/Garmin/Samsung | Non activé (exigé) | décision/licence propriétaire |
| §3.D 20 000 points, 200 km+ | Fait, JVM | bancs 210 km vélo, 20 000 points GPX, 6 000 voies |
| §3.D Greenwich, antiméridien, pôles | Fait / limites prouvées | `WorldFixturesTest`, corrections jalon 5 ; `MapBounds` 180° et `GeoPoint` ±85° = Work |
| §3.D Unités, frontières de source | Fait, JVM | mètres partout ; IGN hors France = `OUT_OF_COVERAGE` ; SRTM > 60° N = inconnu |
| §3.D Mémoire | Partiel | bancs hôte en temps ; mémoire Galaxy = Work |
| §3 Phase 3 Corpus sourcé (licence, date, empreinte) | Fait | `corpus.tsv` 27 entrées vérifiées par test |
| §2 Route fréquentée (trafic) | Inaccessible | aucune donnée de trafic licite |
| §6 Instructions de portage Work | Fait | journal §8/§11, PR #3 |
| Validation terrain / Galaxy | Inaccessible à Grok | Work, propriétaire |

## 14. Jalon 7 (11/10/2026, ~14 h 50–15 h 20 Paris) — intégration de bout en bout
Reprise : HEAD local = distant = `3447d70`, rien de non publié, aucun commit étranger. Suite finale strict `cleanTest` : **1268 tests, 0 échec**.

- **D — heures GPX reçues** : `GpxReceivedTimes` + `PROPOSAL-GPX-RECEIVED-TIMES.md` (options A/B, Work tranche) ; 5 tests (fuseaux du monde, sans fuseau jamais supposé UTC, recul, futur, désalignement, géométrie éditée → heures inapplicables).
- **B — `ElevationQuality`** : bande D+/D- selon seuil 0–10 m, artefacts MNT (≥ 60 %), fiabilité de durée. **Constat** : l'hystérésis 3 m de `RouteMath.ascent` laisse ~15 % de D+ parasite pour un bruit σ = 1,2 m (271 m brut → 39 m ; 10 m → 0). run52 RGE ALTI : D+ 807–920 m selon seuil (écart 13 %).
- **Intégration — `OutdoorPipeline`** (exemple pur pour Work) : import → anomalies → pentes → qualité relief → praticabilité → export → réimport → hors ligne. **Défauts trouvés et corrigés** : (1) `OfflineCoverage.geometryKey` mêlait la demande à la géométrie et utilisait `hashCode` 32 bits → un GPX réimporté identique était « tracé changé » ; désormais géométrie seule, SHA-256 ; (2) `GpxImport` rend une trace en mode par défaut du modèle (`RUN`, course ; corrigé jalon 8 : pas « marche ») : la restriction `bicycle=no` du Tongariro disparaissait sans mode explicite → `Input.travel`. **Constat réel** : les tronçons IGN run52 1→2 ne se touchent pas (3,4 m), rapporté.
- **C — scénarios** (`PlanningScenariosTest`) : boucle IGN, A→B, multi-étapes 3 tronçons (2 écarts), vélo 210 km (0,7 s, relief 92 %), recalcul après édition → hors ligne « préparé pour un autre tracé ». **Limite réelle** : paquet unique plafonné à 500 km² → refus à 210 km.
- **`OfflineCorridor`** : découpe en paquets acceptés tels quels par `OfflineMapGeometry.area` (210 km → 5 paquets, couverture 100 %, 45 ms) ; arête à ±180° rapportée non couvrable.
- **E — Longyearbyen 78,2° N** (OSM ODbL, 1 requête) : marge en longitude ×4,8, corridor complet, relief SRTM absent → inconnu.
- **A** : pont au-dessus d'une étape jamais candidat ; voie parallèle à 2 m candidate sans identité.
- **Documents** : `INTEGRATION-WORK.md` (points de branchement, changements de comportement, mesures hôte, protocole Android en 7 points), `DATA-SHAPES-CLAUDE.md`, `FEASIBILITY-TCX-FIT.md` (TCX impose `Time` sur chaque point → heures fabriquées, bloqué par la règle produit ; FIT licence Garmin ; Health Connect = exercices réalisés).

## 15. Point de reprise
Plus rien de réalisable dans le labo sans décision : migrations heures GPX (Work), libellés et affichage (Claude), essais Galaxy (protocole INTEGRATION-WORK §4), licence FIT (propriétaire). Matrice §13 toujours valable, complétée : heures reçues = **candidat prêt**, offline long tracé = **fait (découpe)**, intégration = **exemple exécutable**.

## Jalon 8 — validation Android (`outdoor-android-probe`) — 11/10/2026

Voir `docs/grok/ANDROID-PROBE.md`. Niveaux atteints : 1 JVM, 2 compilation Android (APK de test dexé), 3 Robolectric (22 exécutions,
SDK 34 + 36). Niveau 4 **non atteint** : KVM imbriqué de la machine de travail fait planter le noyau à la création du vCPU (preuve
conservée). Candidat CI inactif `docs/grok/ci/android-emulator-probe.yml.candidate`.
Environnement : Android SDK cmdline-tools dans `~/android-sdk` (platform 37.0, build-tools 37.0.0, emulator 37.2.12, image API 34
default x86_64), JDK 17 (`~/tools/jdk17`) + JDK 21 (`~/tools/jdk21`, pour Robolectric SDK 36).

**Point de reprise** : `JAVA_HOME=~/tools/jdk21 ANDROID_HOME=~/android-sdk gradle --dependency-verification=strict
-Porg.gradle.java.installations.paths=~/tools/jdk17 :outdoor-android-probe:testDebugUnitTest :outdoor-android-probe:assembleDebugAndroidTest`.
Prochaine étape possible uniquement hors de cette machine : `connectedDebugAndroidTest` sur émulateur KVM fonctionnel ou appareil.

## Jalon 9 — multisport et recherche de lieux — 11/10/2026

- Passation Android : `HANDOFF-WORK-ANDROID-VALIDATION.md` (chantier 8 clos au niveau 3, exécution instrumentée → Work).
- Multisport : `MULTISPORT-GEO-CONTRACT.md` ; 8 tests JVM + banc Robolectric. Constat : route-export-v2 écrit déjà `<trk><type>`.
- Lieux : `PLACE-SEARCH-CONTRACT.md` ; 6 réponses IGN réelles ; 7 + 2 tests JVM + banc Robolectric ; constats sur RouteGeography.
- **Point de reprise** : JVM `gradle --dependency-verification=strict test` (JDK 17) ; Android `JAVA_HOME=~/tools/jdk21 … :outdoor-android-probe:testDebugUnitTest`.

## Cycles A–D après jalon 9 (11/10/2026, après-midi)
- A : `MultisportPlanner` + `ContractRouter` (URL `RouteMath.routeUrl` et analyse `RouteMath.parseRoute` du produit,
  demande « par étapes » `RouteItinerary`), `ReplayTransport` (réponses réelles à l'URL exacte, sinon injoignable),
  `ElevationAdapter` (paramètres de `RouteService.withElevation`). États par segment, recalcul partiel, jeton anti-résultat
  tardif, variantes comparées. Fixtures : `osm-topology-lab/src/test/resources/routing/` (BRouter ODbL, IGN LO 2.0).
- B : banc adverse de 13 requêtes IGN réelles ; `PlaceSearch` : QUARTER, intercommunalité, Match.TOKENS, proximité
  seulement si demandée, sous-titres jamais identiques, notes de couverture et d'absence d'exact. `MapLibreData`.
- C : `CrossEngineChainTest` : chaîne complète et reconstruction ; défaut RouteProfile aller-retour trouvé et corrigé.
- D : `MultisportPropertyTest` : propriétés (400 cas), éditions aléatoires, concurrence, volume (5×210 km : 101 ms JVM,
  32 775 points → refus produit > 20 000 points), swimrun 64 manches (refus > 50 traces), GPX hostile.
- Suite complète : 1322 tests verts (JVM + Robolectric du module sonde).
- Reprise : rejouer le planificateur sous Robolectric dans `outdoor-android-probe` (ressources à copier en assets) ;
  autres parcours réels (Ironman documenté publiquement) seulement si une trace sous licence ouverte existe.

## Étude géocodeur OSM (11/10/2026, 16 h 45)
32 requêtes réelles (Nominatim ≤ 1 req/s + Photon), politique d'usage respectée. `OsmGeocoding` (adaptateur candidat),
`PlaceMerge` (identité IGN↔OSM par ref:INSEE communal seulement), 7 tests. Étude : `STUDY-OSM-GEOCODER.md`. Défauts
corrigés : étiquettes techniques et « homonyme » sans lieu dans les sous-titres. Aucun branchement de production.

## Comptage des tests (vérification 11/10/2026, 16 h 50)
Aucun test perdu. Le « 1322 » (89a271a) incluait 13 exécutions Robolectric du module sonde lancées par `gradle test` sous
JDK 17 (SDK 34 seul) ; le « 1316 » (c210ec5) ne comptait que les répertoires `test/` JVM. Reproduit sur un worktree
89a271a : JVM 1309 + sonde 13 = 1322. À c210ec5 : JVM 1316 (= 1309 + 7 OsmGeocodingTest). Comptage désormais séparé :
JVM pur / Robolectric. Ajout `OsmGeocodingProbeTest` : Robolectric 30 exécutions vertes (SDK 34 et 36).

## Recherche internationale hors ligne (11/10/2026, 17 h)
GeoNames téléchargé une fois (cities500, FR, FJ, alternateNamesV2, admin, countryInfo ; SHA-256 versionnés), hors git.
`GeoNamesIndex` (format GNX2), `PlaceMerge` étendu (Wikidata/INSEE, garde-fous de catégorie et de Wikidata contradictoire),
`OsmGeocoding` : ref:INSEE non communal → territoire. Tests : 8 JVM (+1 mesure, ignorée sans les dumps), 2 Robolectric.
Étude : `STUDY-OFFLINE-PLACE-SEARCH.md`. Reprise : mesures sur appareil (Work), variante MappedByteBuffer si le tas gêne.
