# Programme Sport Lab — Ingénierie parallèle 2027

**Laboratoire privé et NON intégré au produit.** Ce dépôt permet à Mistral et Grok de développer deux grands programmes complets sur des branches distinctes, avec vrais modules Kotlin et tests recopiés depuis des commits sources identifiés.

- **Direction générale** : [docs/DIRECTION-PROGRAMME-2027.md](docs/DIRECTION-PROGRAMME-2027.md)
- **Mistral (SPORT)** : [mandates/MANDAT-MISTRAL-SPORT-2027.md](mandates/MANDAT-MISTRAL-SPORT-2027.md), branche `mistral/sport-2027`.
- **Grok Bot (OUTDOOR)** : [mandates/MANDAT-GROK-OUTDOOR-2027.md](mandates/MANDAT-GROK-OUTDOOR-2027.md), branche `grok/outdoor-2027`.
- **Installation/permissions** : [docs/DEPLOIEMENT-LABORATOIRE-2027.md](docs/DEPLOIEMENT-LABORATOIRE-2027.md).
- **Provenance du code** : [SOURCE-MANIFEST.md](SOURCE-MANIFEST.md).

La branche `main` du lab est une référence commune. Les deux agents publient sur leurs branches puis proposent des PR. Le dépôt produit `paulhug/programme-sport`, les branches Work/Claude, les secrets et les données personnelles ne sont pas modifiés par ce laboratoire. **Aucun code produit ne doit être transféré automatiquement à l'application.**

**Vérification** : Gradle/JVM sur les modules pure Kotlin présents dans ce snapshot. Les tests du produit complet et les validations Android/Galaxy restent à Work. Ce dépôt n'embarque aucune signature, APK ou configuration de santé personnelle.
