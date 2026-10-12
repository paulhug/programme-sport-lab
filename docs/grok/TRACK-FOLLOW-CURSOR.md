# Raccord Cursor — suivi d'une trace sur un parcours qui se recoupe

12 octobre 2026. Branche labo `grok/outdoor-finalisation-2027`, code `1adc3c2aa96b3f04214f045880395d229e101b98`. Ne pas modifier cette branche. Ne pas créer un second moteur.

## Quelle fonction

`OutdoorFacade.alignTrack(planned, observed, receivedTimes = null)` délègue à `TrackAlignment.align`. Même signature. `CONTRACT_VERSION` reste 9.

`LiveGuidance` et `CourseFollow` ne sont pas ce correctif. `LiveGuidance` borne déjà l'avance par la vitesse et le temps, et reprend le passage le plus proche de la dernière position. `CourseFollow` compte les répétitions sur une seule géométrie : ce n'est pas une polyligne de tours copiés. Ne pas les remplacer par `alignTrack`, ni l'inverse.

## Ce que les sorties veulent dire

La trace observée n'est pas réécrite.

| Mesure | Où | Ce que ce n'est pas |
| --- | --- | --- |
| Distance parcourue | longueur 2D de la trace reçue (`DistanceExplain.observed2dM`) | la distance alignée |
| Distance alignée | `alongM` de chaque point, `null` si hors tolérance | un passage inventé |
| Portion inconnue | `OFF_ROUTE`, ou `SIGNAL_GAP` s'il n'y a aucun point entre deux rattachements et que les heures reçues sautent d'au moins 60 s | un raccourci |
| Portion planifiée non suivie | `SKIPPED` | une distance à ajouter à la couverture |
| Progression certaine | `coveredFraction` × `plannedLengthM` | un tour non observé, une avance pendant un hors-itinéraire |

`times = null` laisse le résultat sans `SIGNAL_GAP`. Ne pas fabriquer d'heures pour obtenir ce cas.

## Avant / après, cas synthétiques

Circuit de 2 513 m répété trois fois, départ vers 200 m, long détour, retour au même lieu :

- avant : rattachement à 5 256 m (3e tour), sans `SKIPPED` ;
- après : rattachement sur le 1er tour, portion hors itinéraire explicite, la fin de trace atteint encore le 3e tour observé.

Aller-retour, moitié 2 224 m, même schéma : avant 4 159 m (jambe retour), après la jambe aller.

Un demi-tour échantillonné tous les 10 m n'émettait pas `BACKTRACK` (chaque pas < 30 m). Il l'émet après 40 m de recul cumulé.

## Perf, JVM, 12 octobre 2026

- Alignement, boucle vélo BRouter 210 km, 8 400 points, bruit 8 m : 162 ms, couverture 1,000, aucun `SKIPPED` ni `OFF_ROUTE`.
- Guidage, 253 km, 36 275 positions : 6,3 µs/position. Inchangé par ce lot.

## À ne pas faire

Ne pas appeler `RouteIndex.locate` sans continuité : au 3e tour il se trompe sur plus de 90 % des points. Ne pas prendre `coveredFraction` pour un nombre de tours si la géométrie contient déjà les tours. Ne pas combler un trou par une ligne droite.
