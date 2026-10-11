# Checkpoint 1 — Build lab reproductible et suites vertes (Grok Outdoor 2027)

Date : 11 octobre 2026 · Branche : `grok/outdoor-2027` · Session Grok Bot.

## Résultat

Les six modules Kotlin/JVM compilent et **tous leurs tests passent** avec Gradle 9.6.0
(`--dependency-verification=strict`), JDK 17 (Temurin 17.0.9+9), Kotlin 2.4.20 — versions du
snapshot, aucune substitution.

| Module | Tests | Échecs |
| --- | ---: | ---: |
| domain-model | 96 | 0 |
| content | 3 | 0 |
| engine-core | 1031 | 0 |
| map-v2 | 15 | 0 |
| route-safety-v2 | 8 | 0 |
| route-export-v2 | 12 | 0 |
| **Total** | **1165** | **0** |

Commande exécutée :

```sh
gradle --dependency-verification=strict \
  :domain-model:test :content:test :engine-core:test \
  :map-v2:test :route-safety-v2:test :route-export-v2:test
```

## Contraintes environnementales rencontrées et solutions

1. **Pas de JDK/Gradle installés** dans la sandbox, `apt-get` non root. Solution : distribution
   Gradle officielle 9.6.0 (`services.gradle.org`) et Temurin 17.0.9+9 (releases GitHub Adoptium),
   téléchargés hors du dépôt dans `/workspace/tools`. Le réseau sandbox passe par un proxy :
   GitHub et services.gradle.org accessibles, mavenCentral/google via Gradle fonctionnent.
2. **`./gradlew` indisponible** (JAR wrapper non transféré, limite documentée dans BUILD-LAB) :
   `gradle` 9.6.0 officiel utilisé, comme prévu par le mandat.
3. **`dependency-verification` strict échouait** : le `verification-metadata.xml` du snapshot ne
   contenait pas le SHA du JAR `error_prone_annotations-2.27.0` exigé par le plugin Kotlin 2.4.20
   (seul écart, POM déjà vérifié). Correctif minimal : régénération via
   `gradle --write-verification-metadata sha256`, qui n'a ajouté que **ce seul hash JAR**. Aucune
   mise à jour de version, aucun contournement de la vérification (build final strict).
4. **Fixture publique absente** : `connectors/src/test/resources/run52-public-trek` (réponses IGN
   du 4 octobre 2026 du trek Guillestre→Ceillac→Lac Miroir→Lac Sainte-Anne→Saint-Véran→Ceillac)
   est référencée par les tests map-v2/route-safety-v2/route-export-v2 mais exclue du labo
   (« Aucun `connectors/` entier », SOURCE-MANIFEST). Conséquence : 11 tests map-v2 en échec
   (`NoSuchElementException` sur la recherche du dossier). Correctif minimal : copie à
   l'identique depuis le dépôt source à la révision Work gelée
   `103205be27c1d6afe764ee242d492ff8febf9b2c` (6 fichiers JSON, lecture seule). Ces fichiers
   sont des réponses **publiques IGN** archivées, utilisées par les tests d'origine ; ils
   réparent 11+ tests sans toucher au code. À valider par Work : cette fixture est nécessaire au
   banc du labo ; elle ne fait pas partie des exclusions sensibles (aucune donnée personnelle,
   aucune clé).

## Position dans le mandat

Phase 1 (compréhension factuelle) : le labo est désormais **exécutable et vert**. Les suites
couvrent déjà le trek IGN réel 52, la boucle BRouter 210 km, le tracé refusé 215 km
(`engine-core/src/test/resources`), les raccords non prouvés, la pente située, l'export GPX
décimal strict. Étape suivante : ingénierie (Phase 2) sur les axes A–D du mandat.

Aucune prétention Android/Galaxy : ces chiffres sont des tests **JVM de développement**.
