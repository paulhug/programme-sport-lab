# Règles communes du laboratoire

Lire `README.md`, `SOURCE-MANIFEST.md`, puis son mandat et `docs/DIRECTION-PROGRAMME-2027.md` avant d'intervenir. Les contrats et le code source sont des snapshots : relire les commits d'origine et les écarts si accès en lecture autorisé, mais ne jamais supposer des snapshots à jour.

- Intervenir uniquement sur sa branche `mistral/sport-2027` ou `grok/outdoor-2027`. Le `main` laboratoire est le point de référence, les PR sont soumises à revue.
- Work et Claude restent seuls responsables respectivement de l'intégration Android et de l'Experience. Aucun push sur le produit principal.
- Ne pas inventer modèles de données, faits médicaux, charges, allures, segments de terrain, attributions ni résultats de test.
- Toute sortie doit distinguer code, tests JVM, compilation, instrumentations Android et validation physique ; aucune équivalence trompeuse.
- Ne pas toucher secrets, licences payantes, données personnelles, clés Preview ni workflows de livraison. Pas de nouveaux fournisseurs/connecteurs réseau sans autorisation.
- Les initiatives sont encouragées **à l'intérieur du programme complet**, pas comme nouveaux produits concurrents. Relever chaque décision UX non couverte pour Claude ; les risques irréversibles pour le propriétaire.
- Sauvegarder des checkpoints et produire des PR avec tests, provenance, limites et plan de portage vers Work. Ne jamais demander une nouvelle tâche pour un sous-chantier restant dans le mandat.
