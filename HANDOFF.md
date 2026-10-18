# HANDOFF — reprise Outdoor

Document de reprise seulement. Les cycles G1 à G17 ne sont plus recopiés ici.

Version historique, figée avant ce nettoyage :
https://github.com/paulhug/programme-sport-lab/blob/50c70cfc9356d6cb0dbfdbf63db278a602cf1721/HANDOFF.md

Les mêmes faits restent dans les commits de `grok/outdoor-2027`, dans `docs/grok/OUTDOOR-2027-JOURNAL.md`, `QUALIFICATION-FAMILY6.md`, `CLOSURE-MATRIX.md`, `CONTRACT-WORK-OUTDOOR.md` et les études du même dossier.

## Où écrire

- Dépôt : `paulhug/programme-sport-lab`
- Branche de ce travail : `grok/outdoor-finalisation-2027`
- PR : [#7](https://github.com/paulhug/programme-sport-lab/pull/7), brouillon, base `grok/outdoor-2027`, non fusionnée
- `grok/outdoor-2027` et sa PR #3 ne sont pas déplacés
- Aucune fusion vers `main`, aucune APK

## Causes géographiques typées

- Branche : `grok/causes-geo`, depuis `40a80c39f6ce48f9a46b7b3372a29f3039979408` (docs des longs GPX, PR #25). Elle ne déplace pas `grok/gpx-long-itineraires` ni la PR #102.
- Code : `5614f14da8a123452cde361c2fc17d72542ccf9b`. Raccord : `docs/grok/CAUSES-GEO.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-18-CAUSES-GEO.md`. Ce n'est pas un cycle G56. Partie Grok de CV-MOTEURS-1 seulement.
- `GeoFidelity` lit les décisions déjà prises. Une durée inconnue reste null. `deadlineAllowed` exige une estimation justifiée. L'ordre d'une pesée n'est pas une sécurité. Une heure de roadbook incertaine n'est pas une arrivée à afficher. `CONTRACT_VERSION` reste 9.
- Géométrie : IGN Guillestre → Ceillac du 12 octobre 2026, boucle BRouter publique, tuiles Monaco déjà dans le dépôt. Les contre-épreuves sans allure, à montée trop forte, à relief incomplet ou à trou sont synthétiques. Aucun corpus sous licence n'a été téléchargé.
- JVM ciblée, 18 octobre 2026, vers 20:42 UTC, hors ligne, strict : `GeoFidelityChainTest` 3/3, `RouteDurationTest` 10/10, `OutingFiguresTest` 5/5, `RoadbookTest` 4/4, `OutdoorPrepareTest` 3/3, `OutdoorFacadeContractTest` 7/7, `MessagesContractTest` 3/3, `OutdoorUseTest` 7/7, `PlanFiguresTest` 3/3. Pas la suite complète. Pas d'APK.
- Android garde la session, le journal, `RecordedGpx` et les cartes de la PR #95. Lire `GeoCause`, pas la phrase du moteur. Ne pas ouvrir `OutdoorFollow` dans le démarrage de l'enregistrement.

## Longs itinéraires GPX

- Branche : `grok/gpx-long-itineraires`, depuis `e379c81b06930a497d12fdc0135ce8e94c62d17e` (docs de la préparation, PR #23). Elle ne déplace pas `grok/preparation-sortie` ni la PR #102.
- Code : `96b19e682a1d72d366498f6c8321f33e27567ee5`. Raccord : `docs/grok/GPX-LONG.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-17-GPX-LONG.md`. Ce n'est pas un cycle G56.
- `OutdoorFacade.exportLong` découpe sans retirer de point tant qu'aucun segment ne dépasse 20 000 points. Au-delà, l'allègement est une proposition : l'objet reçu reste intact, et un écart poussé à 2 000 m qui ne passe pas sous la limite ne produit pas de fichier de remplacement. Un segment sans deux points revient à sa place, géométrie vide. `GpxImport.parse` ne le voit pas. `CONTRACT_VERSION` reste 9.
- Géométrie de référence : boucle BRouter publique déjà dans le dépôt, 6 555 points, 210 354 m côté fournisseur, environ 209 985 m par `RouteMath` — les deux chiffres restent distincts. La répétition ×4, les 64 segments et les grilles de 25 000 et 50 000 points sont des charges, pas des parcours. Aucun corpus sous licence n'a été téléchargé.
- JVM ciblée, 18 octobre 2026, vers 17:37 UTC, hors ligne, strict : `LongGpxChainTest` 6/6, `GpxFormatAdaptTest` 4/4, `MultisportPropertyTest` 5/5, `MultisportTest` 9/9, `OutdoorFacadeContractTest` 7/7, `PipelineExportAdaptationTest` 2/2, `MessagesContractTest` 3/3, `CrossEngineChainTest` 2/2, `GpxPartsIdentityReviewTest` 1/1. Pas la suite complète. La sonde Android n'a pas été exécutée. Pas d'APK.
- Android garde la session, le journal, `RecordedGpx` et les cartes de la PR #95. Appeler `exportLong` à côté du journal, pas à la place de `RecordedGpx`. Ne pas ouvrir `OutdoorFollow` dans le démarrage de l'enregistrement. `GpxSalvage` perd toujours les marqueurs multisport : ne pas le réécrire pour les retrouver.

## Préparation de sortie

- Branche : `grok/preparation-sortie`, depuis `381f4a59e342632b384e4ce37445b735ade4ab74` (docs G55). Elle ne déplace pas `grok/g55-chaine-outdoor` ni la PR #102.
- Code : `f742a22b65fc0b6b2eb99274f44d8014927d91b3`. Raccord : `docs/grok/PREPARATION-SORTIE.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-16-PREPARATION.md`. Ce n'est pas un cycle G56.
- Recherche sans index et sans réponse : `NO_SOURCE`, aucun lieu inventé. Un pack d'adresses compte comme source locale. `OutdoorUse.weigh` met le classement et la comparaison côte à côte : le plus court n'est pas choisi, `recommended` reste null, la sécurité n'est pas affirmée. Un segment multisport vide ne cache plus l'écart entre deux géométries reçues, et l'export ne le raccorde pas. `CONTRACT_VERSION` reste 9.
- Géométrie : IGN Guillestre → Ceillac du 12 octobre 2026, géocodage enregistré, adresses et tuiles Monaco déjà dans le dépôt (ODbL, la carte ne couvre pas Guillestre), boucle BRouter publique. Pas de corps automobile pour cette paire. Pas de `cities500`.
- JVM ciblée, 18 octobre 2026, vers 16:13 UTC, hors ligne, strict : `OutdoorPrepareTest` 3/3, `MessagesContractTest` 3/3, `MultisportTest` 9/9, `OsmAddressPackTest` 5/5, `PlaceChainTest` 7/7, `WorldPlaceSearchTest` 6/6. Pas la suite complète. Pas de Robolectric, pas d'appareil, pas d'APK.
- Android garde la session, le journal, `RecordedGpx` et les cartes de la PR #95. Ne pas ouvrir `OutdoorFollow` dans le démarrage de l'enregistrement.

## G55 — chaîne Outdoor, suivi à côté du journal

- Branche : `grok/g55-chaine-outdoor`, depuis `a03e62d5bb04054580f9790a4f2f6f0029dd4d64` (docs G54). Elle ne déplace pas `grok/g54-roadbook`.
- Code : `75a1eb37b8032c044db966cd24b950c5d2c8ac8d`. Raccord : `docs/grok/G55-WORK.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-15-G55.md`.
- `OutdoorFollow` relie un seul guidage, les annonces et le roadbook. Il n'écrit pas le journal. L'application Android garde `OutdoorUse.Session`, `OutingStore` et `ActivityRecorder` (marques, `INTERRUPT`). Même position : `accept`, puis `onFix`. `CONTRACT_VERSION` reste 9.
- Géométrie : réponses IGN Guillestre → Ceillac du 12 octobre 2026, déjà dans le dépôt. Perte avant réponse, annulation, hors ligne sans tuile, point hors tracé, saut qui ne confirme pas l'étape lointaine, export GPX qui n'est pas une activité, reprise sans latitude.
- JVM ciblée, 18 octobre 2026, vers 15:13 UTC, hors ligne : `OutdoorChainTest` 1/1, `RoadbookTest` 4/4, `CourseCuesTest` 9/9, `PrivacyDefaultsTest` 3/3, `OutingTest` 15/15. Pas la suite complète. Pas d'APK.
- Le produit Android n'a pas encore ces types. Ne pas les fusionner en écrasant la session produit. Codex PR #99 n'est pas qualifiée par ce travail et sa branche n'est pas modifiée.

## G54 — roadbook outdoor

- Branche : `grok/g54-roadbook`, depuis `f2ab17333200aee5ec53be4f768bc667519a2c9a` (G53, PR #18). Elle ne déplace pas `grok/g53-annonces-guidage`.
- Code : `39244b14e31d2845e54781d7bdc16d57bf0b566e`. Raccord : `docs/grok/G54-WORK.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-14-G54.md`.
- `Roadbook` pose des étapes, une pause et des annotations sur un tracé déjà calculé. Un point hors tracé n'est pas relié. L'horaire n'existe que si l'allure est déclarée et adaptée. Un saut GPS ne confirme pas une étape. `resume.json` garde l'état confirmé, sans latitude. Le journal n'est pas écrit. `CONTRACT_VERSION` reste 9.
- JVM ciblée, 18 octobre 2026, hors ligne : `RoadbookTest` 4/4 à 14:16:03 UTC, `CourseCuesTest` 9/9, `PrivacyDefaultsTest` 3/3, `LiveGuidanceTest` 14/14 à 14:13:47 UTC (source inchangée ensuite). Jeu synthétique. Pas d'APK.

## G53 — annonces de guidage

- Branche : `grok/g53-annonces-guidage`, depuis `30bdfc55d40fe33cdcde9927e98948c202c1c377` (G52, PR #16). Elle ne déplace pas `grok/g52-mesures-guidage`.
- Code : `798355748ce96c6767d8c206bb0208beacf1fff9`. Raccord : `docs/grok/G53-WORK.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-13-G53.md`.
- `CourseCues` dit une instruction à la fois à partir de `LiveGuidance.Update` : approche, maintenant, étape, écart, retour, pause, arrivée. La même clé n'est pas répétée. Pas de rue, pas de chemin de retour. L'arrivée mesurée de G52 n'est pas recalculée. `CONTRACT_VERSION` reste 9.
- JVM ciblée, 18 octobre 2026, 13:49 UTC, hors ligne : `CourseCuesTest` 9/9, `LiveGuidanceTest` 14/14, `GuidanceMotionTest` 8/8, `LiveGuidanceMotionTest` 9/9, `PrivacyDefaultsTest` 3/3. Jeu synthétique. Pas d'APK.

## G52 — mouvement mesuré du guidage

- Branche : `grok/g52-mesures-guidage`, depuis `417dac210f0ab40a269198387213b499179598a6` (G51, PR #14). Elle ne déplace pas `grok/g51-variantes-authentiques`.
- Code : `7a6c6a5d6bce6cee08cdf79b7284545da443955f`. Raccord : `docs/grok/G52-WORK.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-12-G52.md`.
- `GuidanceMotion` sépare le temps et la distance mesurés d'une immobilité, d'une coupure de plus de 30 s, d'un saut et d'un retour hors continuité. `along` peut avancer : ce n'est pas `movingM`. L'arrivée est `MEASURED`, `PLANNED_SPEED`, ou inconnue. `ActivityRecorder` n'est pas réécrit. `CONTRACT_VERSION` reste 9.
- JVM ciblée, 18 octobre 2026, 13:10 UTC, hors ligne : `GuidanceMotionTest` 8/8, `LiveGuidanceMotionTest` 9/9, `LiveGuidanceTest` 14/14, `LocationIntakeTest` 5/5, `PrivacyDefaultsTest` 3/3. Jeu synthétique. Pas d'APK.

## G51 — variantes authentiques

- Branche : `grok/g51-variantes-authentiques`, depuis `15991d4e549403650baf6c1a1986e79d883cc64c` (G50). Elle ne déplace pas `grok/g50-pertinence-sentier`.
- Code : `35b5ce962cfd44546bc757121f704a6254106b81`. Raccord : `docs/grok/G51-WORK.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-11-G51.md`.
- `OutdoorUse.variantPlan`, `variantNext` et `variantRead` bornent deux sondes : demande ordinaire, puis `prefer importance=6`, seulement quand cette contrainte est déjà celle du mode. Pas de troisième clé. Pas de ligne droite. `RouteNetworkRank` n'est pas réécrit. `CONTRACT_VERSION` reste 9.
- Guillestre → Ceillac : les deux réponses du 12/10/2026, importance 6 devant, 7 027 m de sentier et 2 844,3 m de voirie. La boucle Guillestre reste un seul tracé. Pas d'APK.

## G50 — pertinence sentier, chemin, route

- Branche : `grok/g50-pertinence-sentier`, depuis `50a70b138c669512699ecaf0592ea51582c1270b`. Elle ne déplace pas `grok/g49-chaine-portable` ni `grok/outdoor-finalisation-2027`.
- Code : `5d360ca2c9c079a686b6e94d1820d0addd697f50`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-10-G50.md`. Raccord : `docs/grok/G50-WORK.md`.
- `OutdoorUse.ground` et `OutdoorUse.network` lisent `RouteNetworkRank`. Pas de second moteur. `sentierLeads` faux : ne pas écrire « sentier de montagne ». L'importance 6 ne change pas dans l'URL et ne garantit pas un sentier.
- Guillestre → Ceillac le plus court (réponse du 12/10/2026) reste une route carrossable en tête. La réponse importance 6 a 7 027 m de sentier et 2 844,3 m de voirie : elle passe devant, sans substitution, sans être un sentier continu.
- Pas d'APK. Non audité. N'hérite d'aucun verdict. Ne remplace pas G47, G48 ni G49.

## G49 — chaîne portable, branche séparée

- Branche : `grok/g49-chaine-portable`, depuis `d5c3f0d3b2730ddcbe3687cb676b8de731df9ba5`. Elle ne déplace pas `grok/outdoor-finalisation-2027`.
- Code : `fedf3ae7c0e6829b8ddfecf8a31e69c3900f35ba` (`OutdoorUse`). La chaîne précédente reste `eb81e3a8db500c511a81ef56142df550c33fac31`, incluse. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-9-G49.md`. Raccord : `docs/grok/G49-WORK.md`.
- Work assemble Android. La Preview 0.48 reste figée sans `osm-topology-lab`. Ce lot ne demande pas d'APK.
- G47 `6b4558fb3452009b042eed250b8682d6d39f1955` et G48 `34ef9bac97463df57afb0164596f0a2a3ae6a68e` ne sont pas remplacés. Non audité.

`AGENTS.md`, `MISSION.md` et `ACCEPTANCE.md` ont été synchronisés avec la branche de finalisation et la chaîne Mistral Audit → Cursor, sur autorisation explicite du propriétaire. Les branches historiques restent intactes.

## HEAD

Vérifié par Grok le 12 octobre 2026 : code métier qualifié `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` ; nettoyage documentaire `af25645e736ea747dab255bb6ccfed6dc4ee22b6` ; gouvernance `19558d5659f9dc6b6f4de66e760749836d8b7b10`. **Ne jamais traiter ces SHA comme le HEAD actuel sans nouveau fetch.**

| SHA | Rôle |
| --- | --- |
| `0a588e9df14ab3cabaedb0c4d843ce137796f4f9` | Base, branche `grok/outdoor-2027`, non réécrite |
| `31be421d049dd0f527a3abfaf40bff9ddabfff41` | Dernier SHA lu par Mistral Audit au cycle 4 |
| `bb26a0716a1f987a8c41f5cfddb6d3a90fb73c04` | MA4-01 et MA4-03, inclus dans le cycle 5 |
| `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` | Code métier qualifié sous conditions au cycle 5. GEO-S-01 corrigé |
| `e13251bece83f581194561bd9e08662f4961be92` | Admission `LocationIntake`, sonde de test, protocole Cursor. JVM 5/5. Instrumentation compilée, non lancée. Non audité. N'hérite pas du cycle 5 |
| `715d2cc1edf459b238c733d576a7c454c16447c6` | Nomme le SHA d'admission. Non audité. Le rejeu Android de L-GK-11 reste à faire |
| `070a9a0571ed1d0b30142581f857629d72ff4a9d` | Emprises hors ligne autour de ±180°. `area()` refuse une boîte unique fausse. `areas()` rend plusieurs emprises. Non audité. N'hérite pas du cycle 5 |
| `e1ab2accc566605290271c686446b7a14a5996b5` | Recherche → confirmation → étape. Un plan d'eau n'est pas un point précis. `placeAsWaypoint` refuse tout ce qui n'est pas confirmé. Non audité. N'hérite pas du cycle 5 |
| `5bafb27f366c2f9781a5a2c29fde27311bb986c1` | Préférence de réseau. Sentier et chemin demandés pour la marche et le trail, routes non interdites. `RouteNetworkRank` ne substitue pas. `FootCorridor` ne crée pas d'itinéraire. JVM ciblée 40/40. Non audité. N'hérite pas du cycle 5. Ne crée pas de géométrie alternative |
| `5510c2d6feb788c1913c9ef9a18cc3592f6ddcfb` | Fidélité de position. `PositionFidelity` compare deux points déjà connus. Un rayon de 4 m n'explique pas 200 m. Aucune coordonnée inventée ni réécrite. JVM `PositionFidelityTest` 8/8. Non audité. N'hérite pas du cycle 5 |
| `1adc3c2aa96b3f04214f045880395d229e101b98` | Suivi sur parcours qui se recoupe. Un long détour ne fait plus sauter un tour. `coveredFraction` ignore l'avance non observée. Demi-tour cumulé signalé. JVM `TrackAlignmentTest` 12/12, `LiveGuidanceTest` 14/14, `DistanceExplainTest` 4/4. 210 km : 8 400 points, 162 ms. Non audité. N'hérite pas du cycle 5 |
| `15d8b15ecab08b74e5a512d438eb3be7996a05d4` | Demande IGN supportée. `prefer nature=sentier` est un HTTP 400. Marche et trail demandent `prefer importance=6`. Guillestre → Ceillac : voirie 11 656 m → 2 844 m, +419 m. La boucle Guillestre reste 8 434,3 m : pas d'autre chemin. Non audité. N'hérite pas du cycle 5. Ne déclare pas G46 clos |
| `847f90a2db771c81fbc4766bbe2a223704f00577` | Durée. 81 km et 4 588 m de D+ en course facile : plus de 29 160 s. Marche dense inchangée. Vélo et course sur route gardent leur repère, classe incertaine. `OutingFigures` distingue mesure, estimation, incertain et non calculable. Non audité. N'hérite pas du cycle 5 |
| `1921ccb25c0189a16f2b5e99250c13f16ce9fb8d` | Autres réponses déjà enregistrées, sans nouvelle coordonnée. Paris n'utilise pas les 2 330,6 s IGN. Vélo 210 km : 37 864 s incertains, D+ filtré 944 non repris. run52 0/3/4 et Tromsø sans altitude : dénivelé et durée de marche non calculables. SRTM dense : marche estimée, trail sans durée. JVM `RecordedOtherDataTest` 4/4. Non audité. N'hérite pas de `847f90a` |
| `c083cf70916658571d40fa4398ad7d60e846bb53` | Même code que `1921ccb`. Suite JVM rejouée sur cet arbre : 1 545 tests, 0 échec, 3 ignorés. Robolectric 48/48. Instrumentation compilée, non lancée. Non audité. N'hérite d'aucun verdict antérieur |
| `6b4558fb3452009b042eed250b8682d6d39f1955` | G47. Demande modifiable avec jeton : un calcul annulé ne remplace pas le parcours. Suivi distinct des mètres enregistrés. GPX relu non réalisé. JVM ciblée 4+5+5+15, 0 échec. Vélo 8 400 points en 211 ms. Non audité. N'hérite pas de L-GK-18 ni du cycle 5 |
| `34ef9bac97463df57afb0164596f0a2a3ae6a68e` | G48. Préparation hors ligne : tuiles lues, pas une emprise. Badge éteint si le tracé change, si le zoom dépasse l'archive, si le pack est périmé ou corrompu. Recalcul toujours réseau. JVM `OfflinePreparationTest` 11/11. Vélo 6 555 points, 210 354 m, 230 ms, 205 tuiles manquantes. Non audité. Ne remplace pas G47 |

Un descendant n'hérite pas du verdict de son ancêtre. Le commit documentaire posé sur `e1ab2ac` non plus. `5bafb27f366c2f9781a5a2c29fde27311bb986c1` non plus. `5510c2d6feb788c1913c9ef9a18cc3592f6ddcfb` non plus. `1adc3c2aa96b3f04214f045880395d229e101b98` non plus. `15d8b15ecab08b74e5a512d438eb3be7996a05d4` non plus. `847f90a2db771c81fbc4766bbe2a223704f00577` non plus. `1921ccb25c0189a16f2b5e99250c13f16ce9fb8d` non plus. `c083cf70916658571d40fa4398ad7d60e846bb53` non plus. `6b4558fb3452009b042eed250b8682d6d39f1955` non plus. `34ef9bac97463df57afb0164596f0a2a3ae6a68e` non plus.

## Fonctions disponibles

Héritées de `0a588e9`, non réécrites ici : recherche de lieux, parcours, GPX, hors ligne, guidage, tuiles, façade `OutdoorFacade`. Le détail est dans `docs/grok/CONTRACT-WORK-OUTDOOR.md`.

Ajoutées sur cette branche, paquet `com.programmesport.outing` :

- `CoursePlan` et `CourseFollow` : boucles explicites, suivi séparé du plan
- `ActivityRecorder` et `OutingStore` : enregistrement volontaire, journal sans purge automatique
- `GpxExchange` : échange GPX sans altitude inventée
- `FamilyLink` : lien vers calendrier et statistique, sans écrire dans ces familles

`OfflinePreparation` (`com.programmesport.offline`) évalue un parcours et les ressources déjà sur l'appareil. Ce n'est pas un second service de carte. Contrat : `docs/grok/G48-CURSOR.md`.

Contrats : `docs/grok/outing/CONTRACT.md`, `HANDOFF-MISTRAL.md`, `HANDOFF-CURSOR.md`.

Cette branche n'a pas d'écran. Les écrans R10 à R12 sont dans `paulhug/programme-sport`, pas ici.

## Tests réellement exécutés sur cette branche

| Test | Niveau | Résultat |
| --- | --- | --- |
| `OutingTest` | JVM, JDK 17 | 15/15, 0 échec |
| `HostileInputTest` | JVM, JDK 17 | 4/4, 0 échec |
| `StoreLockSymlinkTest` | JVM, sur `50c70cfc` | 2/2, 0 échec |
| `ArchiveAndLockQualifTest` | JVM, sur `50c70cfc` | 3/3, 0 échec |
| `LocationIntakeTest` | JVM, JDK 21.0.12.1, 12 octobre 2026 | 5/5, 0 échec. Pas un GPS |
| `compileDebugAndroidTestKotlin` | compilation de la sonde | réussie. Test instrumenté non lancé |
| `OfflineAntimeridianTest` | JVM, JDK 21.0.12.1, 12 octobre 2026, 16:39 UTC | 10/10, 0 échec. 20 000 points : 52,4 ms, 1 emprise. 400 franchissements : 9,5 ms, 2 emprises |
| `OfflineCoverageTest` | JVM, même passe | 5/5, 0 échec |
| `WorldFixturesTest` | JVM, même JDK, 16:42 UTC | 10/10, 0 échec. Taveuni : 2 emprises, 1,569 km² |
| `OfflineCorridorTest` | JVM, 16:47 UTC | 2/2, 0 échec. Vélo 210 km inchangé. Antiméridien : deux côtés, mise à jour stable |
| `OfflineCorridorUpdateTest` | JVM, 16:47 UTC | 1/1, 0 échec |
| `compileDebugUnitTestKotlin` (sonde) | compilation | réussie. `OutdoorProbeTest` non exécuté |
| `PlaceChainTest` | JVM, JDK 21.0.12.1, 12 octobre 2026, 17:29 UTC | 7/7, 0 échec. Fixture GeoNames 3 211 lieux : moyenne 1,82 ms/requête |
| `PlaceSearchTest` | JVM, même passe | 7/7, 0 échec. Un lac n'est plus confirmable sans aiguille |
| `WorldPlaceSearchTest` | JVM, même passe | 6/6, 0 échec |
| `PlaceSearchAdversarialTest` | JVM, même passe | 9/9, 0 échec |
| `GeoNamesIndexTest` | JVM, même passe | 8/8, 0 échec. Fixture 3 211 lieux, 506 957 octets |
| `OsmGeocodingTest` | JVM, même passe | 7/7, 0 échec |
| `OsmAddressPackTest` | JVM, même passe | 4/4, 0 échec |
| `MessagesContractTest` | JVM, même passe | 3/3, 0 échec |
| `CrossEngineChainTest` | JVM, même passe | 2/2, 0 échec |
| `MapLibreDataTest` | JVM, même passe | 2/2, 0 échec |
| `OutdoorFacadeContractTest` | JVM, même passe | 7/7, 0 échec. Contrat v9 |
| `RouteNetworkRankTest` | JVM, JDK 17.0.20.1, 12 octobre 2026, 18:19 UTC | 7/7, 0 échec. Ceillac : part 0,491 au lieu de 0,620 |
| `RouteMathTest` | JVM, même passe | 10/10, 0 échec |
| `RouteTerrainUnknownRecipeTest` | JVM, même passe | 1/1, 0 échec |
| `TravelModeTest` | JVM, même passe | 9/9, 0 échec. URL vélo inchangée |
| `FootCorridorTest` | JVM, même passe | 3/3, 0 échec. Ceillac `NO_OTHER_LINK`. Guillestre `IDENTICAL` |
| `MultisportPlannerTest` | JVM, même passe | 5/5, 0 échec. Trail sans corps enregistré : `UNREACHABLE` |
| `PositionFidelityTest` | JVM, JDK 17.0.20.1, 12 octobre 2026, 19:16 UTC | 8/8, 0 échec. Mercator < 1 cm. 0,0018° = 195–205 m, hors d'un rayon de 4 m |
| `TrackAlignmentTest` | JVM, JDK 17.0.20.1, 12 octobre 2026, 19:49 UTC | 12/12, 0 échec. Avant : retour à 5 256 m. 210 km : 8 400 points, 162 ms |
| `IgnFootPreferenceTest` | JVM, JDK 17.0.20.1, 12 octobre 2026, 21:05 UTC | 3/3. Ceillac 7 406,4 → 7 607,5 m. Guillestre → Ceillac 12 558,1 → 12 976,8 m |
| `RouteNetworkRankTest` | même JDK, 21:05 UTC | 7/7. L'URL trail ne contient plus `prefer` sur `nature` |
| `FootCorridorTest` | 21:06 UTC | 3/3. Le village de Ceillac reste sans autre lien dans l'extrait |
| `LiveGuidanceTest` | même passe | 14/14, 0 échec. 253 km, 36 275 positions, 6,3 µs/position. Moteur non modifié |
| `DistanceExplainTest` | même passe | 4/4, 0 échec |
| `OutdoorFacadeContractTest` | JVM, JDK 17.0.20.1, 12 octobre 2026, 19:49 UTC | 7/7, 0 échec |
| `GeoEdgeQualifTest` | même passe | 1/1, 0 échec |

Suite rejouée le 17 octobre 2026 sur l'arbre `c083cf70916658571d40fa4398ad7d60e846bb53`, code identique à `1921ccb`. Gradle 9.6.0, `--offline`, `--dependency-verification=strict`. Détail : `docs/evidence/grok-outdoor/CHECKPOINT-5-SUITE.md`.

| Suite | Runtime | Résultat |
| --- | --- | --- |
| `:domain-model:test` | JDK 17.0.20.1, XML 13:03:39Z | 96 tests, 9 classes, 0 échec |
| `:engine-core:test` | même JDK, XML jusqu'à 13:03:36Z | 1 093 tests, 124 classes, 0 échec. `RouteDurationTest` 9/9 à 13:03:34Z. `OutingFiguresTest` 5/5 à 13:03:27Z |
| `:content:test` | même JDK, 13:03:42Z | 3 tests, 0 échec |
| `:map-v2:test` | même JDK, 13:03:41Z | 36 tests, 0 échec. `PositionFidelityTest` 8/8 |
| `:route-safety-v2:test` | même JDK, 13:03:44Z | 8 tests, 0 échec |
| `:route-export-v2:test` | même JDK, 13:03:47Z | 15 tests, 0 échec |
| `:osm-topology-lab:test` | même JDK, XML 13:03:51Z à 13:09:22Z | 294 tests, 63 classes, 0 échec, 3 ignorés |
| `:outdoor-android-probe:testDebugUnitTest` | JDK 21.0.12.1, Robolectric, XML 13:10:35Z à 13:10:56Z | 48 tests, 12 classes, 0 échec. Ce n'est pas un appareil |
| `compileDebugAndroidTestKotlin` | même JDK 21, 17 octobre 2026 | compilation réussie. Test instrumenté non lancé |

Ignorés, par `assume`, pas par échec : `GeoNamesBench` et `GeoNamesRelevanceBench` (`~/data/geonames` absent, non téléchargé), `MapStyleTest` archive Andorre absente. Les trois autres cas de `MapStyleTest` passent. L'audit avait 4/4 sur `50c70cfc` avec l'archive. Ce n'est pas ce rejeu.

Non exécutés : instrumentation, émulateur, Galaxy. `/dev/kvm` est présent. Aucun binaire `emulator`, aucune image système, `adb devices` vide. Aucune image n'a été téléchargée.

Les totaux des cycles G1 à G16 ne sont pas ce résultat. Le résultat de ce HEAD est le tableau ci-dessus.

## Verdicts d'audit

- `50c70cfc` : Mistral Audit, cycle 5, fiche `handoff/audit/validations/L-GK-02.md`, PR documentaire #19 **fusionnée**. **PRÊT À INTÉGRER, sous conditions.** Ce mot est celui de l'audit, pour ce SHA seulement. MA4-01, MA4-03 et GEO-S-01 sont clos. L'audit a exécuté `MapStyleTest` 4/4 et `StoreLockSymlinkTest` 2/2.
- Condition encore ouverte sur ce verdict : le rouge de localisation instrumentée (0 position). Rejeu avec service de premier plan. JVM et Robolectric seulement. Pas d'émulateur, pas de Galaxy.
- `e13251bece83f581194561bd9e08662f4961be92` est un descendant. Il n'hérite pas de ce mot. Le commit documentaire `715d2cc1edf459b238c733d576a7c454c16447c6` non plus. Le lot antiméridien posé ensuite n'hérite pas davantage. Lire `git rev-parse HEAD`.
- `31be421` : cycle 4, ancêtre. Son verdict ne s'étend pas seul aux descendants ; le cycle 5 a nommé `50c70cfc`.
- `0a588e9` : la base n'est pas réécrite. Le verrou lien y était encore ouvert ; le correctif est `50c70cfc`.

## Obstacles encore ouverts

- **Localisation instrumentée.** Cause établie à partir des preuves du 12 octobre, sans nouvel émulateur : le fournisseur de test avait la position (`dumpsys`), l'application n'en a reçu aucune, la permission fine était accordée, et le processus n'avait ni activité ni service de premier plan. Le moteur n'a pas été alimenté. `GuidanceProbeTest` a réussi le même jour avec des positions synthétiques. Protocole : `docs/grok/LOCATION-VALIDATION-CURSOR.md`. Admission : `LocationIntake`. Ce n'est pas une navigation réelle validée.
- **Antiméridien.** `OfflineMapGeometry.area` refuse une emprise unique qui serait fausse ou mondiale. `areas` rend une emprise par côté, chacune ≤ 500 km². `MapBounds` n'est pas changé. Un manifeste reste une seule emprise : `OfflineCoverage` ne couvre pas les deux côtés avec un seul paquet. Contrat : `docs/grok/OFFLINE-ANTIMERIDIAN.md`. Pas de tuiles. Pas de téléphone.
- **Recherche puis étape.** Un plan d'eau ou un cours d'eau est une emprise approximative (`AREA`), plus un point précis. `OutdoorFacade.placeAsWaypoint` n'accepte qu'une phase `CONFIRMED`. Le centre de la carte et le premier résultat ne deviennent pas une étape. Contrat : `docs/grok/PLACE-TO-ROUTE.md`. Pas une navigation. Pas un index de toutes les adresses.
- **Préférence de réseau (G46-MAP-01, moteur).** `chemin_rural` ne changeait pas Guillestre (8 434,3 m identiques). La marche et le trail demandent maintenant nature sentier ou chemin, sans bannir les routes. La route empierrée ne compte plus comme sentier (Ceillac 0,620 → 0,491). Le village de Ceillac, dans l'extrait OSM, n'a pas d'autre raccord à pied une fois la route retirée. Aucune nouvelle réponse IGN. Pas une carte Galaxy. Cette préférence ne crée pas un autre tracé. Enquête : `docs/grok/G46-MAP-01-RESEAU.md`. Fiche : `docs/grok/G46-MAP-01-MISTRAL.md`. Raccord : `docs/grok/ROUTE-NETWORK-CURSOR.md`.
- **Fidélité de position (G46-MAP-02).** Un écart visuel d'environ 200 m avec un rayon Android d'environ 4 m n'est pas, à lui seul, une coordonnée fausse. Aller-retour Mercator < 1 cm. Axes inversés : plus de 1 000 km. Huit pixels au zoom 12 valent environ 200 m en tuile 256, et la moitié en tuile 512. Le cap et l'inclinaison ne déplacent pas l'ancre. Aucun point de terrain inventé. Enquête : `docs/grok/G46-MAP-02-POSITION.md`. Protocole Galaxy : `docs/grok/POSITION-CURSOR.md`. Le diagnostic Cursor déjà en place n'est pas réécrit.
- **Suivi sur parcours qui se recoupe.** Avant : retour de détour placé à 5 256 m sur un tour de 2 513 m, sans `SKIPPED`. Après : le passage quitté. L'aller-retour ne bascule plus sur la jambe retour (avant 4 159 m, moitié 2 224 m). La trace reçue n'est pas modifiée. `LiveGuidance` et `CourseFollow` inchangés. Raccord : `docs/grok/TRACK-FOLLOW-CURSOR.md`.
- **Durée.** Une course facile de 81 km et 4 588 m de D+ n'a plus 29 160 s. Course sur route et vélo gardent leur repère, classe incertaine. Les champs IGN et BRouter ne sont pas repris. Code `847f90a`. Preuve des autres réponses `1921ccb`. Raccord : `docs/grok/OUTING-FIGURES-CURSOR.md`. Fiche : L-GK-18, https://github.com/paulhug/programme-sport/pull/85. Non audité. Ce n'est pas une heure d'arrivée.
- **Itinéraire modifiable et cycle d'enregistrement (G47).** `ItineraryHold` refuse un résultat dont le jeton a été annulé ou dont les étapes ont changé. L'ancien trait n'est plus le parcours courant. `OutingCycle` sépare mètres enregistrés et progression. Une pause et un trou ne créent pas de corde. Un GPX relu n'est pas une activité. Raccord : `docs/grok/G47-CURSOR.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-6-G47.md`. Code `6b4558fb3452009b042eed250b8682d6d39f1955`. Non audité. N'hérite pas de L-GK-18.
- **Préparation hors connexion (G48).** `OfflinePreparation` dit si le tracé courant, les tuiles au zoom demandé, l'index de lieux, l'intégrité et le recalcul sont disponibles sans réseau. Le badge carte exige des tuiles lues, un tracé aligné et un pack valide. Une emprise, un fichier ou un zoom trop fin ne suffisent pas. Rien n'est téléchargé ni effacé. Le recalcul reste IGN ou BRouter. Raccord : `docs/grok/G48-CURSOR.md`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-7-G48.md`. Code `34ef9bac97463df57afb0164596f0a2a3ae6a68e`. Non audité. Ne remplace pas G47.
- **Routage montagne (suite G46).** `prefer nature=sentier` est refusé par IGN (HTTP 400). La marche et le trail demandent `importance` 6, contrainte supportée, sans interdire les routes. Guillestre → Ceillac change de tracé. La boucle Guillestre → Mont-Dauphin non : pas d'autre chemin dans BD TOPO. Enquête : `docs/grok/G46-MAP-01-SUITE.md`. G46 n'est pas clos. La suite du 17 octobre ne crée pas de sentier.
- **MA4-02.** Non mesuré.
- Pas de Galaxy. Pas de routage routier ni de TOP25 dans ce lot. Pas de navigation vocale.

## Dépendances

- **Mistral Audit** a nommé `50c70cfc` : prêt à intégrer sous conditions. Ce mot ne couvre pas les descendants, ni `847f90a`, ni `1921ccb`, ni `c083cf7`, ni le lot G47. La localisation instrumentée reste à rejouer. La fiche durée est L-GK-18.
- **Cursor** assemble `50c70cfc` seulement selon les conditions du cycle 5, et rejoue la sonde selon `docs/grok/LOCATION-VALIDATION-CURSOR.md`. Pour le hors ligne autour de ±180°, le raccord est `docs/grok/OFFLINE-ANTIMERIDIAN.md`. Pour la recherche, le raccord est `docs/grok/PLACE-TO-ROUTE.md` : une étape seulement après confirmation, jamais le centre de la carte. Pour le choix marche / trail / route, le raccord est `docs/grok/ROUTE-NETWORK-CURSOR.md` : `RouteNetworkRank`, jamais une substitution, jamais « sûr ». Il ne modifie pas cette branche. Les écrans R10 à R12 déjà assemblés viennent d'un autre SHA, `c25aff04`, pas de celui-ci. Les corrections visuelles `5720ba9` (L-GK-10) ne sont pas ce lot. L-GK-12 et L-GK-13 ne sont pas repris ici.
- **Claude** garde les textes, les couleurs et les gestes. Les écrans d'enregistrement, de suivi et d'import GPX listés dans `DESIGN-KIT-CHECK.md` n'existent pas dans ce dépôt.

## Prochaine action

Cursor raccorde d'abord G47 (`6b4558fb3452009b042eed250b8682d6d39f1955`, `docs/grok/G47-CURSOR.md`, `docs/evidence/grok-outdoor/CHECKPOINT-6-G47.md`). G48 (`34ef9bac97463df57afb0164596f0a2a3ae6a68e`, `docs/grok/G48-CURSOR.md`) ne remplace pas ce raccord : il dit ce qui manque hors ligne, il ne montre pas une carte Galaxy, il n'efface pas un pack, et il ne présente pas IGN ou BRouter comme un routage hors ligne. Mistral Audit qualifie encore le lot durée : code `847f90a2db771c81fbc4766bbe2a223704f00577`, autres réponses `1921ccb25c0189a16f2b5e99250c13f16ce9fb8d`, suite rejouée sur `c083cf70916658571d40fa4398ad7d60e846bb53`. Fiche L-GK-18. Ce n'est pas une clôture Outdoor, ni une carte Galaxy, ni un itinéraire sûr. Cursor lit aussi `docs/grok/OUTING-FIGURES-CURSOR.md` et n'affiche pas 29 160 s pour 81 km et 4 588 m de D+ en course facile. Il ne reprend pas la durée IGN ni le `total-time` BRouter. Il rejoue `EmulatorLocationCampaignTest` selon `docs/grok/LOCATION-VALIDATION-CURSOR.md` : la sonde instrumentée n'a pas été lancée ici. Pour le hors ligne déjà livré autour de ±180°, il suit `docs/grok/OFFLINE-ANTIMERIDIAN.md` sans fusionner ce SHA. Pour un lieu devenu étape, il suit `docs/grok/PLACE-TO-ROUTE.md`. Pour une variante marche ou trail, il suit `docs/grok/ROUTE-NETWORK-CURSOR.md` et ne présente pas l'ancien tracé Guillestre comme la réponse à la nouvelle URL. Pour un écart visuel d'environ 200 m, il suit `docs/grok/POSITION-CURSOR.md` : le diagnostic déjà sur sa branche, sans réécrire les coordonnées et sans traiter un rayon de 4 m comme une position vraie. Pour une trace sur un parcours qui se recoupe, il suit `docs/grok/TRACK-FOLLOW-CURSOR.md` : `alignTrack` seulement, sans second moteur et sans inventer un tour. Pour une marche ou un trail, il envoie l'URL actuelle de `RouteMath.routeUrl` (`importance` 6) et ne renvoie pas `prefer` sur `nature`. Il ne présente pas l'ancien plus court de Guillestre → Ceillac comme la réponse à cette URL. `docs/grok/G46-MAP-01-SUITE.md`. Ne pas réécrire `grok/outdoor-2027`. Ne pas lancer R13. Ne pas présenter un test JVM comme une carte validée sur téléphone, ni comme une navigation, ni comme un itinéraire sûr. Le mot du cycle 5 ne se recopie pas sur le descendant.

## Reprise

```text
git fetch origin grok/outdoor-finalisation-2027
git status
git rev-parse HEAD
```

Le HEAD courant peut être plus récent que le dernier SHA métier cité ci-dessus : vérifier `origin` avant d'agir. Ne pas effacer les fichiers locaux non suivis ni réécrire l'historique.
