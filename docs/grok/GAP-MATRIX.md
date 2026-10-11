# Matrice des écarts — Outdoor 2027 (état au 11/10/2026, HEAD 1123bba avant cycles A–D)

Légende : ✅ fait et prouvé · ◐ partiel · ❌ non · — sans objet. Colonnes :
**Mod** modèle défini · **Algo** algorithme implémenté · **Chaîne** chaîne fonctionnelle prouvée de bout en bout ·
**Réel** validé sur données publiques réelles · **AC** compilé Android · **RB** Robolectric · **Instr** instrumenté
(émulateur/appareil) · **Intég** intégré au produit · **Galaxy** appareil du propriétaire.
Instrumenté, intégré et Galaxy sont ❌ partout : rien n'a été exécuté sur appareil ni intégré (Work).

| Capacité | Mod | Algo | Chaîne | Réel | AC | RB | Instr | Intég | Galaxy | Remarque honnête |
|---|---|---|---|---|---|---|---|---|---|---|
| Import/export GPX (trk/rte/wpt, tronçons) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | altitude arrondie 0,1 m ; mode RUN par défaut |
| Heures reçues GPX | ◐ | ✅ | ✅ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | modèle = proposition, pas dans `GeoPoint` ; fixtures synthétiques |
| Fraîcheur après édition (RouteFreshness) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | |
| Couverture hors ligne / corridor | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | pas de tuiles réelles téléchargées ; antiméridien non franchissable |
| Pentes (GradeSections) sur relief réel | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | RGE ALTI Ceillac, SRTM international |
| Qualité du relief / D+ D- | ✅ | ✅ | ✅ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | artefacts SRTM détectés sur peu de cas |
| Durées indicatives | ✅ | ✅ | ◐ | ◐ | ✅ | ◐ | ❌ | ❌ | ❌ | règles existantes ; jamais de durée multisport complète |
| Topologie OSM / tags / IGN↔OSM | ✅ | ✅ | ✅ | ✅ | ✅ | ◐ | ❌ | ❌ | ❌ | identité jamais par proximité |
| Comparaison de variantes | ✅ | ✅ | ◐ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | variantes déjà calculées seulement |
| Anomalies de trace | ✅ | ✅ | ✅ | ◐ | ✅ | ◐ | ❌ | ❌ | ❌ | |
| OutdoorPipeline mono-discipline | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | |
| Annulation / résultat périmé (Android) | ✅ | ✅ | ◐ | — | ✅ | ✅ | ❌ | ❌ | ❌ | contrat hôte ; RouteController non validé |
| **Multisport : modèle et formats** | ✅ | ✅ | ◐ | ❌ | ✅ | ✅ | ❌ | ❌ | ❌ | un IRONMAN = **gabarit vide à compléter** (aucune géométrie) |
| Multisport : géométrie par discipline | ◐ | ❌ | ❌ | ◐ | — | — | ❌ | ❌ | ❌ | tracés fournis à la main au test ; **aucun routage par discipline** |
| Multisport : lacunes / transitions / nage | ✅ | ✅ | ◐ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | nage = tracés synthétiques déclarés ; pas de plan d'eau réel |
| Multisport : recalcul partiel, variantes, provenance | ◐ | ◐ | ❌ | ❌ | — | — | ❌ | ❌ | ❌ | `stale()` existe, pas de planificateur |
| Multisport : GPX disciplines/transitions | ✅ | ✅ | ✅ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | durées et segments vides non représentables |
| **Recherche de lieux : regroupement/classement** | ✅ | ✅ | ◐ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | 6 requêtes réelles choisies (Paris, Ceillac, Saint-Martin, lac) — **banc trop étroit** |
| Lieux : quartiers, adresses, rues, équipements, fautes, langues | ❌ | ◐ | ❌ | ❌ | — | — | ❌ | ❌ | ❌ | non testé |
| Lieux : international multi-fournisseur | ◐ | ◐ | ❌ | ❌ | — | — | ❌ | ❌ | ❌ | un candidat synthétique (Tokyo) seulement |
| Parcours de placement (recherche → confirmation) | ✅ | ✅ | ◐ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | pas d'adaptateur carte (MapLibre) |
| Cohérence inter-moteurs bout en bout multisport | ❌ | ❌ | ❌ | ❌ | — | — | ❌ | ❌ | ❌ | à construire (cycle C) |
| Tests par propriétés / contre-exemples indépendants | ◐ | — | — | — | — | — | ❌ | ❌ | ❌ | contre-tests ciblés seulement |
| Contrat géographique pour Mistral | ❌ | — | — | — | — | — | — | ❌ | — | |
| SunlightWindows (Mistral) | ✅ | ✅ | ◐ | ◐ | ✅ | ❌ | ❌ | ❌ | ❌ | revue faite ; non retouché |

Cycles prévus : A planification multisport, B recherche de lieux élargie, C cohérence inter-moteurs, D robustesse/perf.
L'état après chaque cycle est ajouté ci-dessous.

## État après cycles A–D (11/10/2026)

| Capacité | Mod | Algo | Chaîne | Réel | AC | RB | Instr | Intég | Galaxy | Preuve / reste |
|---|---|---|---|---|---|---|---|---|---|---|
| Multisport : géométrie par discipline (planificateur) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | contrats produit IGN/BRouter rejouant 3 réponses réelles ; transport HTTP réel = Work |
| Multisport : relief RGE ALTI des segments routés | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | relief échantillonné non exportable en GPX (dit à l'export) |
| Multisport : recalcul partiel, résultat tardif, variantes, provenance | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | 60 éditions aléatoires, 20 calculs concurrents |
| Multisport : IRONMAN réel | ✅ | ✅ | ❌ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | **toujours un gabarit** : aucune géométrie réelle d'un parcours Ironman |
| Multisport : limites GPX produit | ✅ | ✅ | ✅ | — | ✅ | ❌ | ❌ | ❌ | ❌ | 50 traces / 20 000 points / 4 Mo : refus explicite, signalé à l'export |
| Lieux : banc adverse (quartier, rue, adresse, sommet, lac, équipement, faute, étranger, ancien nom, abréviation) | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | 13 requêtes réelles ; échecs fournisseur constatés (Celliac, Châlons-sur-Marne, « ceilla ») |
| Lieux : international multi-fournisseur | ✅ | ✅ | ◐ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | adaptateur OSM (Nominatim/Photon) + fusion IGN/OSM par INSEE seulement ; 32 réponses réelles ; **aucune instance de production** (auto-hébergement ou décision propriétaire) |
| Adaptateur données MapLibre | ✅ | ✅ | ◐ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | GeoJSON seulement ; rendu réel MapLibre non testé |
| Cohérence inter-moteurs bout en bout | ✅ | ✅ | ✅ | ✅ | — | ❌ | ❌ | ❌ | ❌ | recherche → … → export → relecture → reconstruction (JVM) |
| Tests par propriétés | ✅ | — | ✅ | — | — | — | ❌ | ❌ | ❌ | 400 itinéraires aléatoires, 4 zones dont antiméridien et 78° N |
| Contrat géographique Mistral | ✅ | — | — | — | — | — | — | ❌ | — | `GEO-CONTRACT-MISTRAL.md` |

Défauts corrigés pendant ces cycles (tous dans du code lab) : profil échantillonné d'un aller-retour (RouteProfile :
couverture 50 % → 100 %), « plus longue de 0 m » (RouteComparison), emprise MapLibre de 360° à l'antiméridien,
transition GPX en double prise au hasard, « St » abrégé en milieu de nom.

Robolectric (SDK 34 et 36) : `MultisportPlannerProbeTest` rejoue les mêmes réponses réelles sur le runtime Android — 30 exécutions vertes au total dans le module sonde (dont adaptateur OSM). Instrumenté : toujours ❌ (KVM hôte défaillant, délégué à Work).

## Recherche internationale hors ligne (11/10/2026, 17 h)
| Capacité | Mod | Algo | Chaîne | Réel | AC | RB | Instr | Intég | Galaxy | Preuve / reste |
|---|---|---|---|---|---|---|---|---|---|---|
| Index local GeoNames (préfixe, toutes écritures, homonymes) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | mesuré JVM sur dumps complets ; tests hors réseau |
| Packs régionaux (GeoNames pays) | ✅ | ✅ | ◐ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | FR, FJ mesurés ; téléchargement/mise à jour = Work |
| Fusion GeoNames/OSM/IGN par Wikidata/INSEE seulement | ✅ | ✅ | ✅ | ✅ | ✅ | ◐ | ❌ | ❌ | ❌ | garde-fous Q90 et départements/arrondissements |
| Packs OSM (Geofabrik) | ◐ | ❌ | ❌ | ❌ | — | — | ❌ | ❌ | ❌ | étude seule (ODbL partage à l'identique) |
