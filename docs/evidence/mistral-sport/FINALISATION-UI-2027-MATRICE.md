# MATRICE DE FINALISATION UI — CONTRIBUTIONS MISTRAL LAB (kit Claude v1.1, SHA 637c6d5)

> Mission : finaliser les interfaces de toutes les familles Mistral Lab. Méthode §12
> du kit : scène pure (lab, JVM, testée) → écran Compose (jetons/composants du kit
> uniquement, aucune règle sportive) → raccord d'hôte décrit pour Cursor.
> Livraison en **patchs isolés** (transport git vers le dépôt produit bloqué par le
> sandbox) : `docs/ui-deliverables/` du lab, destination `app-ui/.../adaptive/` et
> branche `mistral/ui-2027-<famille>` à créer par Cursor/Claude.
> Statuts : **D**éveloppé · **Vs** vérifié statiquement · **Te** tests écrits ·
> **Tx** tests exécutés (JVM) · **Au**dité · **Int**égré Android · **V.Claude** relu
> esthétiquement. Rappel : aucun test n'est exécutable dans le sandbox Mistral
> (pas de JDK/Gradle — revérifié chaque lot).

| Famille / R | Écran | Scène pure (lab, tests) | Écran Compose (patch isolé) | Statut |
|---|---|---|---|---|
| 13 · R23 Journal | `Journal2027` | `JournalScenes` + `JournalScenesTest` (7) | `docs/ui-deliverables/Journal2027.kt` | D Vs Te ; Int non ; V.Claude à venir |
| 13 · R6 Records | intégré à Journal2027 (section Records) | idem | idem | idem |
| 13 · R25 Badges | intégré à Journal2027 (FilterChip non interactifs) | idem | idem | idem |
| 15 · R27 Sauvegarde | `DataManagement2027` | `DataGuardScenes` + `DataGuardScenesTest` (9) | `docs/ui-deliverables/DataManagement2027.kt` | D Vs Te ; Int non ; V.Claude à venir |
| 15 · R28 Consentements | `Consents2027` | idem | `docs/ui-deliverables/Consents2027.kt` | idem |
| 1 · R2 Formulaires objectif | `GoalForm2027` | `GoalFormScenes` + `GoalFormScenesTest` (7) | `docs/ui-deliverables/GoalForm2027.kt` (signatures exactes Forms.kt) | D Vs Te ; Int non ; V.Claude à venir |
| 3 · R7 Matériel | `Equipment2027` | `EquipmentScenes` + `EquipmentSourcesScenesTest` (6) | `docs/ui-deliverables/Equipment2027.kt` | D Vs Te ; Int non ; V.Claude à venir |
| 8 · R15 Sources | `Sources2027` | `SourcesScenes` (idem test) | `docs/ui-deliverables/Sources2027.kt` | idem |
| 2 · R4 Tests course | fiche protocole → chrono (modèle « Séance vivante » réduit) | `RunTestScenes` + `RunTestScenesTest` (6) — écran chrono à assembler par Cursor avec les repères du kit (séance vivante existante) | fiche/résultat consommables ; chrono = variant de `Training2027` | D Vs Te (scène) ; écran fiche/résultat à intégrer |
| 2 · R5 Zones FC en séance | affichage zones dans la séance | `RunTestScenes.hrZones` (idem test) | consommable par `Training2027` (teinte Cardio HealthHues côté écran) | D Vs Te (scène) ; Int non |
| 1 · R1 Trajectoire | `Trajectory2027` | **scène EXISTANTE de Claude** (`TrajectoryExplainer` + adaptateur `CoachDecisions` sur mon `Coach.build`) — aucun recréage | `docs/ui-deliverables/Trajectory2027.kt` | D (écran) ; Int non ; V.Claude à venir |

## Familles sans écran nouveau requis (moteurs sans UI propre ou déjà couverts)

- **4 HYROX / 5 Multisport (R8/R9)** : décisions Claude D1 en attente — NON développées,
  conformément au §14.2 du kit (documenté, pas contourné).
- **7 Récupération (R14)** : saisie de douleur = décision Claude D2 — non développée.
- **9 Séance en direct (R17/R18)** : mode une main = D4 ; l'existant (`Training2027`,
  `LiveSessionBar`, `SessionScore2027` de Claude/Work) couvre le nominal ; mes moteurs
  `LiveSessionResume`/`summary` alimentent le bilan existant — aucun écran concurrent.
- **10 Calendrier (R19)** : vues jour/semaine/mois = décision Claude D5 — non développées.
- **12 Pédagogie** : livrée ET validée esthétiquement (passage 1 de Claude, `cd806d6`) ;
  mes `TeachingEngine`/`SessionBriefing` = DONNÉES pour `SessionGuide` de Claude
  (frontière documentée, PEDAGOGY-2027 §12).
- **11 Experience** : pont `AssistantSportBridges` (lecture seule) — les faits produits
  alimentent l'assistant existant ; aucun écran.

## Décisions Claude attendues (bloquantes pour ces écrans uniquement)

D1 partition course/stations (R8, R9) · D2 saisie douleur (R14) · D4 mode une main (R17) ·
D5 calendrier (R19) — aucune n'est commencée ; tout le reste est livré.

## Arbitrages esthétiques soumis à Claude (non bloquants)

1. Badges R25 : sous la ligne (3 max) vs dans la ligne (`LabelAndTrailing`).
2. Journal : ordre des sections (Volumes → Records → Activités).
3. R4 : le chrono plein écran réutilise le modèle « Séance vivante » réduit —
   validation du raccord avant assemblage.
