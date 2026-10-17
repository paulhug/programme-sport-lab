# Checkpoint 10 (Mistral SPORT INTELLIGENCE 2027) — Cycle A : contrat multisport, enchaînements, tests instrumentés

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base vérifiée : `f12349d`.

## Cycle A — diagnostic et premières capacités multisport (méga-mandat chantiers A/B)

### Lacunes prouvées (avant ce cycle)
- **Aucune fiche de natation** dans le catalogue (`swim` existe comme sport avec qualités
  mais aucun exercice) : toute prescription swim serait refusée par `Validator`.
- **Vélo = intérieur uniquement** (`bike_easy`, type cardio) ; pas de métrique km/h ni watts
  dans `Step` (seul `paceLow/High` en s/km existe, pour la course).
- **Pas de phases enchaînées** : `Plan.steps` est plate, `Plan.sport` unique — une séance
  triathlon ne pouvait pas exister ; aucune transition.

### Livré (nouveau, pur, aucune refonte du moteur existant)

**1. `MultisportContract.kt`** (engine-core) — le modèle candidat partagé avec Grok/Work/Claude
(`CONTRAT-MULTISPORT-GROK-WORK.md`) :
- `MultisportSession` : une identité globale, **phases ordonnées** (1..N sans trou, répétitions
  permises — swimrun S,R,S,R…), **au moins deux disciplines** ;
- `Phase` : discipline, ordre, prescription `Step` standard, `PhaseMetrics`, résultats de
  cette phase **portant le phaseId** (pas de double comptage possible) ;
- `PhaseMetrics` : **métriques par discipline, jamais converties** — course min/km, natation
  min/100 m, vélo km/h **ou** watts, le tout vérifié par le constructeur (min/100 m refusé
  sur run, watts refusés hors bike, etc.) ;
- `TransitionSpec` : durée **uniquement si fondée** (référence/objectif/estimation déclarée),
  sinon null — **jamais inventée** ;
- `isChained(phase)` : pré-fatigue **déclarée** (> 60 min cumulées avant la phase) — le
  générateur borne alors à l'endurance et le dit ; aucun modèle physiologique inventé ;
- contribution au journal par les transferts du pack via `Engine.replay` — **aucun transfert
  de performance inter-disciplines déduit**.

**2. `BrickPrograms.kt`** (engine-core) — générateur d'enchaînements (bike→run, duathlon
run→bike→run, aquathlon/swimrun, personnalisé), même discipline que `HyroxPrograms` :
- phases ordonnées avec `MultisportSession` complet + `Plan` standard publiable (les phases
  dans l'ordre, transitions dites en raisons) ;
- **course** : allure chiffrée depuis l'`easyPace` déclaré (refus sans) ; **vélo** : durée
  seule, **aucune vitesse/watts sans référence** (dit dans la consigne et les raisons) ;
- **natation** : REFUS avec la raison exacte tant que le catalogue n'a pas de fiche swim —
  « aucune métrique n'est extrapolée d'une autre discipline » ;
- transitions inconnues et dites ; pré-fatigue dite si > 60 min ; restrictions/red flag/
  disponibilités/équipement non confirmé → blocages ; reprise plafonnée `CoachRecovery` ;
- sport du plan : `hyrox` existant du pack (multi-effort) — aucune invention de sport.

**3. Tests — 13 nouveaux (`MultisportContractTest`), tous verts :**
métriques jamais converties (interdictions vérifiées par le constructeur) ; transition sans
base refusée ; ordres stricts, phaseId uniques, ≥ 2 disciplines ; swimrun (répétitions) ;
pré-fatigue ; brick bike-run (allure chiffrée, vélo sans vitesse inventée, transitions
inconnues dites, `Validator` propre) ; natation refusée avec raison exacte ; sans allure →
refus ; restriction/red flag → blocage ; vélo non confirmé → blocage ; reprise plafonnée et
dite ; duathlon 3 phases sans moyenne multisport ; déterminisme.

### Complément G — corrections des deux constats de la revue du chantier 9

1. **Vrais tests instrumentés implémentés** : `src/androidTest/…/SportEngineInstrumentedTest.kt`
   (4 tests) — `assembleDebugAndroidTest` BUILD SUCCESSFUL (APK de test compilé, strict).
   Niveau de preuve exact : **implémentés et compilés, NON exécutés** (pas de KVM/device) ;
   commande pour Work : `gradle :sport-android-probe:connectedDebugAndroidTest`.
2. **Jeton de génération** : le test instrumenté `jetonDeGeneration_rejetPublicationTardive`
   démontre le contrat — un résultat de génération périmée doit être rejeté avant publication
   et la relance produit un résultat sain. Le runtime Work compare le jeton de la demande à
   la publication ; le moteur reste pur. (Le test JVM « résultat périmé » antérieur reste
   valable pour le déterminisme ; celui-ci ajoute le rejet de publication.)

### Non-régression
- engine-core : **1 080 tests, 0 échec** (1 067 + 13) — tous les scénarios Coach/Hyrox/Grip/
  longitudinaux rejoués.
- sport-android-probe : 14 Robolectric verts (inchangés) + 4 instrumentés **compilés**.
- `--dependency-verification=strict` partout.

## Suites (Cycle B)
- Raccord `BrickPrograms` à `Coach.build` (avec les autres familles) ;
- objectifs multisport (triathlon comme objectif de préparation) et lien `GoalProgress` ;
- métriques vélo fondées (références déclarées de sortie mesurée) ;
- banc Android multisport (scénarios enchaînés sur Robolectric).
