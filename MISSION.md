# MISSION ACTIVE — GROK BOT / OUTDOOR INTELLIGENCE 2027
**Version de pilotage : 11/10/2026. Domaine exclusivement géospatial.**

> **But : fournir des capacités géographiques mondiales réelles, cohérentes entre elles, vérifiables et faciles à intégrer dans Programme Sport Android, non une collection d'objets Kotlin ni une liste finie de tickets.**

## Source de vérité et autorité
- Dépôt : `paulhug/programme-sport-lab`, branche d'écriture **exclusive dans cette session** `grok/outdoor-finalisation-2027` ; **PR #7 en brouillon**, base `grok/outdoor-2027` (PR #3), jamais fusion automatique. La branche source reste inchangée ; ne pas y écrire depuis cette session.
- Voir d'abord `AGENTS.md` → ce document → `ACCEPTANCE.md` → `HANDOFF.md`, puis les lois et contrats conservés sous `docs/source/` et `docs/contracts/`. Les fichiers historiques `mandates/MANDAT-GROK-OUTDOOR-2027.md`, `docs/DIRECTION-PROGRAMME-2027.md`, `README.md` et `SOURCE-MANIFEST.md` gardent leur **valeur de provenance**, mais leurs états de démarrage 11/10 (« non connecté », « pas de tests ») sont caducs.
- Claude possède UX/MapLibre présentée, Cursor Android/permissions/persistance/CI/Galaxy/intégration finale, Mistral la prescription sportive multisport. Grok peut fabriquer **contrats, adaptateurs candidats, preuves et prototypes purs** destinés aux autres, **pas décider ni pousser à leur place**.
- Le propriétaire a fixé **gratuité maximale** pour le géocodage mondial : IGN en France quand approprié, GeoNames/offline comme piste avancée, placement manuel précis en repli, aucun service tiers payant ni auto-hébergement facturé sans accord. Licences et attributions non négociables.

## Capacités réellement attendues (non exhaustives)
**1 — Recherche/localisation exploitable :** taper Paris, Ceillac, Genève, Tokyo ou de petites localités ; distinguer communes, homonymes, rues, régions, POI ; rechercher → aperçu non confirmé → centrage carte → choix manuel exact → confirmation. Démontrer l'absence de faux rapprochements et la provenance. `PlaceSearch`, `PlacementFlow`, `OsmGeocoding`, `GeoNamesIndex` existent comme candidats ; leur seule existence ne clôt PAS cette chaîne. Prouver taille/latence/mémoire de vrais index, données FR et hors FR, mises à jour/attributions et repli sans connexion. Un index de villes ≠ recherche de toutes les adresses du monde.

**2 — Itinéraires et édition :** boucles, A→B, étapes multiples, marche, course/trail, vélo long, changements de tracé, variantes calculées par sources **déjà autorisées** ; profil altimétrique, pentes locales, types de voies, accès spécifiques au mode, preuve topologique, risques/incertitudes, daylight si fiable. Ne jamais transformer la proximité IGN/OSM en identité ni l'absence de trafic/tag en verdict « sûr ». Géométrie invalide/inconnue explicitement inconnue.

**3 — Multisport géographique :** triathlon, duathlon, swimrun à nombreuses manches, natation→vélo→course et compositions quelconques. Une identité globale, phases géographiques ordonnées, tracés par mode, points T1..Tn éditables, écarts jamais reliés fictivement, provenance et fraîcheur par segment, calcul/recalcul partiel, variantes, offline et export/relecture. Une trace aquatique doit être importée ou dessinée, jamais routée avec un réseau terrestre ni validée « sûre ». Un gabarit IRONMAN sans géométrie n'est PAS un itinéraire fabriqué.

**4 — Hors ligne/interopérabilité :** GPX, tronçons, modes explicites, étapes, altitude, temps réellement reçus seulement, limites de format ; corridor et packs couvrant les parcours longs y compris proche de ±180°, états périmés, tolérances et coûts. Le transport HTTP du produit, GPS, MapLibre et stockage appartiennent à Cursor, mais proposer des adaptateurs et bancs reproductibles.

**5 — Fiabilité monde réel :** essais publics/licites traçables (identifiants, licence, date, empreinte) + corpus synthétique, hémisphères, hautes latitudes, Greenwich/antiméridien, noms non latins, frontières et couvertures des sources IGN/OSM/SRTM. Tester désalignement, annulation, vie des données, 20 000 points et longues routes ; corriger les défauts de ses propres moteurs.

## Comportement attendu d'un responsable de domaine
- **Ne te contente pas de suivre les libellés des demandes** : pars d'un trajet utilisateur complet, examine les vrais contrats/producteurs/consommateurs, cherche les obstacles et construis les éléments utiles et autorisés. Un obstacle Cursor/Claude n'empêche pas le travail indépendant.
- **Un outil absent déclenche une recherche de solution**, dans les limites des permissions ; une impossibilité prouvée déclenche un protocole exact pour Cursor. Pas d'achats, serveur, quota payant, migration de produit, workflow nouveau actif ou signature sans décision.
- À chaque cycle : choisir les manques fonctionnels réellement prouvés → développer → contre-tester → mesurer → préparer raccord Cursor/Claude/Mistral → checkpoint → **enchaîner la prochaine lacune**. Ne sollicite pas le propriétaire après un premier gabarit ou 10 tests.
- Ne fabriquer ni deuxième application/cartographie native, ni deuxième moteur sport, ni nouveau fournisseur en production sous couvert d'initiative.
- Mettre à jour `HANDOFF.md` avec dernier HEAD **réellement publié**, ce qui est prouvé, les lacunes, et le prochain travail autonome. Les anciens journaux sont des preuves, pas des ordres de clôture.

## Scénarios de réception représentatifs
A. « Paris » et « Ceillac » : choix de commune non ambigu, localisation provisoire puis aiguille précise, aucun effet d'écriture avant confirmation ; Genève/Tokyo et petite commune hors couverture fournisseur, sans résultat français trompeur.
B. Une boucle vélo 210 km à étapes modifiées : géométrie authentique/partielle, relief, variantes, emprises offline et invalidation sélective ; export/relecture sans point fictif.
C. Un triathlon personnalisable : natation dessinée, vélo et course obtenus via sources autorisées, T1/T2, modification locale et recalcul approprié, lacunes et temps inconnus explicites ; travail géographique compatible avec contrat sportif Mistral.
D. Traces et sources hostiles : DTD/GPX, noms internationaux, tags contradictoires, 180°, chemins parallèles, plusieurs milliers de voies ; aucune identité, temps ou sécurité fabriqués.
Ce sont **des scénarios transversaux à étoffer**, pas quatre cases de fin. Les niveaux d'évidence et la réception figurent dans `ACCEPTANCE.md`.

## Fermeture réelle
Le programme **laboratoire** peut être déclaré « candidat à la qualification de Mistral Audit » seulement lorsque les scénarios pertinents sont démontrés et que tous les écarts propres à Grok, accessibles dans son environnement, sont résolus ou justifiés. **Jamais « Outdoor utilisateur terminé »** sans intégration et tests natifs Cursor/Galaxy. Une fin de session ou de quota est un **point de reprise**, non un accomplissement produit.
