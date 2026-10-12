# CONTRAT DE REPRISE CURSOR — correctif différentiel L-ML-11 (fidélité du journal)

Contexte : Cursor intègre actuellement le cœur sportif du lab. Ce document donne le correctif
différentiel MINIMAL de L-ML-11 sur le lot qualifié `525746d` (L-ML-08/09/10). Il ne demande
PAS de réintégrer le laboratoire : seuls les fichiers listés changent par rapport à `525746d`.

## Fichiers affectés (différentiel exact depuis 525746d)

| Fichier | Nature du changement |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/SportHistory.kt` | 3 compteurs passent au prédicat `ActivityFacts.isCompleted` : `Volume.sessions`, `WeekVolume.sessions`, `PeriodComparison.currentSessions/previousSessions`. 2 nouveaux champs avec valeur par défaut : `Volume.partialSessions = 0`, `WeekVolume.partialSessions = 0`. Les volumes (durées, distances, séries, tonnages, records) restent sur COMPLETED ∪ PARTIAL. |
| `engine-core/src/main/kotlin/com/programmesport/JournalScenes.kt` | le titre de l'en-tête compte `sessions` (terminées) ; ligne supplémentaire si des PARTIAL existent. |
| `engine-core/src/main/kotlin/com/programmesport/AssistantSportBridges.kt` | fait assistant : « terminée(s) » + partielles dites à part. |
| `docs/ui-deliverables/ActivityJournal2027.kt` | candidat R23 aligné sur les signatures réelles du kit v1.9 (M3–M6) — voir plus bas. |
| `engine-core/src/test/kotlin/com/programmesport/JournalFidelityPartialSessionsTest.kt` | nouveau : 7 contre-tests. |

Fichiers explicitement NON modifiés : `domain-model/**` (dont `ActivityFacts.kt` et le modèle
sérializable), `SessionReducer`, `EncryptedBackup`, `ActivityFusion`, `SportLoop`, toutes les
autres familles. Aucune signature de fonction publique n'est cassée (les nouveaux champs ont
des valeurs par défaut Kotlin).

## Tests à rejouer (dans cet ordre)

```bash
# 1. Contre-épreuve (rouge sur 525746d, verte sur L-ML-11)
./gradlew :engine-core:test --tests "com.programmesport.JournalFidelityPartialSessionsTest"
# 2. Non-régressions directement concernées
./gradlew :engine-core:test --tests "com.programmesport.SportHistoryTest" \
  --tests "com.programmesport.JournalScenesTest" \
  --tests "com.programmesport.ActivityTraceabilityTest" \
  --tests "com.programmesport.SportLoopTest"
# 3. Non-régression du module (si l'environnement le permet)
./gradlew :engine-core:test
```

## Contrat pour les consommateurs Android (à l'intégration)

1. `Volume.sessions` signifie désormais « séances TERMINÉES (COMPLETED) ». Tout consommateur
   qui affichait « N séances » doit dire « N séances terminées » ou utiliser
   `sessions + partialSessions` uniquement en nommant les deux réalités, jamais fusionnées
   (même règle que `ActivityOutcome.countFr` de Claude, CL-16).
2. `Volume.partialSessions` / `WeekVolume.partialSessions` : compteurs séparés des PARTIAL,
   à afficher comme faits conservés (« 3 réalisées · 1 partielle »), jamais comme réussites.
3. Ne pas filtrer à `== COMPLETED` pour les volumes d'exposition : le prédicat reste
   `ActivityFacts.setsAreFacts` / `isObserved` (contrat §3 du HANDOFF de Claude inchangé).

## Candidat R23 (`ActivityJournal2027.kt`)

Corrigé selon les constats M3–M6 de Claude contre le kit v1.9 (`b688db1`) :
- signatures réelles : `ListRow(glyph, title, subtitle, modifier, icon, onClick)`,
  `EmptyState(icon, title, body, actionLabel, onAction)`, `SportIcons.Archive` ;
- plus de `LazyColumn` dans `Page` (déjà défilante) — `forEach` dans la colonne ;
- badges R25 de la scène TOUJOURS affichés sous la ligne (état, provenance, « confirmé »,
  « corrigée ») ;
- vide avec action réelle : `onRecordActivity` (à raccorder au flux d'enregistrement existant).

Ce fichier reste un patch isolé non compilé dans le lab (pas d'Android) : Cursor compile et
banc-rend contre le kit à jour. La compilation Android et le test Robolectric avec une vraie
`Activity` PARTIAL/ABANDONED restent à la charge de Cursor, conformément à L-ML-10 et L-CL-13.

## Interdits

- Ne pas fusionner des compteurs (jamais `sessions + partialSessions` présentés comme un seul
  nombre de réussites).
- Ne pas transformer une donnée partielle en séance réussie.
- Aucune modification de `ActivityFacts` ou du modèle sérializable dans ce lot.
