# Contrat géographique candidat — itinéraire multisport (pour Mistral, Work, Claude)

Code : `osm-topology-lab/src/main/kotlin/com/programmesport/multisport/` (`Multisport.kt`, `MultisportGpx.kt`).
**Modèle de travail du labo, PAS le modèle persistant** : la persistance, la migration et l'UI appartiennent à Work/Claude.
Mistral (sport/entraînement) consomme ces données sans que Grok décide d'allures, de charges ou de durées.

## Structure
- `Itinerary(id, name, segments[1..64], transitions[n-1])` : ordre = ordre de course ; une transition entre chaque paire.
- `Segment(id, discipline, geometry: tronçons, origin, source, customLabel, declaredDistanceM, constraints)`
  - `Discipline` : `SWIM_OPEN_WATER`, `BIKE`, `RUN`, `WALK`, `PADDLE`, `CUSTOM` (libellé libre).
  - `GeometryOrigin` : `ROUTED`, `IMPORTED`, `MANUAL`, `NONE`. Géométrie vide = **inconnue**.
- `Transition(id, location?, userDurationS?, note?)` : libellé **T1..Tn positionnel** calculé à l'analyse ; identifiant stable.
- Formats : triathlon sprint/olympique, IRONMAN 70.3, IRONMAN (distances **annoncées** de référence), nage-vélo-course,
  duathlon, course-vélo, course-nage-course, swimrun (n manches alternées), personnalisé. Aucune distance annoncée inventée
  pour duathlon/swimrun/personnalisé.

## Règles garanties par les tests (`MultisportTest`, 8 tests ; banc Android `MultisportPlaceProbeTest`)
1. **Jamais de ligne droite** entre segments séparés ni entre tronçons : `GAP_INCOMPLETE` / `INTERNAL_GAP` avec la distance,
   tolérance 50 m ; l'export GPX ne contient aucune jonction ajoutée.
2. **Nage en eau libre / pagaie jamais routées** : `replaceGeometry(..., ROUTED)` refusé ; une donnée ROUTED existante →
   `SWIM_ROUTED_REFUSED` (bloquant). Toujours `NO_WATER_SAFETY_GUARANTEE`. Pas de dénivelé pour l'eau.
3. **Aucune durée de transition inventée** : seule `userDurationS` ; total `null` si une seule manque.
4. Relief par segment terrestre si toutes les altitudes sont présentes, sinon `RELIEF_UNKNOWN`.
5. Distance annoncée ≠ mesurée (> max(100 m, 5 %)) → `DECLARED_DISTANCE_DIFFERS` (information, pas correction).
6. **Fraîcheur par segment** : `stale(before, after)` = segments dont la géométrie, la position ou une transition adjacente a
   changé ; `fingerprint` SHA-256 de l'ensemble. Déplacer T2 ne périme que les segments 2 et 3.
7. Réutilisation : `toRoute(segment)` → `RunningRoute` (mode issu de la discipline) pour RouteProfile/GradeSections/
   OutdoorPipeline/OfflineCoverage ; `offlinePlan` = `OfflineCorridor` par segment (eau comprise).

## Import / export — ce que les formats tiennent réellement
| Information | GPX 1.1 | Remarque |
|---|---|---|
| Discipline | `<trk><type>` (standard, **texte libre**) | valeurs écrites : `swimming`, `cycling`, `running`, `hiking`, `paddling`, libellé libre ; relu aussi `trail_running`/`walking` (route-export-v2) |
| Ordre des segments | ordre des `<trk>` | |
| Transitions | `<wpt><name>T1</name><type>transition</type>` | seulement si l'emplacement est connu |
| Durée de transition | **non représentable** | jamais exportée ni recréée (avis affiché) |
| Segment sans tracé | **non représentable** | omis + avis ; relecture ⇒ moins de segments, signalé |
| Distances annoncées, contraintes | non | à porter par le modèle Work |
D'autres applications ignorent `<type>` : à l'import d'un GPX quelconque, la discipline est `CUSTOM` « à choisir »
(`disciplineFromFile=false`), rien n'est deviné. TCX (`MultiSportSession`) et FIT (sessions multisport) existent mais
exigent des horodatages / un SDK : non traités (voir `FEASIBILITY-TCX-FIT.md`).

## Données à afficher (Claude)
`Report.segments[]` (position, discipline, libellé, longueur, D+/D-, pertinence du relief, distance annoncée, sources,
contraintes), `transitions[]` (T1.., entre quels segments, emplacement, durée fournie, écarts avant/après), `findings[]`
(nature, segment/transition, distance, phrase FR), `knownLengthM`, `complete`, `closedLoop`, `blocking`.
Messages : lacune « non relié » ; eau « tracé indicatif, aucune garantie de sécurité ».

## Pour Work
Persistance (modèle, migration), tracé manuel sur MapLibre pour l'eau, calcul par segment via RouteController
(jamais pour l'eau), stockage des durées fournies.
