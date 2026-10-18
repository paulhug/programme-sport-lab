# CHECKPOINT 11 — G51, variantes authentiques

18 octobre 2026. Branche `grok/g51-variantes-authentiques`. Dépôt `paulhug/programme-sport-lab`.

Parent : `15991d4e549403650baf6c1a1986e79d883cc64c` (G50). Code : `35b5ce962cfd44546bc757121f704a6254106b81`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G50, ni G47 `6b4558fb3452009b042eed250b8682d6d39f1955`, ni G48 `34ef9bac97463df57afb0164596f0a2a3ae6a68e`, ni G49 `fedf3ae7c0e6829b8ddfecf8a31e69c3900f35ba`.

## Mission

Quand le fournisseur peut réellement répondre à deux demandes documentées, demander la géométrie ordinaire puis `prefer importance=6`, garder les corps reçus, écarter doublons et réponses hors demande, et laisser G50 classer. Ne pas inventer de paramètre. Ne pas tracer de sentier entre les étapes.

## Produit

- `RouteVariantSearch` prépare au plus deux URL, dit quand s'arrêter, et lit les corps.
- `OutdoorUse.variantPlan`, `variantNext`, `variantRead` sont le raccord. `OutdoorFacade` reste en version 9.
- `RouteMath.routeUrl` accepte un jeu de contraintes explicite. L'appel sans cet argument ne change pas.
- `RouteMath.parseRoute` distingue une demande ordinaire d'une préférence importance 6. L'appel sans cet argument ne change pas.
- `RouteNetworkRank` n'est pas réécrit.

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/RouteVariantSearch.kt`
- `engine-core/src/main/kotlin/com/programmesport/RouteMath.kt`
- `engine-core/src/test/kotlin/com/programmesport/RouteVariantSearchTest.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/RecordedVariantSearchTest.kt`
- `docs/grok/G51-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict --no-daemon`, 18 octobre 2026, 11:57 UTC.

| Classe | Résultat | XML |
| --- | --- | --- |
| `RouteVariantSearchTest` | 6/6, 0 échec | `2026-10-18T11:57:14.998Z` |
| `RouteNetworkRankTest` | 10/10, 0 échec | `2026-10-18T11:57:15.199Z` |
| `RecordedVariantSearchTest` | 2/2, 0 échec | `2026-10-18T11:57:29.540Z` |
| `OutdoorUseTest` | 7/7, 0 échec | `2026-10-18T11:57:28.938Z` |
| `IgnFootPreferenceTest` | 3/3, 0 échec | `2026-10-18T11:57:29.740Z` |
| `FootCorridorTest` | 3/3, 0 échec | `2026-10-18T11:57:29.665Z` |

Guillestre → Ceillac et l'aller de Ceillac sont les fichiers déjà versionnés. La boucle Guillestre → Mont-Dauphin rejoue deux fois le même corps enregistré, parce que la réponse importance 6 du 12/10/2026 n'a pas été dupliquée. `RouteVariantSearchTest` annonce un jeu synthétique.

## Tests non exécutés

Suite complète du labo, Robolectric, instrumentation, émulateur, Galaxy, MapLibre, nouvel appel IGN ou BRouter. `RouteMathTest` a été vert sur l'arbre précédant le correctif d'arrêt (26 tests, un seul échec alors dans `RouteVariantSearchTest`, corrigé avant le passage ci-dessus). Aucune de ces absences n'est une validation.

## Risques

Deux sondes par corridor court doublent le trafic piéton de la marche et du trail. Un trek de plus de quatre tronçons, s'il reste découpé, ne compare pas l'importance 6 à la demande ordinaire. `mountainTrailTitleAllowed` vrai ne veut pas dire sentier continu : Guillestre → Ceillac garde 2 844,3 m de voirie.

## Prêt pour Work

Oui pour le raccord `docs/grok/G51-WORK.md`, sur cette branche seulement. Bloqué pour toute APK et pour la Preview 0.48.
