# CHECKPOINT 40 — SÉANCE ALTERNATIVE À LA DEMANDE (P0 EXPERIENCE 2027)

Nouveau grand chantier Experience, au-dessus du HEAD 881530f (checkpoint 39, livraison familles 1-5).
Branche exclusive `mistral/sport-2027`. Aucun autre moteur touché ; aucun modèle de données modifié.

## Recette traitée

« Aujourd'hui, je n'ai pas envie de courir. Je veux une séance de musculation Full Body
de 45 minutes. » — le Coach privilégiait la course, et l'utilisateur n'avait pas de
remplacement immédiat : la conversation enchaînait les questions sans produire de plan.

Critère de réussite : **avec une demande déjà suffisamment précise, le moteur produit
immédiatement une proposition exploitable, pas une chaîne de questions.**

## Livré

- `engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt` — module autonome,
  contrats indépendants d'Android. Aucune dépendance nouvelle ; réutilise `Coach`,
  `CoachPeriodization`, `CoachRecovery`, `AnatomicalLoad`, `PlateauResponse`,
  `ExerciseProgress`, `Validator`, `Engine.stepSafetyErrors`.
- `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandTest.kt` — contre-épreuves
  de la recette en tests JVM (voir ci-dessous).

## Contrat Kotlin minimal (bouton « Changer ma séance » depuis Aujourd'hui)

```kotlin
// Entrée : le choix utilisateur, déjà précis — aucune question en retour.
val request = SessionOnDemandRequest(
    kind = SessionKind.STRENGTH,          // STRENGTH | RUN | MOBILITY | CALISTHENICS
    minutes = 45,                          // 10..180 ; null = budget des réglages
    bodyweightOnly = false,                // filtre « sans matériel » explicite
    excludedSports = setOf("run"),         // « pas de course aujourd'hui »
    at = now,
)
// Sortie : une séance complète et cohérente, ou une impossibilité justifiée.
val proposal = SessionOnDemand.propose(pack, input, now, request)
if (proposal.plan != null) {
    // proposal.plan.plan : Plan complet (échauffement, MAIN, tronc, mobilité, retour au calme)
    // proposal.plan.estimatedMinutes : durée estimée
    // proposal.plan.adjustments / reasons : adaptations dites honnêtement
    val session = SessionOnDemand.accept(proposal, now)   // -> Session? (départ de séance)
} else {
    // proposal.blockers : impossibilité justifiée, affichable telle quelle
}
val refused = SessionOnDemand.decline(proposal)           // -> rien n'est écrit, jamais
```

États distincts : `PROPOSED` (consultation) → `ACCEPTED` (séance démarrée) →
le réalisé appartient à `Session`/`Activity` comme toute séance (arrêt partiel =
faits partiels, jamais complétés). `REFUSED` = journal intact.

## Lois métier implémentées (aucune n'est négociable)

1. **Pure fonction** : `propose` n'écrit rien — pas d'`Input`, pas de `Decision`, pas
   d'`Activity`, pas de `Settings`. La séance Coach initialement prévue n'est ni
   réalisée, ni manquée, ni à rattraper.
2. **Aucune charge inventée** : sans exposition réalisée comparable
   (`ExerciseProgress.exposures`, contexte normal, technique confirmée), l'étape porte
   « poids du corps » + méthode de choix explicite (RIR cible). Avec historique, la
   charge reprise est DITE comme reprise (« reprise de votre dernière exposition
   réalisée comparable — aucune extrapolation »).
3. **Sécurité Coach à l'identique** : red flag douleur = refus immédiat ; douleur de zone
   = substitution `PlateauResponse` (remplaçant direct réel, charge comparable sinon
   retrait dit) puis `stepSafetyErrors` + `Validator` sur chaque étape ; contrainte
   anatomique (`AnatomicalLoad.hardOverlap`) = refus nommé ; récupération/périodisation
   bloquantes = refus nommé. La demande ne contourne jamais une restriction.
4. **Budget honnête** : réduction du nombre de séries, jamais suppression d'échauffement,
   tronc, mobilité ni retour au calme ; si même à dose minimale le budget ne tient pas,
   refus justifié (pas de séance tronquée déguisée).
5. **Aucun changement de fond** : objectifs, priorités et préférences Coach inchangés ;
   la trajectoire du lendemain reste celle du Coach. Une demande de musculation ne
   devient jamais un changement de priorité sportive.
6. **Exclusions disciplinaires respectées** : une discipline exclue aujourd'hui
   (ex. « pas de course ») n'apparaît dans aucun bloc, même pour « compléter ».

## Contre-épreuves (tests JVM, `SessionOnDemandTest`)

1. Course prévue → Full Body 45 min : séance complète immédiate (WARMUP/MAIN/CORE/MOBILITY/COOLDOWN), tempo+RIR sur les MAIN, durée ≤ budget, zéro question.
2. Musculation prévue → mobilité légère 20 min : template mobilité, 19 min, aucun travail difficile, tout au poids du corps.
3. Aucun matériel : pullup retiré avec notice « matériel non confirmé (pullbar) », aucune variante inventée ; séance restante honnête. `bodyweightOnly` : même loi, filtrage explicite.
4. Matériel + charges historiques connus : charge MACHINE reprise de l'exposition comparable et dite dans l'instruction ; sans historique : « poids du corps » + méthode RIR explicite.
5. Récupération incompatible : séance produite uniquement modérée, suspension dite en notice ; red flag : refus nommé ; douleur épaule : pushup/pullup retirés, retrait dit.
6. Refus : `decline()` → état REFUSED, journal et objectifs intacts, plus acceptable.
7. Acceptation : `accept()` → `Session` en WARMUP, zéro `actual`, `finished` null ; arrêt partiel simulé : les faits partiels restent partiels (1 série de 4, jamais complétés).

Plus : demande excluant sa propre discipline = refus nommé ; budget 5 min ou 400 min =
refus « entre 10 et 180 » ; course à la demande = allure des réglages (ou plage prudente
dite comme telle), MAIN borné par le budget ; contexte `live`/`declined` = suspension
pour ne pas écrire deux fois le même jour.

## Limitations honnêtes (statut exact des preuves)

- **Tests JVM écrits mais NON exécutés dans cette session** : l'environnement de rédaction
  ne dispose d'aucun JDK (pas de `java`/`javac`, pas de sudo, réseau d'installation
  interdit). Ils suivent les conventions exactes des suites existantes (pack
  `ContentPack.load()`, JUnit 4) et ont été vérifiés statiquement contre les modèles et
  templates du pack (durées estimées recalculées à la main : Full Body 33 min, mobilité
  19 min, course 29 min pour budget 30). **Exécution `gradle :engine-core:test` requise
  par Work ou une session outillée avant fusion.**
- Aucun test Android/Robolectric : le périmètre est le moteur et ses contrats, comme
  demandé. Navigation et interface de Gemma : hors mandat, non implémentés.
- Le Full Body est assemblé depuis les templates réels du pack (`foundation`, `push`,
  `pull`, `legs`) ; aucune fiche d'exercice ni template nouveau n'a été inventé.

## Décisions UX relevées pour Claude (non couvertes par ce chantier)

- Libellé et emplacement du bouton « Changer ma séance » dans Aujourd'hui.
- Présentation des `blockers` (toast, écran, voix Gemma) — le texte est prêt à afficher.
- Reste-t-il une entrée «Changer ma séance » quand `proposal.blockers` est non vide,
  avec suggestion de mobilité ?
- Le rappel « la séance Coach prévue n'est ni manquée ni à rattraper » doit-il être
  visible dans l'UI ou rester dans les reasons du moteur ?

## Contrôle de direction (obligation de livraison vérifiable)

- **SHA du commit de livraison** : `8c5f4c0bf995026b6c13b3b28d6d2e37499bab46`
  (code et tests). Le commit du présent rapport de contrôle est le suivant sur la même branche — il suit celui-ci, voir `git log mistral/sport-2027` ; le SHA courant s'obtient par `git ls-remote origin mistral/sport-2027`.
- **Branche** : `mistral/sport-2027` (branche exclusive d'écriture Mistral, aucune autre branche touchée).
- **PR** : [#4 — SPORT 2027](https://github.com/paulhug/programme-sport-lab/pull/4), actualisée,
  jamais fusionnée automatiquement, jamais passée « prête » sans qualification Work.
- **Checkpoint** : `docs/evidence/mistral-sport/CHECKPOINT-40-SEANCE-A-DEMANDE.md` (ce fichier).
- **Fichiers modifiés/créés** : `engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt` (créé),
  `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandTest.kt` (créé),
  `HANDOFF.md` (checkpoint 40 ajouté), le présent fichier (créé).
  **Aucun** fichier moteur existant ni modèle de données modifié.

### Tests réellement exécutés — aucun

- **Aucun test n'a été exécuté dans cette session** : l'environnement de rédaction ne
  dispose d'aucun JDK (`java`/`javac` absents, pas de sudo, installation réseau interdite).
  `gradle :engine-core:test --tests 'com.programmesport.SessionOnDemandTest'` n'a pas
  pu être lancé. Aucun test écrit n'est présenté comme exécuté ; aucune « non-régression
  1 245 tests » n'est revendiquée pour ce lot.
- Vérification faite : revue statique ligne à ligne contre les modèles (`Model.kt`),
  les moteurs réutilisés (`Coach`, `CoachRecovery`, `PlateauResponse`, `Validator`,
  `AnatomicalLoad`) et le pack réel (`ContentPack.load()`) ; durées estimées recalculées
  indépendamment (Full Body 33 min, mobilité 19 min, course 29 min pour budget 30) ;
  incompatibilité `Equipment.allows` détectée et corrigée avant commit. Cela ne remplace
  pas une exécution.

### Anomalies restantes et risques connus

- Les 21 tests JVM sont **non exécutés** : risque d'erreurs de compilation ou
  d'assertions à rejouer. Aucune autre anomalie connue dans le périmètre livré.
- Risque produit : le comportement « séance modérée uniquement quand la récupération
  est suspendue » est un choix moteur prudent ; si la direction veut un refus complet
  dans ce cas, c'est un arbitrage explicite, pas un bug.

### Prêt / à vérifier / bloqué

- **Prêt à intégrer (après exécution des tests)** : le contrat `SessionOnDemand` et les
  21 tests — aucun modèle destructeur, aucune dépendance nouvelle.
- **Nécessite une vérification** : exécution complète `gradle :engine-core:test` sur une
  machine outillée (Work ou CI du lab) avant fusion ; qualification Android par Work.
- **Bloqué** : rien côté moteur. L'UI « Changer ma séance » (Cursor/Work) et les choix
  d'habillage (Claude) restent hors de ce mandat.

### Dépendances envers d'autres agents

- **Work/Cursor** : intégration du contrat Kotlin au bouton « Changer ma séance » depuis
  Aujourd'hui (extrait de code dans ce fichier) ; exécution des tests JVM si session
  outillée disponible.
- **Claude** : décisions UX listées ci-dessus.
- **Grok** : aucune.

### Prochaine action concrète recommandée

1. Exécuter `gradle :engine-core:test` (Work ou session outillée) — attendu : 21 verts,
   0 rouge, non-régression sur les 1 245 tests existants.
2. Work câble le bouton « Changer ma séance » sur `SessionOnDemand.propose`.
3. Claude tranche les 4 décisions UX listées.
