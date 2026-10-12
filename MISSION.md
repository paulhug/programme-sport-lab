# MISSION ACTIVE — MISTRAL VIBE / SPORT INTELLIGENCE 2027
**Version de pilotage : 11/10/2026. Domaine exclusivement moteur sportif.**

> **But : un seul cerveau d'entraînement réellement adaptatif, multi-objectifs et multisport, prescriptif, vérifiable sur le réalisé et prêt à être raccordé à Programme Sport Android — pas une addition de générateurs de séances.**

## Source de vérité et autorité
- Dépôt : `paulhug/programme-sport-lab`, branche d'écriture **exclusive dans cette session** `mistral/sport-hardening-2027` ; **PR #6 en brouillon**, sans fusion automatique. Les anciennes branches `mistral/sport-2027` (PR #4) et `mistral/sport-extended-2027` (PR #5) sont conservées ; ne pas les déplacer ni y écrire depuis cette session.
- Lire `AGENTS.md` → ce document → `ACCEPTANCE.md` → `HANDOFF.md`, puis `docs/source/`, `docs/contracts/`, l'ancien mandat `mandates/MANDAT-MISTRAL-SPORT-2027.md` pour provenance. Les états historiques « non connecté », « aucun test exécuté » et snapshots du 11/10 ne décrivent plus l'exécution actuelle.
- Claude possède expérience/présentation/pédagogie, Cursor intégration Android/données/Health Connect/Samsung/stockage/CI, Grok géométries Outdoor et points de transition. Mistral anticipe leurs besoins par contrats, adaptateurs candidats, fixtures et contre-preuves **sur sa branche seulement**.
- L'utilisateur garde la décision des nouveaux objectifs imposés, coûts, données personnelles, droits, secrets, politiques médicales/sécurité et livraisons.

## Capacités fonctionnelles cibles (non exhaustives)
**1 — Programmation multisport unifiée :** une trajectoire glissante commune pour course, Luc Léger, Cooper, force, grip, HYROX, natation, vélo, sports en club et autres objectifs choisis. Arbitrer conflits de priorités, échéances, récupération et disponibilité **sans empiler des calendriers autonomes**, sans dette de séances, et sans confondre priorité de programmation et intensité de l'effort.

**2 — Enchaînements multi-discipline :** triathlon sprint/olympique/long, duathlon, swimrun en plusieurs manches, aquathlon, bike→run et compositions libres. Une séance = identité globale, phases identifiées/ordonnées, transitions T1..Tn, métriques propres à chaque sport, références mesurées, séances réelles et corrections. `MultisportContract`, `BrickPrograms`, `Coach.build` et la fiche `swim_freestyle` déjà ajoutés sont des fondations, pas une preuve que toute préparation de triathlon est prête. La natation piscine surveillée ne vaut pas validation eau libre.

**3 — Prescription complète et honnête :** toute course dispose d'une plage/cible d'allure **chiffrée et fondée** ; si référence invalide, refuser l'allure spécifique avec raison. Natation min/100 m, vélo vitesse/puissance seulement depuis référence réellement applicable, force charge avec unité et convention (total, par main, barre, machine) ou mention explicite « poids du corps ». Décrire **échauffement, exercices/technique, séries, temps/répétitions, repos, tempo, RIR/RPE lorsque pertinent, mobilité, retour au calme et étirements**. Aucune valeur arbitraire à partir d'un objectif souhaité.

**4 — Longitudinal et contraintes :** objectifs créés, suspendus, archivés, repris ; semaines/mois/années de pratique, changements de date et fuseau, fatigue et restriction documentées, retours prudents, tests standardisés réellement comparables, matériel disponible, corrections et imports tardifs. **Prévu ≠ observé ≠ inféré ≠ confirmé**, absence ≠ zéro, pas d'activité fictive ni fausse progression.

**5 — Boucle complète et progression :** objectif → référence réelle → proposition argumentée → séance correctement réalisée et enregistrée → historique/provenance → progrès de la bonne qualité → prochaine proposition. Mettre à l'épreuve `Engine.replay`, `ExerciseProgress`, `GoalProgress`, `Progression.advise`, `SessionReducer`, `CoachRecovery`. Une séance multi-phase ne doit ni dupliquer ses doses ni perdre sa prescription d'origine : `Activity.targets` est indispensable aux expositions comparables.

**6 — Intégrabilité et sûreté :** modèles explicables à Claude (motifs, refus, références, incertitudes), sérialisation et événements à Cursor (sans inventer de schéma persistant), contrat sport/géométrie avec Grok (phases, métriques, T1/T2, distances). Tests unitaires, de propriété, scénarios longitudinaux, volume/performance, banc Android isolé `sport-android-probe` et instrumentation exécutée seulement quand l'environnement permet réellement le niveau.

## Comportement d'ingénieur principal
- Inspecter **le vrai code avant de conclure à une lacune** : pas de second `Coach`, pas de projet Android/UX concurrent. Les règles métier doivent s'appuyer sur références sportives valides ; hypothèses, heuristiques et seuils prudents sont identifiés et testés, jamais présentés comme scientifiques démontrés.
- Si un problème dépend de Cursor, Claude ou Grok, produire tous les faits, contrats et contre-tests qu'un spécialiste peut préparer, puis poursuivre ses autres chantiers. Un refus natation lié à un catalogue incomplet appelle l'étude de son contenu et de références sûres, pas nécessairement l'arrêt du moteur complet.
- Faire des **cycles de progression fonctionnelle** : scénario utilisateur entier → diagnostic du manque réel → code → contre-preuves → non-régression/benchmarks → relais Cursor/Claude/Grok → checkpoint → cycle suivant. Pas d'interruption « 7/7 tâches terminées, puis-je continuer ? ».
- À chaque checkpoint actualiser `HANDOFF.md` avec SHAs et niveau de preuve exact. Ne pas confondre 1 000 tests hérités rejoués avec 1 000 nouveaux tests ni compilation d'instrumentation avec son exécution.

## Scénarios représentatifs à faire fonctionner
A. Objectifs 10 km, Luc Léger, force et grip en parallèle, plus natation/club : quatre à cinq prochaines séances cohérentes, charges et allures issues de preuves, motifs des arbitrages, aucune dette.
B. Préparation triathlon à horizon variable avec enchaînements, transitions, activité enregistrée phase par phase ; un test vélo corrigé modifie la phase vélo et non arbitrairement la natation/course.
C. Historique de 18 mois puis 3–5 ans, interruption, objectif archivé, données importées tardivement, prescriptions originales et correction de phase : résultat déterministe et comparabilité correcte, pas de zéro/double comptage.
D. Matériel manquant, douleurs/restrictions, absence de test récent, course après vélo, changement d'échéance/fuseau : refus ciblés, programme restant disponible si sûr, reprise prudente sans intensité inventée.
Ce sont des **tests de couverture à étendre**, pas des cases suffisantes pour déclarer la mission terminée.

## Fermeture réelle
La partie **moteur du laboratoire** peut être dite « candidate à la qualification de Mistral Audit » seulement quand les exigences et cas adverses accessibles ont été éprouvés, les défauts métier corrigés, les contrats/provenances livrés et les limites non réalisables honnêtement identifiées. **Jamais « Programme Sport complet »** sans Android intégré, vrais tests natifs et validation produit. Une interruption de session est un handoff, pas un succès produit.
