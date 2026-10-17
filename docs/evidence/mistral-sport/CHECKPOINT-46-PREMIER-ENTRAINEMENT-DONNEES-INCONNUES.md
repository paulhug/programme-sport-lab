# CHECKPOINT 46 — PREMIER ENTRAÎNEMENT, DONNÉES INCONNUES ET ÉVALUATION INITIALE

Réponse au mandat : le moteur doit accompagner aussi bien un sportif connu qu'une
personne réalisant son **PREMIER entraînement** — aucune donnée initiale inventée,
et l'absence de données n'interdit jamais une séance ordinaire prudente.

## SHA

- Base : `621f0804a106b7cd6959700916748e37f194c093` (checkpoint 45).
- SHA du lot : HEAD de `mistral/sport-2027` publiant ce checkpoint (annoncé dans
  la PR #4, section Checkpoint 46 ; le SHA complet est celui du commit de push).

## Contexte d'exécution — le verrou historique est levé

Le checkpoint 45 s'était arrêté sur « Aucun test exécuté dans cette session
(environnement sans JDK) ». Cette session a **installé un JDK 17 Temurin et Gradle
9.6.0** (SHA de distribution vérifié `bbaeb2fe…` conforme au
`gradle-wrapper.properties`), complété le wrapper (`gradlew` + jar, absents du
dépôt) et **exécuté réellement** toute la suite. Les 13 tests du checkpoint 45 ont
d'abord été exécutés TELS QUELS : **11/13 passaient, 2 échouaient** —
`the real galaxy recipe builds the session in three turns without re-asking` et
`equipment answer is kept and never re-asked`.

### Cause racine des 2 échecs (réelle, pas devinée)

La reconnaissance lexicale ne désaccentuait pas l'entrée : « J'ai accès à tout le
**matériel** » et « j'ai **accès** aux machines » ne matchaient aucune expression
`materiel`/`acces` — le tour 2 de la recette Galaxy ne retenait donc jamais le
matériel (`fullEquipment` restait null). Correctif : désaccentuation systématique
de l'entrée avant fusion (`unaccented()`), et le changement EXPLICITE de souhait
(« finalement, seulement au poids du corps ») met à jour la proposition au lieu de
rester figé sur l'acquis.

## Capacités nouvelles

1. **Séance « salle équipée »** (`SessionOnDemandRequest.gymSetup`, demandée
   explicitement — « j'ai accès aux machines et aux haltères ») : le squelette
   Full Body s'enrichit d'un **tirage** à machine/poulie (`lat_pulldown`,
   `low_row` — le catalogue n'a AUCUN tirage modéré sans matériel), d'une poussée
   (`chest_press`) et d'un travail de jambes (`leg_press`, `leg_curl`) —
   uniquement sur revendication explicite. Sans `gymSetup`, la séance sans
   historique reste le socle poids du corps **inchangé** (aucune loi affaiblie).
   Toutes les étapes salle sont modérées : aucune `hard`, 2 × 8-10, RIR 3,
   repos complets — **une série ordinaire n'est pas un test maximal**.
2. **Charge inconnue typée** : nouveau `LoadKind.EQUIPMENT_UNKNOWN` —
   `Load(EQUIPMENT_UNKNOWN, equipment="lat_machine")`, kg **null**. Le label dit
   « inconnue — équipement lat_machine ; la charge réellement utilisée sera
   saisie ». L'instruction dit l'inconnue ET la méthode de choix (RIR) ET la
   saisie possible. **Jamais 0 kg, jamais une charge fictive, jamais une
   estimation présentée comme mesurée.** La charge n'est jamais convertie en
   interdiction de s'entraîner : la séance est produite, la valeur sera exigée à
   la saisie d'un résultat (`ResultValidation` exige `load.valid()` avec kg réel).
3. **Première évaluation** (`FirstAssessment`, module pur) : trois niveaux séparés —
   - **prise de repères sous-maximale** : toujours proposable sans historique
     (tractions 2×2 RIR 3, échauffement scapulaire, « N'EST PAS un test
     maximal » dit dans le plan) ;
   - **test strict standardisé** (`StrictTestGate`) : exige une référence MAIN
     réelle de moins de 7 jours ; sans elle, **pas d'impasse circulaire** — la
     réponse dit la marche suivante (« commencez par la première prise de
     repères ») ; le protocole du pack reste la référence, rien n'est affaibli ;
   - **test maximal** : reste gouverné par `BenchmarkEngine`, aucune dérogation.
   - **Prise en catégories simples** : `NARROW` / `SHOULDER` / `WIDER`
     (« rapprochée », « largeur d'épaules », « plus large que les épaules ») —
     les centimètres sont **facultatifs** (`GripWidth.cm`), conservés quand
     donnés, jamais requis. La technique réellement déclarée est conservée
     (`DeclaredTechnique`), aucune répétition inventée.

## Cas réellement testés (JVM, exécutés) — 1406 tests, 0 échec

Exécution complète `:engine-core:test :domain-model:test :content:test`
(Gradle 9.6.0, JDK 17 Temurin) : **1406 tests, 0 échec, 0 erreur**.
Dont les 13 du checkpoint 45 (désormais verts après correctif), 10 nouveaux
`FirstTrainingTest` et 2 nouvelles recettes conversationnelles.

- `FirstTrainingTest` : première séance force sans historique offerte
  immédiatement et prudemment ; salle équipée avec tirage présent et charges
  inconnues typées (kg null, équipement identifié, saisie dite) ; composition
  honnête **20/45/90/120 min** (aucune logique spéciale 45) ; historique riche →
  charge démontrée reprise (40 kg machine) et inconnues conservées sur les
  mouvements sans exposition ; `EQUIPMENT_UNKNOWN` **refusé comme cible LOAD**
  (`ExerciseGoalSpec.valid()` exige un kg réel) ; prise de repères tractions sans
  historique avec catégorie de prise suffisante ; test strict bloqué sans
  référence mais avec prochaine étape expliquée, débloqué après référence
  réelle ; bloqueurs nommés (barre absente, douleur) ; centimètres facultatifs
  conservés quand donnés.
- `SessionOnDemandConversationTest` (+2) : « Je veux faire de la musculation
  aujourd'hui » → question durée unique ; « J'ai accès aux machines et aux
  haltères » → salle retenue, question résolue jamais re-posée ; « Je dispose
  d'une heure » → séance salle équipée 60 min produite avec facts de charges
  inconnues typées ; « Finalement, seulement au poids du corps » → proposition
  **refaite** sans gymSetup ni étape machine (le changement explicite prime sur
  l'acquis).
- Non-régression : les 13 tests du cp45, les contre-épreuves Cursor et les
  1297 tests préexistants d'`engine-core` restent verts.

## Représentation des charges inconnues (contrat)

- `Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "<id>")` : kg null, valide comme
  **état transitoire d'une proposition** ; `Load.label()` dit l'inconnue et la
  saisie ; le `Validator` l'accepte uniquement si l'équipement référencé est
  confirmé ; `ResultValidation`/`ExerciseGoalSpec` refusent tout résultat ou
  cible fondé dessus sans kg réel — **le moteur n'apprend que d'une valeur
  réellement saisie**.
- Convention inchangée pour le poids du corps : `Load(BODYWEIGHT)`, « aucune
  charge additionnelle présumée ».

## Contrat d'intégration Android minimal et stable (pour Cursor)

**Aucune signature existante ne change.** Deux ajouts purs :

```kotlin
// 1. Séance salle équipée (déjà couvert par la conversation) :
val proposal = SessionOnDemand.propose(pack, input, now,
    SessionOnDemandRequest(kind, minutes, bodyweightOnly, gymSetup = true, excluded, now))
// gymSetup=false par défaut → comportement identique à avant.

// 2. Première évaluation tractions :
val report = FirstAssessment.build(pack, input, now,
    grip = FirstAssessment.GripWidth(FirstAssessment.GripCategory.WIDER),   // cm facultatif
    technique = FirstAssessment.DeclaredTechnique(strict = true))
// report.plan (sous-maximal, pas un test), report.blockers, report.notes,
// report.nextStep() — l'UI affiche le niveau 1 ; le niveau 2 (StrictTestGate.review)
// dit quand le test standardisé devient abordable ; le maximal reste au BenchmarkEngine.
```

La conversation (`SessionOnDemandConversation.turn`) reconnaît « salle équipée /
machines et haltères » et propage `gymSetup` automatiquement — aucun changement
du `SessionOnDemandBridge` ni des appels existants.

## Écarts entre comportement demandé et comportement réellement possible

- **Durée demandée vs estimée** : une demande sans historique reste **plafonnée
  par les doses prudentes du catalogue** (ex. 45 min demandés → 41 min estimés,
  écart DIT avec les deux nombres ; 60 min salle → 41 min). Le moteur ne remplit
  pas artificiellement le temps : c'est une limite assumée, pas un bug — le
  reliquat est explicitement laissé au ressenti ou à une seconde discipline.
- **Test maximal sans référence** : jamais proposé — ses conditions de sécurité
  (pack + BenchmarkEngine) ne sont pas négociables ; la marche d'escalier
  (repères → test standardisé → maximal) est la voie réellement possible.
- **Centimètres de prise** : acceptés et conservés, jamais exigés ; la
  comparabilité future dépend de garder la même prise/technique, dit dans le plan.
- **`sport-android-probe`** : non exécutable ici (SDK Android absent de
  l'environnement) — aucun changement n'y est requis ; les modules JVM couvrent
  le périmètre vérifié.

## Différence avec le comportement du Sport Lab 44 (avant ce lot)

Le Lab 44 plafonnait une demande de force sans historique à ~26 min faute de
contenu constructible ; ce lot permet une **composition de démarrage de durée
variable** (échauffement, pratique raisonnable, repos, tronc, mobilité, retour
au calme) — 20 à 120 min testés — sans inventer de séries « démontrées » : le
volume supplémentaire reste fondé sur les seules expositions réelles, la
structure des blocs porte la durée.
