# HANDOFF — FAMILLES 8, 12, 15 — destinataire : MISTRAL AUDIT

> Livraison pour contrôle indépendant, conformément à la règle commune
> (issue #7 `paulhug/programme-sport`) : Développeurs → Mistral Audit → Cursor.
> Après qualification, le HANDOFF technique pour Cursor est `docs/contracts/FAMILLES-8-12-15-MOTEURS.md`.

## Références exactes

- Dépôt : `paulhug/programme-sport-lab`
- Branche : `mistral/sport-extended-2027` (PR #5, brouillon, jamais fusionnée)
- SHA de base vérifié avant développement : `ba1fc85` (familles 7/9/10/13, confirmé
  par `git ls-remote` — conforme à l'annonce et à l'issue #7)
- SHA de la présente livraison : voir `git log -1` (commit familles 8/12/15)
- Familles concernées : 8 (santé connectée/capteurs, moteurs métier), 12 (pédagogie,
  moteur de connaissances), 15 (sécurité/sauvegardes/intégrité)

## Inventaire de l'existant (avant développement) et lacunes comblées

### Famille 8
- **Existant conservé** : `SyncCore` (idempotence, conflits, file par connecteur),
  `HealthImport` (revue incrémentale, statuts NEW/UPDATE/POSSIBLE_DUPLICATE, actions
  d'arbitrage), `ActivityFusion` (fusion métrique par métrique, classement des origines,
  conservation des valeurs, conflits, arbitrage utilisateur), `HealthSourcePriority`,
  `ConnectorRegistry` (état réel des connecteurs, jamais de mock), `SyncRuns`.
- **Lacunes comblées** : (a) lecture unifiée des métriques sportives (FC, calories,
  cadence, puissance, dénivelé, allure) avec provenance et qualité par métrique —
  absente = dite absente ; (b) correspondance multisource à PREUVE SUFFISANTE avec
  verdict explicite (AUTO_FUSION / NEEDS_REVIEW) — jamais de fusion aveugle ; (c) fusion
  avec JOURNAL des corrections (champ retenu, source, valeurs écartées citées).

### Famille 12
- **Existant conservé (Claude + pack)** : interfaces pédagogiques et anatomie visuelle de
  Claude (non touchées, aucun écran développé) ; pack de contenu versionné : 202
  exercices avec technique complète (setup/exécution/respiration/erreurs/sécurité/
  progression/régression), 109 termes de glossaire, tests, équipement.
- **Lacunes comblées** : (a) briefing complet de séance — objectif, échauffement,
  ordre, séries/répétitions, charge prescrite ou « poids du corps » EXPLICITE, repos,
  tempo, allures cibles en min/km OBLIGATOIRES pour la course (absentes = dites
  absentes), retour au calme, justification des exercices (absence dite, jamais
  inventée) ; (b) référentiel de 13 concepts d'entraînement attendus (VMA, VO2max,
  zones, seuil, endurance fondamentale, fractionné, RPE/RIR, surcharge progressive,
  mobilité, force/hypertrophie, récupération, technique de course, tests/sélections)
  en 3 niveaux, sources citées, honnêteté intégrée (estimation ≠ mesure, formules d'âge
  refusées, aucun diagnostic) ; (c) pont avec le glossaire du pack sans duplication.

### Famille 15
- **Existant conservé** : `Journal` (validation, supersedes, suppression logique,
  limites), `EncryptedBackup` (AES-GCM, mot de passe, entête authentifié),
  `PortableHealthBackup`, stockage Android et permissions de Work (NON réécrits).
- **Lacunes comblées** : (a) vérification d'intégrité AVANT restauration/migration
  avec refus explicite et localisation du dommage ; (b) plan de restauration NON
  DESTRUCTIF (le local plus récent n'est jamais écrasé, conflits listés à arbitrer,
  `silentOverwriteOccurred` toujours faux) + restauration partielle (entrées
  incomplètes écartées et dites) ; (c) migrations contrôlées étape par étape avec
  restitution intégrale en cas d'échec, descendantes refusées ; (d) journal technique
  réduit (aucun contenu de payload) ; (e) suppression à la demande par tombstone
  `Decision` valide au journal, réversible, sans copie du payload effacé.

## Tests — inventaire et exécution

| Suite | Scénarios | Couverture principale |
|---|---|---|
| `MultisourceActivitiesTest` | 7 | métriques présentes/absentes avec provenance, capteurs liés par fenêtre (et non-pollution hors fenêtre), record partagé → AUTO_FUSION, sports différents/durées incompatibles/preuve insuffisante → NEEDS_REVIEW, journal des corrections, groupe hétérogène refusé, 2 000 paires déterministes |
| `DataGuardTest` | 10 | digest déterministe + insensible à l'ordre, sauvegarde valide/corrompue/schéma futur, restauration non destructive, restauration d'entité absente, conflit réel listé (jamais tranché), partielle avec écarts dits, migration réussie/restaurée/descendante refusée/journal invalide, rédaction sans fuite de payload, tombstone valide au journal, restauration répétée idempotente |
| `TeachingEngineTest` | 8 | briefing structure complète, prescriptions et technique, allure obligatoire (absente dite absente, présente chiffrée « 6:30/km à 7:00/km »), 13 concepts × 3 niveaux, honnêteté pédagogique, fiche exercice poids du corps/charge, pont glossaire, compteurs du pack verrouillés |

**Exécution** : AUCUN test exécuté dans le sandbox Mistral (pas de JDK ni Gradle,
ni root ni réseau). Vérifications statiques documentées dans le contrat. Les trois
familles précédentes (7/9/10/13, 78 scénarios) restent dans le même état : écrites,
non exécutées ici.

## Défauts corrigés pendant le développement (auto-audit)

1. `mergeWithLog` identifiait la valeur retenue par `rawObservationIds` (ids bruts,
   pas ids d'activités) — corrigé : identification par source de champ canonique.
2. Tombstone d'effacement : payload `Map<String,String>` REJETÉ par `Journal.validate`
   (kind `decision` exige un `Decision` avec `id == entity`) — corrigé : `Decision`
   réel, validé par le validateur du journal dans le test.
3. Libellé d'allure : `pace()` du modèle produit déjà « X:XX/km » — le moteur
   n'ajoute plus de suffixe dupliqué.
4. Test de conflit de restauration : le scénario initial ne produisait PAS un conflit
   (backup plus récent = restauration légitime) — corrigé : local plus récent avec
   supersedes divergents = vrai conflit à arbitrer.

## Risques résiduels

1. Exécution réelle des suites à la charge de l'Audit/Cursor (commandes dans le contrat).
2. Famille 8 : la fenêtre de liaison capteur (±1 h avant le début, fin de séance) est
   une heuristique prudente ; les échantillons temporels haute fréquence (séries de
   points GPS/FC) restent un chantier de contrat avec le connecteur (aucun fabriqué ici).
3. Famille 12 : les 13 concepts sont des définitions moteur sourcées ; une revue
   sportive indépendante (références institutionnelles) reste recommandable avant
   traduction visuelle par Claude.
4. Famille 15 : `DataGuard` ne remplace pas le stockage Android ; l'application des
   permissions et du chiffrement au repos reste le chantier Work/Cursor.
5. Concurrent : tous les moteurs sont purs (aucun état partagé) — aucune race par
   construction ; l'intégrateur ne doit pas introduire de cache mutable autour.

## Non-régression

Aucun fichier des familles 1-5, 6 (Grok), 11 (Claude) ni des moteurs 7/9/10/13 n'a
été modifié. Seuls des fichiers NOUVEAUX (`engine-core/src/{main,test}` + 2 documents)
sont ajoutés. Le pack de contenu est INTACT (test de contrat verrouille 202 exercices
et 109 termes).

## Décision attendue de l'Audit

Qualifiable / avec réserves / bloqué — pour chacune des familles 8, 12, 15
indépendamment. Les commandes de rejeu sont dans `docs/contracts/FAMILLES-8-12-15-MOTEURS.md`.
