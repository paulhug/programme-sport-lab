# Raccord Work — variantes authentiques

18 octobre 2026. Branche `grok/g51-variantes-authentiques`. Code `35b5ce962cfd44546bc757121f704a6254106b81`. Parent `15991d4e549403650baf6c1a1986e79d883cc64c` (G50, PR #12). Cette branche ne reclasse pas les natures et ne remplace pas G50.

`OutdoorFacade` n'est pas modifié. `CONTRACT_VERSION` reste 9. Pas de second moteur. Pas d'appel réseau dans ce module. Pas d'APK.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-11-G51.md`.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Préparer les URL | `OutdoorUse.variantPlan(request, points, legCount)` | inventer une clé ; envoyer `prefer` sur `nature` ; relancer `chemin_rural` ou `itineraire_vert` |
| Savoir s'il faut continuer | `OutdoorUse.variantNext(plan, réponses, elapsedMs, annulé)` | lancer la sonde suivante si le résultat est `Halt` ; dépasser 12 s ou 20 s ; paralléliser les deux sondes |
| Lire les corps reçus | `OutdoorUse.variantRead(request, plan, réponses, instant, stop)` | dessiner les étapes en ligne droite ; intituler « sentier de montagne » si `mountainTrailTitleAllowed` est faux |
| Une géométrie déjà classée | `OutdoorUse.ground` et `OutdoorUse.network` | les remplacer par cette recherche |

`points` sont les arrêts déjà choisis (2 à 17). Cette stratégie ne fabrique pas de triangle de boucle. `RouteMath.waypoints` n'est pas appelé.

Pour un trek, un seul corridor avec les intermédiaires (`legCount = 1`) tient en deux demandes. Si Work découpe encore tronçon par tronçon, passer le vrai `legCount` : au-delà de 4 tronçons, chaque tronçon ne reçoit que l'URL déjà publiée par `RouteMath.routeUrl`, pas le double.

## Bornes

| Constante | Valeur | Effet |
| --- | --- | --- |
| `MAX_PROBES` | 2 | demande ordinaire, puis `prefer importance=6`. Jamais une troisième |
| `MAX_LEGS_FOR_PAIR` | 4 | au-dessus, la paire n'est pas ouverte |
| `MAX_LEGS` | 16 | au-delà, aucune demande |
| `ATTEMPT_TIMEOUT_MS` | 12 000 | Work coupe la socket. Une réponse plus lente bloque la suivante |
| `BUDGET_MS` | 20 000 | par corridor, pas par trek entier |
| nouvel essai | aucun | la même URL n'est pas relancée |

La paire n'est ouverte que si `RouteMath.footConstraints(mode, travel)` est exactement la contrainte déjà documentée `prefer importance=6`, que `venue` est nul, que la forme n'est pas `GENERATED_LOOP`, que `legCount` est entre 1 et 4, et que ce n'est pas du vélo. Course sur route, course facile, vélo, accès au terrain et boucle générée gardent une seule demande : l'URL actuelle.

GetCapabilities `bdtopo-pgr` du 12/10/2026 : `nature` n'accepte que `banned`. Un HTTP 400 ou un corps « is not available » arrête la recherche. Aucune autre clé n'est substituée.

## Arrêts

| `Stop` | Quand | Géométrie |
| --- | --- | --- |
| `COMPLETE` | chaque sonde prévue a une réponse | seulement les corps acceptés |
| `UNSUPPORTED_CONSTRAINT` | HTTP 400 ou contrainte refusée | la réponse précédente si elle était valide ; pas de nouvelle clé |
| `INTERRUPTED` | coupure, HTTP absent, 408, 429, 5xx, délai d'une sonde | rien inventé pour la sonde manquante |
| `BUDGET` | 20 s atteintes avant la sonde suivante | idem |
| `CANCELLED` | l'appelant annule | idem |
| `NO_PLAN` | points ou nombre de tronçons hors borne | aucune |

## Ce que la lecture veut dire

`Outcome.substitutes` reste faux. `display` est nul quand il n'y a rien à montrer : Work ne trace pas les arrêts.

| `Verdict` | Fait | Affichage |
| --- | --- | --- |
| `RANKED` | deux géométries reçues, distinctes | l'ordre de `RouteNetworkRank` (G50). Détour, part de sentier, chemin qui n'est pas un sentier |
| `IDENTICAL` | même tracé, ou écart d'au plus 20 m et longueurs à 2 % | une seule ligne. La préférence n'a pas créé d'autre géométrie |
| `SINGLE` | une seule géométrie utilisable | le dire. L'autre absence ne prouve pas un sentier |
| `NONE` | rien d'utilisable | le dire. Pas de ligne droite |
| `NOT_ALTERNATIVES` | les extrémités reçues ne sont pas les mêmes à 50 m | n'en choisir aucune |
| `REFUSED` | la demande elle-même est hors borne | pas d'URL |

`mountainTrailTitleAllowed` n'est vrai que pour `display`, et seulement si `sentierLeads` l'est. Même alors : dire les mètres de sentier et la voirie restante. Ce n'est pas un sentier continu. Pour une autre géométrie de `kept`, relire `reading` : le drapeau du résultat ne s'applique pas à elle.

Chaque corps est parsé par `RouteMath.parseRoute`. Un profil, une distance, un accès ou une extrémité qui ne correspondent pas à la demande est écarté, pas réparé. Une rupture de plus de 1 500 m reste un refus. Une `nature_de_la_restriction` restreinte écarte le tracé. `position_par_rapport_au_sol` différent de 0 est noté et n'est pas converti en altitude. Les altitudes présentes sur les sommets sont conservées ; les manquantes ne sont pas interpolées. Le dénivelé agrégé et la durée ne sont pas recalculés ici.

La demande ordinaire est notée sans « Préférence demandée ». La sonde importance 6 porte cette phrase. L'ancien `parseRoute` sans argument garde son comportement.

## Réponses déjà enregistrées

Fichiers du 12 octobre 2026, non modifiés. Licence Ouverte 2.0.

| Corridor | Résultat |
| --- | --- |
| Guillestre → Ceillac | deux URL : le fichier le plus court, puis le fichier importance 6. Ordre `importance 6`, `FOOT_VARIANT_RANKED_FIRST`, 7 027 m de sentier, 2 844,3 m de voirie. Titre de sentier permis pour celle-ci seulement, pas un sentier continu. La demande ordinaire reste `CARRIAGE_LEADING` |
| Ceillac, aller public | même lecture. Voirie importance 6 : 1 146,6 m. Le sentier dépasse le chemin |
| Guillestre → Mont-Dauphin → Guillestre | les deux sondes reçoivent le même corps (8 434,3 m). `IDENTICAL`. Le sentier mène (3 693,4 m) avec 2 932,2 m de voirie. Pas une seconde géométrie |

## Jeu synthétique

`RouteVariantSearchTest` pose ses mètres. Il n'est pas une mesure IGN. Il couvre la paire, les autres modes, la boucle générée, le trek long, les étapes, l'aller-retour, le refus de contrainte, le délai, le budget, l'annulation, la coupure, les doublons, les réponses identiques, l'unique géométrie, l'absence de solution, le relief partiel, la rupture, la restriction et deux tracés qui ne sont pas le même corridor.

## Hors de cette question

Réseau réel, cycle de vie Android, publication MapLibre, durée recalculée, difficulté technique, APK, Preview 0.48.
