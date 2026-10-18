# Raccord — chaîne Outdoor déjà tenue

18 octobre 2026. Branche `grok/g55-chaine-outdoor`. Code `75a1eb37b8032c044db966cd24b950c5d2c8ac8d`. Parent `a03e62d5bb04054580f9790a4f2f6f0029dd4d64` (docs G54). Cette branche ne reprend pas G47 à G54. Elle ne modifie pas les dépôts ni les branches de Codex, Claude, Work ou Grok Bot.

`CONTRACT_VERSION` reste 9. `OutdoorFacade.openFollow` est un ajout. Pas de second GPS. Pas de second calculateur. Pas de second journal. Pas d'APK. Pas de permission nouvelle.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-15-G55.md`.

## Ce que l'application Android a déjà

Dépôt `paulhug/programme-sport`, lecture seule pour ce travail. Le port produit `engine-core/.../outing/OutdoorUse.kt` tient déjà :

- `plan`, `modes`, `ground`, `network`, `variantPlan`, `variantNext`, `variantRead` ;
- `Session` avec `summary()`, et `Session.restore(saved, marks, plannedM, journal)` ;
- le journal chiffré `OutingStore` et `OutdoorRecordingRuntime` (`app-ui/.../OutdoorRecordingRuntime.kt`).

`OutingMark` Android est `(kind, timeMs, afterSamples)`. Le genre `INTERRUPT` existe. `ActivityRecorder.restore` Android casse l'ancre sur `PAUSE`, `RESUME` et `INTERRUPT`. L'export de la sortie terminée est `RecordedGpx.write(journal, marks)`.

Le produit n'appelle pas `OutdoorFacade`, `LiveGuidance`, `CourseCues`, `Roadbook` ni `OutdoorFollow`. Ces types restent dans le laboratoire, purs, sans Android et sans coroutine.

## Ce qu'il ne faut pas remplacer

- Garder la session Android, `OutingStore` et `ActivityRecorder` du produit. Ne pas y recopier le `ActivityRecorder` du laboratoire : il n'a pas de marque `INTERRUPT` et son `restore` ne prend pas les marques.
- Ne pas écrire le roadbook, `movingM` ou `confirmedM` dans le journal. `plannedM` reste à côté de `recordedM`.
- Ne pas créer un second enregistrement dans `OutdoorFollow.onFix`. Le même fix est déjà donné à `Session.accept`.
- Ne pas remplacer `RecordedGpx` par `GpxExchange`. L'import laboratoire `OutdoorUse.intake` reste un fichier (`FileOnly`) : `realizedActivity` est faux. Ce n'est pas une activité.
- Ne pas relancer un routage dans le suivi. L'itinéraire est déjà reçu.
- Ne pas monter `CONTRACT_VERSION`.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Ouvrir le suivi | `OutdoorUse.follow(route, sheet, guidance, cues, roadbook)` ou `OutdoorFacade.openFollow(...)` | ouvrir une session vide si la fiche ou l'instantané ne correspond plus : le premier rend `null`, le second `Refused` |
| Annuler avant l'ouverture | `openFollow(..., cancel = { true })` | publier un suivi partiel |
| Même position que le journal | `follow.onFix(lat, lon, timeMs, accuracyM)` après `session.accept(...)` | demander une autre position, ou écrire un échantillon |
| Annonces | `startAnnouncements()` au lancement volontaire, puis rien : `onFix` appelle `hear` | une seconde lecture GPS ; répéter une clé |
| Couper les annonces | `stopAnnouncements()` | dire un chemin de retour |
| Pause du curseur | `holdGuidance()` | inventer un temps de pause dans le roadbook |
| Éditer la fiche | `replaceRoadbook(sheet)` si `sheet.routeKey` est la même | garder une confirmation dont le point a bougé de plus de 15 m |
| Reprendre | `snapshot()` puis `ResumeSnapshotStore.save(guidance, cues, roadbook)` | écrire une latitude dans `resume.json` |
| Export de la trace tenue | côté produit, le journal déjà là ; côté laboratoire, `OutdoorUse.export(session.summary().samples)` | mettre le texte du roadbook dans le GPX |

`OutdoorFollow` tient un seul `LiveGuidance`. `CourseCues` et `RoadbookFollow` ne lisent que son `Update`. `summary()` sur la session du laboratoire est la même porte que `Session.summary()` Android : la trace déjà dans l'enregistreur, pas un second magasin.

## Où brancher dans le produit

Dans `OutdoorRecordingRuntime.accept`, après `current.accept`, si un suivi a été ouvert pour cet itinéraire :

`follow.onFix(lat, lon, at.toEpochMilli(), accuracy)`

L'enregistrement peut exister sans guidage. N'ouvrez pas `OutdoorFollow` dans `start` de l'enregistrement. Ouvrez-le quand la personne lance le guidage sur un tracé déjà tenu.

Deux reprises, deux fichiers :

- journal : `OutdoorUse.Session.restore` Android, avec les marques et `INTERRUPT` ;
- suivi : `OutdoorFollow.open(route, sheet, store.load(), store.loadCues(), store.loadRoadbook())`.

`resume.json` ne contient que les instantanés (clé de tracé, distances, états, identifiants, heures). Les coordonnées prévues du roadbook restent sur la fiche, pas dans ce fichier. Un ancien `resume.json` sans clé `roadbook` charge encore. `loadRoadbook()` vaut alors null : aucune étape n'est marquée atteinte.

Pour amener le code : copier les types purs (`LiveGuidance`, `GuidanceMotion`, `CourseCues`, `Roadbook`, `OutdoorFollow`, `ResumeSnapshotStore`) à côté du journal produit. Ne pas fusionner les deux `OutdoorUse` en écrasant la session Android. Ajouter `follow` et `guidanceCues` à côté.

## Scénario exécuté

Réponses IGN Géoplateforme déjà enregistrées le 12 octobre 2026, Guillestre → Ceillac, Licence Ouverte. Fichiers `ign-guillestre-ceillac-shortest-2026-10-12.json` et `ign-guillestre-ceillac-importance6-2026-10-12.json`. Aucun corps synthétique. L'horloge du test n'est pas une heure de passage.

1. Annulation avant toute réponse : `variantNext(..., cancelled = true)` s'arrête `CANCELLED`. `variantRead` avec des réponses vides donne `Verdict.NONE` et pas de tracé.
2. Les deux corps conservés sont lus. Le tracé affiché a plus de 100 points. `ascentM` est null. `OutdoorUse.plan` n'est pas une estimation justifiée.
3. Sans tuile : `OfflinePreparation.Trace.ON_DEVICE`, `MapTiles.NOT_INSTALLED`. La géométrie n'est pas une carte.
4. Deux étapes déclarées sur des sommets reçus. Un point à environ 2 km au nord est `NOT_ON_TRACE`. Aucun raccord. Sans relief, le temps de marche des tronçons est `NOT_CALCULABLE`.
5. `openFollow` sur une autre clé est `Refused`. Une annulation déjà posée est `Cancelled`. Sinon `Ok`.
6. Marche sur les sommets reçus, environ 1,1 m/s, précision 8 m, jusqu'à dépasser la première étape. Au plus une annonce par position. La première étape est `REACHED`. La suivante reste `AHEAD`.
7. Un saut vers la seconde étape, 4 s plus tard, ne la marque pas `REACHED`. `observedAtMs` reste null.
8. La session s'arrête à part. `plannedM` est la distance du tracé reçu. `recordedM` est plus court et n'est pas `confirmedM`. Le GPX exporté puis relu est `FileOnly`, pas une activité, et ne contient ni « roadbook » ni le nom de l'étape.
9. `resume.json` ne contient pas `"lat"` ni `"lon"`. La reprise garde la première étape confirmée et ne confirme pas la seconde.

## Limites qui restent

- Une annonce par position. Une précision absente est encore traitée comme utilisable (G53).
- `ActivityRecorder` du laboratoire ne ré-ancre pas après un `GAP`. Celui d'Android le fait via les marques. Ne pas les unifier ici.
- Un pas qui saute la fenêtre de 30 m peut omettre « maintenant ».
- Le temps de roadbook de cette réponse IGN n'est pas calculé : la géométrie n'a pas d'altitude. Ce n'est pas un dénivelé inventé.
- Le point hors tracé est un refus déclaré, pas une ressource mesurée.
- Le suivi ne télécharge rien et n'installe pas de tuile.
- JVM ciblée seulement. Pas la suite complète, pas d'appareil, pas d'APK.
