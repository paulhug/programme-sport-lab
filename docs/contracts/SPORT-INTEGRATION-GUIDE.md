# GUIDE D'INTÉGRATION DU DOMAINE SPORT — BÊTA

Document unique de préparation à l'intégration Android (destiné à Codex). Il
consolide tous les contrats publiés et ajoute le facade `SportDirector` pour un
raccord au coût minimal.

## 1. Point d'entrée recommandé : `SportDirector`

```kotlin
// Écran d'accueil sport — UN appel assemble tout :
val overview = SportDirector.overview(
    pack, input, tests, now,
    withoutEquipment = false,
    declaredRides = …,            // vélo (existant)
    engagements = clubEngagements, // Sport 53 : planning (vide = pas de planning)
    onDemandRequest = request,     // Sport 46-49B : séance à la demande (null = aucune)
    battery = battery,             // Sport 54 : bilan dans les notes (null = aucune)
    batteryResults = done,
)
overview.trajectory   // CoachTrajectory existante (Coach.build délégué tel quel)
overview.planning     // SportPlanner.Plan? : occurrences club + propositions + écarts
overview.onDemand     // SessionOnDemandProposal? : séance complète du jour
overview.notes        // bilans batteries + raisons/écarts, affichables tels quels

// Conversation (déroulé existant, délégué) :
val (state, turn) = SportDirector.conversationTurn(pack, input, now, state, text, budget, tests)
```

Aucune seconde vérité : `SportDirector` délègue `Coach.build`, `SportPlanner`,
`SessionOnDemand.propose`, `SessionOnDemandConversation.turn`,
`AssessmentBatteryEngine.build` — il n'assemble que des appels purs.

## 2. Contrats par capacité (déjà publiés, inchangés)
- **46-49B — séances à la demande** : musculation (focus, matériel de séance,
  charges inconnues typées EQUIPMENT_UNKNOWN), course (types réels, VMA sourcée
  Léger/Cooper), multisport (marche, vélo, natation, HYROX réutilisé, ruck,
  escalade honnête), conversation typée.
  → contrats SPORT50-DUREE-ACTIVE-MISTRAL.md et checkpoints 46-49B.
- **50-52 — durée active et consommateurs** : `Activity.activeDuration` +
  `effortContinuity` (champs optionnels en fin de constructeur — les appels
  positionnels Android restent valides) ; verdicts `ActiveDuration` appliqués à
  EnduranceProgress, MultisportProgress, CoachRecovery, Engine.contribution.
  → contrats SPORT50/51/52.
- **53 — planning et club** : `SportEngagement` (+ exceptions datées),
  `Settings.timeZoneId` (optionnel, null = UTC), `SportPlanner.plan`.
  → contrat SPORT53-PLANNING-MISTRAL.md.
- **54 — batteries d'évaluation** : `AssessmentBattery`/`BatteryItem`/
  `BatteryTarget`/`BatteryResult`, `AssessmentBatteryEngine.build`.
  → contrat SPORT54-BATTERIE-MISTRAL.md.

## 3. Invariants transversaux (tous testés)
- Aucune invention : vitesse, puissance, distance, charge, VMA — jamais
  fabriquées ; charges inconnues typées, jamais 0 kg.
- Une sortie avec pause ne devient jamais une course continue démontrée.
- Un engagement club ne crée ni résultat, ni charge, ni séance.
- Une épreuve de batterie manquante n'est ni échec, ni zéro.
- Aucun score global fictif, aucune moyenne entre protocoles non comparables.

## 4. Preuves d'exécution (branche de livraison)
- **JVM : 1532 tests, 0 échec** (`:engine-core:test :domain-model:test :content:test`).
- **Android Robolectric : 17 tests, 0 échec** sur le banc `sport-android-probe`
  réel (3000 activités, fuseaux horaires, corrections d'historique,
  enchaînements/triathlon, résilience) — exécutés SUR la branche de livraison
  avec l'ensemble Sport 48-54 : la compatibilité binaire des modèles
  (constructeurs positionnels Android intacts) est PROUVÉE.
- **Interopérabilité** : `SportIntegrationReadinessTest` — un journal unique
  portant pauses/durée active, ruck chargé, engagement club, batterie partielle
  et séance à la demande, digéré sans contradiction par Coach, EnduranceProgress,
  SportPlanner et SessionOnDemand.
- Bricks (triathlon, swimrun, duathlon, aquathlon) couverts sur JVM en plus du
  banc Robolectric.

## 5. Limites honnêtes
- Tests instrumentés sur appareil (androidTest) : compilés, NON exécutés ici
  (aucun appareil/émulateur dans l'environnement) — le banc Robolectric reste
  la preuve exécutable maximale de cet environnement.
- `Settings.timeZoneId` null garde l'UTC historique : renseigner le fuseau de
  l'appareil est RECOMMANDÉ pour le planning (l'écart est documenté cp53).
- L'escalade reste une prescription refusée (pratique libre enregistrable) ;
  l'aerobic n'est pas arbitré par le planner (disciplineProvider explicite).
- Récurrences multi-semaines non gérées (granularité hebdomadaire seule).

## 6. Dépendances Android signalées (aucune action de ma part au-delà)
- Le banc Robolectric exige le SDK Android (plateforme 37) : `local.properties`
  est ignoré par le dépôt ; l'environnement Android de Work fournit le sien.
- Aucune nouvelle dépendance de code : uniquement les versions existantes
  (Robolectric 4.16, JUnit 4.13.2) déjà déclarées dans `sport-android-probe`.
