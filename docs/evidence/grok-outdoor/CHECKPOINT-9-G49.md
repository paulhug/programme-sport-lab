# CHECKPOINT 9 — G49, surface lisible par Work

17 octobre 2026. Branche `grok/g49-chaine-portable`. Dépôt `paulhug/programme-sport-lab`.

Code : `fedf3ae7c0e6829b8ddfecf8a31e69c3900f35ba`. Parent : `e4cfd3ec25b1019f88250d6a691c4c00af0fcba4`. La branche `grok/outdoor-finalisation-2027` reste `d5c3f0d3b2730ddcbe3687cb676b8de731df9ba5`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G47 `6b4558fb3452009b042eed250b8682d6d39f1955` ni G48 `34ef9bac97463df57afb0164596f0a2a3ae6a68e`.

## Mission

Rendre G47/G48 appelables sans second moteur : plan, activité mesurée, GPX, diagnostic de tuiles. Pas d'APK. Pas la Preview 0.48.

## Produit

- `OutdoorUse.plan` lit `OutingFigures`. Il ne pose une durée que si le tracé en a déjà une. Si `ascentM` manque et que chaque tronçon a un profil complet, il reprend `RouteMath.ascent`. Sinon le dénivelé reste non calculé.
- `OutdoorUse.Session` enregistre via `ActivityRecorder`. `plannedM` reste à côté de `recordedM`. Les marques `START`/`PAUSE`/`RESUME`/`STOP` sont écrites. Un arrêt en pause n'invente pas de `RESUME`.
- `OutdoorUse.intake` / `export` sont `GpxExchange`. Un fichier n'est pas une activité.
- `OutdoorUse.offline` est `OfflinePreparation.assess`. Aucun téléchargement, aucune suppression.
- `OutdoorUse.modes` rapporte `RouteMath.footConstraints`. Pas de `prefer` sur `nature`.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutdoorUseTest.kt`
- `outdoor-android-probe/src/sharedTest/kotlin/com/programmesport/probe/OutdoorUseProbeTest.kt`
- `docs/grok/G49-WORK.md`

## Tests exécutés

Gradle 9.6.0 `/tmp/gradle-dl/gradle-9.6.0/bin/gradle`, JDK 17.0.20.1, `--offline --dependency-verification=strict`. Sonde : `ANDROID_HOME=/opt/android-sdk`.

| Commande | Résultat | XML |
| --- | --- | --- |
| `:osm-topology-lab:test --tests com.programmesport.outing.OutdoorUseTest` | 6/6, 0 échec | `2026-10-17T20:49:45.769Z` |
| `:outdoor-android-probe:testDebugUnitTest --tests com.programmesport.probe.OutdoorUseProbeTest` | 1/1, 0 échec, Robolectric SDK simulé 34, 4,594 s | `2026-10-17T20:50:00.322Z` |

Les 6 tests JVM couvrent : fiche 81 km / 4 588 m (course facile sans durée, marche 100 428 s incertaine, route 29 160 s incertaine) ; session randonnée avec 15 000 m prévus non recopiés, saut, pause, reprise, `loadRecording.elapsedMs` à 0 et `recover` à 102 000 ms ; boucle répétée 3 fois et aller-retour sans copie de géométrie ; run52 fixture 7 956 m, durée indisponible, D+ égal à la somme `RouteMath.ascent` des deux tronçons ; vélo fixture > 200 km, durée `UNCERTAIN` ; GPX vide, DTD, latitude absente, point invalide, point sans altitude non complétée ; tuiles Monaco absentes, lues sur le trait court de la fixture, absentes ou partielles hors emprise, fichier corrompu conservé (`UNUSABLE` / `CORRUPT`). Ce ne sont pas des promesses hors de ces fixtures.

La sonde relit le run52, le vélo, une session courte, un GPX vide et l'absence de tuiles. Libellé écrit dans l'XML : `Robolectric/JVM hôte (SDK simulé 34)`. `OutdoorUse.plan` du vélo déjà parsé : 5,0 ms. Ce n'est pas un téléphone.

## Tests non exécutés

Suite complète du labo, autres tests Robolectric, instrumentation, émulateur, Galaxy, MapLibre, GPS physique. Aucune de ces absences n'est une validation.

## Risques

Le badge carte n'est vrai que pour la fixture Monaco installée et alignée. Un tracé ailleurs reste non prêt même si le fichier est présent. Le D+ du run52 est l'hystérésis du profil RGE déjà fourni, pas un levé nouveau.

## Prêt pour Work

Oui pour le raccord décrit dans `docs/grok/G49-WORK.md`, sur cette branche seulement. Bloqué pour toute APK et pour la Preview 0.48.

## Suite

Work branche l'écran. Claude décide l'affichage. Ne pas montrer les mètres prévus comme mètres parcourus.
