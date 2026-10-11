# Formes de données Outdoor proposées à Claude (affichage : décision Claude)

Source : `OutdoorPipeline.Report` (lab). Le moteur fournit faits, inconnus et messages ; aucune couleur, aucun ordre de panneaux, aucune hiérarchie imposés.

| Champ | Sens | À ne pas laisser croire |
|---|---|---|
| `slopeZones[]` (tronçon, de/à m, montée/descente, pente max de fenêtre, `probableArtefact`) | portions raides mesurées sur le MODÈLE de relief, fenêtre 100 m | que c'est la pente du sentier ; qu'une zone rend le reste difficile |
| `reliefGaps[]` (+ raison) | portions sans relief exploitable | qu'elles sont plates |
| `reliefCoverage` | part analysée | — |
| `ascentBandM` (min..max selon seuil 10 m → 0 m) | incertitude du D+ | un D+ exact au mètre |
| `durationReliable` | relief complet et D+ peu sensible | une durée « garantie » |
| `practicability[]` (de/à, verdict ROUTE-SAFETY-V2, codes de raison) | ce que disent les attributs placés | « sûr » ; « interdit » sans tag lu |
| `practicabilityCoverage` / message « non évaluée » | attributs disponibles | vert par défaut |
| `anomalies[]` (sauts, doublons, pointes, altitudes aberrantes, écarts entre tronçons) | défauts de la trace reçue, situés | qu'ils ont été corrigés |
| `receivedTimeFlags` | état des heures reçues (aucune, partielles, sans fuseau…) | une activité réalisée pour un tracé prévu |
| `exportRoundTripStable` | export GPX restitue le tracé | — |
| `offline` (statut, part couverte, portions non couvertes, message) | emprise seulement | que les tuiles sont à jour ou lisibles |
| `noticesFr[]` | messages prêts, factuels | — |

Autres sorties : `RouteComparison.Comparison` (différences / inconnus / à vérifier, `recommended` toujours nul) ; `OsmTagChecks.Finding` (sens unique, structure, contradictions, accès propre au mode, âge des relevés) ; `IgnOsmMatcher.Match` (`identityProven` seulement par référence explicite unique).

Messages à arbitrer (libellés) : avertissement « pente du modèle », « artefact probable », « relief incomplet », « praticabilité non évaluée », « carte préparée pour un autre tracé », « résultat périmé après modification ».
