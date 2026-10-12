# ARCHIVE — Journal des checkpoints 13 à 39 (familles 1–5)

> Archive intégrale du « Journal des checkpoints » retiré du `HANDOFF.md` lors du
> nettoyage documentaire du 12 octobre 2026. Aucune décision ni preuve n'est perdue :
> ce document conserve le texte intégral de la version historique du HANDOFF
> (`881530f13a49f7563c0cc949b82688b51b01a980`, dernier commit la modifiant, sur
> `mistral/sport-2027` ; aussi visible dans tout l'historique git : `git show 881530f:HANDOFF.md`).
> Les preuves matérielles (fixtures, matrices, contrats) vivent dans ce dossier et
> dans `docs/contracts/` ; seuls les récits de cycle n'existaient que dans le HANDOFF —
> ils sont ici, mot pour mot.

---

### Checkpoint 39 — d340c13 : levée des blocages Work O prouvée + livraison finale familles 1-5 (ENCHAÎNÉ)

- HEAD réel : d340c13 sur mistral/sport-2027.
- Revérification blocages Work O sur HEAD : (a) test rouge « seance multisport » reproduit sur le candidat 4fdfc50 via worktree — le rouge venait du périmètre du banc Work (MultisportContractTest sans candidat BrickPrograms, corrigé par Work en O) ; vert sur HEAD et couvert en permanence. (b) 10 violations O : fermées cp33, désormais prouvées par un MIROIR JUNIT EXACT du banc Work (WorkCounterexamplesMirrorTest, fixtures identiques au blob e680d0c7) : 26/26 verts — 15 digest, 4 baseline/evidence, 2 cause/douleur, 1 multisport, 3 progression + test rouge O. (c) 2 controles O ajoutés (annulation = aucune exposition ; repos cible = fait de prescription modifié).
- Statut exact : corrections candidates livrées et prouvées côté lab ; qualification formelle par Work (banc rejoué sur son checkout) reste à Work — je ne déclare pas « accepté par Work ».
- Livraison finale : docs/evidence/mistral-sport/LIVRAISON-FINALE-FAMILLES-1-5.md — états par famille, procédure de requalification Work (38 cases attendues vertes + suites), points d'entrée Android, fixtures, dépendances P3 (niveaux HYROX = habillage Claude ; sandbag = décision pack ; barèmes = source officielle requise), limitations honnêtes (natation sans protocole = comportement correct ; cotes = GEO ; instrumentés compilés non exécutés).
- Non-régression : 1 245 tests engine-core, 0 échec | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Conclusion : SPORT FAMILLES 1-5 TERMINÉ CÔTÉ MISTRAL — EN ATTENTE DE QUALIFICATION WORK (conclusion B).

### Checkpoint 38 — 19a2306 : WeightedPullups — tractions lestées P3 (ENCHAÎNÉ)

- HEAD réel : 19a2306 sur mistral/sport-2027.
- Code : WeightedPullups (famille 3, P3 « lesté dédié ») — passage au lest uniquement après 2 expositions au POIDS DU CORPS réussies (cible atteinte, RIR >= 2, technique confirmée, contexte normal, écart < 7 jours, dernière < 7 jours) ; palier = plus petite valeur > 0 du matériel CONFIRMÉ (jamais de valeur par défaut) ; convention BODYWEIGHT_PLUS « poids du corps + N kg » ; aucune extrapolation poids du corps -> lest.
- Contre-tests : 5 verts (réussites -> palier minimal déclaré ; sans matériel -> null ; cible manquée/technique/écart -> refus ; déterminisme).
- Non-régression : 1 219 tests engine-core, 0 échec | Robolectric 17 verts.
- P3 restants : niveaux HYROX nommés (habillage Claude), sandbag pack (aucun équipement — à décider côté contenu), barèmes institutionnels (source externe), cotes (donnée GEO Grok). Aucun de ces restants n'est réalisable sans décision externe ou données manquantes — documentés, pas abandonnés.
- Prochain cycle si session continue : revue finale MISSION/ACCEPTANCE ; sinon reprise exacte ici.
- Contrôle de branche (incident coordination du 11/10) : ls-remote confirme origin/mistral/sport-2027 = 0e9a64f (HEAD réel, identique à la PR #4) ; la branche contient les 77 commits SPORT au-dessus de la base 334b444 du coordinateur ; aucun travail Grok touché ; les 18 modules moteur + docs/evidence + sport-android-probe sont bien dans l'arbre livré.

### Checkpoint 37 — 50a9dd1 : AthleteProfile + matrice resynchronisée (ENCHAÎNÉ)

- HEAD réel : 50a9dd1 sur mistral/sport-2027.
- Constat : la matrice familles 1-5 datait du HEAD 4fdfc50 et déclarait absents des modules déjà livrés (RunSessions, RunTrainingZones, ScenarioSimulation, conversions km/h). Vérification ligne à ligne contre le code avant tout nouveau développement — aucune refonte inutile.
- Code : AthleteProfile (famille 1, P2 « profil sportif ») — déclarations par discipline (niveau, séances/semaine visées), âge transporté jamais interprété (aucune formule physiologique), inconnu reste inconnu (jamais « débutant » deviné), niveau = formulation jamais intensité, voulu ≠ dette (declaredVsObserved = constat seul, « aucune séance de rattrapage »), valeurs invalides refusées avec raison (âge négatif, 0 séance, discipline inconnue, doublon), annulées/futures exclues.
- Matrice : lignes P0/P1/P2 marquées résolues avec références réelles (RunSessions/RunTrainingZones cp antérieurs, ScenarioSimulation cp30, StructuredAvailability cp32, PlateauResponse cp34/36, LongDistanceCalibration cp34/35, AthleteProfile cp37).
- Contre-tests : 5 verts. Non-régression : 1 214 tests engine-core, 0 échec | Robolectric 17 verts.
- P3 restants (résumé) : lesté dédié, niveaux HYROX nommés, sandbag pack, barèmes institutionnels (source externe requise), cotes (donnée GEO Grok).
- Prochain cycle (commencé immédiatement) : P3 réalisables — générateur tractions lestées (BODYWEIGHT_PLUS).

### Checkpoint 36 — 3db102a : substitution par douleur exposée dans Coach (ENCHAÎNÉ)

- HEAD réel : 3db102a sur mistral/sport-2027.
- Code : Coach.build expose désormais les substitutions PlateauResponse des étapes MAIN douloureuses des plans proposés (course/hybride/préhension) en notices nommées. Constat honnête documenté dans le code : la seule paire substituable du pack actuel est pullup→low_row (douleur poignet + cable confirmé) et aucun template Coach ne contient pullup en MAIN — le raccord est donc silencieux tant que le pack n'évolue pas, ce qui est le comportement correct (aucune fabrication, aucune notice d'absence inventée).
- Non-régression : 1 209 tests engine-core, 0 échec | Robolectric 17 verts.
- Prochain cycle (commencé immédiatement) : revue de la matrice familles 1-5 pour la prochaine lacune réalisable.

### Checkpoint 35 — c182eac : raccord LongDistanceCalibration à Coach.build (ENCHAÎNÉ)

- HEAD réel : c182eac sur `mistral/sport-2027`.
- Manque démontré : le calibrage longue distance (checkpoint 34) était un module isolé — la trajectoire Coach ne l'exposait pas ; un sportif avec objectif Ironman n'obtenait aucune lecture de progression par discipline.
- Code : `Coach.build` — un objectif hybride actif (qualité "hybrid") reçoit le calibrage par discipline en NOTICES NOMMÉES ("<objectif> · <discipline> : <raison>") ; les notes de prudence (eau libre jamais implicite, spécificité/pre-fatigue) sont aussi exposées. Aucune séance inventée, aucun second Coach.
- Contre-test de raccord : objectif Ironman + 3 sorties vélo réelles → notices "Ironman · bike : … un seul palier …" et "Ironman : … jamais activée implicitement".
- Non-régression : 1 209 tests engine-core, 0 échec | Robolectric 17 verts.
- Prochain cycle (commencé immédiatement) : substitution PlateauResponse dans les notices Coach pour les étapes MAIN douloureuses des plans proposés.

### Checkpoint 34 — `4a4df94` : familles 3 et 5 P2 — PlateauResponse + LongDistanceCalibration (ENCHAÎNÉ)

- HEAD réel : `4a4df94...` sur `mistral/sport-2027`.
- Manque démontré (matrice familles 1-5) : (a) famille 3 — le moteur détectait le plateau (ProgressionStates) mais ne proposait ni déchargement ni substitution d'exercice par douleur ; (b) famille 5 — BrickPrograms produisait des séances en durée de base, sans calibrage longitudinal Ironman par discipline.
- **Famille 3 — `PlateauResponse`** : déchargement sur plateau (≥ 4 échecs comparables sur les 6 dernières expositions, plateau installé ≥ 14 jours depuis le PREMIER fait du plateau, 90 % de charge proposé jamais imposé, répétitions/repos conservés) ; douleur causale active = refus de décharger (restriction ≠ plateau) ; technique non confirmée = refus. Substitution par douleur : remplaçant DIRECT pour la même qualité, SANS zone douloureuse overlappante, matériel CONFIRMÉ requis (low_row sans cable = pas de substitution), red flag = arrêt pas remplacement, aucune performance transférée, déterministe. Constat honnête du pack : le développé couché avec douleur thorax n'a AUCUN remplaçant push valide (toutes les alternatives sollicitent épaule/coude/poignet) — le moteur dit « aucune substitution », il n'invente pas.
- **Famille 5 — `LongDistanceCalibration`** : calibrage longue distance par discipline sur le journal RÉEL — volume hebdomadaire avéré (4 semaines), palier unique +10 % sur le volume avéré, sortie longue plafonnée à 110 % du fait démontré, distances uniquement si ≥ 3 expositions mesurées et plafonnées aux faits, activités annulées/futures exclues, natation sans exposition = découverte (jamais d'ambition), eau libre jamais activée implicitement, aucune prédiction physiologique, déterminisme.
- Contre-tests : 10 (PlateauResponse) + 5 (LongDistanceCalibration), verts au premier passage après implémentation ; non-régression complète.
- Preuve : JVM **1 208 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle (commencé immédiatement) : revue MISSION/matrice pour la prochaine lacune — candidates : exposition de LongDistanceCalibration dans Coach.build (raccord trajectoire), substitution dans les plans Coach existants, progression Ironman par discipline vers GoalProgress.

### Checkpoint 33 — `d6b98c7` : défauts Work campagne O corrigés en priorité — digest SHA-256 complet, stagnation sur plateau réel, PAIN_PROTECTION protectrice (ENCHAÎNÉ)

- HEAD réel : `d6b98c7...` sur `mistral/sport-2027`.
- Défauts signalés par Work (campagne O, candidat `4fdfc50` antérieur à mon `e8cc230` ; commentaire PR #4) : 8 nouvelles violations du contre-exemple `SportAdditionalCounterexamples.kt` + 1 ancienne (`progress.filtered_date_identity`) + point d'inspection (augmentation + douleur ≠ protection). Reproduits en 3 tests de reproduction AVANT correction (rouges vérifiés), puis corrigés à la racine :
- **Digest incomplet** (`SportDecisions.inputsDigest`) : ajoutés `Activity.state` (PLANNED/COMPLETED/CANCELLED), `Activity.rpe`, champs cibles `rest`/`tempo`/`rir`/`perSide`/`paceLow`/`paceHigh`/`hard`/`distanceM`, champs objectif `name`/`quality`/`metric`/`unit`/`baseline`/`baselineAt`/`created`/`lowerIsBetter`, et `Settings.coachMaxMinutes`.
- **Collision d'identité** (`digest.distinct_goal_identity_must_not_collide`) : `String.hashCode` possède des collisions triviales (`"Aa".hashCode() == "BB".hashCode() == 2112`) — deux objectifs distincts produisaient le MÊME empreinte. Le digest est désormais **SHA-256** (16 hex) sur la chaîne canonique ; ordre canonique inchangé, déterminisme conservé.
- **Outlier masquant le plateau** (`progress.first_distance_outlier_keeps_comparable_plateau`) : la distance dominante était calculée sur une liste `distinct()` (chaque distance comptée une fois) — un 20 km isolé pouvait l'emporter sur trois 10 km. Corrigé : fréquences sur les occurrences réelles.
- **Date de stagnation** (`progress.filtered_date_identity`) : `lastProgressAt` identifiait le dernier FAIT DE PROGRÈS ; Work attend le premier fait du PLATEAU (première exposition sans progrès). Corrigé : `comparable[lastProgressIndex + 1].at`. Test historique mis à jour en conséquence (la sémantique documentée change, pas la mécanique de détection).
- **PAIN_PROTECTION sur augmentation** (point d'inspection Work) : une augmentation (progression) avec douleur causale ne prouve pas une protection — la cause reste PROGRESSION. PAIN_PROTECTION n'est plus affirmé que pour les transformations protectrices (`decrease`/`return`/`restore`).
- Contre-tests : 3 tests de reproduction Work O (rouges avant correction, verts après) + mise à jour du test de stagnation historique (r5 = premier fait du plateau).
- Non-régression : **1 193 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM). Fixtures JSON resynchronisées par `FixtureGenerationTest` (digests SHA-256 nouveaux : `fcc4e632…` → SHA).
- Contre-exemple Work `SportAdditionalCounterexamples.kt` conservé dans `tools/lab-compatibility/`.
- Prochain cycle (commencé immédiatement) : P2 famille 3 — déchargement sur plateau + substitution d'exercice par douleur ; puis calibrage longue distance Ironman (famille 5).

### Checkpoint 32 — `a8e493dc4a6d5593a248cf2e843997612af0d310` : StructuredAvailability — P2 famille 1 (ENCHAÎNÉ)

- HEAD réel : `a8e493dc4a6d5593a248cf2e843997612af0d310` sur `mistral/sport-2027`.
- P2 « disponibilités structurées » : `StructuredAvailability` — budgets par jour de semaine déclarés ; jour non déclaré = INCONNU (jamais « indisponible », jamais « libre » — le mot même est évité dans les formulations) ; budget déclaré strictement positif (0 = absence inventée, refusé) ; filtrage du jour courant : séances trop longues écartées ET dites (« aucune séance n'est reportée ni rattrapée ») ; aucune semaine civile construite, aucun calendrier imposé ; interfaçable avec `ScenarioSimulation`.
- Contre-tests (5 verts) : jour inconnu → aucune séance écartée + inconnu dit ; budget dépassé → écartées et dites ; budget suffisant → rien d'écarté ; jours non déclarés listés en inconnus ; entrées invalides (jour 8, budget 0) refusées.
- Non-régression : **1 190 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle (commencé immédiatement) : P2 famille 3 — déchargement sur plateau + substitution par douleur, puis calibrage Ironman (F5).

### Checkpoint 31 — `245f3cd5fd48a64c5d257f438feb92f4d567d111` : défaut Work prioritaire corrigé — PAIN_PROTECTION = transformation causée, pas refus (ENCHAÎNÉ)

- HEAD réel : `245f3cd5fd48a64c5d257f438feb92f4d567d111` sur `mistral/sport-2027`.
- Défaut signalé par Work (commentaire PR #4 sur le correctif `e8cc230`) : `appliedToThis = stepSafetyErrors(step).isNotEmpty()` puis `cause = PAIN_PROTECTION` décrivait un REFUS de sécurité d'une étape inchangée comme une protection déjà appliquée — le contraire du comportement. Valide, reproduit, corrigé à la racine :
  1. **Étape inchangée + douleur causale** : cause **UNKNOWN**, la douleur est DITE en limite (« aucune protection n'est affirmée à sa place ») ; si le moteur refuserait l'étape, le refus est dit en limite aussi — jamais une protection.
  2. **Étape transformée (ajustement) + douleur causale active sur les zones de CET exercice** : **PAIN_PROTECTION** avec preuve PAIN datée (le fait causal existe : douleur + adaptation).
  3. **Étape transformée SANS douleur causale** : la cause reste celle de l'ajustement (REDUCTION, PROGRESSION, RETURN_AFTER_GAP, RESTORE) — jamais confondue avec une protection.
- Contre-tests (2 nouveaux, `SportDecisionsTest` à 10, tous verts) : plan non transformé avec douleur → UNKNOWN + limite dite + aucune preuve PAIN ; adaptation avec douleur causale → PAIN_PROTECTION avec preuve datée.
- Note pour Work sur les JSON : le champ `violations` et les cases individuelles restent la lecture de référence (le collecteur rend toujours exit 0) ; confirmé de notre côté — la correction se vérifie dans `groups.sport.fixture.violations` du banc `SportCounterexamples.kt` (inchangé dans `tools/lab-compatibility/`).
- Non-régression : **1 185 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).

### Checkpoint 30 — `5d4b09b7faa026c2fdbbcb288049986047517ff4` : ScenarioSimulation — P1 famille 1 (ENCHAÎNÉ)

- HEAD réel : `5d4b09b7faa026c2fdbbcb288049986047517ff4` sur `mistral/sport-2027`.
- P1 « simulation » de la matrice : `ScenarioSimulation` — le Coach répond à « que se passerait-il si… » SANS ÉCRIRE : recalcul sur entrées hypothétiques, **diff honnête en nombres** (séances, minutes estimées, objectifs servis, notices nouvelles), scénarios **disponibilité réduite** (les séances trop longues sont écartées et dit), **changement de priorité** (l'ordre change, jamais l'intensité — les deux restent distinctes), **faisabilité d'échéance** (projection prudente reprenant GoalProgress : sans points comparables, « aucune projection » ; inconnus dits, « avis indicatif, ni promesse ni conseil médical »). Immutabilité : la trajectoire réelle n'est jamais modifiée.
- Contre-tests (5 verts) : diff cohérent avec le recalcul réel + inconnus dits ; priorité ≠ intensité ; faisabilité avec/sans échéance ; projection sans données = aucune invention ; entrées invalides refusées proprement.
- Non-régression : **1 184 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle (commencé immédiatement) : P2 de la matrice — déchargement sur plateau (famille 3) et calibrage longue distance Ironman (famille 5).

### Checkpoint 29 — `4105640b16bc36edc5e5bde27e0e9011871cd269` : matrice familles 1-5 + P0 course (ENCHAÎNÉ)

- HEAD réel : `4105640b16bc36edc5e5bde27e0e9011871cd269` sur `mistral/sport-2027`.
- Référentiel lu : `INVENTAIRE-FONCTIONNEL-EXPERIENCE-2027.md` (Work `433c5db`) — matrice différentielle exhaustive publiée dans `docs/evidence/mistral-sport/MATRICE-FAMILLES-1-5.md` (✅/◐/✗/≇ par exigence, code, tests, lacunes, priorités).
- P0 traité (lacune la plus importante de la matrice) : **`RunTrainingZones`** — VMA dérivée UNIQUEMENT d'un test valide : Luc Léger (vitesse du palier complet = MESURE) ou Cooper (relation d'Astrand = ESTIMATION dite, jamais une mesure) ; sans test valide dans les 28 jours → null avec raison, aucune zone inventée ; Luc Léger complet prime sur Cooper ; fenêtres ENDURANCE/TEMPO/SEUIL/VMA en s/km ET km/h (tapis), incertitude transportée. **`RunSessions`** — les 6 types de séances manquants (seuil, tempo, fractionné court, fractionné long, VMA, sortie longue) avec TOUTE portion courue chiffrée (échauffement, intervalles, récupérations, retour au calme) depuis les zones sourcées ; **côtes refusées sans donnée de relief** (le moteur n'en connaît aucune — renvoi explicite vers Outdoor/GEO) ; restrictions/red flag/séance en cours → refus honnête ; déterminisme.
- Découverte par contre-test : la sémantique d'allure du moteur (`paceLow` = borne la PLUS RAPIDE, `paceHigh` = la plus lente, cf. `paceLow=easy / paceHigh=easy+20`) — corrigée dans mes fenêtres avant publication (un écart à cette convention cassait `Validator` avec « Allure manquante »).
- Contre-tests (13 verts) : VMA Luc Léger = vitesse de palier (mesure) ; Cooper = estimation Astrand dite ; sans/périmé test → aucune zone (raison exacte) ; ordre des fenêtres + conversions tapis cohérentes ; Luc Léger prime ; chaque type de séance chiffré de bout en bout ; 8×45 s / 4×4 min / 70 min vérifiés ; cotes refusées sans relief ; restriction course refusée ; Cooper prescrit avec incertitude dite ; déterminisme.
- Non-régression : **1 179 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- P1 suivants (commencés immédiatement) : simulation de scénarios (famille 1), calibrage longue distance Ironman (famille 5), déchargement sur plateau (famille 3).

### Checkpoint 28 — `e8cc230` : correction des violations du banc de raccord Work J (clôture de mission, ENCHAÎNÉ)

- HEAD réel : `e8cc230` sur `mistral/sport-2027`.
- Manque démontré par la revue Work J (23 violations sur 27 contrôles) : cinq familles de défauts racines dans mon moteur, toutes vérifiées contre le banc de Work avant correction :
  1. **Digest incomplet** : cible/priorité d'objectif, statut/expiration/red flag des douleurs, valeurs de matériel, allure facile, disponibilités, technique/RIR/latéralité des séries, prescription d'origine (targets), contexte d'activité, validité/respect/protocole des tests — aucune ne changeait l'empreinte. **Corrigé** : toutes ces entrées sont hachées dans un ordre canonique déterministe.
  2. **Référence** : `perSide` de la baseline dérivé du RIR (`it.rir != null`) — latéralité inventée ; preuves datées `0` ; `baselineAt` = dernière exposition plutôt que l'activité citée. **Corrigé** : latéralité = celle de la PRESCRIPTION (step.perSide) ; dates réelles ; baselineAt = date de la première activité citée.
  3. **Protection inventée** : PAIN_PROTECTION attribué à une étape inchangée que le moteur Work REFUSE. **Corrigé** : la cause n'est émise QUE si le mécanisme s'applique réellement ; seules douleurs ACTIVES et causales citées.
  4. **Phase** : troisième dose d'un run/bike/run rattachée à « Phase 1 » (rapprochement par exercice). **Corrigé** : `stepId` ajouté à `DoseDecision` ; `ofMultisport` rattache par `Step.id`.
  5. **Stagnation mal fondée** : direction de progrès ignorée, distances différentes dites comparables, durées absentes traitées comme valeurs, dates décalées. **Corrigé** : mesures comparables uniquement ; **direction respectée** (lowerIsBetter) ; identité et date conservées.
- Le banc `SportCounterexamples.kt` de Work est publié tel quel dans `tools/lab-compatibility/` pour requalification ; mes tests corrigés là où ils encodaient l'ancienne sémantique fausse — jamais pour masquer un défaut.
- Non-régression : **1 166 tests engine-core, 0 échec** ; Robolectric 17 verts.

### Checkpoint 27 — `1072d05b5e2ca2b11674e4ca74ca0adae8cdb9a7` : fixtures physiques JSON publiées pour Work (ENCHAÎNÉ)

- HEAD réel : `1072d05b5e2ca2b11674e4ca74ca0adae8cdb9a7` sur `mistral/sport-2027`.
- Code/tests : `FixtureGenerationTest` génère les **trois fixtures du contrat CW-ENGINES-001** par les MÉCANISMES RÉELS et les publie dans `docs/evidence/mistral-sport/fixtures/` (`progression.json`, `return-after-gap.json`, `pain-protection.json`) ; un **test de régression** compare le moteur aux fichiers publiés.
- Preuve : JVM **1 166 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).

### Checkpoint 26 — `94b102e` : restriction eau libre éprouvée + cycle 25-26 clos (ENCHAÎNÉS)

- HEAD réel : `94b102e` sur `mistral/sport-2027`.
- Épreuves (2 verts) : la consigne de la phase natation porte la restriction de la fiche ; aucun équipement d'eau libre au catalogue — la piscine (`pool`) est la seule porte d'entrée, prouvé par l'absence. Aucun garde surérogatoire.
- Preuve : JVM **1 163 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).

### Checkpoint 25 — `9568160328edb921f73adc4252695a7a8e07b048` : MultisportProgress dans le flux standard GoalProgress.series (ENCHAÎNÉ)

- HEAD réel : `9568160328edb921f73adc4252695a7a8e07b048` sur `mistral/sport-2027`.
- Code : `GoalProgress.series` expose désormais `discipline:<swim|bike|run>` pour les objectifs multisport — faits datés avec provenance `activité:phase`, tendance honnête, projection « aucune conversion » ; le flux course reste inchangé.
- Contre-tests (2 verts) : triathlon voit ses trois disciplines dans le flux standard ; un objectif course ne voit AUCUNE série discipline (non-régression).
- Preuve : JVM **1 161 tests engine-core, 0 échec** | Robolectric 17 verts.

### Checkpoint 24 — `c281f4dc1eb28dfefd87def671077089b21cd3c7` : Coach.build sur journal multisport volumineux (ENCHAÎNÉ)

- HEAD réel : `c281f4dc1eb28dfefd87def671077089b21cd3c7` sur `mistral/sport-2027`.
- Banc : **Coach.build complet** (triathlon + course concurrents) sur **200 bricks = 600 phases** — trajectoire complète en **32 ms JVM**, déterminisme structurel. Mesure JVM indicative.
- Preuve : JVM **1 159 tests engine-core, 0 échec** | Robolectric 17 verts.

### Checkpoint 23 — `2c571ff54b8e289945ebbbf0ef6b4b1bd71e3bc1` : banc multisport volumineux (ENCHAÎNÉE)

- HEAD réel : `2c571ff54b8e289945ebbbf0ef6b4b1bd71e3bc1` sur `mistral/sport-2027`.
- Banc : **400 bricks = 1 200 phases** — progression par discipline complète en **4 ms JVM**, déterminisme structurel vérifié. Mesure JVM indicative.
- Preuve : JVM **1 158 tests engine-core, 0 échec** | Robolectric 17 verts.

### Checkpoint 22 — `624a175e2ddaabad3d795c6a6c5688110c610409` : fixtures JSON issues du vrai moteur pour Claude (ENCHAÎNÉ)

- HEAD réel : `624a175e2ddaabad3d795c6a6c5688110c610409` sur `mistral/sport-2027`.
- Code : `SportDecisionJson.kt` — miroirs sérialisables de `SessionDecision` (+ `phaseDiscipline`/`phaseOrder`), `ProgressionState` et `DisciplineSeries` ; encode via `Codec.json` ; aller simple documenté.
- Contre-tests (7 verts) : les trois scénarios du contrat Claude par les MÉCANISMES RÉELS ; multisport (phases 1..3, aller-retour sans perte) ; stabilité des champs du contrat.
- Preuve : JVM **1 157 tests engine-core, 0 échec** (7 nouveaux) | Robolectric 17 verts.

### Checkpoint 21 — `db4274ff11e244fcb6bc739908e02f572a8d58ab` : ProgressionStates — le dernier point du contrat Claude exposé (ENCHAÎNÉ)

- HEAD réel : `db4274ff11e244fcb6bc739908e02f572a8d58ab` sur `mistral/sport-2027`.
- Code : `ProgressionStates.kt` — phase de bloc dérivée des MÉCANISMES RÉELS ; **semaine N sur M uniquement si échéance** ; **stagnation uniquement sur faits comparables** (≥ 3 expositions, ≥ 14 jours), datée, avec témoins, « aucune cause médicale » dit.
- Contre-tests (10 verts). Preuve : JVM **1 150 tests engine-core, 0 échec** (10 nouveaux) | Robolectric 17 verts.

### Revue ACCEPTANCE §5 — six questions de maturité (`8870f8bc64fbadd4dc0749467c129c25bdbf6685`)

Répondues à cette date : aucun squelette vide ; lacunes identifiées (allures natation : dépend d'un protocole de test pack — comportement CORRECT en attendant ; ProgressionState : depuis livré cp21 ; bench multisport : depuis livré cp23-24) ; cas adverses couverts (corrections rétroactives, import tardif, transition non adjacente, métriques invalides, digest insensible — trouvé et corrigé cp16 ; non couvert : échec concurrent de deux corrections simultanées — sérialisation = responsabilité Work, documenté) ; pour Work/Claude/Grok : contrats livrés (CONTRATS-INTEGRATION-WORK, CONTRAT-MULTISPORT, DeclaredRide, SportDecisions/ofMultisport, alignements GEO) ; blocage réel d'utilisation immédiate : portage Android/Work et décision de schéma persistant — hors de mon domaine ; prochaine opération prioritaire : exposer ProgressionState — depuis livré (cp21).

### Checkpoint 20 — `84c9362b90126f6d34d489dc7ac1973baa077dcf` : contre-épreuves du scénario D de la MISSION (ENCHAÎNÉ)

- Contre-tests (4 verts, `MultisportContractTest` à 33) : matériel multi manquant → refus ciblé PAR manque, propositions sûres conservées ; test périmé → aucun spécifique course, raison dite ; course après vélo → endurance seule chiffrée, pré-fatigue dite ; douleur genou no_run → brick refusé ciblé, natation-vélo reste prescriptible.
- Preuve : JVM **1 140 tests engine-core, 0 échec** (4 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).

### Checkpoint 19 — `7aa19b5034717140ae638d63b17585ee6045c905` : SportDecisions multisport + références vélo dans Coach (ENCHAÎNÉ)

- Code : **`SportDecisions.ofMultisport`** — chaque phase porte son ordre et sa discipline dans les faits limitants ; **`Coach.build` accepte `declaredRides`** et les transmet au brick (vitesse chiffrée fondée).
- Contre-tests (3 verts). Preuve : JVM **1 136 tests engine-core, 0 échec** (3 nouveaux).

### Checkpoint 18 — `8138d258501dc0331439ebeb7b4adf8e739d3d74` : banc pluriannuel multisport 30 mois (ENCHAÎNÉ)

- Scénario 30 mois dans `LongitudinalRobustnessTest` — triathlon + course + grip, interruption 3 mois, correction de PHASE lisible dans la progression bike, import tardif (date conservée), grip suspendu, reprise honnête, déterminisme.
- Preuve : JVM **1 134 tests engine-core, 0 échec** (1 nouveau) | Robolectric 17 verts.

### Checkpoint 17 — `df4837951e2fe5acd2c712e747f60a5548b0ec1a` : objectifs triathlon dédiés (ENCHAÎNÉ)

- Code : **`MultisportProgress.kt`** — progression par discipline depuis les phases (phaseId) ET les mono-disciplines ; aucune conversion inter-disciplines ; discipline absente ≠ zéro ; correction d'UNE phase ne touche QUE sa discipline ; tendances sur faits comparables ; **raccord `Coach.build`** (triathlon pour objectif hybride, notice sans piscine confirmée, aucun plan fantôme).
- Contre-tests (10 verts). Preuve : JVM **1 133 tests engine-core, 0 échec** (10 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).

### Checkpoint 16 — `84422c0a9e784c3a8af878caef048d689d8269c2` : SportDecisions — faits métier structurés (CW-ENGINES-001)

- Code : `SportDecisions.kt` — cause déduite UNIQUEMENT des mécanismes réels (UNKNOWN jamais une cause plausible) ; `Dose` en nombres ; `baseline`+`baselineAt` ; `evidence` ; `confidence` limitée par des faits ; `wouldChange` ; `feedback` (questions nécessaires seulement) ; `inputsDigest`.
- Défaut réel trouvé par contre-test et corrigé : le digest initial n'incluait pas la distance/durée d'activité — corrigé. Découverte documentée : `easy_run` est un plan calibration.
- Contre-tests (8 verts). Preuve : JVM 1 123 tests engine-core, 0 échec (8 nouveaux).

### Checkpoint 15 — `14508ebb` : contre-épreuves d'adjacence et de bornes

- Code : `MultisportContract` — transitions **strictement adjacentes** ; bornes de plausibilité sur toutes les métriques ; `declaredDistanceM` **distinct** de `distanceM` mesuré (alignement GEO-CONTRACT : « une distance déclarée n'est pas une distance mesurée »).
- Contrat Grok relu et rapproché ; l'écart réel (mesuré vs annoncé) corrigé côté SPORT.
- Contre-tests (8 verts). Preuve : JVM 1 115 tests engine-core, 0 échec (8 nouveaux), Robolectric 17 verts.

### Checkpoint 14 — `47a23eb7b8254a7ad84f54bef0c923df04de7dd0` (11/10/2026) : BikeReferences — références vélo fondées (lacune n°2)

- Code et tests : `BikeReferences.kt` — sortie mesurée déclarée (date, durée, distance ; watts seulement si capteur) ; fenêtre 28 j ; vitesse = la mesure, bornée 3–60 km/h ; périmée/absente → durée seule avec raison. `BrickPrograms` accepte `declaredRides`.
- Contrat pour Work : `DeclaredRide` = saisie d'une sortie vélo mesurée ; `BikeReferences.applicable` rend la référence ou la raison.
- Contre-tests (7 verts). Preuve : JVM 1 107 tests engine-core, 0 échec (7 nouveaux).

### Checkpoint 13 — `ca9bc66` (11/10/2026) : MultisportJournal — boucle correction par phase (scénario B de la MISSION)

- Code : `MultisportJournal.kt` (reconstruction du réalisé par phase depuis `Activity.targets` — discipline relue depuis la prescription ; `correct(phaseId)` préserve strictement les autres phases, la prescription d'origine, la date et l'identité ; séries orphelines signalées ; phases absentes dites) + **correctif CoachRecovery** : la phase course d'un enchaînement compte pour la reprise course (défaut trouvé PAR le contre-test).
- Chaîne éprouvée : prescription → réalisation → correction phase vélo uniquement → replay/progression (zéro double comptage) → CoachRecovery alimenté → nouvelle prescription déterministe.
- Contre-tests (9 verts). Preuve : JVM 1 100 tests engine-core, 0 échec (9 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés NON exécutés (KVM).
- Non-prétentions : natation piscine surveillée uniquement ; seuils de reprise heuristiques déclarées ; aucune validation médicale.
