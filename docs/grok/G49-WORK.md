# Raccord Work — surface Outdoor G49

17 octobre 2026. Branche `grok/g49-chaine-portable`. Code `fedf3ae7c0e6829b8ddfecf8a31e69c3900f35ba`. Base de la PR : `grok/outdoor-finalisation-2027` à `d5c3f0d3b2730ddcbe3687cb676b8de731df9ba5`, non déplacée. PR brouillon [#9](https://github.com/paulhug/programme-sport-lab/pull/9). Ne pas intégrer ce module dans la Preview 0.48. Ne pas produire d'APK.

Ce SHA n'hérite d'aucun verdict. Il ne remplace pas G47 `6b4558fb3452009b042eed250b8682d6d39f1955` ni G48 `34ef9bac97463df57afb0164596f0a2a3ae6a68e`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-9-G49.md`.

Les fichiers `G47-CURSOR.md` et `G48-CURSOR.md` décrivent encore le comportement. Le destinataire de l'assemblage est Work. Claude choisit la présentation.

## Appeler

Dépendance : le module produit doit dépendre de `osm-topology-lab`, et aussi de `engine-core` et `domain-model` (`engine-core` n'est pas `api` du labo). Pas de nouveau moteur. `OutdoorFacade` n'est pas modifié : `CONTRACT_VERSION` reste 9. `OutdoorUse` est la lecture de ce lot, pas une version 10.

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Distance, D+, durée d'un tracé déjà calculé | `OutdoorUse.plan(route)` | appliquer une allure de plat si `duration.kind` est `NOT_CALCULABLE` |
| Boucle ou aller-retour déjà géométré | `OutdoorUse.plan(course)` | recopier la géométrie pour compter les tours ; la durée d'un `CoursePlan` est indisponible |
| Modes réellement décrits | `OutdoorUse.modes()` | envoyer `prefer nature=sentier` ; ce n'est pas un routage |
| Enregistrer | `OutdoorUse.Session(id, kind, plannedM, store)` puis `start`, `accept`, `pause`, `resume`, `stop` | afficher `plannedM` comme distance parcourue |
| Reprendre | `store.recover(id)` | afficher `loadRecording(id).elapsedMs` (il reste 0) |
| GPX | `OutdoorUse.export` / `OutdoorUse.intake` | traiter `FileOnly` comme une activité |
| Carte locale | `OutdoorUse.offline(geometry, tiles = store)` | badge si `announceMapReady` est faux ; rien n'est téléchargé ni effacé |
| Édition et jeton | `OutingChain.offer` | calculer un autre itinéraire dans cette chaîne |

`Session.plannedM` est recopié seulement dans `Activity.plannedM`. `recordedM` vient du recorder.

Si `ascentM` est absent et que chaque tronçon a un profil complet, `plan` pose la somme de `RouteMath.ascent` (hystérésis 3 m). Un profil incomplet reste `NOT_CALCULABLE`. Ce n'est pas un levé.

La durée n'est pas recalculée ici. 81 km / 4 588 m en course facile, après `RouteDuration.apply`, reste sans durée. La marche de la même fiche reste 100 428 s, classée `UNCERTAIN` faute de profil. La course route reste 29 160 s, `UNCERTAIN`, hors relief. Le vélo de la fixture longue reste `UNCERTAIN`.

## Plateforme — à Work

| Sujet | Contrat |
| --- | --- |
| GPS | Le moteur ne demande aucune position. Work ouvre le fournisseur, après consentement, et passe les mesures à `Session.accept`. |
| Permission | `offline(...).gps.permissionVerified` est toujours faux. Le badge téléphone n'est pas déduit du moteur. |
| Service de premier plan | Absent ici. L'arrêt du processus ne complète pas une activité. Le journal survit si `OutingStore` a reçu les échantillons. |
| Stockage | `OutingStore(répertoire privé)`. Pas de purge. `deleteRecording` retire aussi les marques. |
| Tuiles | Passer le `TilePackStore` déjà installé. `VERIFIED` + intégrité `VALID` + tracé aligné : seul cas du badge. `PARTIAL`, `NOT_INSTALLED`, `UNUSABLE` et `STALE` restent sans badge. |
| Recalcul | Toujours réseau, ou impossible si l'import n'est pas recalculable. Pas de routage hors ligne. |
| UI | Claude. Ne pas montrer 15 km prévus quand l'activité en a mesuré d'autres. Ne pas remplir une altitude absente. |

## Ce que ce lot complète

G47 et G48 restent. `OutdoorUse` ne les réécrit pas : il les lit. `OutingChain` et `RecordingRecovery` restent les objets du lot précédent, inclus dans ce SHA.

## Encore ouvert

- Pas d'appareil Galaxy, pas d'émulateur, pas de MapLibre, pas d'instrumentation lancée pour ce lot.
- Le graphe IGN n'est pas appelé. Une demande que le service ne peut pas garantir doit continuer à échouer chez le contrôleur, pas ici.
- Un `CoursePlan` n'a pas de durée. Ne pas en fabriquer une.
- La vitesse instantanée reprise d'un fichier est toujours inconnue.
- Andorra et tout autre paquet absent ne sont pas téléchargés.

## Chaîne déjà en place

`OutingChainScript` enchaîne le run52 segmenté et `brouter-public-long-loop.json` : édition vers un point déjà sur le trait, jeton périmé refusé, annulation, départ confirmé avant `start`, trou et pause sans mètres, GPX `FileOnly`, Monaco qui ne couvre pas ces tracés, recalcul `NEEDS_NETWORK`. Les marques sont un fichier à part. Détail : checkpoint 8, toujours valable pour `eb81e3a8db500c511a81ef56142df550c33fac31`, inclus dans le code ci-dessus.
