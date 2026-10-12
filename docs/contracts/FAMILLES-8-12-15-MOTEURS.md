# Contrats d'intégration — Familles 8, 12, 15 (Mistral Sport Lab, `mistral/sport-extended-2027`)

> Moteurs purs JVM (`engine-core`). Aucune dépendance Android/Compose/permission/SDK.
> Ces moteurs ENRICHISSENT l'existant (`SyncCore`, `HealthImport`, `ActivityFusion`,
> `EncryptedBackup`, `Journal`, pack de contenu) : rien n'est remplacé.

## FAMILLE 8 — `MultisourceActivities`

### Métriques unifiées (`metrics`)
- **Entrées** : `Activity` (durée, distance, provenance par champ via `fieldSources`),
  `Observation` optionnelles (métriques capteur liées par fenêtre horaire de la séance).
- **Sorties** : `SportActivityMetrics` — lectures canoniques `duration_s`, `distance_m`,
  `hr_mean_bpm`, `hr_max_bpm`, `calories_kcal`, `speed_mps`, `pace_s_per_km`, `cadence_spm`,
  `power_w`, `elevation_m`, chacune avec : valeur, unité, `present` (absent = jamais fabriqué,
  jamais zéro), `origin` (`Origin` du modèle, jamais inférée d'un nom), `quality`
  (MEASURED/CALCULATED/ESTIMATED/DECLARED/UNKNOWN), `statement` explicite.
- **Règle pace** : l'allure est CALCULÉE depuis durée+distance et dite « calculée » ;
  sans distance ou durée : absente, aucune invention.
- **Contrat Android** : les connecteurs (Samsung Health/Health Connect, Work/Cursor)
  produisent des `Activity`/`Observation` avec `Source.recordId` — ce moteur ne fait
  AUCUN appel SDK.

### Correspondance à preuve suffisante (`matchConfidence`)
- **Entrées** : deux `Activity` (une locale, une importée).
- **Sorties** : `MatchEvidence` — verdict `AUTO_FUSION` (record source partagé sans
  contradiction, OU sport+état+créneau compatibles ET durée/distance compatibles),
  `NEEDS_REVIEW` (toute contradiction ou preuve insuffisante), `DISTINCT` réservé.
  `reasons` liste les contradictions, `corroborations` les preuves.
- **Règle absolue** : deux activités similaires ne sont JAMAIS fusionnées
  automatiquement si les preuves sont insuffisantes — l'arbitrage humain reste requis
  (contrat `HealthImport` existant : `LINK`/`KEEP_SEPARATE`).

### Fusion avec journal (`mergeWithLog`)
- **Entrées** : groupe d'`Activity` homogènes (même sport, même état — garde
  `ActivityFusion`).
- **Sorties** : `MergeLog` — activité canonique (délégation au classement établi :
  arbitrage utilisateur > mesuré > importé > déclaré > calculé > estimé),
  `corrections` par champ (valeur retenue, origine, source, valeurs écartées citées),
  `mergedIds` (identités conservées). Les conflits restent dans `Activity.conflicts`
  (aucun écrasement silencieux) ; la résolution passe par `ActivityFusion.resolveConflict`
  (arbitrage utilisateur).

## FAMILLE 12 — `TrainingConcepts` + `SessionBriefing`

### Briefing de séance (`SessionBriefing.brief(pack, plan)`)
- **Sorties** : `Briefing` — objectif, échauffement/travail/retour au calme détaillés par
  étape (ordre, prescription `Step.label()`, libellé de charge, repos, tempo, technique
  LUE depuis le pack — source unique), `paceMandatory`/`paceCompliant`/`paceNotice`
  (toute étape de course DOIT porter une allure chiffrée en min/km ; absente = DITE
  absente, jamais inventée), `loadNotices` (« poids du corps » explicite pour tout
  exercice sans charge — jamais de charge suggérée), `whyTheseExercises` (raisons du
  plan ou absence DITE), `missing`.
- **Fiche exercice** (`exerciseSheet(pack, id)`) : poids du corps vs matériel, muscles
  (`zones`), technique complète (setup/exécution/respiration/erreurs/sécurité/
  progression/régression), niveau, familles. Exercice inconnu = null.
- **Frontière Claude** : ce moteur fournit les DONNÉES et contrats ; les écrans,
  l'anatomie visuelle et la pédagogie visuelle restent à Claude. Le pack de contenu
  (202 exercices, 109 termes) est LU, jamais modifié (test de contrat verrouille les
  compteurs).

### Frontière avec `SessionGuides` (Claude, PR #8 — point #3 du signalement)
Le `SessionBriefing` de ce moteur et le `SessionGuides` de Claude (branche
`claude/youthful-faraday-jfif52`, PR #8 du dépôt produit) couvrent le même objet
métier — expliquer une séance — depuis deux couches distinctes, sans contradiction
sur les doses :
- **`SessionBriefing` (lab, moteur pur)** : structure de DONNÉES (blocs, ordre,
  prescriptions `Step.label()`, libellés de charge `Load.label()`, allures `pace()`,
  écarts et absences dites). Aucune présentation, aucune décision visuelle.
- **`SessionGuides` (Claude)** : PRÉSENTATION et parcours pédagogique (« Comprendre
  cette séance », fiche, lexique sur place, parcours d'apprentissage).
Les doses proviennent des deux côtés des mêmes modèles `Plan`/`Step` du
`domain-model` — il ne peut pas y avoir de dose contradictoire tant que les deux
couches lisent le même pack. Claude conserve l'autorité pédagogique/visuelle ;
ce moteur ne produit que les faits. Toute évolution du pack (compteurs, exercices)
est suivie par des invariants structurels, et non par des compteurs figés (point #1
corrigé).

### Concepts d'entraînement (`TrainingConcepts`)
- 13 concepts attendus : `vma`, `vo2max`, `zones`, `threshold`, `endurance`, `intervals`,
  `rpe`, `overload`, `mobility`, `strength`, `recovery`, `run_technique`, `tests`.
- Trois niveaux (BEGINNER/INTERMEDIATE/ADVANCED) ; chaque explication citée avec sa
  source (« moteur pédagogique » ou « pack de contenu » via `glossaryBrief` — pont sans
  duplication). Honnêteté intégrée : estimation ≠ mesure, formules d'âge refusées comme
  fondement de prescription, aucun diagnostic.

## FAMILLE 15 — `DataGuard`

### Intégrité (`digest`, `verify`)
- `digest(entries)` : SHA-256 canonique (tri par id+recorded) — déterministe, insensible
  à l'ordre, sensible au contenu.
- `verify(bytes)` : AVANT toute restauration/migration — illisible/corrompu = refus avec
  raison (« aucune donnée modifiée ») ; schéma futur = refus explicite ; validation
  `Journal.validate` + détection d'ids dupliqués. Les sauvegardes chiffrées
  (`EncryptedBackup.isEncrypted`) sont signalées valides côté structure (le chiffrement
  est déjà authentifié par AES-GCM).

### Restauration non destructive (`restorePlan`, `filterComplete`)
- **Règle** : pour une même entité, l'écriture locale la plus récente gagne ; la
  sauvegarde ne restaure que ce qui est plus récent qu'elle ; deux évolutions
  indépendantes (supersedes divergents) = `CONFLICT_REQUIRES_USER`, JAMAIS tranché.
  `silentOverwriteOccurred` est TOUJOURS faux.
- `filterComplete` : restauration partielle — entrées incomplètes écartées ET dites.

### Migrations (`migrate`)
- Étape par étape (fromSchema → toSchema) : vérification avant, transformation
  (montée de `Entry.schema`), validation après ; au premier échec, restitution de
  l'état antérieur — jamais d'écriture partielle. Migration descendante refusée.
- **Contrat Android** : le stockage reste à Work/Cursor ; ce moteur valide et
  transforme des listes d'`Entry`, il n'ouvre aucun fichier.

### Confidentialité (`redact`, `erasePlan`)
- `redact(message, entries)` : journal technique sans AUCUN contenu de payload
  (identifiants techniques seuls).
- `erasePlan(entity, entries, now)` : suppression à la demande — tombstone `Decision`
  valide au journal (`kind="decision"`, `id == entity`), réversible, le payload effacé
  n'est PAS recopié. Conservation locale par défaut : aucun de ces moteurs n'émet de
  réseau, de télémétrie ou de transmission.

## État d'exécution — sandbox Mistral

Aucun test exécuté ici (pas de JDK/Gradle, pas de root/réseau). Vérifications statiques :
équilibre délimiteurs, unicité des noms, signatures vérifiées contre `Model.kt`
(`Activity`, `Entry`, `Decision`, `Technique`, `Exercise`), `Journal.validate` lu
ligne à ligne pour le tombstone, compteurs du pack vérifiés par lecture directe
(202 exercices, 109 termes, `foundation` = 3 warmup/4 main/3 cooldown), sémantique
`pace()` vérifiée (« 6:30/km »).

**À exécuter** (Audit/Cursor) :
```
git checkout mistral/sport-extended-2027
./gradlew :engine-core:test --tests "com.programmesport.MultisourceActivitiesTest"
./gradlew :engine-core:test --tests "com.programmesport.DataGuardTest"
./gradlew :engine-core:test --tests "com.programmesport.TeachingEngineTest"
./gradlew :engine-core:test        # non-régression complète
```
Dépendances : JDK 17, wrapper du dépôt, aucune ressource externe.
