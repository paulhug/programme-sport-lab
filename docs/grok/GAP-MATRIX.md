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
