# Contrat — sorties Outdoor

Branche `grok/outdoor-finalisation-2027`. Le SHA audité `0a588e9` de `grok/outdoor-2027` n'est pas modifié.

## Parcours

`CoursePlan` assemble des tronçons dont la géométrie est déjà fournie (trace, GPX, résultat d'un routeur).

- `LINK` : liaison, une fois, ou répétée explicitement.
- `LOOP` : `repeats` multiplie la distance. La géométrie reste stockée une fois.
- `OUT_AND_BACK` : l'aller fourni est compté à l'aller et au retour. Aucun chemin retour n'est inventé.
- Moins de deux points : `pathAbsent`, distance nulle au sens « inconnue », pas une ligne droite.
- Dénivelé seulement sur les paires qui ont deux altitudes. Sinon `elevationPartial` ou null.
- La longitude est ramenée à ±180° pour la distance. Les coordonnées reçues ne sont pas réécrites.

Il n'y a pas de plafond à 50 km. Un itinéraire de 250 km fourni est accepté.

## Enregistrement

`ActivityRecorder.start` est obligatoire. Avant cela, aucune position n'est acceptée.

`accept` conserve chaque échantillon. `JUMP`, `GAP` (plus de 30 s), `LOW_ACCURACY` (> 40 m), `OUT_OF_ORDER`, `DUPLICATE` et `INVALID` ne comptent pas dans la distance. Un trou ne relie pas les deux bords.

La vitesse instantanée n'est publiée que si la précision est ≤ 15 m, l'intervalle est entre 1 et 8 s, et la vitesse reste sous le plafond du sport. L'allure n'existe que pour la marche, la randonnée, la course et le trail.

Les heures sont des instants. Un changement de fuseau ne rallonge pas la durée.

## Fichiers

`OutingStore` écrit le parcours, le résumé, le journal brut et, si l'appelant les fournit, les marques de départ, pause, reprise et arrêt. Rien n'expire. `deleteRecording` et `deletePlan` sont les seules suppressions. `loadRecording` relit le fichier : une durée écoulée à 0 n'est pas une mesure. `OutingStore.recover` reprend seulement ce que le fichier et les marques permettent. Contrat : `docs/grok/G49-WORK.md`.

## Suivi

`CourseFollow` projette une position sur le parcours prévu. La géométrie du plan n'est pas remplacée par la trace réelle. Sans géométrie, il n'annonce pas un chemin. Rester au point commun d'une boucle ne termine pas le tour suivant. L'aller-retour rebrousse la géométrie fournie.

Pour une sortie enregistrée, la progression lue par Cursor est `OutingCycle.followUp`, pas ce curseur. Contrat : `docs/grok/G47-CURSOR.md`.

## GPX

`GpxExchange` n'écrit pas d'altitude absente et refuse un DTD. L'empreinte sert à ne pas importer deux fois le même fichier. `intake` rend un fichier, jamais une activité réalisée.

## Autres familles

`FamilyLink` rapproche une séance de calendrier seulement si le jour et le sport coïncident. Un VTT ou un vélo reste `CYCLE`, jamais une course. Ce module ne crée pas la séance dans le calendrier.

## Cartes

Aucun fond TOP25 n'est fourni. Les tuiles PMTiles déjà présentes dans le labo restent la voie hors ligne, sous leur licence. Le relief absent n'est pas inventé.

Avant le départ, `OfflinePreparation.assess` dit ce qui est lu sur l'appareil et ce qui manque. Le badge carte n'est pas une emprise ni un fichier. Le recalcul reste en ligne. Contrat : `docs/grok/G48-CURSOR.md`. Cela ne remplace pas le cycle d'enregistrement.

## Android

L'assemblage du produit et les APK sont à Work. Les documents qui nommaient Cursor comme intégrateur final décrivent encore le comportement, pas le destinataire. `OutdoorUse` lit le plan, l'enregistrement et le diagnostic de tuiles sans second moteur. `OutingChain` ne demande pas de permission et ne publie pas un tracé à la place du contrôleur. `LocationPolicy.Session.RECORDING` existe déjà : pas de localisation si aucune session n'est lancée. Contrat : `docs/grok/G49-WORK.md`.
