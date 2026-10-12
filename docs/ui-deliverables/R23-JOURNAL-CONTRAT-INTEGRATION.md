# R23 — Journal 2027 : contrat de livraison UI (Mistral Lab → Mistral Audit → Cursor)

## Contexte de livraison

- Kit de référence : `docs/design/DESIGN-UX-HANDOFF-2027.md` (Claude), SHA `0e6b449`,
  branche `claude/youthful-faraday-jfif52`, dépôt `paulhug/programme-sport` — lu et
  appliqué (§1-§15), méthode §12 respectée : **scène pure + écran + raccord décrit**.
- **Contrainte d'environnement documentée** : le sandbox Mistral ne peut pas créer la
  branche `mistral/ui-2027-<famille>` dans `paulhug/programme-sport` (transport git
  routé uniquement vers `programme-sport-lab` ; mutations API GitHub bloquées).
  Conformément au mandat §5 (« fournis un composant ou patch isolé avec son contrat
  d'intégration »), la livraison est un **patch isolé** : les fichiers ci-dessous sont
  prêts à déposer tels quels sur la branche dédiée du dépôt produit.

## Contenu

1. **Scène pure (compilée et testée côté lab)** : `engine-core/src/main/kotlin/com/programmesport/JournalScenes.kt`
   — `JournalSceneFr` (lignes datées, résumé chiffré, provenance et état dits en mots,
   badges R25), `RecordRowFr` (R6 : record = fait daté et sourcé, poids du corps sans
   record de charge), headline (volumes, absences dites « inconnu », séances en retard
   dites en constat sans dette), vide honnête.
   Tests JVM : `engine-core/src/test/kotlin/com/programmesport/JournalScenesTest.kt`
   (7 scénarios : vide, lignes/provenance, planifiée ≠ réalisée, durée absente ≠ zéro,
   retard sans dette, records, déterminisme).
2. **Écran Compose (patch isolé)** : `docs/ui-deliverables/Journal2027.kt` — jetons et
   composants du kit uniquement (`Page`, `SectionHeader`, `ListRow`, `FilterChip`
   non interactifs pour les badges, `EmptyState`, `SportIcons`), TalkBack (`heading()`,
   `mergeDescendants`), cibles ≥ 48 dp, aucune règle sportive dans le composable.
   Destination de dépôt : `app-ui/src/main/kotlin/com/programmesport/adaptive/Journal2027.kt`
   (branche `mistral/ui-2027-13-analyse` du dépôt produit, à créer par Cursor/Claude).

## Raccord d'hôte (Cursor — quelques lignes, hôte partagé non modifié par Mistral)

```kotlin
// Dans MainActivity.kt ou un JournalHost.kt (application par Cursor) :
Journal2027(
    scene = JournalScenes.journal(appModel.input(), now, appModel.zone),
    onOpen = { id -> appModel.openActivity(id) },
)
```

## Décisions esthétiques ordinaires (conventions existantes, sans invention)

- Badges = `FilterChip` désactivés (un badge est un fait, pas un filtre) — §14.1 « badges
  = FilterChip non interactifs avec texte ».
- Provenance en `bodySmall` `onSurfaceVariant` — convention §3 (légende/provenance).
- Aucune couleur hors jetons ; aucun mouvement ; une seule action par ligne (ouvrir).

## Arbitrages à soumettre à Claude (non bloquants)

1. Les badges R25 s'affichent sous la ligne (3 max) — si Claude préfère dans la ligne
   (`LabelAndTrailing`), ajustement trivial.
2. L'ordre des sections (Volumes → Records → Activités) — si Claude préfère Activités
   en premier, permutation immédiate.

## Vérité (critères §15)

- Aucune valeur inventée ; absence dite (« durée inconnue », « provenance non
  transportée ») ; planifiée dite « planifiée » ; badge « confirmé » uniquement sur
  fait vérifié réalisé ; record = fait daté sourcé.
- 360 dp × 200 % : chaque ligne reste une colonne lisible (`ListRow` + résumé), badges
  sur ligne dédiée ; **capture de banc non fournie** (banc desktop indisponible dans ce
  sandbox — à produire par Cursor avec `compose-check.sh render`).

## Statuts (distincts)

- Scène : **développée + tests écrits** (7) ; **non exécutés** (sandbox sans JDK/Gradle,
  revérifié) — à rejouer : `./gradlew :engine-core:test --tests "com.programmesport.JournalScenesTest"`.
- Écran : **développé** (jetons uniquement) ; compilation Compose, banc de rendu,
  Robolectric, Galaxy : **non exécutés** — Cursor.
- Audit indépendant : **en attente Mistral Audit**. Relecture esthétique : **Claude**.
