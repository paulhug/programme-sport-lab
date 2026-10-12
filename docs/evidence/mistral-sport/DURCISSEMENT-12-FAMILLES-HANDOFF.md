# HANDOFF — GRAND CYCLE DE DURCISSEMENT DES 12 FAMILLES — destinataire : MISTRAL AUDIT

## Références exactes

- Dépôt : `paulhug/programme-sport-lab`
- Branche de durcissement : `mistral/sport-hardening-2027` (NOUVELLE, créée depuis
  `ee64333` identifié par `git ls-remote` — le SHA annoncé est confirmé actuel)
- Branche auditée : `mistral/sport-extended-2027` — INTACTE à `ee64333`, aucun commit
  ajouté ni réécrit : l'audit examine les livraisons originales sans changement.
- PR : #5 (brouillon, jamais fusionnée). PR #4 (familles 1-5) : intacte à `881530f`.
- Matrice complète : `docs/evidence/mistral-sport/DURCISSEMENT-12-FAMILLES-MATRICE.md`

## Ce que ce cycle contient

1. **Vérification des HEAD réels avant tout travail** : `ee64333` confirmé (conforme à
   l'annonce) ; audit Mistral Audit en cours sans conclusion publiée à ce jour
   (issue #7 `paulhug/programme-sport` : seul signalement = le mien).
2. **Audit interne des 12 familles** : familles 1-5 relues (Coach/trajectoire,
   arbitrages multi-objectifs, périodisation, substitutions — robustes et massivement
   testées à cp39 : 1 245 tests verts côté Work) ; familles 7-10 et 12-15 relues avec
   le durcissement cp `ba1fc85` déjà en place.
3. **Anomalie démontrée corrigée** (méthode : observé → attendu → test → cause) :
   - **13 — `SportHistory.coverage.deduplicatedImports`** comptait TOUTE fusion
     (deux saisies manuelles proches = « imports dédupliqués »). Attendu : ne compter
     que les fusions impliquant un import réel. Corrigé via `rawObservationIds` ;
     non-régression par le scénario B.
4. **8 scénarios inter-familles** (`HardeningScenariosTest`, A-H) : ajout d'objectif,
   import double cross-connecteurs, programme interrompu/redémarré, sauvegarde/
   restauration avec conflit, historique volumineux (2 200 activités, LCG
   déterministe), contraintes multiples avec repos imposé, suppression planifiée,
   changement de fuseau. Invariants vérifiés : pas de perte silencieuse, pas de double
   comptage, pas d'écrasement silencieux, prévu ≠ réalisé, identités préservées,
   surcharge dite.

## Statuts par famille (ne pas confondre)

Pour CHAQUE famille : **développée** (code livré sur branche de référence) ;
**vérifiée statiquement** (lecture critique + cohérence signatures/compteurs
dans le sandbox) ; **tests écrits** (suites ci-dessous) ; **tests exécutés** :
NON dans le sandbox Mistral (pas de JDK/Gradle — vérifié de nouveau ce cycle,
aucune installation possible) ; **audit indépendant** : EN COURS (Mistral Audit,
aucune conclusion publiée) ; **intégrée Android** : NON (périmètre Cursor).

## Exécution demandée à l'Audit/Cursor

```bash
git checkout mistral/sport-hardening-2027   # durcissement (inclut tout ee64333)
./gradlew :engine-core:test                 # non-régression globale (baseline cp39 : 1 245)
# Suites nouvelles :
./gradlew :engine-core:test --tests "com.programmesport.HardeningScenariosTest"
# Suites déjà livrées à reconfirmer :
./gradlew :engine-core:test --tests "com.programmesport.SportHistoryTest"
./gradlew :engine-core:test --tests "com.programmesport.RecoveryAdvisorTest"
./gradlew :engine-core:test --tests "com.programmesport.TrainingCalendarTest"
./gradlew :engine-core:test --tests "com.programmesport.LiveSessionSupportTest"
./gradlew :engine-core:test --tests "com.programmesport.FamiliesCrossTest"
./gradlew :engine-core:test --tests "com.programmesport.MultisourceActivitiesTest"
./gradlew :engine-core:test --tests "com.programmesport.DataGuardTest"
./gradlew :engine-core:test --tests "com.programmesport.TeachingEngineTest"
```

Dépendances : JDK 17, wrapper Gradle du dépôt, aucune ressource externe.

## Limitations

1. Aucun test exécuté ici — un échec de compilation ou d'assertion ne peut pas être
   exclu formellement sans exécution (vérifications statiques faites : équilibre
   délimiteurs, unicité des noms, PAUSE/RESUME du réducteur relu, `ActivityFusion`
   `rawObservationIds` relu, compteurs du pack vérifiés).
2. Familles 1-5 : je n'ai pas réécrit leurs moteurs (robustes et testés) ; le
   durcissement porte sur mes familles 7-15 et les scénarios transversaux qui
   exercent AUSSI les 1-5 (scénario A traverse `Coach.build`).
3. Les conclusions de Mistral Audit ne sont pas disponibles : dès leur publication,
   les anomalies confirmées seront corrigées sur CETTE branche avec tests de
   non-régression, puis soumises à une nouvelle vérification ciblée. Mes propres
   corrections ne sont jamais présentées comme auditées.

## Décision attendue

Qualifiable / avec réserves / bloqué — par famille, après exécution des suites
ci-dessus. La matrice (`DURCISSEMENT-12-FAMILLES-MATRICE.md`) sert de base de
contrôle ligne par ligne.
