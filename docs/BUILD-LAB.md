# Compilation du laboratoire — Kotlin/JVM

Modules pure Kotlin du dépôt Work, versions et verrous Gradle d'origine, sans application Android.
**Aucune compilation n'est encore déclarée exécutée par l'agent de coordination.**

Installer **Gradle 9.6.0** et JDK 17 (distribution Gradle officielle dont le SHA-256 attendu figure dans `gradle/wrapper/gradle-wrapper.properties`), puis à la racine :

```sh
gradle --dependency-verification=strict :domain-model:test :content:test :engine-core:test :map-v2:test :route-safety-v2:test :route-export-v2:test
```

Les suites peuvent dépendre de fixtures source absentes du labo ; ne déclarer réussi que ce qui a été réellement exécuté. Pour tester sans toutes les suites, utiliser `gradle :engine-core:test --tests '*RunningProgramsTest'` ou `gradle :route-safety-v2:test` avec les fixtures nécessaires.

**Limite connue :** le JAR binaire du wrapper du dépôt original n'a pas été transféré par le connecteur GitHub. `./gradlew` n'est donc pas encore disponible ; utiliser un `gradle` 9.6 vérifié. Les versions de plugin `2.4.20` sont celles du dépôt source, aucune substitution silencieuse.
