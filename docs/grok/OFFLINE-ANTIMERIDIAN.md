# Hors ligne et antiméridien — contrat pour Cursor

12 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Ce document ne valide aucune carte sur un téléphone.

## Ce qui était faux

`MapBounds` impose `west < east` dans [-180 ; 180]. Ce contrat n'est pas changé.

`OfflineMapGeometry.area` prenait le minimum et le maximum de longitude. Deux effets :

- Un parcours de Taveuni, entièrement vers −179,99°, avec 500 m de marge, dépassait −180°. La boîte devenait invalide. Le message disait « zone trop étendue » alors que la surface réelle est de l'ordre du kilomètre carré.
- Une arête courte de 179,995° à −179,995° (environ 1 km) devenait une boîte d'un tour du monde, ou était déclarée non couvrable (`uncrossableEdges`). Le découpage des lignes faisait de même : l'interpolation droite passait par Greenwich.

## Contrat

| Élément | Règle |
| --- | --- |
| `MapBounds` | inchangé. Une emprise ne se referme pas. |
| `OfflineMapManifest.bounds` | toujours une seule emprise. Ne pas y mettre les deux côtés. |
| `OfflineMapGeometry.area` | une emprise, même formule qu'avant, seulement si la marge reste dans ±180°. Sinon `IllegalArgumentException` dont le message contient « 180 ». Ce n'est pas « zone trop étendue ». |
| `OfflineMapGeometry.areas` | une ou plusieurs emprises. Même marge (250 m à 5 km, 111 000 m/°, cosinus plancher 0,05). Chaque emprise ≤ 500 km². |
| Sommets du parcours | non modifiés. Un point sur ±180° n'existe que dans le calcul de l'emprise ou du découpage. Altitude interpolée seulement si les deux extrémités en ont une. |
| `OfflineCorridor.plan` | une arête qui franchit ±180° produit plusieurs `Part` (une de chaque côté), indices `fromPoint` / `toPoint` de cette arête. `uncrossableEdges` ne signale plus l'antiméridien. |
| `OfflineCorridor.update` | ne retélécharge pas ces paquets s'ils couvrent déjà la marge, y compris la lamelle de l'autre côté. |
| `OfflineCoverage.check` | regarde une seule emprise de manifeste. Un seul paquet ne couvre pas les deux côtés : le statut reste partiel ou non couvert. C'est voulu. |
| `clip` | une ligne ou un polygone qui franchit ±180° est découpé par le chemin court. Une boîte autour de 0° ne reçoit pas ce trait. |

Consommateurs : `OutdoorFacade.offlinePlan`, `OutdoorFacade.offlineUpdate`, futur stockage des paquets côté Cursor. Pas de fournisseur, pas de permission, pas de téléchargement dans ce lot.

## Raccord

1. Préparer le hors ligne avec `OfflineCorridor.plan(route, marginM)`, pas avec un seul `area()` si le parcours approche ±180°.
2. Persister chaque `Part.bounds` comme un paquet distinct. Le manifeste à une emprise ne suffit pas pour ce parcours.
3. Avant le départ, `OfflineCoverage.check` sur chaque paquet, pas sur une boîte inventée de −180° à 180°.
4. Ne pas tracer un segment dont `abs(lon2 - lon1) > 180` en ligne droite dans l'espace des longitudes. `clip` le fait déjà pour les objets coupés.

## Non prouvé

Pas de tuiles téléchargées. Pas d'émulateur. Pas de Galaxy. La surface est une approximation plate (111 km/°, déjà celle du plafond de 500 km²), pas une aire géodésique.
