# CHECKPOINT 13 — G53, annonces de guidage

18 octobre 2026. Branche `grok/g53-annonces-guidage`. Dépôt `paulhug/programme-sport-lab`.

Parent : `30bdfc55d40fe33cdcde9927e98948c202c1c377` (G52, PR #16). Code : `798355748ce96c6767d8c206bb0208beacf1fff9`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G52.

## Mission

Pendant une sortie, le guidage déjà tenu par `LiveGuidance` doit dire la prochaine instruction au moment utile, une fois, et se taire ensuite. Pas un second moteur. Pas une rue inventée. Pas un chemin de retour inventé.

## Produit

- `CourseCues` lit `LiveGuidance.Update`. `OutdoorUse.guidanceCues` ouvre la session.
- `hear` renvoie zéro ou une annonce : texte français, priorité, canaux écran / voix / motif haptique.
- Une approche, un « maintenant », une étape, un écart, un retour, une pause, une reprise et l'arrivée ont chacun une clé. La même clé n'est pas redite.
- Une position trop imprécise, ou trop loin du fil, ne dit pas « maintenant ».
- `stop` dit l'arrêt puis se tait. `restore` / `resume.json` ne rejoue pas les clés déjà dites.
- `Update.eta` et `Update.motion` restent ceux de G52. `CONTRACT_VERSION` reste 9.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/nav/CourseCues.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/privacy/PrivacyDefaults.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/nav/CourseCuesTest.kt`
- `docs/grok/G53-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026, 13:49 UTC.

| Classe | Résultat | XML |
| --- | --- | --- |
| `CourseCuesTest` | 9/9, 0 échec | `2026-10-18T13:49:39.155Z` |
| `GuidanceMotionTest` | 8/8, 0 échec | `2026-10-18T13:49:39.484Z` |
| `LiveGuidanceMotionTest` | 9/9, 0 échec | `2026-10-18T13:49:39.498Z` |
| `LiveGuidanceTest` | 14/14, 0 échec | `2026-10-18T13:49:39.972Z` |
| `PrivacyDefaultsTest` | 3/3, 0 échec | `2026-10-18T13:49:40.720Z` |

Polylignes et horloges synthétiques. Aucune réponse IGN ou BRouter. Aucune trace de terrain.

## Tests non exécutés

Suite complète du labo, Robolectric, instrumentation, émulateur, Galaxy, synthèse vocale, vibreur. Aucune de ces absences n'est une validation.

## Risques

Deux alertes sur le même fix : une seule part, l'autre attend la position suivante. Un pas plus long que la fenêtre des 30 m peut sauter « maintenant ». `accuracyM` null est traité comme utilisable. L'ancien `resume.json` sans clé `cues` ne répète pas les manœuvres déjà dépassées, mais la fenêtre encore devant peut être dite une fois.

## Prêt pour Work

Oui pour le raccord `docs/grok/G53-WORK.md`, sur cette branche seulement. Codex raccorde l'écran, la voix, les notifications et le retour haptique. Bloqué pour toute APK.
