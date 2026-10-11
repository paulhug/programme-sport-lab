# SOURCE-MANIFEST — Programme Sport Lab (snapshot vérifié)

**Gel de référence : 11 octobre 2026.** Les modules ci-dessous sont de véritables copies octet-à-octet du code Git (hors métadonnées de dépôt) de `paulhug/programme-sport` à la révision immuable Work `103205be27c1d6afe764ee242d492ff8febf9b2c`. Leur **SHA de tree Git** a été comparé directement entre le dépôt d'origine et `paulhug/programme-sport-lab` ; les six modules concordent. Les contrats Claude portent une **autre révision**, voir plus bas.

## Six modules source copiés exactement

| Module lab (même chemin d'origine) | Tree SHA Git source et lab | Fichiers versionnés |
| --- | --- | ---: |
| `domain-model/` | `2f96e1c12443855e668fb9f8101fe83a051afb52` | 59 |
| `engine-core/` | `38fb260753433306f066caf65589ef884ed863dc` | 231 |
| `content/` | `e9c83f9e506085af835e115f51b7a9a64db7d841` | 13 |
| `map-v2/` | `c53ca7fab657347edbdb419f7be017f91f919172` | 14 |
| `route-safety-v2/` | `fcc260394ee082988d324453651b8a2d74a7a87a` | 9 |
| `route-export-v2/` | `3ff443cf632ccd50ed6b5c9bf686da1ab2b82a3e` | 8 |

**Total : 334 fichiers de code, tests, ressources et verrous de ces modules**, sans aucun écart SHA à la publication du manifeste. `engine-core` comprend **l'ensemble** de ses 231 fichiers source/test/fixtures d'origine, et non plus seulement une sélection. Le `base-fr.json` fait partie des ressources static du catalogue, pas d'un journal personnel.

**Liens source :** `https://github.com/paulhug/programme-sport/tree/103205be27c1d6afe764ee242d492ff8febf9b2c`.

## Références et contrats

- `docs/source/PROJECT-LAWS.md`, `docs/source/BOUNDARIES-2027.md` : copies de la révision Work `103205be27c1d6afe764ee242d492ff8febf9b2c`, pour préserver ses garanties et frontières.
- `docs/contracts/{PROGRAMS-2027,PROGRESS-2027,TRAINING-2027,OUTDOOR-2027,ROUTE-SAFETY-V2,ROUTE-EXPORT-V2,MAP-V2,CLAUDE-WORK-RELAYS}.md` : **copies de documents Claude** à la révision immuable `f1383467e0d15f4c62f47585697d559d1f40337b` (plus récente que celle citée dans les mandats initiaux). Ces copies sont des **contrats à lire**, pas une autorisation pour Mistral/Grok de modifier la branche Claude ou de redéfinir l'Experience.
- `docs/source/platform/{RouteController.kt,RouteService.kt,OsmTopologyEvidence.kt}` : copies textuelles de Work `103205be27c1d6afe764ee242d492ff8febf9b2c`. **Références uniquement**, non incluses dans les six modules du build lab ; leurs dépendances Android/platform ne sont pas importées.
- `docs/evidence/assistant-benchmark/` : 11 fichiers de ressources de tests existants de Work ; copiés pour préserver les chemins de fixtures du `engine-core`. Ce sont des témoins de tests enregistrés, pas des conversations personnelles.

## Racine et limites de compilation

La racine `build.gradle.kts` et `settings.gradle.kts` du laboratoire sont **adaptées** pour assembler uniquement les six modules Kotlin/JVM ci-dessus. Elles ne sont pas copiées telles quelles du produit Android. `gradle.properties`, les **Gradle lockfiles des modules**, `gradle/verification-metadata.xml` et `gradle/wrapper/gradle-wrapper.properties` proviennent du snapshot Work indiqué. Versions préservées : Kotlin `2.4.20`, cible JDK 17, Gradle `9.6.0`.

**Limite vérifiée :** le binaire `gradle-wrapper.jar` est absent du laboratoire (le connecteur GitHub n'a pas pu transférer ce fichier binaire). Utiliser un exécutable Gradle 9.6.0 téléchargé depuis la distribution officielle avec validation d'empreinte ; voir `docs/BUILD-LAB.md`.

**IMPORTANT : aucun test Gradle du laboratoire n'a encore été exécuté avec succès dans cette session.** La comparaison SHA prouve l'intégrité du transfert, **pas** que Gradle s'installe ni que les tests passent dans les nouveaux environnements Mistral/Grok. Le premier jalon de ces agents est d'obtenir un build local reproductible ou de documenter exactement le blocage et le correctif minimal non destructif.

## Exclusions volontaires

- Aucun `app-ui/`, `data-local/` ou `connectors/` entier ; aucun SDK Samsung binaire, aucune archive de santé, aucun contenu de l'appareil personnel.
- Aucun `*.jks`, `*.keystore`, token, PAT, `.env` secret, APK ou historique Git du dépôt source.
- Aucune prétention que des modules purs valident MapLibre natif, GNSS physique, SQLCipher/Keystore Android, inférence Gemma ou compatibilité des montres.
- Les mandats sont **en lecture de gouvernance**, et les futures modifications agentiques des sources restent candidates jusqu'à revue de Work (ou arbitrage Claude pour l'Experience).

## Méthode de retour vers le produit

Un livrable lab doit fournir : branche/PR, snapshot `SOURCE-MANIFEST` utilisé, diff du module original, tests prouvés, cas limites, exactitude des sources, permissions/risques, documentation concise. Work compare les fichiers modifiés à sa dernière branche Work (qui peut avancer) et porte **seulement** les éléments compatibles ; ne jamais fusionner automatiquement le dépôt lab dans le dépôt produit. Aucun `push --force`.

### Coordination

- Direction / suivi : `https://github.com/paulhug/programme-sport/issues/3`.
- Mistral SPORT : `https://github.com/paulhug/programme-sport/issues/4`.
- Grok OUTDOOR : `https://github.com/paulhug/programme-sport/issues/5`.

Les sources sont **une photographie** : si Claude ou Work avancent, leurs derniers HEAD doivent être relus avant portage ; leur existence ne modifie pas rétroactivement les SHA de ce manifeste.
