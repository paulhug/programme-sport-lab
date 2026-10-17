# CHECKPOINT 8 — G49, chaîne portable G47/G48

17 octobre 2026. Branche `grok/g49-chaine-portable`. Dépôt `paulhug/programme-sport-lab`.

Code : `eb81e3a8db500c511a81ef56142df550c33fac31`. Les tests ci-dessous ont été exécutés sur cet arbre, avant le commit qui ne fait que nommer ce SHA. Parent : `d5c3f0d3b2730ddcbe3687cb676b8de731df9ba5`. La branche `grok/outdoor-finalisation-2027` n'est pas déplacée. Ce SHA n'hérite d'aucun verdict.

## Mission

Rendre G47 et G48 compilables ensemble dans le module Android de test, avec un exemple d'exécution, sans second moteur et sans APK. Le destinataire est Work. La Preview 0.48 n'est pas retardée.

## Produit

- `OutingChain` tient `ItineraryHold` et appelle `OfflinePreparation`. `offer` publie seulement un résultat déjà fourni, avec le bon jeton.
- `OutingChainScript` joue le scénario sur le run52 segmenté et le vélo long. L'édition déplace une étape vers un point déjà présent. Aucun autre itinéraire n'est calculé. Annuler l'édition rend le même trait. Le départ est confirmé avant l'enregistrement. Un trou de temps et une pause n'ajoutent pas de mètres. Le GPX relu n'est pas une activité. Monaco ne couvre pas ces tracés. Le recalcul reste `NEEDS_NETWORK`.
- `RecordingRecovery` reprend la distance et le temps de marche du fichier. L'horloge seulement si `START` et `STOP` ont été écrits. Le dénivelé seulement si le rejeu retrouve la même distance. La vitesse instantanée reste inconnue. `loadRecording.elapsedMs` reste 0.
- Les marques sont un fichier à part. Le journal de positions n'est pas coupé par elles.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutingChain.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/RecordingRecovery.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutingCycle.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutingStore.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutingChainScriptTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/RecordingRecoveryTest.kt`
- `outdoor-android-probe/src/sharedTest/kotlin/com/programmesport/probe/OutingChainProbeTest.kt`
- `docs/grok/G49-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`. `ANDROID_HOME=/opt/android-sdk` pour le module Android. XML du 17 octobre 2026.

| Test | Résultat | XML |
| --- | --- | --- |
| `RecordingRecoveryTest` | 4/4, 0 échec | 16:55:57Z |
| `OutingChainScriptTest` | 1/1, 0 échec | 16:55:57Z |
| `OutingCycleTest` | 5/5, 0 échec | 16:56:23Z |
| `OutingTest` | 15/15, 0 échec | 16:56:24Z |
| `OutingChainProbeTest` | 1/1, 0 échec, Robolectric SDK 34 | 16:56:29Z |

Chaîne JVM : 2 segments, 122,8 m enregistrés, 13 lignes de journal, vélo 112 ms, 205 tuiles demandées, 205 manquantes. L'alignement n'a pas posé `SIGNAL_GAP`. Robolectric : le même script en 318,4 ms. L'étiquette est « Robolectric/JVM hôte (SDK simulé 34) ».

## Tests non exécutés

- Suite JVM complète (1 545) : non rejouée.
- Les autres tests Robolectric du probe : non rejoués.
- Instrumentation, émulateur, Galaxy, MapLibre, GPS physique : non lancés.
- Andorre : non téléchargée. Aucune recherche Guillestre.

## Risques

- Une pause sans échantillon `PAUSED` empêche de reprendre le dénivelé. C'est voulu.
- `loadRecording.elapsedMs == 0` peut encore être affiché si Work lit le mauvais champ.
- Robolectric ne dit rien du téléphone.
- Le script n'a pas de second tracé réel pour l'étape déplacée : il refuse la publication, puis annule l'édition. Ce n'est pas un nouveau calcul montagne.

## Prêt ou bloqué

Prêt pour lecture par Work sur cette branche. Bloqué pour la Preview 0.48 : Work a déjà choisi de ne pas y mettre `osm-topology-lab`. Pas une carte, pas un routage hors ligne, pas un verdict d'audit.

## Dépendances

- **Work** assemble l'écran, la permission et le téléchargement. Il ne fusionne pas cette branche dans la 0.48.
- **G47** `6b4558fb3452009b042eed250b8682d6d39f1955` et **G48** `34ef9bac97463df57afb0164596f0a2a3ae6a68e` restent les comportements de base.
- **Mistral** n'a pas qualifié ce SHA. L-GK-18 n'est pas rouvert.

## Prochaine action

Work lit `docs/grok/G49-WORK.md`. Il branche la prochaine grosse Preview, pas la 0.48. Il passe le résultat de son contrôleur à `offer`. Il affiche `recover`, pas l'elapsed nul du fichier. Il n'ouvre pas le GPS depuis `OutingChain`. Il ne présente pas les 205 tuiles manquantes comme une carte prête.

## Reprise

```text
git fetch origin grok/g49-chaine-portable
git checkout grok/g49-chaine-portable
git rev-parse HEAD
```

Ne pas écrire sur `grok/outdoor-finalisation-2027` pour ce lot.
