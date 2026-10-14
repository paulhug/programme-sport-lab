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
