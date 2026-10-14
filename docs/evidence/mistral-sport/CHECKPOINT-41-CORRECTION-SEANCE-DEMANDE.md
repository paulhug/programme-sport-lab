# CHECKPOINT 41 — CORRECTION DES 10 ÉCHECS DE LA SÉANCE À LA DEMANDE

Suite directe du checkpoint 40. Qualification Cursor exécutée sur le dépôt produit
(`paulhug/programme-sport`, PR #66, commit `cfad65d009f7c3e0dd9f57de374642f36d011672`,
rapport `docs/evidence/cursor/SEANCE-A-DEMANDE-20261014.md`) : moteur importé, compilé,
21 tests exécutés — **10 échecs**. Ce lot corrige le moteur sur la branche lab.

## Mission reçue et périmètre

Corriger les 10 échecs identifiés par Cursor sans contourner la sécurité, sans modifier
silencieusement `Engine`, `Validator`, `CoachRecovery` ou `PlateauResponse`, sans toucher
au catalogue, sans affaiblir les assertions pour obtenir du vert. Périmètre : uniquement
`SessionOnDemand`, ses helpers propres et ses tests.

## Diagnostic racine (confirmé par le rapport Cursor)

`strengthTemplate` copiait le premier MAIN de `push` (pushup) et de `pull` (pullup).
Ces deux étapes sont `hard: true` dans `base-fr.json`. `Engine.stepSafetyErrors` refuse
tout exercice **difficile** sans série MAIN réelle de cet exercice dans les 28 derniers
jours (« Référence spécifique à construire »). Le plan assemblé laissait `calibration`
à faux : le refus était **correct** — c'est la construction du plan qui violait la règle.

Les 9 autres échecs étaient le même refus ou un refus voisin (sans matériel, poids du
corps, douleur épaule, récupération, acceptation/arrêt partiel tombaient avec le plan).

## Réponses aux trois questions de Cursor (arbitrages métier)

1. **Full Body 45 min sans historique** : la séance produite est une **prise de repères
   corps entier** fondée sur les MAIN modérés de `foundation` (wall_pushup, squat,
   bridge — `hard=false` dans le catalogue) + `calf` (modéré, sans matériel). `pushup`
   et `pullup` n'entrent QUE si une exposition MAIN réelle ≤ 28 jours existe déjà
   (alors la règle « référence à construire » est naturellement satisfaite ; pullup
   exige en plus la barre confirmée et son échauffement `scap_pull` l'accompagne).
   Aucun `calibration=true` forcé, aucun `hard` retourné, aucun exercice difficile
   transformé en facile : la sélection se fait en amont, la vérification finale reste
   appliquée étape par étape.
2. **Douleur** : `filterPain` examine **chaque étape de chaque bloc** — échauffement,
   MAIN, tronc, mobilité, retour au calme. Une zone douloureuse active qui recouvre les
   zones de l'exercice fait retirer l'étape (substitution directe réelle pour les MAIN
   si `PlateauResponse` en fournit une compatible) ; si un bloc obligatoire (échauffement,
   retour au calme) se vide, refus honnête nommé. Une séance amputée n'est plus « sûre »
   parce que seuls les MAIN ont disparu. Red flag : refus conservé à l'identique.
3. **Récupération** : `filterHardWork` retire les étapes **difficiles** servant un
   objectif dont le travail difficile est suspendu (récupération ou périodisation) et le
   dit en notice ; la séance modérée reste proposée. Si aucun MAIN ne subsiste,
   impossibilité justifiée en aval. Jamais de contournement.

## Les dix échecs et leur traitement

| Échec ( rapport Cursor ) | Traitement |
|---|---|
| Recette Full Body | Séance prise de repères modérée produite immédiatement (wall_pushup, squat, bridge, calf) ; pushup/pullup réservés aux expositions réelles |
| Course exclue | Inchangé côté moteur (déjà vert attendu) — la séance reste sans `run` |
| Sans matériel | Sélection en amont : pullup jamais inclus sans barre confirmée ; MAIN tous sans équipement |
| Poids du corps | Idem : le plan de base est entièrement au poids du corps |
| Charge historique | Repris tel quel : charge MACHINE reprise de l'exposition comparable et dite |
| Absence de calibration | « poids du corps » + méthode RIR explicite sur chaque MAIN sans exposition |
| Récupération | `filterHardWork` : étapes difficiles retirées et dites, séance modérée proposée, notice « suspendu » |
| Douleur active | `filterPain` sur tous les blocs : wall_slide (échauffement) retiré avec les MAIN concernés, séance reste complète |
| Acceptation | `accept()` produit un départ de `Session` (WARMUP, zéro `actual`) — comportement inchangé, désormais atteignable |
| Arrêt partiel | Les faits partiels restent partiels — comportement inchangé, désormais atteignable |

## Règles métier conservées (aucune protection touchée)

- `Engine.stepSafetyErrors`, `Validator`, `CoachRecovery`, `CoachPeriodization`,
  `AnatomicalLoad`, `PlateauResponse` : **aucune modification** (aucun fichier de ces
  moteurs touché ; le diff le prouve).
- Aucune donnée du catalogue modifiée.
- Pure fonction : aucun journal, aucune activité, aucun objectif modifié ; états
  PROPOSED/ACCEPTED/REFUSED inchangés ; refus = journal intact.
- Charges fondées sur les faits seulement ; poids du corps explicitement indiqué ;
  allures de course en s/km issues des réglages ou plage prudente dite comme telle.

## Adaptations justifiées des tests (aucune assertion affaiblie)

- **Recette centrale** : `pushup`/`pullup` ne sont plus attendus sans historique —
  c'est la conséquence directe de la règle « référence à construire » que le test
  précédent violait de fait. Le test affirme désormais : séance complète immédiate,
  MAIN = wall_pushup/squat/bridge/calf, aucun `hard`, `calibration=false`, tempo+RIR
  sur les MAIN, durée ≤ budget. **Nouveau test** : avec expositions pushup+pullup
  réelles, les deux étapes difficiles entrent, avec `scap_pull` en échauffement.
- **Sans matériel / poids du corps** : le test attendait une notice de retrait qui
  n'a plus lieu d'être — la sélection en amont rend le plan nativement compatible.
  Les assertions portent le résultat métier (plan produit, aucun exercice à matériel,
  aucun pullup) au lieu d'un détail d'implémentation.
- **Récupération** : le test affirme la loi générale (aucune étape difficile ne sert
  un objectif suspendu ; notice « suspendu » ; séance modérée proposée). **Nouveau
  test dédié** : pushup servant un objectif push suspendu → retiré et dit.
- Tous les autres tests : inchangés en substance.

## Diff exact

- `engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt` : réécrit —
  `strengthTemplate` (sélection fondée sur les expositions réelles), `filterPain`
  (tous les blocs), `filterHardWork` (nouveau), `hasRecentMainExposure` (nouveau,
  même règle que `stepSafetyErrors`), garde-fous blocs obligatoires, notice de
  marge de budget, `applyKnownLoads`/`fitBudget`/`filterEquipment` conservés.
- `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandTest.kt` : réécrit —
  23 tests (21 adaptés + 2 nouveaux), helper `exposureActivity` pour les historiques.
- Aucun autre fichier du dépôt modifié.

## Tests réellement exécutés — aucun

L'environnement de rédaction ne dispose toujours d'aucun JDK (`java`/`javac` absents,
pas de sudo, installation réseau interdite). `gradle :engine-core:test --tests
'com.programmesport.SessionOnDemandTest'` n'a pas pu être lancé ici. **Aucun test n'est
présenté comme exécuté.** Chaque scénario a été recalculé à la main contre le pack réel
(durées : base 23 min ≤ 45 ; fit budget 10 → 17 min > 10 → refus honnête ; fatigues/
`hardAt`/fenêtres 28 j/48 h vérifiés numériquement) — cela ne remplace pas l'exécution.

## Anomalies restantes et risques connus

- Risque résiduel d'erreur de compilation ou d'assertion au rejeu (tests non exécutés
  ici) ; comportement attendu : 23 verts.
- Choix métier signalé pour arbitrage : une demande Full Body avec budget généreux
  produit une séance plus courte que le budget (prise de repères prudente) avec notice
  explicite ; comblage artificiel refusé.

## Prêt / à vérifier / bloqué

- **Prêt après exécution** : le moteur corrigé et les 23 tests.
- **À vérifier** : rejeu par Cursor sur le pack produit (`SessionOnDemandTest` puis
  non-régression `EngineTest`, `CoachCycle029Test`, `SessionOnDemandBridgeTest`).
- **Bloqué** : rien côté moteur. Le correctif `toLowerCase` → `lowercase()` côté
  produit reste à Cursor (déjà appliqué dans son import).

## Instructions de reprise pour Cursor et Work

1. Cursor : importer le nouveau `SessionOnDemand.kt` et `SessionOnDemandTest.kt`
   (remplacement intégral des deux fichiers), rejouer
   `./gradlew :engine-core:test --tests com.programmesport.SessionOnDemandTest`.
2. Si vert : rejouer le raccord (`SessionOnDemandBridgeTest`) et la non-régression,
   puis admettre sur Samsung selon la procédure du rapport du 14/10.
3. Work : le contrat public (`propose`/`accept`/`decline`, `SessionOnDemandRequest`) est
   inchangé — aucun changement à prévoir côté bouton « Changer ma séance ».

## SHA

- Commit du correctif : le commit HEAD de `mistral/sport-2027` qui publie ce
  checkpoint (SHA complet annoncé dans la PR #4, section Checkpoint 41 — un commit ne
  peut pas contenir son propre SHA).
