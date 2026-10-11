# Connecteurs Work — références, pas modules compilés

Ces fichiers sont des **copies textuelles fidèles** de trois connecteurs du dépôt Programme Sport depuis le commit Work `103205be27c1d6afe764ee242d492ff8febf9b2c`.

Ils ne font **pas** partie du graphe Kotlin/JVM du laboratoire. Ils sont fournis pour que Grok puisse analyser les contraintes de **RouteController**, de **RouteService** et de **OsmTopologyEvidence** avant de proposer des changements compatibles. L'intégration Android / MapLibre / GPS et la lecture de données réelles restent à Work.

Pour toute proposition : conserver les propriétaires d'annulation/génération et les identités de géométrie, éviter la réutilisation d'un résultat périmé, ne pas supposer que proximité = identité OSM/IGN. Ne pas essayer de compiler ces fichiers sous le module `engine-core` sans adapter explicitement dépendances et plateforme.
