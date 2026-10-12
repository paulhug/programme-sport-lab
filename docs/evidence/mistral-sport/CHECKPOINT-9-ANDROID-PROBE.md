# Checkpoint 9 (Mistral SPORT) — banc Android de validation du moteur sportif

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base : `f1dd5f9` (vérifié identique
local/distant avant toute modification).

## Niveaux de preuve — distingués sans équivalence (règle §8)

| Niveau | État | Preuve |
| --- | --- | --- |
| Tests JVM | ✓ acquis (checkpoints 1-8) | engine-core 1 067 tests, 0 échec |
| **Compilation Android** | ✓ **démontrée ici** | `:sport-android-probe:assembleDebug` BUILD SUCCESSFUL — AGP **9.4.0**, compileSdk **37**, minSdk **34**, JDK 17, `--dependency-verification=strict` |
| **Tests Robolectric** | ✓ **démontrés ici** | 10 tests verts sur le Runtime Android simulé API 34 (`testDebugUnitTest`) |
| Tests instrumentés émulateur | ✗ **impossible dans cet environnement** | `/dev/kvm` absent, aucun device : un émulateur ne démarre pas (documenté, pas contourné) |
| Mesures sur émulateur | ✗ | idem — les mesures ci-dessous sont **host Android simulé**, pas un émulateur |
| Appareil physique / Galaxy | ✗ | réservé à Work |
| Intégration Programme Sport | ✗ | PR #4 candidate, sans fusion |

## Environnement construit (sans secret, sans SDK propriétaire)

- SDK Android installé depuis les dépôts officiels Google : cmdline-tools, `platforms;android-37.0`, `build-tools;37.0.0`, `platform-tools`. Chemin local hors du dépôt (`local.properties`, ignoré par git).
- `--write-verification-metadata` : +262 artefacts AGP/Android vérifiés par SHA-256 ; la régénération a exigé un passage `--dependency-verification=off` **pour la commande de génération uniquement** (la résolution stricte bloque sa propre mise à jour — œuf et poule documenté) ; **tous les builds de code et de tests ont été rejoués en strict ensuite**.
- Découverte AGP 9 : le plugin `org.jetbrains.kotlin.android` est refusé par AGP ≥ 9.0 (support Kotlin intégré) — le module utilise `com.android.library` seul. Utile pour Work si le produit migre un jour.

## Le banc `sport-android-probe` (minimal, réutilisable, vrais moteurs)

Bibliothèque Android (pas une application, pas d'APK, pas d'icône, pas de permissions) qui
dépend des **vrais** modules `engine-core`, `domain-model`, `content` — aucun moteur factice.

**Scénarios sportifs complets (`SportEngineAndroidProbeTest`, 7) :**

1. **Multi-objectifs** : course + Luc Léger + force (développé couché barre, charge totale
   barre comprise) + préhension + HYROX actifs simultanément → une seule trajectoire ;
   chaque objectif servi **ou** expliqué (zéro disparition silencieuse) ; priorité de
   programmation distincte de l'intensité ; **zéro dette** (toute mention de « rattraper »
   est une négation produit, vérifié par analyse de contexte).
2. **Prescriptions réelles** : échauffement et retour au calme présents ; toute course porte
   une **allure chiffrée** positive ; charges valides avec convention ou « poids du corps »
   sans kg ; consigne + purpose non vides partout.
3. **Historique de 3 ans** : entraînement régulier → arrêt de 5 mois → reprise avec tests ;
   déterminisme structurel sur Android ; aucune invention.
4. **Cycle prescrit → exécuté → progression** : deux exécutions complètes d'une station
   ouvrent +2 répétitions (une seule variable) ; une exécution **corrigée sous la cible**
   ne progresse plus.
5. **`Engine.replay` + `ExerciseProgress`** : une séance hybride **réellement enregistrée**
   (sport `hyrox`, stations burpee + kb_swing chargé) contribue à l'état des qualités et
   alimente les expositions avec technique connue.
6. **Fuseaux horaires** : la même échéance à des heures différentes garde sa sémantique de
   jours civils (`GoalDates.days`).
7. **Sûreté Android** : contexte applicatif Robolectric fonctionnel (le banc est bien un
   environnement Android).

**Mesures Android simulées (`SportEngineAndroidPerfTest`, 3) — host Robolectric, PAS un appareil :**

| Mesure | Résultat | Comparaison JVM (cp 6, indicative) |
| --- | --- | --- |
| `Coach.build` sur **3 000 activités** | **32 ms**, delta heap ≈ 0 Mo | ~0,3-1 s JVM sur 100 act. — échelles différentes, ordres cohérents |
| 2 recalculs après changement d'objectifs (500 act.) | 140 ms | — |
| Recalcul après correction d'historique (400 act.) | 4 ms, résultat stable et identique au recalcul | — |

Le moteur est largement sous les seuils de blocage du fil principal **en host simulé** ; la
mesure réelle sur appareil reste à Work (le Runtime Robolectric partage la JVM hôte —
aucune équivalence prétendue). Recommandation inchangée : calcul hors fil principal.

## Défauts trouvés et corrigés pendant le chantier

1. **Vérification stricte vs régénération** : `--write-verification-metadata` ne peut pas
   résoudre les artefacts manquants quand la vérification bloque la résolution. Correctif
   documenté : génération en `off` **une fois**, re-vérification stricte systématique.
2. **AGP 9 refuse `kotlin-android`** (support intégré) — module corrigé.
3. Un défaut de mes propres tests d'abord trop laxistes sur le texte dette (« rattraper »
   apparaissant aussi dans les **négations**) : l'invariant est reformulé précisément
   (toute mention doit être une négation produit), plus fort qu'avant.
4. Incident de manipulation (séquences `\uXXXX` écrites littéralement dans un fichier
   Kotlin par mes scripts de patch) : corrigé par réécriture en UTF-8 réel ; le fichier a
   été reconstruit proprement et recompilé.

## Ce que Work peut exécuter tel quel (protocole reproductible)

```sh
# Prérequis : JDK 17, Android SDK (platform 37, build-tools 37), ANDROID_HOME défini.
gradle --dependency-verification=strict :sport-android-probe:assembleDebug      # compilation
gradle --dependency-verification=strict :sport-android-probe:testDebugUnitTest  # Robolectric API 34
# Instrumenté (nécessite un émulateur KVM ou un appareil — absent ici) :
gradle :sport-android-probe:connectedDebugAndroidTest
```

`connectedDebugAndroidTest` est câblé (runner `androidx.test`) mais **non exécutable dans
cet environnement** (pas de KVM) : c'est le point de reprise exact pour Work sur appareil.

## Suites identifiées

- Exécuter `connectedDebugAndroidTest` sur un émulateur/appareil (Work) — le banc est prêt ;
- approfondir `CONTRATS-INTEGRATION-WORK.md` avec les états d'annulation/concurrence réels
  du runtime Work (fermeture d'écran pendant calcul, résultat périmé) — protocole préparé,
  exécution dépendante du runtime ;
- scénario 12 mois du §3C (le banc couvre 3 ans ; ajouter la granularité intermédiaire).

## Complément (même checkpoint) — contre-épreuves de résilience (`SportEngineResilienceTest`, 4)

Exécutées sur le banc Android simulé, propriétés métier **démontrées** (le moteur est pur) :

1. **Annulation** : un calcul abandonné n'écrit rien ; le calcul suivant est identique au
   direct (aucun état résiduel).
2. **Concurrence** : 4 demandes simultanées rendent des résultats **structurellement
   identiques** — pas d'état partagé mutable, pas de course critique.
3. **Résultat périmé** : des objectifs modifiés après un calcul ne contaminent pas l'ancien
   résultat (immuable) ; le recalcul avec les nouveaux objectifs est déterministe.
4. **`Activity.targets` — preuve reproductible du point critique du contrat Work** : la même
   activité exécutée **avec** sa prescription d'origine donne une exposition complète
   (`WorkReference.issues` vide) ; **sans**, jamais un repère complet. C'est la contre-épreuve
   exacte que Work peut rejouer pour valider sa persistance.

Total banc Android : **14 tests verts** (7 scénarios + 3 mesures + 4 résilience).
Ces épreuves ne valident pas le runtime Work (écrans, cycle de vie, actual dispatchers) —
elles garantissent les propriétés métier dont ce runtime a besoin, et le protocole est
rejouable tel quel.
