# Recherche de lieux internationale hors ligne, sans coût récurrent — étude et prototype mesuré

Décision du propriétaire : solutions gratuites et ouvertes uniquement ; aucun fournisseur payant, clé, abonnement ni
serveur facturé. France : géocodage IGN conservé. Ailleurs : index local GeoNames ; placement manuel toujours possible.

## 1. Sources étudiées
| Source | Contenu | Licence | Obligations | Taille (11/10/2026) |
|---|---|---|---|---|
| GeoNames `cities500` | 236 041 lieux habités ≥ 500 hab. (ou chefs-lieux) | CC BY 4.0 | attribution « GeoNames », lien licence, mention des modifications | 13,9 Mo zip |
| GeoNames `cities1000` / `cities15000` | sous-ensembles (≥ 1 000 / ≥ 15 000 hab.) | idem | idem | 11,1 / 3,4 Mo zip |
| GeoNames par pays (`FR.zip`, `FJ.zip`) | tous objets (lieux-dits, sommets, lacs, îles…) | idem | idem | 7,3 Mo / 0,46 Mo zip |
| GeoNames `alternateNamesV2` | noms par langue, Wikidata (`wkdt`), noms historiques | idem | idem | 205 Mo zip |
| GeoNames `admin1/admin2/countryInfo` | noms des régions, comtés, pays (anglais) | idem | idem | < 3 Mo |
| `allCountries.zip` | 12 M+ objets mondiaux | idem | idem | 422 Mo zip (non téléchargé) |
| Geofabrik `.osm.pbf` | extraits OSM régionaux complets | **ODbL** | attribution ; **partage à l'identique** de toute base dérivée diffusée publiquement | Fidji 17 Mo, PACA 390 Mo, Suisse 548 Mo, France 5,1 Go (taille seule, rien téléchargé) |

Téléchargements : une seule fois depuis download.geonames.org (empreintes SHA-256 dans
`osm-topology-lab/src/test/resources/geonames/SOURCES.sha256`), fichiers bruts hors git (`~/data/geonames`).
Geofabrik : seulement des requêtes HEAD (5) pour connaître les tailles.

### ODbL et bases dérivées
Un index construit depuis OSM et **distribué** dans l'application est une « base de données dérivée » : elle doit être
proposée sous ODbL (ou sous forme permettant de la reproduire), avec l'attribution. Les résultats affichés
(« produced works ») demandent l'attribution seulement. Conséquence : un pack OSM régional est possible
gratuitement, mais il faut publier la base dérivée ou la méthode de dérivation. **Décision Work/propriétaire.**
GeoNames (CC BY) n'a pas cette contrainte de partage à l'identique : attribution seulement.

## 2. Prototype : `GeoNamesIndex` (osm-topology-lab, Kotlin, java.io seulement)
- Format colonnaire « GNX2 » : colonnes entières (id, lat/lon ×1e5, population, code de nature, pays, admin1,
  admin2, admin4, Wikidata, nom, nom français) + bloc UTF-8 de clés normalisées **triées** (nom principal + noms
  alternatifs toutes écritures). Recherche par préfixe dichotomique sur les octets ; travail borné pour les préfixes
  de moins de 3 caractères. Noms alternatifs non stockés en clair (−30 % de taille) : le « nom trouvé » est la clé normalisée.
- Normalisation : celle de `PlaceSearch` (casse, diacritiques latins, tirets/apostrophes, « St » → « saint ») ;
  écritures non latines conservées ; translittérations seulement quand GeoNames les fournit (« Moskva »).
- Catégories : P.* → commune (centre, précision « zone »), P.PPLX → quartier, P.PPLL → lieu-dit, A.ADM4 → commune,
  autres A.* → territoire, îles → lieu-dit, T.* → relief, H.* → eau.
- Classement : correspondance exacte d'abord, puis population. Sous-titre : comté, région, pays ; si deux lignes
  restent identiques, coordonnées arrondies.
- Code INSEE seulement pour l'objet commune (A.ADM4 en France). Un hameau porte l'admin4 de sa commune : ce n'est pas
  son identité. Doublon interne GeoNames (P.PPL et A.ADM4 de même nom et même admin4) réuni sur ce lien explicite ;
  le Wikidata du jumeau passe à la commune.

## 3. Mesures (JVM hôte de la box, PAS Android)
| Index | Lieux | Clés | Taille | gzip | Construction | Chargement | Tas | p50 | p95 | max |
|---|---|---|---|---|---|---|---|---|---|---|
| base ≥ 15 000 hab. | 34 178 | 232 312 | 7,5 Mo | 3,2 Mo | 1,6 s | 33 ms | ≈ 9 Mo | 27 µs | 252 µs | 1,6 ms |
| base ≥ 1 000 hab. | 148 375 | 606 673 | 23,2 Mo | 9,6 Mo | 2,6 s | 81 ms | ≈ 32 Mo | 86 µs | 516 µs | 4,8 ms |
| base cities500 | 236 041 | 841 640 | 33,2 Mo | 13,6 Mo | 3,3 s | 119 ms | ≈ 37 Mo | 85 µs | 788 µs | 7,1 ms |
| pack FR (P/A/T/H/L) | 119 892 | 256 144 | 12,5 Mo | 4,9 Mo | 1,0 s | 52 ms | ≈ 14 Mo | 121 µs | 2,2 ms | 7,4 ms |
| pack FJ | 16 349 | 23 376 | 1,5 Mo | 0,5 Mo | 0,1 s | 6 ms | ≈ 1 Mo | 34 µs | 417 µs | 2,0 ms |
| base + FR + FJ | 372 282 | 1 121 160 | 46,8 Mo | 18,7 Mo | 4,7 s | 187 ms | ≈ 58 Mo | 110 µs | 1,7 ms | 7,6 ms |

2 015 requêtes par index (1 000 noms exacts tirés au hasard, 1 000 préfixes de 3 caractères, 15 cas adverses), après
chauffe. Robolectric (fixture de 3 211 lieux, SDK 34/36) : p50 145/71 µs, max 7,7/4,2 ms, mais c'est encore la JVM
hôte. **Aucune mesure sur appareil Android** : à faire par Work, dans le même protocole que `HANDOFF-WORK-ANDROID-VALIDATION.md`.
Hors ligne : les 8 tests de l'index passent dans un espace de noms réseau isolé (`unshare -rn`, aucun accès réseau, vérifié par curl).

Recommandation : livrer `base ≥ 15 000` (3,2 Mo compressé) avec l'application, et proposer `cities500` ou des packs
pays en téléchargement facultatif. Le tas de 37 Mo pour cities500 est à vérifier sur appareil ; une variante sur
fichier projeté en mémoire (`MappedByteBuffer`) réduirait le tas si nécessaire.

## 4. Intégration
`GeoNamesIndex.find` → `PlaceSearch.Candidate` → `PlaceSearch.group` → `PlacementFlow` : un centre GeoNames (précision
« zone » ou « lieu-dit ») n'est jamais confirmable sans placement manuel (testé, Longyearbyen). `PlaceMerge.merge(…, geonames)` :
- fusion **seulement** sur identifiant explicite partagé et de même catégorie : Wikidata (GeoNames `wkdt` ↔ OSM
  `extratags.wikidata`), INSEE communal (GeoNames A.ADM4 ↔ IGN ↔ OSM `ref:INSEE`) ;
- garde-fous constatés sur données réelles : la commune ET le département de Paris portent Q90 sur OSM (catégories
  différentes : non fusionnés) ; OSM type la relation départementale « city » (ref:INSEE 75) : reclassée en territoire ;
  deux Wikidata différents ne se regroupent jamais (département et arrondissement de Paris) ;
- sans identifiant : lignes séparées, « possible doublon » (Ceillac OSM sans extratags).
Attributions renvoyées : « GeoNames (geonames.org), CC BY 4.0 », « © contributeurs OpenStreetMap (ODbL) », IGN LO 2.0.

## 5. Constats sur les cas adverses (fixtures réelles)
- Springfield : ≥ 5 villes américaines distinguées par comté et État ; San José : États-Unis, Costa Rica, Philippines.
- Genève / Geneve / Genf → Genève (Suisse) en tête. Le nom affiché reste « Geneva » : dans GeoNames, « Genève »
  n'est pas étiqueté « fr » (constat sur les données).
- 東京 → Tokyo ; Москва / Moskva / Moscou → Moscou (Russie) en tête grâce à la population ; Moskva (Tadjikistan) conservé.
- Αθήνα → Athènes ; Suva (Fidji) ; Taveuni (île, longitude −179,95°, « lieu-dit ») ; Longyearbyen (78,2° N) ; Ushuaïa.
- **Petites localités** : Ceillac (≈ 300 hab.) est absente de cities500 et présente avec le pack FR (INSEE 05026).
- Introuvable (xyzzyqwv) : vide, avec la note « placez le point sur la carte ».

## 6. Services en ligne gratuits (rappel, voir STUDY-OSM-GEOCODER.md)
Nominatim public : ≤ 1 req/s au total pour l'application, autocomplétion interdite, attribution, changement de
service sans mise à jour ; usage modéré seulement. Photon public : « soyez raisonnable », bridage, aucune garantie.
**Aucun service en ligne gratuit n'est juridiquement sûr pour une application diffusée à grande échelle.** Aucune
nouvelle requête Nominatim/Photon dans cette étape.

## 7. Impossible gratuitement (ou à décider)
- Recherche d'adresses précises hors de France (rue + numéro) hors ligne : il faudrait OSM complet ou OpenAddresses
  par pays (tailles de plusieurs Go, ODbL ou licences variables).
- Autocomplétion en ligne mondiale fiable sans serveur : impossible sans auto-hébergement (coût serveur non nul).
- Noms français garantis : GeoNames n'étiquette pas toujours la langue.
- Fraîcheur : les dumps changent quotidiennement ; une mise à jour de l'index suppose un pipeline de reconstruction (Work).

## Banc de pertinence hors France (cycle G2, 11/10/2026)
`GeoNamesRelevanceBench` (index complet cities500, hors git, ignoré sans dumps) : 34 requêtes fixées AVANT exécution.
- Avant correction : top-1 31/34, top-3 33/34. Défaut trouvé : « Bombay » ne trouvait pas Mumbai, car `geonames-derive.py` excluait les noms historiques (`isHistoric=1`).
- Correction : noms historiques conservés sous la langue `hist` (trouvables, jamais affichés comme nom français). Après : **top-1 32/34, top-3 33/34** ; index base 33,4 Mo (zip 13,7 Mo), tas ≈ 37 Mo, p50 261 µs / p95 1 026 µs (JVM hôte).
- Échecs restants, conservés et non « réglés » : Valencia (Venezuela, plus peuplée, avant l'Espagne) et Queenstown (Afrique du Sud avant la Nouvelle-Zélande, rang 4) : ambiguïtés réelles, à lever par la proximité (`around`) ou le choix de la personne, pas par un biais codé.
