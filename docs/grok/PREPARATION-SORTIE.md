# Raccord — préparation de sortie

18 octobre 2026. Branche `grok/preparation-sortie`. Code `f742a22b65fc0b6b2eb99274f44d8014927d91b3`. Parent `381f4a59e342632b384e4ce37445b735ade4ab74` (docs G55, PR #21). Cette branche ne reprend pas G52 à G55. Elle ne modifie pas les dépôts ni les branches de Codex, Claude, Work ou Grok Bot, y compris `grok/outdoor-android-2027` (PR #102).

Ce n'est pas un cycle G56. `CONTRACT_VERSION` reste 9. `OutdoorUse.weigh` n'est pas ajouté à `OutdoorFacade`. Pas de second GPS. Pas de second calculateur. Pas de second journal. Pas d'APK. Pas de permission nouvelle. Pas de fournisseur payant. Aucun corpus sous licence n'a été téléchargé.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-16-PREPARATION.md`.

## Parcours fermé

Rechercher un lieu → ne pas le confondre avec un itinéraire → peser des géométries déjà reçues → préparer sans prétendre que la carte est là → exporter et réimporter sans altérer les faits. Le suivi de ces faits reste celui de G55, à côté du journal Android.

## Ce que l'application Android a déjà

Dépôt `paulhug/programme-sport`, non modifié par ce travail. Grok Bot intègre G52–G55 dans la PR #102. Le produit a déjà la recherche de lieux IGN, `RouteVariantSearch` / `RouteNetworkRank`, les cartes hors ligne par sections (PR #95), `GpxImport`, `RecordedGpx` et les sessions multisports.

À ne pas remplacer : `OutdoorUse.Session`, `OutingStore`, `ActivityRecorder`, `RecordedGpx`, le journal chiffré, le GPS, le routeur, les cartes de la PR #95.

`RouteComparison`, la pesée, `GpxSalvage`, `GpxReceivedTimes`, `OfflinePreparation` et la recherche mondiale hors ligne restent du laboratoire tant qu'ils ne sont pas portés à côté, pas à la place.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Chercher un lieu | `WorldPlaceSearch(index, ign, addressPacks).search(texte)` ou `OutdoorFacade.openPlaceSearch` | inventer un lieu ; dire « France en ligne » ou « hors ligne seulement » s'il n'y a aucune source |
| Aucune source | mode `NO_SOURCE`, code `PLACE_NO_SOURCE` | proposer un homonyme approchant |
| Réponse en ligne, pas d'index | `PLACE_NO_OFFLINE_INDEX` | émettre ce code si le transport n'a pas répondu |
| Pack d'adresses seul | mode `OFFLINE_ONLY` | écrire « pas d'adresses » ; ce pack est une source locale (Monaco, ODbL, déjà dans le dépôt) |
| Homonymes | les lignes restent séparées, `PLACE_HOMONYM_COMMUNES` | en retenir une |
| Confirmer un lieu | `PlacementFlow`, puis `OutdoorFacade.placeAsWaypoint` | accepter une commune, une localité ou une rue ; tracer une route |
| Peser deux géométries reçues | `OutdoorUse.weigh(named, travel, mode)` à côté de `network` | lire l'ordre comme un conseil ; `comparison.recommended` est toujours null |
| Court ≠ pertinent | `shorterIsFirst` et `linesFr` | appeler « sûr » un tracé ; `substitutes` reste faux |
| Carte absente | `OutdoorUse.offline(geometry, archives, tiles, places, today)` | remplacer `OfflineMapStore` ; un tracé sur l'appareil n'est pas des tuiles lues |
| GPX prévu | `RouteExport` : « non réalisé », pas d'heure sur les `<trkpt>` | y mettre une activité |
| Heures reçues | `GpxReceivedTimes.read` puis `forRoute` | les garder si `OfflineCoverage.geometryKey` a changé (sommets des tronçons, pas les métadonnées) |
| Fichier coupé | `OutdoorFacade.salvageGpx` | inventer la fin ; appliquer le sauvetage en silence |
| Trou entre disciplines | `Multisport.analyse` | dessiner un raccord ; additionner vélo, course et marche en une performance |

`knownLengthM` est la somme des segments connus. `userTransitionTotalS` reste null si une durée manque. Une nage vide est `GEOMETRY_MISSING`, pas une nage de zéro. Une nage `ROUTED` est refusée. L'écart de part et d'autre d'un segment sans tracé est un seul `GAP_INCOMPLETE`, émis au départ du trou.

## Où brancher

À côté du journal, pas dedans.

- Recherche : le transport IGN reste celui de Work. `ign = null` est le hors ligne strict. Une exception réseau n'est pas une liste de lieux.
- Pesée : après `variantRead`, sur les `RunningRoute` déjà gardées. Ne pas lancer une troisième sonde. Ne pas dessiner une variante qui n'a pas été reçue.
- Hors ligne : en complément de la PR #95. `announceMapReady` reste faux tant que les tuiles demandées n'ont pas été lues, que le tracé n'est pas aligné, ou que l'intégrité n'est pas `VALID`.
- GPX importé : `OutdoorUse.intake` reste `FileOnly`, `realizedActivity` faux. L'export d'une sortie faite reste `RecordedGpx.write`.
- Multisport : ne pas copier `confirmedM` ni `movingM` dans le journal. Ne pas ouvrir `OutdoorFollow` dans le démarrage de l'enregistrement (G55).

Ne pas fusionner les deux `OutdoorUse` en écrasant la session Android. Copier `weigh` et, s'il n'y est pas déjà, `RouteComparison`. Ne pas recopier `Session`.

## Scénario exécuté

Réponses déjà dans le dépôt. Aucun corps automobile Guillestre → Ceillac : il n'existe pas ici, il n'a pas été fabriqué. L'horloge du test n'est pas une heure de passage.

1. Sans index et sans réponse, « Ceillac » : groupes vides, `NO_SOURCE`, `PLACE_NO_SOURCE`. Le placement manuel reste offert. Un transport qui jette donne le même état.
2. Corps IGN `search-ceillac.json` (Licence Ouverte, commune 05026) sans pack : `ONLINE_FR_AND_OFFLINE` et `PLACE_NO_OFFLINE_INDEX`. La commune confirmée n'est pas une étape. `search-saint-martin.json` : au moins deux communes exactes, sous-titres distincts, aucune retenue.
3. Pack d'adresses Monaco seul (`monaco-addr.tsv`, ODbL) : « 4 Avenue de la Madone » est une adresse réelle, mode `OFFLINE_ONLY`. Si le transport jette, la note ne dit pas « pas d'adresses ».
4. Guillestre → Ceillac, marche / trail, corps du 12 octobre 2026 : annulation avant réponse = `CANCELLED`. Les deux corps lus, « importance 6 » devant, pas la plus courte. `sentierLeads` vrai, `substitutes` faux, relief inconnu non comparé, durée de `plan` pas une estimation justifiée. Le tracé affiché a plus de 100 points et plus de 10 km. `ascentM` null.
5. Les mêmes deux géométries lues en vélo / route : la plus courte passe devant, `sentierLeads` faux. Ce n'est pas un itinéraire automobile. C'est une autre lecture des géométries à pied déjà reçues.
6. Archive `tiles/monaco-z14.pmtiles` (ODbL) sur le tracé de Guillestre : géométrie `ON_DEVICE`, `announceMapReady` faux, index de lieux absent. La boucle BRouter publique (`brouter-public-long-loop.json`, plus de 200 km, plus de 1 000 points) sans tuile : `NOT_INSTALLED`, une seule géométrie, aucune variante dessinée.
7. Export prévu : le texte dit « non réalisé » et n'a pas de `<time>` dans la trace. Une heure injectée sur le premier point est `PARTIAL` et suit la clé d'origine. La même heure ne suit pas une géométrie dont le premier sommet de tronçon a bougé de 0,01° (clé, pas mesure). Un fichier coupé au cinquième des points, plus un `<trkpt>` incomplet, est sauvé sans la queue manquante.
8. Multisport : boucle BRouter importée, nage vide, run52 importé. Un seul `GAP_INCOMPLETE` de plus de 500 km. `complete` faux. `knownLengthM` = longueur vélo + longueur course. L'export relu a deux traces et aucun pas d'au moins 2 km. Les jambes run52 déjà tenues, distantes d'environ 3 m, ne deviennent pas un trou (`JOIN_TOLERANCE_M` = 50).

## Données et licences

| Donnée | Provenance | Usage ici | Pas fait |
| --- | --- | --- | --- |
| `ign-guillestre-ceillac-shortest-2026-10-12.json` et `importance6` | IGN Géoplateforme, 12/10/2026, Licence Ouverte | les deux variantes réelles | aucun autre tracé entre ces points |
| `search-ceillac.json`, `search-saint-martin.json` | géocodage enregistré, Licence Ouverte | commune et homonymes | pas une identité inventée |
| Index GeoNames du dépôt | extrait CC BY 4.0 déjà versionné | tests de recherche mondiale existants | pas de `cities500` ni de `FR.zip` ; distribution = décision du propriétaire, avec attribution |
| `monaco-addr.tsv`, `monaco-z14.pmtiles` | OpenStreetMap, ODbL, déjà dans le dépôt | adresse exacte ; archive qui ne couvre pas Guillestre | aucun téléchargement de tuiles supplémentaire ; share-alike si une base est redistribuée |
| `brouter-public-long-loop.json` | réponse BRouter publique déjà versionnée | volume, une seule géométrie | pas un itinéraire de démonstration dessiné pour l'occasion |
| run52 | réponses déjà versionnées | seconde géométrie réelle, loin de la boucle | pas une performance fusionnée |

Aucun Ironman réel n'est dans le dépôt : le modèle vide reste un modèle. Aucun corps de calcul automobile pour Guillestre → Ceillac.

## Invariants

- Absence de donnée = état explicite. Jamais un résultat, une heure, une altitude, une vitesse ou une coordonnée fabriqués.
- Court, pertinent, praticable connu et sécurité démontrée restent quatre choses. Cette pesée ne démontre pas la sécurité, l'ouverture du jour, ni un chemin non reçu.
- Randonnée et vélo sur les mêmes géométries ne s'affichent pas dans le même ordre. Cela ne crée pas une route pour voiture.
- Un itinéraire enregistré ne prouve pas que les tuiles existent.
- Un GPX importé reste un fichier. Les segments vides ne sont pas exportés et ne sont pas reliés.
- `resume.json` ne devient pas une seconde trace. Les coordonnées d'activité restent dans le journal protégé.

## Limites

- Confirmer un lieu ne calcule pas d'itinéraire.
- Pas d'index mondial distribuable dans ce lot. Hors ligne monde = seulement les packs réellement ouverts.
- Monaco z14 ne couvre pas les Alpes. L'état lu est « pas prêt », pas une carte partielle mesurée dalle par dalle dans ce test (`NOT_INSTALLED` ou `PARTIAL`, badge éteint).
- Pas de routage voiture. La lecture vélo des géométries à pied ne doit pas être présentée comme tel.
- Le +0,01° et la troncature GPX sont des mutations de test, pas des observations de terrain.
- `ActivityRecorder` du laboratoire ne ré-ancre toujours pas après un `GAP`. Celui d'Android le fait via les marques. Ne pas les unifier.
- Une annonce par position, précision absente encore utilisable : inchangé depuis G53.
- JVM ciblée seulement.

## Prochaines étapes, autres domaines

- **Grok Bot (PR #102).** Porter les appels ci-dessus à côté du journal et du GPS existants. Ne pas recommencer G52–G55. Ne pas ouvrir le suivi dans `start` de l'enregistrement. L'inventaire de la PR disait ces quatre compléments non commencés côté Android : ils sont spécifiés ici, pas codés dans le produit.
- **Codex.** Convergence générale ensuite. Cette branche ne se fusionne pas dans `main`. Ne pas traiter l'ordre vélo comme un corps automobile.
- **Propriétaire.** Décider, ou non, la distribution d'un index GeoNames complet (CC BY 4.0, attribution, taille) et d'autres archives PMTiles (ODbL). Rien n'a été téléchargé ici.
- **Claude.** Présenter `PLACE_NO_SOURCE` et `PLACE_NO_OFFLINE_INDEX` comme deux informations différentes. Pas de badge « recommandé » sur `weigh`.
- **Mistral.** Les faits géographiques s'arrêtent ici. Pas de prescription d'allure ni d'analyse de performance.
