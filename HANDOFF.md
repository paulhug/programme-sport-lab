# HANDOFF — MISTRAL LAB · SPORT INTELLIGENCE 2027

**État opérationnel au 12 octobre 2026.** Nettoyage documentaire : les 39 checkpoints
historiques et les instructions dépassées sont retirés du chemin de reprise et archivés
intégralement dans
[docs/evidence/mistral-sport/ARCHIVE-CHECKPOINTS-13-39.md](docs/evidence/mistral-sport/ARCHIVE-CHECKPOINTS-13-39.md).
Version historique exacte de ce fichier : `881530f13a49f7563c0cc949b82688b51b01a980`
(`git show 881530f:HANDOFF.md`).

## Mission

Développement, correction, durcissement et finalisation des moteurs métier et interfaces de
Programme Sport — Experience 2027, familles attribuées : **1–5** (Coach, Course, Force,
HYROX, Multisport), **7** (récupération), **8** (santé connectée), **9** (séances en
direct), **10** (calendrier), **11** (pont assistant), **12** (pédagogie — moteur de
connaissances), **13** (statistiques), **15** (données/sécurité). Chaîne de projet :
Développeurs → **Mistral Audit** → **Cursor** (assemblage Android exclusif) → recette.
Publication des livraisons selon le protocole `handoff/experience-2027` (dépôt principal).

## Identité et branches

- Dépôt de développement : `paulhug/programme-sport-lab`.
- **Branche active : `mistral/sport-hardening-2027`** — elle contient l'intégralité
  courante (familles 1–13 + UI, corrections, exécutions réelles).
- Branches historiques conservées, non modifiées :
  `mistral/sport-2027` (@ `881530f1`, PR lab #4, familles 1–5) et
  `mistral/sport-extended-2027` (@ `ee643336`, PR lab #5, familles 7/9/10/13).
- **Candidate PR : lab #6** (`mistral/sport-hardening-2027` → `main` du lab, brouillon,
  jamais fusionnée automatiquement).
- ⚠ **Contradiction de gouvernance signalée (non publiée)** : `AGENTS.md:8` et
  `MISSION.md:7` désignent encore `mistral/sport-2027` comme branche exclusive
  d'écriture — obsolète depuis l'ouverture de `mistral/sport-extended-2027` puis
  `mistral/sport-hardening-2027`. Correction de gouvernance proposée (voir §
  « Gouvernance »), **en attente de validation du propriétaire**.

## Derniers SHA et livraisons (protocole handoff)

| Lot | Contenu | SHA | État |
| --- | --- | --- | --- |
| L-ML-01 | familles 1–5 | `881530f1` (lab, sport-2027) | historique, bloqué au SHA cité |
| L-ML-02 | familles 7/9/10/13 | `ee643336` (lab, extended) | historique, remplacé |
| L-ML-03 | durcissement cycle 3 corrigé | `91d7f06` (lab, hardening) | livré, non audité |
| L-ML-04 | SPORT-S-01/02 corrigés | **`2e6cba8` (lab, hardening) — HEAD actuel** | livré, non audité — candidat unique d'assemblage |

Fiches de livraison : `handoff/mistral-lab/livrables/` sur `paulhug/programme-sport`,
branche `handoff/experience-2027` — PR documentaire #15 (brouillon, vers la branche commune).

## Preuves de tests (exécution réelle)

- **Dernière exécution complète** (lab `2e6cba8`, JDK Temurin 17.0.9+9 + Gradle 9.6.0,
  exécutée par Mistral Lab le 12/10/2026) : `./gradlew :engine-core:test
  :domain-model:test :content:test` → **1 514 tests, 0 échec**
  (engine-core 1 415, domain-model 96, content 3), 0 erreur de compilation.
- Historique famille 1-5 (rapporté, non rejoué ici) : 1 245 tests engine-core au cp39
  (banc Work), Robolectric 17 verts, 4 instrumentés compilés non exécutés (KVM).
- **Niveaux jamais confondus** : JVM exécuté ✓ ; Robolectric/instrumentés/émulateur/
  Galaxy : NON exécutés par Mistral Lab (périmètre Cursor/audit).
- Comptes rendus : `docs/evidence/mistral-sport/CYCLE3-EXECUTION-REELLE.md` et
  `CYCLE3-CORRECTIONS.md`.

## Dernier verdict indépendant

- **Mistral Audit, cycle 3** : livraison `325a322` déclarée **BLOQUÉE** (18 erreurs de
  compilation, 30 échecs, MA3-01 à MA3-04). Corrections publiées et **exécutées pour
  de réel** aux SHA `91d7f06` puis `2e6cba8` — **le nouveau SHA n'est pas audité** :
  aucune clôture n'est autodéclarée ; la contre-vérification et le verdict sur `2e6cba8`
  appartiennent à Mistral Audit.
- Rapport détaillé du cycle 3 : introuvable publiquement (constat documenté au moment de
  la correction) ; les constats accessibles (registre UI Cursor, message de mission) ont
  été tous traités avec preuve.

## Blocages et anomalies ouvertes

- **SPORT-S-01 / SPORT-S-02** (registre handoff, bloquantes pour l'adoption) :
  **corrigées** à lab `2e6cba8` (digest longueur-préfixe ; `exerciseTarget` inclus) —
  clôture formelle à Mistral Audit sur ce SHA.
- **Restants connus, non réalisables sans décision externe** (documentés, pas abandonnés) :
  niveaux HYROX nommés (habillage Claude), sandbag pack (décision contenu), barèmes
  institutionnels (source officielle requise), cotes/donnée de relief (GEO Grok),
  protocole test natation (pack).
- **Écrans en attente de décision Claude** : R8/R9 (D1 — adaptateurs et écran livrés,
  extension partition par Claude), R17 une main (D4 — composant de Claude).
- Robolectric/instrumentés/Galaxy : jamais exécutés (environnement).

## Prochaine action (et responsables)

1. **Mistral Audit** : contre-vérification ciblée de lab `2e6cba8` (compilation, 1 514
   tests, SPORT-S-01/02, MA3) → verdict par lot sur `handoff/experience-2027`.
2. **Cursor** : fusion de la PR documentaire #15, mise à jour du registre, puis — après
   verdict — assemblage depuis `mistral/sport-hardening-2027` (fiches L-ML-01→04 citent
   les SHA exacts et les renommages registre appliqués).
3. **Mistral Lab (moi)** : traitement immédiat de toute anomalie confirmée sur mes lots ;
   correction + nouveau SHA + non-régression, sans jamais déclarer la clôture moi-même.

## Gouvernance — contradiction signalée, correction PROPOSÉE (non publiée)

`AGENTS.md` et `MISSION.md` disent « branche exclusive `mistral/sport-2027` » ; la réalité
depuis trois cycles est un enchaînement de branches Mistral successives
(`sport-2027` → `sport-extended-2027` → `sport-hardening-2027`), chacune conservée, la
courante portant toutes les familles. **Proposition préparée** (mise à jour des deux
fichiers vers : « branches Mistral Lab successives, la courante citée dans ce HANDOFF ;
aucune écriture sur les branches des autres agents ») — **en attente de validation du
propriétaire avant publication**, conformément au périmètre de gouvernance.

## Règles permanentes (rappel court)

Vérité avant décoration : absence ≠ zéro, prévu ≠ réalisé, estimation dite « estimation » ;
inconnu jamais converti en fait. Moteurs purs, aucune règle sportive dans un composable.
Jamais : APK, Release, fusion vers `main`, branche d'un autre agent, suppression de tests
pour un vert, validation fictive. Statuts toujours distincts : écrit / compilé / exécuté
JVM / Robolectric / instrumenté / Galaxy / audité / intégré. Contrôler branche et cible de
push avant chaque git push (incident du 11/10 : `docs/coordination/REPRISE-SURE-MISTRAL-SPORT-2026-10-11.md`).
