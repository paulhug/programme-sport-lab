# Contrat de messages Outdoor → Claude (candidat, 11/10/2026)

Claude décide du ton, de la hiérarchie, des couleurs et de l'emplacement. Grok garantit **quand** chaque message apparaît, **ce qu'il affirme** et **ce qu'il n'affirme jamais**. Aujourd'hui les messages sont des chaînes françaises (`noticesFr`/`notesFr`/`reasonFr`). Les **codes stables** ci-dessous sont portés dans le code par l'enum `com.programmesport.messages.OutdoorMessage`, exposée en propriété calculée `codes` sur les sorties (`WorldPlaceSearch.Response`, `PlaceIndexStore.Opened` / `Install.Rejected`, `MultisportGpx.Written` / `Read`, `GpxFormatAdapt.Rejoined`, `OutdoorPipeline.Report`). Les textes restent inchangés. `MessagesContractTest` vérifie que le document et l'enum sont identiques et que chaque texte est réellement émis.

| Code proposé | Texte actuel (début exact) | Déclencheur | N'affirme jamais | Type suggéré |
|---|---|---|---|---|
| PLACE_IGN_UNAVAILABLE | `Recherche IGN indisponible : résultats hors ligne seulement` | transport IGN en panne ou sans réponse, et un index local existe | qu'il n'y a pas de résultat ; « pas d'adresses » seulement s'il n'y a pas de pack d'adresses | information |
| PLACE_IGN_UNREADABLE | `Réponse IGN illisible : ignorée.` | JSON invalide | — | information |
| PLACE_NO_OFFLINE_INDEX | `Index hors ligne absent : recherche limitée à la France en ligne.` | ni index de noms ni pack d'adresses, et une réponse en ligne a bien été obtenue | qu'une recherche en ligne a réussi si elle n'a pas répondu | action (installer un pack) |
| PLACE_NO_SOURCE | `Aucune source de lieux : ni index local, ni réponse en ligne.` | ni index de noms, ni pack d'adresses, ni réponse en ligne | un lieu approchant | information |
| PLACE_NO_RESULT | `Aucun résultat : placez le point directement sur la carte.` | liste vide | que le lieu n'existe pas | action (placement manuel) |
| PLACE_FRANCE_ONLY | `Résultats limités à la France (IGN).` | IGN seul a répondu | qu'il n'existe rien ailleurs | information |
| PLACE_PACK_UNHEALTHY | `Index hors ligne « ` | pack MISSING/CORRUPT/UNREADABLE | — | action (réinstaller) |
| PLACE_PACK_REJECTED_SHA | `Empreinte SHA-256 différente : pack refusé` | téléchargement altéré | — | erreur |
| GPX_TOO_MANY_TRACKS | `Plus de 50 segments : la relecture par l'application refusera ce fichier` | export > 50 traces | — | avertissement (proposer l'export en parties) |
| GPX_TOO_MANY_POINTS | `Plus de 20 000 points : la relecture par l'application refusera ce fichier` | export > 20 000 points | — | avertissement (proposer l'allègement) |
| GPX_RELIEF_NOT_EXPORTED | `Relief échantillonné à part (IGN) non exporté` | profil séparé, points sans `<ele>` | — | avertissement (proposer `elevationFromProfile`) |
| GPX_GAPS_KEPT | `Lacunes conservées telles quelles : aucun raccord ajouté.` | itinéraire avec lacune | que l'enchaînement est continu | information |
| GPX_OMITTED_RESTORED | `Segments sans tracé repris depuis le fichier` | marqueur d'un segment sans deux points, relu | qu'une géométrie a été ajoutée | information |
| GPX_OMITTED_MARKER_BAD | `Marqueur de segments sans tracé incohérent` | marqueur tronqué ou indices incompatibles | un segment reconstruit quand même | erreur |
| GPX_LIGHTEN_SHORT | `Allègement insuffisant pour rester relisible :` | la tolérance d'écart ne passe pas sous la limite, ou la version produite ne se relit pas | qu'un fichier allégé est proposé | information |
| GPX_TRANSITION_DUPLICATE | `Transition(s) ` | deux `<wpt>` T identiques | une position choisie | action (placer) |
| GPX_DISCIPLINE_MISSING | `Discipline absente du fichier pour ` | `<type>` absent | une discipline devinée | action (choisir) |
| GPX_PARTS_FOREIGN | `Parties d'itinéraires différents` | lot différent ou absent | — | erreur |
| GPX_PARTS_INCOMPLETE | `Parties manquantes, en double ou étrangères` | partie manquante/double | — | erreur |
| EXPORT_UNSTABLE | `L'export GPX ne restitue pas exactement ce tracé` | aller-retour non identique | — | avertissement |
| EXPORT_LIGHTENED | `Export proposé en version allégée : ` | tracé > 20 000 points | que le D+ recalculé fait foi (afficher le D+ d'ORIGINE) | choix utilisateur |
| PRACTICABILITY_NONE | `Praticabilité non évaluée : aucune source d'attributs de voie fournie.` | aucune preuve fournie | que la voie est praticable | information |
| PLACE_EMPTY_QUERY | `Recherche vide : aucun lieu n'est proposé.` | saisie vide ou blanche | un lieu par défaut | action (saisir ou placer) |
| PLACE_HOMONYM_COMMUNES | `Plusieurs communes portent exactement ce nom :` | au moins deux communes au nom exact | qu'une ligne est déjà choisie | action (choisir une ligne) |

## Données associées (pas de texte)
- `WorldPlaceSearch.Response.mode` (ONLINE_FR_AND_OFFLINE / OFFLINE_ONLY / NO_SOURCE), `manualPlacementOffered` (toujours vrai), `attributionsFr` (à afficher avec les résultats : IGN, GeoNames CC BY 4.0, © contributeurs OpenStreetMap ODbL).
- `OfflineCorridor.Update` : nombre de paquets gardés / inutiles / à ajouter, à présenter comme une proposition de téléchargement (Work fait le téléchargement).
- `OutdoorPipeline.ExportAdaptation` : points avant/après, écart plan, `rereadable`, D+ avant/après (montrer l'ORIGINAL).
- Précision d'un résultat (`Precision.ADDRESS` ou `FEATURE` ponctuel confirmable ; un plan d'eau ou un cours d'eau est `AREA`, comme une commune, un lieu-dit ou une voie : aiguille provisoire, placement manuel exigé).
