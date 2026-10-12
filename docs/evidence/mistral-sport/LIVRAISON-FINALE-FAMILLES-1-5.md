# LIVRAISON FINALE MISTRAL — SPORT INTELLIGENCE 2027, FAMILLES 1 À 5

Document de passation vers Work (qualification Android/intégration) et Claude (expérience).
À lire avec `HANDOFF.md` (checkpoints 1-38), `docs/evidence/mistral-sport/MATRICE-FAMILLES-1-5.md`,
`CONTRATS-INTEGRATION-WORK.md` et `CONTRAT-MULTISPORT-GROK-WORK.md`.

## HEAD et états exacts

- Branche : `mistral/sport-2027` ( HEAD au moment de la rédaction : voir le checkpoint 39 du HANDOFF).
- PR #4 : brouillon, jamais fusionnée, jamais passée en « prête ».
- Tests **JVM exécutés** : engine-core 1 245, 0 échec (dont le miroir exact du banc Work : 26/26).
- Tests **Robolectric exécutés** : 17 verts (sport-android-probe).
- Tests **instrumentés : 4 compilés, NON exécutés** (aucun KVM/émulateur dans l'environnement — jamais déclarés exécutés).
- **Aucune** preuve émulateur / appareil physique / Galaxy / intégration produit : ces niveaux appartiennent à Work.

## Blocages Work — revérification sur HEAD actuel

Work O (candidat `4fdfc50`, source `ce9270b`) : 1 test rouge + 10 violations. Revérifié :

- **Test rouge « seance multisport »** : reproduit sur le candidat `4fdfc50` via worktree (9/9 verts
  sur SportDecisionsTest à ce SHA dans MON harnais — le rouge O venait du périmètre du banc Work,
  qui incluait MultisportContractTest sans le candidat BrickPrograms ; corrigé côté banc par Work
  lui-même, cf. son commentaire O). Sur le HEAD actuel : vert, et couvert en permanence par le miroir.
- **10 violations O** (8 digest + 2 progression) : corrigées au checkpoint 33 (`d6b98c7`), contre-testées,
  et désormais **prouvées par le miroir JUnit exact du banc** (`WorkCounterexamplesMirrorTest`,
  fixtures identiques au blob `e680d0c7`) : 26/26 verts.
- **Point d'inspection O (PAIN_PROTECTION sur augmentation)** : pris en compte — cause réservée aux
  transformations protectrices (`decrease`/`return`/`restore`) ; une augmentation avec douleur reste PROGRESSION.
- **21 violations J** : déjà corrigées avant O (confirmé par Work : « 21 anciennes violations J sont corrigées, merci »).

**Statut exact : corrections candidates livrées et prouvées côté lab. La qualification formelle (banc Work
rejoué par Work sur son checkout) reste à Work — je ne déclare pas « blocage levé par Work », je déclare
« toutes les violations connues sont fermées côté moteur avec preuves reproduisibles ».**

## Comment rejouer la qualification (procédure Work)

1. Vérifier HEAD/PR (`gh pr view 4`), actualiser les copies exactes de blobs dans `tools/lab-compatibility/candidates.json`.
2. Rejouer `SportCounterexamples.kt` + `SportAdditionalCounterexamples.kt` sur le nouveau candidat :
   attendu 27 + 11 = 38 cases vertes (0 violation).
3. Rejouer les suites candidates : `SportDecisionsTest` (13), `MultisportContractTest` (35),
   `RunTrainingZonesTest` (13), `PlateauResponseTest` (11), `LongDistanceCalibrationTest` (6),
   `AthleteProfileTest` (5), `WeightedPullupsTest` (5), `WorkCounterexamplesMirrorTest` (26).
4. Alternative directe : mon miroir `WorkCounterexamplesMirrorTest` exécute la logique exacte du banc
   en JUnit — `gradle :engine-core:test --tests '*WorkCounterexamplesMirrorTest*'`.
5. Robolectric : `gradle :sport-android-probe:testDebugUnitTest` (17 verts attendus).
6. Instrumentés : `gradle :sport-android-probe:connectedDebugAndroidTest` — nécessite émulateur/appareil
   (4 tests compilés, jamais exécutés ici).

## Familles 1-5 — états de livraison

### Famille 1 — Coach intelligent
Terminé côté moteur : objectifs multiples avec arbitrages (`Coach.build`), périodisation, récupération
(`CoachRecovery`), adaptation aux séances réalisées (`Engine.replay`, `SessionReducer`), douleurs/red flags
(`Engine.stepSafetyErrors`), explications sur faits (`SportDecisions` + fixtures CW-ENGINES-001),
simulation (`ScenarioSimulation`), disponibilités structurées (`StructuredAvailability`),
profil déclaratif (`AthleteProfile`), stagnation + phases de bloc (`ProgressionStates`).
Incomplet côté moteur : néant d'identifié. Dépendances : affichage (Claude), Android (Work).

### Famille 2 — Course et sélections
Terminé : Luc Léger/Cooper versionnés (`ShuttleBenchmark`), 5-42 km + distances libres, zones
test-fondées (`RunTrainingZones` : aucune VMA inventée, Cooper = estimation dite), types de séances
(`RunSessions` : tempo/seuil/fractionnés court-long/VMA/sortie longue, toutes portions courues chiffrées ;
côtes refusées sans relief — dépendance GEO Grok), allures ou refus explicite, conversions km/h (tapis).
Sélections : tests pack (pushup, pullup, hang, plank…) ; **barèmes institutionnels volontairement absents**
(décision produit : aucune source officielle versionnée fournie à ce jour — ne pas inventer).

### Famille 3 — Musculation, force, calisthenics
Terminé : charges avec convention (`Load.label` : total/par main/par côté/ajouté/machine),
« poids du corps » explicite, progression (`Progression.advise` : palier unique après 2 réussites,
recul d'un palier après 3 échecs), plateau (`PlateauResponse.deload` : 90 % proposé jamais imposé),
substitution par douleur (direct même qualité, matériel confirmé ; constat honnête : une seule paire
substituable dans le pack — pullup→low_row), tractions lestées (`WeightedPullups` : palier du matériel
confirmé uniquement), grip (`GripPrograms`), échauffements/mobilité/retour au calme dans chaque plan.

### Famille 4 — HYROX et hybride
Terminé : 8 stations prescrites avec charges par catégorie et règlement du pack (jamais de standards
inventés), enchaînements course/stations, adaptation par expositions réelles, fatigue anatomique
(`AnatomicalLoad`), simulations. Niveaux nommés : **décision d'habillage Claude** — le moteur s'adapte
par expositions réelles (plus honnête que des niveaux arbitraires) ; aucun blocage moteur.

### Famille 5 — Multisport
Terminé : natation piscine surveillée uniquement (eau libre jamais implicite), vélo avec références
mesurées (`BikeReferences`), triathlon/duathlon/swimrun/bike-run/composition libre (`BrickPrograms`,
phases identitaires stables, répétitions, transitions sans durée inventée), calibrage Ironman
(`LongDistanceCalibration`, raccord Coach), journal multisport sans double comptage
(`MultisportJournal`, correction par phase), progression par discipline (`MultisportProgress`).
Sports en club : contribuent à la charge via `SportTransfer`, sans conversion inter-discipline.

## Dépendances P3 — décisions en attente (produit, pas moteur)

1. **Niveaux HYROX nommés** : Claude décide de l'habillage ; le moteur fournit l'adaptation par expositions.
2. **Sandbag** : aucun équipement pack — station remplacée prudemment (reverse_lunge/step_up proches) ;
   ajout = décision contenu (pack), pas moteur.
3. **Barèmes institutionnels** : nécessite une source officielle identifiée et datée. Sans elle : aucun
   seuil, aucune estimation présentée comme exigence.

## Points d'entrée Android (Work)

- Modules purs Kotlin/JVM : `domain-model`, `engine-core`, `content` (pack `base-fr` 1.7.0).
- Banc Android isolé : `sport-android-probe` (Robolectric 17 verts, 4 instrumentés compilés).
- Fixtures réelles : `docs/evidence/mistral-sport/fixtures/*.json` (progression, return-after-gap,
  pain-protection — resynchronisées SHA-256, cp33).
- Contrats : `Activity.targets` (prescription d'origine — critique pour `Engine.replay`),
  `MultisportContract` (phases/transitions), `SportDecisionJson` (transport `@Serializable`).

## Limitations connues (honnêtes)

- Natation : aucune allure min/100 m sans protocole de test défini — comportement CORRECT, pas une lacune.
- Cotes de course : refusées sans donnée de pente (GEO Grok).
- Instrumentés non exécutés ; aucune preuve appareil/Galaxy.
- La substitution par douleur est silencieuse sur le pack actuel (paire unique hors templates) — documenté.
- Tests de convergence Work à rejouer par Work sur son checkout (procédure ci-dessus).
