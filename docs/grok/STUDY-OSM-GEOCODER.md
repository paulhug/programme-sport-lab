# Étude : géocodeur OpenStreetMap pour la recherche de lieux hors de France

Statut : **étude et adaptateur candidat**. Aucun point d'accès n'est branché dans le produit ; le choix de l'instance
appartient à Work et au propriétaire.

## Fournisseurs étudiés (sans clé, sans abonnement)

| | Nominatim public (OSMF) | Photon public (komoot) | IGN Géoplateforme (déjà utilisé) |
|---|---|---|---|
| Couverture | mondiale (OSM) | mondiale (OSM) | France (dont outre-mer) |
| Licence des données | ODbL 1.0, attribution obligatoire | ODbL 1.0 (données OSM) ; logiciel Apache 2.0 | Licence Ouverte 2.0 |
| Règles d'usage | ≤ 1 req/s **au total pour toute l'application** ; User-Agent identifiant ; attribution ; **autocomplétion interdite** ; pas de requêtes systématiques ; l'application doit pouvoir changer de service **sans mise à jour** ; proxy + cache recommandés ; usage modéré seulement | « soyez raisonnable » : usage intensif bridé, aucune garantie de disponibilité, conditions susceptibles de changer | service public IGN |
| Autocomplétion | interdite | prévue (« search-as-you-type ») mais instance publique sans garantie | oui |
| Score | `importance` | aucun (ordre seulement) | `score` |
| Identifiants | osm_type/osm_id ; `ref:INSEE` avec `extratags=1` | osm_type/osm_id | code INSEE |

Sources : https://operations.osmfoundation.org/policies/nominatim/ et https://photon.komoot.io/ (consultées le 11/10/2026).
La politique Nominatim demande en outre que les outils d'assistance qui la suggèrent renvoient vers ces règles : c'est fait ici.

## Conclusion pour une application
Les instances publiques **ne conviennent pas** à une application distribuée : le plafond Nominatim s'applique à la somme
de tous les utilisateurs, l'autocomplétion y est interdite, Photon public est bridé sans garantie. Options, à décider
par Work / le propriétaire (aucune dépense engagée ici) :
1. **Auto-hébergement** de Photon ou Nominatim (données OSM gratuites ; coût = serveur et maintenance ; import mondial
   lourd : plusieurs centaines de Go pour Nominatim, moins pour Photon) ;
2. un fournisseur tiers listé par OSM (souvent payant au-delà d'un quota : décision du propriétaire) ;
3. pas de recherche hors de France : placement manuel sur la carte (déjà prévu par `PlacementFlow`).
Dans tous les cas : URL configurable à distance, cache, attribution affichée, pas d'appel à chaque frappe sur Nominatim.

## Constats sur les 32 réponses réelles (requêtes choisies avant de voir les résultats)
- **Genève / Geneve** : les deux fournisseurs trouvent la ville suisse (là où l'IGN ne renvoyait que des homonymes français).
- **Homonymes** : Springfield (≥ 4 États américains), San José (États-Unis, Costa Rica…) : distingués par région + pays.
- **東京** : Nominatim → Tokyo (limite administrative) ; Photon → d'abord une **gare**, puis des voies et la baie.
- **Москва** : Moscou des deux côtés. **Moskva** (translittération) : Nominatim → Moscou ; Photon → d'abord un village
  tadjik, un lieu-dit suédois, une rue tchèque ; Moscou plus bas. Le modèle ne « devine » pas la translittération.
- **Paris + extratags** : la relation de la commune (ref:INSEE 75056) est typée `suburb` ; un autre objet porte
  ref:INSEE **75** (département) et un `751` : seuls les codes communaux (5 caractères, 2A/2B) sont retenus.
- **Suva, Taveuni** (Fidji, antiméridien), **Longyearbyen** (78° N), **Ushuaïa** (54° S) : trouvés ; Taveuni est une
  île → précision « lieu-dit », jamais confirmable sans placement manuel.
- **xyzzyqwv** : 0 résultat chez les deux.

## Adaptateur candidat (`osm-topology-lab/.../place/OsmGeocoding.kt`)
- `fromNominatim` / `fromPhoton` → `PlaceSearch.Candidate` : catégorie (commune, territoire, quartier, lieu-dit, relief,
  eau, voie, adresse, site sportif, lieu), précision, commune, région, pays, `sourceId` (osm:R…), attribution ODbL.
- Libellés français ; les étiquettes techniques `osm:clé=valeur` ne sont jamais affichées.
- Hors France, le sous-titre est « région, pays ».

## Fusion IGN + OSM (`PlaceMerge`)
1. Jamais de fusion sur nom + proximité : la clé de regroupement inclut la famille de fournisseur tant qu'aucun code
   commune explicite n'existe.
2. Identité **seulement** par identifiant explicite partagé : ref:INSEE communal OSM = code INSEE IGN (Ceillac 05026).
3. Même nom, même catégorie, < 5 km, sources différentes, sans identifiant : **deux lignes**, signalées « possible
   doublon, identité non prouvée ».
4. Attributions de toutes les sources présentes renvoyées pour affichage (IGN LO 2.0, OSM ODbL).

## Limites
Pas de fournisseur mondial de production ; translittérations dépendantes du fournisseur ; pays/région nécessaires pour
lever les homonymes ; ordre Photon sans score ; ces 32 réponses ne prouvent pas une couverture mondiale.
