# Réponses réelles du géocodage IGN Géoplateforme (11/10/2026)

Service public `https://data.geopf.fr/geocodage/` (celui qu'appelle déjà `RouteService.search` du produit), 6 requêtes,
réponses enregistrées sans modification. Données : BAN et BD TOPO (IGN), **Licence Ouverte 2.0 / Etalab**.

| Fichier | Requête |
|---|---|
| search-paris.json | `search?q=Paris&limit=15&index=address,poi&autocomplete=0` |
| search-ceillac.json | `search?q=Ceillac&…` |
| search-saint-martin.json | `search?q=Saint-Martin&…` |
| search-lac-sainte-anne.json | `search?q=Lac Sainte-Anne Ceillac&…` |
| completion-ceillac.json | `completion/?text=Ceillac&type=PositionOfInterest,StreetAddress&maximumResponses=15` |
| completion-paris.json | `completion/?text=Paris&…` |

Empreintes SHA-256 : `docs/grok/corpus/corpus.tsv`. Aucune donnée personnelle (lieux publics, voies).
