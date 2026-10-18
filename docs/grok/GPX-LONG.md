# Raccord — longs itinéraires GPX

18 octobre 2026. Branche `grok/gpx-long-itineraires`. Code `96b19e682a1d72d366498f6c8321f33e27567ee5`. Parent `e379c81b06930a497d12fdc0135ce8e94c62d17e` (docs de la préparation de sortie, PR #23). Cette branche ne reprend pas G52 à G55 ni le parcours de préparation. Elle ne modifie pas les dépôts ni les branches de Codex, Claude, Work ou Grok Bot, y compris `grok/outdoor-android-2027` (PR #102).

Ce n'est pas un cycle G56. `CONTRACT_VERSION` reste 9. `OutdoorFacade.exportLong` est un ajout de la version 9 : il ne fait pas monter la constante. Pas de second GPS. Pas de second calculateur. Pas de second journal. Pas d'APK. Pas de permission nouvelle. Pas de fournisseur payant. Aucun corpus sous licence n'a été téléchargé.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-17-GPX-LONG.md`.

## Parcours fermé

Préparer un itinéraire long → l'exporter → le découper seulement quand une limite réelle de relecture est franchie → le réimporter sans inventer de point, d'heure, d'altitude ni de raccord droit → laisser une géométrie trop dense comme proposition mesurée, jamais comme remplacement silencieux. Un fichier GPX reste un fichier importé. Ce n'est pas une sortie effectuée.

## Ce que l'application Android a déjà

Dépôt `paulhug/programme-sport`, non modifié par ce travail. Grok Bot intègre G52–G55 dans la PR #102 (`OutdoorRecordingRuntime.accept` puis `OutdoorFollow.onFix`). Le produit a déjà la recherche de lieux IGN, `RouteVariantSearch` / `RouteNetworkRank`, les cartes hors ligne par sections (PR #95), `GpxImport`, `RecordedGpx` et les sessions multisports.

À ne pas remplacer : `OutdoorUse.Session`, `OutingStore`, `ActivityRecorder`, `RecordedGpx`, le journal chiffré, le GPS, le routeur, les cartes de la PR #95.

Pas commencé sur Android, et toujours du laboratoire : recherche de lieux internationale ou hors ligne, `OfflineCorridor` / `OfflinePreparation`, `GpxSalvage`, `GpxReceivedTimes`, la géométrie multisport du lab. `RouteComparison` et `ElevationQuality` restent du laboratoire.

`GpxImport` produit a les mêmes bornes que le lab : 4 Mo, 50 traces, 20 000 points. Un fichier trop gros est déjà refusé. Ce lot ne change pas ce parseur.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Itinéraire long, export puis réimport | `OutdoorFacade.exportLong` ou `GpxFormatAdapt.exchange` | appeler `exportMultisport` sur un segment de plus de 20 000 points : `writeParts` refuse encore, il faut alléger d'abord |
| Découpage sans perte | `losslessParts` quand aucun segment ne dépasse 20 000 points | retirer des points pour « faire tenir » un fichier qui se découpe |
| Allègement | `lightened` seulement si un segment dépasse 20 000 points | remplacer l'objet reçu ; `rejoinedFromLightened` est vrai seulement si la relecture vient de la proposition |
| Allègement impossible | `withinLimit` faux, note « Allègement insuffisant pour rester relisible : », code `GPX_LIGHTEN_SHORT` | présenter un fichier illisible comme la sortie à garder ; le plafond de 2 000 m est celui de l'algorithme, pas une limite d'appareil |
| Segment sans deux points | marqueur `programme-sport-sans-trace` dans `<metadata><desc>`, relu par `MultisportGpx.read` | écrire une `<trk>` vide : `GpxImport` refuse alors tout le fichier ; ne pas dessiner de droite |
| Relecture des parties | `GpxFormatAdapt.readParts` | assembler une partie manquante, dupliquée ou d'un autre lot |
| GPX prévu | `RouteExport` : « non réalisé », pas d'heure sur les `<trkpt>` | y mettre une activité ; l'export d'une sortie faite reste `RecordedGpx.write` |
| Heures reçues | `GpxReceivedTimes.read` puis `forRoute` | les garder si `OfflineCoverage.geometryKey` a changé |
| Fichier coupé | `OutdoorFacade.salvageGpx` | inventer la fin ; le sauvetage reconstruit un GPX minimal et **perd** les marqueurs multisport — ne pas le réécrire pour ça |
| Trou entre disciplines | `Multisport.analyse` | dessiner un raccord ; compter le trou deux fois |

`exchange` ne modifie pas l'itinéraire reçu. `GpxImport.parse` ne voit que les traces réellement écrites : un segment vide ne revient que par `MultisportGpx.read` (donc par `importMultisport` / `readParts` / `exchange`). Un marqueur tronqué ou dont l'indice ne tombe pas dans la liste complète n'ajoute rien (`GPX_OMITTED_MARKER_BAD`).

## Où brancher

À côté du journal, pas dedans.

- Export d'un itinéraire prévu : `exportLong`. Ne pas écrire le résultat dans `OutingStore`. `FileOnly`, `realizedActivity` faux.
- Export d'une sortie faite : `RecordedGpx.write`. Ne pas passer par `exportLong`.
- Suivi : ne pas ouvrir `OutdoorFollow` dans le démarrage de l'enregistrement (G55).
- Ne pas fusionner les deux `OutdoorUse` en écrasant la session Android.

## Limites mesurées, pas inventées

| Borne | Où | Ce qui a été vu |
| --- | --- | --- |
| 1 à 64 segments | `Itinerary` | 65 est refusé avant tout export. « Plus de 50 segments » est démontré à 64, le plafond du modèle. La transition la plus haute d'un itinéraire légal est T63. |
| 50 traces, 20 000 points, 4 Mo | `GpxImport` | Une trace de moins de 2 points refuse le fichier entier. Distance d'une trace : 1 m à 1 000 km. |
| Un segment > 20 000 points | `writeParts` | Refus explicite « alléger d'abord ». `exportLong` propose alors `simplify`, il ne découpe pas ce segment en silence. |
| 4 Mo avant 20 000 points | notre écrivain | Non atteint. Environ 60 octets par point. La plus grosse partie de la répétition ×4 fait 1 186 907 octets. Un fichier tiers plus gras peut encore toucher 4 Mo. Aucun découpage par octets n'a été ajouté. |
| Écart Douglas–Peucker | `simplify` | Recherche dichotomique, tolérance poussée jusqu'à 2 000 m. Si ce plafond ne passe pas sous 20 000 points, l'original est gardé. |
| 8 s sur 50 000 points colinéaires | le test | Garde de régression sur cette JVM. Pas une limite matérielle. |

Le motif `T(\\d{1,6})` et le motif de partie `(\\d{1,4})/(\\d{1,4});decalage=(\\d{1,6})` sont élargis. Avec le plafond de 64 segments, un débordement de deux chiffres n'est pas un défaut observé sur un itinéraire légal : c'est un durcissement latent. Le plafond du texte SAX passe à 16 384 seulement pour `gpx/metadata/desc` et `gpx/metadata/keywords`. Un texte tronqué n'applique pas le marqueur.

Les distances déclarées et les durées de transition ne sont toujours pas dans le GPX. Ce n'est pas nouveau.

`GpxSalvage` s'arrête à la première erreur XML, garde les points valides déjà lus, coupe sur un point rejeté, refuse DTD et entités. Il réécrit un GPX minimal : les marqueurs d'omission et les mots-clés de lot n'y sont pas. Documenté, pas réécrit.

## Scénarios exécutés

L'horloge du test n'est pas une heure de passage. Le décalage de 0,01° sur le premier sommet est un changement de clé déclaré, pas un déplacement mesuré. La coupure du GPX est une coupure déclarée du fichier exporté.

1. **Référence, pas une charge.** Boucle BRouter publique déjà dans le dépôt : `engine-core/src/test/resources/brouter-public-long-loop.json`, origine `GeoPoint(48.8674, 2.3637)`, `RunMode.ROAD`, `TravelMode.BIKE`, 20 km/h, demande 200 000 m. Mesuré : 6 555 points, `route.distanceM` = 210 354 m. La somme `RouteMath` des mêmes points est environ 209 985 m. Les deux chiffres ne sont pas réconciliés. Le réimport compare `knownLengthM` à la somme recalculée, à 1 m près. GPX brut 395 632 octets, relisible, 128 ms, aucun allègement. `RouteExport` contient « non réalisé » et aucune `<time>` après `<trk>`. Une seule heure injectée : `PARTIAL`, et `forRoute` devient null si le premier sommet d'un tronçon gagne 0,01° en latitude. Fichier coupé après un cinquième des `</trkpt>` plus un `<trkpt` cassé : `Salvaged`, entre 2 points et le total. DTD avec entité : `Unrecoverable`.

2. **Volume, même géométrie répétée.** Quatre copies de cette boucle : 26 220 points, brut 1 582 261 octets, fichier unique non relisible, 2 parties sans perte, plus grosse partie 1 186 907 octets, pas d'allègement, 513 ms. Le réimport a le même nombre de points et les transitions au dernier point de la boucle, à 0,05 m. `MultisportPropertyTest`, sur le même arbre, répète cinq fois : 32 775 points, 1 931 Ko, 181 ms, tas +35 Mo, refus « Maximum 20 000 points ». Ce n'est pas une cinquième sortie mesurée.

3. **64 segments, charge synthétique.** Latitudes 59 + i×0,002, longitude 18, source « synthétique de charge, pas un parcours réel ». L'index 10 n'a pas de point. Brut 14 759 octets, 63 traces écrites, non relisible (plafond 50 traces), 2 parties, 41 ms. Le segment vide revient, `GeometryOrigin.NONE`, et les 63 transitions restent à moins de 0,05 m. Partie seule, partie dupliquée, partie d'un autre lot : rien n'est assemblé. 65 segments : refus « 1 à 64 segments ».

4. **Trou sur la géométrie réelle.** 80 premiers points de la boucle en vélo, nage sans tracé, 80 points à partir du milieu en course avec altitudes retirées pour le cas (coordonnées réelles, altitudes absentes). Une seule lacune `GAP_INCOMPLETE` de plus de 1 000 m. Aucun pas d'au moins 2 km dans les deux traces écrites. La seconde trace n'a pas de `<ele>`. Transition connue au dernier point du vélo. Transition inconnue : position null. Marqueur réécrit vers l'indice 9 : deux traces gardées, `GPX_OMITTED_MARKER_BAD`, aucun segment ajouté.

5. **Allègement, charge synthétique.** 25 000 points sur une droite plan avec altitude sinus : 25 000 → 18 161, écart plan environ 6×10⁻⁹ m, écart vertical environ 1,2×10⁻⁴ m, 2 443 ms. L'objet d'origine a encore 25 000 points. `rejoinedFromLightened` est vrai. Ce n'est pas une coupe destructive à 5 m. Le test déjà là de `GpxFormatAdapt` continue d'exiger moins de 5 m sur sa propre sinusoïde.

6. **Coût linéaire, charge synthétique.** 50 000 points colinéaires : 50 000 → 2, écart quasi nul, 431 ms, sous la garde de 8 s. L'écart plan et l'écart vertical parcourent la sous-suite conservée. L'ancienne distance à toute la polyligne n'est plus le chemin normal. Aucun temps « avant » n'a été mesuré sur cette machine : ne pas en inventer un.

## Défauts corrigés

- Un segment sans deux points n'était pas écrit. Au réimport, les transitions suivantes changeaient d'indice. Le marqueur remet le trou à sa place, sans coordonnée.
- `simplify` pouvait annoncer un écart après un parcours quadratique, et une réduction qui ne passait pas sous 20 000 points n'était pas distinguée d'une proposition relisible. `withinLimit` est faux dans ce cas, l'original reste, la note le dit.
- `OutdoorPipeline` ne préfixe plus « Export proposé en version allégée » quand la note dit déjà que l'allègement est insuffisant.

## Hors de ce lot

Recherche de lieux, pesée, cartes, guidage, roadbook, annonces, journal Android, PR #102, PR #95, branches Codex / Claude / Mistral / Work. Aucune fusion. Aucune APK.
