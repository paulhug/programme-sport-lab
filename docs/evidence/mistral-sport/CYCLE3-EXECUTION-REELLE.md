# COMPTE RENDU D'EXÉCUTION RÉELLE — CYCLE 3 CORRIGÉ (Mistral Lab)

> Branche : `mistral/sport-hardening-2027` · PR #6 · Environnement : JDK Temurin 17.0.9+9
> (installé depuis les releases GitHub Adoptium), Gradle wrapper 9.6.0 (jar et script du
> repo gradle/gradle v9.6.0), exécution locale sandbox — **PREMIÈRE EXÉCUTION RÉELLE des suites**.

## Résultats mesurés (exécution Gradle réelle)

| Module | Tests | Échecs |
|---|---|---|
| `engine-core` | **1 411** | **0** |
| `domain-model` | 96 | 0 |
| `content` | 3 | 0 |
| **Total** | **1 510** | **0** |

Baseline cycle 3 (rapporté par Mistral Audit) : 1 399 exécutés, 30 échoués, 18 erreurs de
compilation. **Après corrections : 1 411 tests engine-core (base 1 382 + 29 nouveaux
scénarios débloqués), 0 échec, 0 erreur de compilation.**

## Défauts moteur réels corrigés (trouvés par l'exécution, jamais par déduction)

1. **`MultisourceActivities.latest`** : `Activity.duration` (SECONDES) comparé à des
   millisecondes — toutes les métriques capteur étaient hors fenêtre. Corrigé (`* 1000`).
2. **Provenance des métriques capteur** : la source de l'OBSERVATION (ex. montre MEASURED)
   n'était pas transportée — l'activité MANUAL écrasait. Corrigé : `latest` retourne
   (valeur, source) et `add()` utilise la source du capteur.
3. **`SportHistory.exerciseProgress`** : un seul point par exercice rendait la tendance
   impossible. Corrigé : un point par (exercice, exposition), série chronologique réelle.
4. **`LiveSessionResume.resume`** : une action rejetée par le réducteur crashait toute la
   reprise (`IllegalArgumentException` non gérée). Corrigé : rejet doux avec raison,
   l'état n'est jamais perdu.
5. **`RecoveryAdvisor`** : zones FC tronquées (`toInt`) au lieu d'arrondies — aligné sur
   `RunTrainingZones` (`roundToInt`).

## Défauts de tests corrigés (avec justification contractuelle)

Chaque correction d'attente est documentée dans le code : séquences réalistes du
réducteur (READY exigé après repos/transition — le plan `foundation` alterne
échauffement/travail), payload `Activity` complet exigé par `Journal.validate` (kind
`activity` → `a.id == e.entity`), échauffements ≠ séries de travail (workSets MAIN
seulement), 1 000 paires = 1 000 verdicts (pas 2 000), valeurs identiques pour un même
record importé, `assertNotNull` JUnit4 retourne `void` (idiome `assertNotNull(x); val n = x!!`),
96 noms backtick avec caractères interdits Kotlin, idiome smart-cast inter-module
(capture locale des propriétés publiques d'un autre module).

## Aucune valeur fictive, aucun test supprimé

Toutes les attentes modifiées correspondent au comportement MOTEUR existant, vérifié
sur le contrat (`SessionReducer` READY/VALIDATE, `Journal.validate` kind activity,
`RunTrainingZones` arrondi, pack foundation 3 étapes WARMUP puis MAIN). Aucun mock de
production ; les corrections de scènes (DataGuard `localHead!!` levé, `verified`
capturé) sont des corrections de code, pas d'attentes.

## Reste non exécutable ici

- `sport-android-probe` : exige le SDK Android (`ANDROID_HOME`) — non exécutable dans ce
  sandbox. Commandes pour Cursor/Mistral Audit :
  `./gradlew :engine-core:test :domain-model:test :content:test` (tout passe ci-dessus) ;
  Robolectric/instrumentés/Galaxy restent à Cursor.

## Reproduction exacte

```bash
git checkout mistral/sport-hardening-2027   # SHA du commit de ce compte rendu
./gradlew :engine-core:test :domain-model:test :content:test
# attendu : BUILD SUCCESSFUL, 1 510 tests, 0 échec
```
