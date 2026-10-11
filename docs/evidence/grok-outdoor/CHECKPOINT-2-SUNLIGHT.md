# Checkpoint 2 — SunlightWindows : lever/coucher astronomiques et « partez avant HH:MM » (Grok Outdoor 2027)

Date : 11 octobre 2026 · Branche : `grok/outdoor-2027`.

## Livrable

`engine-core/src/main/kotlin/com/programmesport/SunlightWindows.kt` — moteur **pur** (aucun
réseau, aucune horloge interne, aucune permission) exigé par le contrat OUTDOOR-2027 §7
« Avant de partir » : *« coucher du soleil astronomique calculé sur le téléphone au point de
départ, “partez avant 16:16 pour finir de jour” ; sortie de nuit dite »*. Le laboratoire n'en
disposait pas (aucun calcul solaire dans les six modules).

## API (UTC pure — Work affiche dans le fuseau du téléphone)

| Fonction | Rôle |
| --- | --- |
| `elevationDeg(lat, lon, utcMillis)` | élévation solaire apparente (Meeus ch. 22/25, mêmes séries que suncalc.js BSD-2) |
| `solarNoonUtcMillis(lat, lon, utcMillis)` | transit du jour solaire contenant l'instant (itération angle horaire nul, Meeus 15.2) |
| `dayWindow(lat, lon, utcMillis)` | journée solaire locale : lever (dernier passage montant avant le transit) et coucher (premier descendant après) ; jour polaire / nuit polaire dits, jamais inventés |
| `plan(lat, lon, departUtcMillis, durationSeconds?)` | plan de lumière du départ : finit de jour (astronomique) ou de nuit, `latestDepartureUtcMillis` (dernier départ qui finit au coucher, même déjà passé), départ de nuit dit ; **sans durée estimée, rien n'est conclu** (« Durée non estimée ») |

## Vérité (contrat respecté)

- « Finir de jour » est **astronomique** : météo, neige, visibilité non modélisées, dit dans la note.
- Sans durée, aucune conclusion sur l'arrivée. Durée invalide : refus.
- Jour polaire/nuit polaire : dits, aucun événement inventé.
- Les instants sont en UTC ; le jour solaire local peut traverser minuit UTC (antiméridien) :
  lever et coucher restent les bons instants du jour local demandé.

## Validation croisée

Valeurs attendues produites par **suncalc.js** (implémentation Meeus validée, BSD-2, exécutée
en Node dans la session) — la même origine que MAP-V2 pour l'évaluation MapLibre. 9 tests
(`SunlightWindowsTest`) : Paris solstices (03:46/19:57 et 07:41/15:56 UTC), équateur équinoxe,
Guillestre (point de départ du trek public réel, 04:02/19:16 UTC), antiméridien Fidji (lever
traverse minuit UTC), jour/nuit polaires (Svalbard), plan « partez avant » + fin de nuit +
départ de nuit + durée inconnue, déterminisme, latitude invalide refusée. Tolérance ±4 min
(exigence du contrat ; écart mesuré < 1 min).

**Aucune prétention Android/Galaxy** : banc JVM de développement.

## Défauts trouvés et corrigés pendant le développement (traçabilité)

1. Le jour de l'année ne se calcule pas en jours cumulés depuis 1970 (dérive bissextile de la
   déclinaison) — résolu en travaillant en jours juliens J2000 comme suncalc.
2. Signe du temps sidéral local : la longitude Est **s'ajoute** (un test à l'équateur, où elle
   ne se voit pas, avait laissé passer un bug de 2×lon).
3. Sélection du transit : l'arrondi Kotlin `kotlin.math.round` est **bancair** (half-even),
   la sélection du jour solaire exige un arrondi arithmétique (half-up) — résolu par
   `floor(x + 0,5)` comme suncalc, et par l'ancre `solarDayTransit` exacte (le transit le plus
   proche de l'instant), pas une ancre « jour civil UTC » qui échoue à l'antiméridien.

## Limites connues

- Précision intrinsèque du modèle Meeus tronqué : de l'ordre de la minute (suffisant pour le
  contrat ±4 min) ; pas une éphéméride.
- L'élévation du point de départ ne tient pas compte de l'ombre du relief (horizon montagne) :
  le coucher astronomique peut être plus tôt en fond de vallée — à dire dans l'UI (relais Claude).
- `plan` suppose une durée estimée déjà validée par `RouteDuration` (durée « indicative ») ;
  c'est la même prudence que le contrat : une durée inconnue ne conclut rien.

## Portage Work

Fichier unique, aucune dépendance nouvelle, `java.time` seul. Raccord proposé : dans le panneau
« Avant de partir » (OUTDOOR-2027 §7), appeler `SunlightWindows.plan(origin.lat, origin.lon,
departUtc, route.durationEstimateSeconds)` hors fil principal, afficher
`latestDepartureUtcMillis` en heure locale du téléphone (« partez avant 16:16 pour finir de
jour ») et la note du plan. Décision du libellé : Claude. Fuseau : `java.time` du téléphone.
