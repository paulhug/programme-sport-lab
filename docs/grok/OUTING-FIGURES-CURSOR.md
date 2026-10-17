# Raccord Cursor — distance, dénivelé, durée

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Code `847f90a2db771c81fbc4766bbe2a223704f00577`. Ne pas modifier cette branche. Pas d'écran ici.

## Lire

Après `RouteDuration.apply`, appeler `OutingFigures.assess(route)`.

| Champ | Classe | Ce qu'il faut afficher |
| --- | --- | --- |
| `distance` | `MEASURED` | la somme des segments reçus. Les écarts entre tronçons ne sont pas dedans |
| `distance` | `UNCERTAIN` | le nombre, et la phrase : une corde longue n'est pas un chemin |
| `ascent` | `JUSTIFIED_ESTIMATE` | le D+ et « hystérésis 3 m, pas un levé » |
| `ascent` | `UNCERTAIN` | le nombre, jamais comme total certain. Profil absent, lacunaire ou espacé de plus de 250 m |
| `ascent` | `NOT_CALCULABLE` | rien. Ne pas écrire 0 |
| `duration` | `JUSTIFIED_ESTIMATE` | la règle de marche, avec ses exclusions (pauses, descente, terrain, météo, charge) |
| `duration` | `UNCERTAIN` | un repère, pas une heure d'arrivée. Course sur route et vélo sont ici : le relief n'est pas dans le nombre |
| `duration` | `NOT_CALCULABLE` | pas de durée. C'est le cas d'une course facile de 81 km et 4 588 m de D+ |

`durationEstimateSeconds` seul ne dit pas la classe. S'il est null, ne pas le remplacer par une allure personnelle.

Pour un `CoursePlan`, lire `PlanFigures.distance` et `PlanFigures.ascent`. Si `elevationPartial` est vrai, le D+ est `UNCERTAIN` : des altitudes manquent.

Les pentes restent `GradeSections`. Une lacune n'est ni plate ni raide. Ce lot ne change pas ce calcul.

## Seuils, à dire comme tels

- Montée : 1 min pour 10 m, le même terme que la marche. S'il atteint la moitié du temps de plat, la course hors mode route n'a plus de durée. Aucune allure de trail n'est inventée.
- Corde ou trou d'altitude de plus de 2 km : pas de durée de marche ni de course hors route. Les fixtures IGN de ce dépôt ont des sommets à moins de 80 m.
- Course `ROAD` et vélo : le nombre historique reste. La classe est `UNCERTAIN`.

## À ne pas faire

- Ne pas présenter `importance` 6 comme un sentier ouvert. Voir `docs/grok/G46-MAP-01-CLOTURE.md`.
- Ne pas redemander un sentier pour la boucle Guillestre → Mont-Dauphin : le service n'en a pas rendu.
- Ne pas additionner les durées de tronçons si l'une est absente. `RouteSegments.join` ne le fait plus.
- Ne pas inventer une pente, une vitesse, ni une géométrie entre deux étapes.
