# G46-MAP-02 — précision annoncée et fidélité de position

Le SHA métier de `PositionFidelity` est nommé dans `HANDOFF.md`. Il n'hérite pas du cycle 5, ni de `5bafb27`.
Ce lot ne crée pas de géométrie d'itinéraire. Il ne reprend pas la préférence de réseau (`5bafb27`) : cette préférence ne fabrique pas un autre tracé.
Aucune position de téléphone, ni aucun point de terrain, n'est inventée. La latitude 44,660355 utilisée dans les tests est celle d'une réponse IGN déjà enregistrée.

## Ce que la recette ne démontre pas

Un écart visuel d'environ 200 m, avec un rayon Android d'environ 4 m, ne prouve pas que les coordonnées GPS sont fausses. Le rayon est une incertitude fournie par le système. Il n'est pas une exactitude réelle, et il ne dit pas où le symbole est dessiné.

## Déjà acquis sur la branche Cursor, non refait

Lu sur `cursor/android-convergence-2027` à `6c8f2c0be213986ae7874e54a2fa078c9313a680`. Aucune modification de cette branche.

- `OutdoorPositionDiagnostic` sépare le fix Android, le point transmis au renderer, la caméra, l'aller-retour écran, et une référence saisie par la personne. Le texte dit que l'aller-retour ne contrôle pas le fond ni le GPU.
- `OutdoorPositionDiagnosticTest` construit déjà un écart d'environ 200 m (`+0,0018°` de latitude, 195–205 m) avec un rayon de 4 m, et affirme que ce rayon ne remplace pas l'écart mesuré.
- Le point vivant MapLibre est un cercle GeoJSON `[longitude, latitude]` centré sur le point. `icon-anchor: left` concerne les étiquettes, pas ce cercle.
- `LatLng` est `(latitude, longitude)`. L'ordre GeoJSON est l'inverse, les deux sont cohérents.
- Une position périmée passe au statut `STALE` et le fix affiché est retiré (`OutdoorLocationController`).
- L'inclinaison au doigt est désactivée. Le suivi de caméra copie le fix. Une carte libre peut être loin du point.

## Hypothèses éliminées ici, par le calcul

`PositionFidelity` (`map-v2`) réutilise `CameraPlanner` et `RouteIndex.haversine`. Il ne lit pas de capteur.

| Hypothèse | Résultat sur des points synthétiques ou déjà enregistrés |
| --- | --- |
| Aller-retour Web Mercator faux d'environ 200 m | Résidu < 1 cm à la latitude enregistrée, à l'équateur, et près de ±180° |
| Latitude et longitude inversées | Écart de plus de 1 000 km, pas 200 m. Cas `AXES_SWAPPED` |
| Le rayon de 4 m « contient » 200 m | `+0,0018°` de latitude = 195–205 m. Cas `OUTSIDE_REPORTED_RADIUS` |
| Les coordonnées différent alors que seul le dessin est décalé | Si les deux points sont égaux : `SAME_COORDINATES`. L'écart visuel n'est pas dans les nombres |
| Le cap ou l'inclinaison déplace l'ancre géographique | `CameraState` change `bearing` et `pitch` sans changer `center` |
| Une feuille basse déplace le fix | `CameraPlanner.fit` déplace le centre de caméra. Le fix comparé à lui-même reste identique |
| Tuile 256 et tuile 512 sont le même zoom | 8 px au zoom 12, latitude enregistrée : environ 200 m en tuile 256, la moitié en tuile 512. Au zoom 16, les mêmes 8 px font moins de 20 m |

Un écart qui reste ~200 m à tous les zooms n'est pas un décalage de quelques pixels. Un écart qui suit `1/2^zoom` est un décalage d'écran, pas un datum.

## Correction de code

Aucune coordonnée n'est réécrite. Le seul ajout est le classeur `PositionFidelity.classify` et ses contre-tests. `Kind` ne substitue pas un point. Un point invalide reste invalide.

## Non démontré

La recette Galaxy n'est pas rejouée. Aucun fond IGN ou OSM n'a été comparé à un lieu physique. Le calage des tuiles, le symbole GPU et le fournisseur GNSS restent à mesurer sur l'appareil, selon `docs/grok/POSITION-CURSOR.md`.
