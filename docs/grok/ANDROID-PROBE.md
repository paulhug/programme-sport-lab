# Validation Android des moteurs Outdoor — `outdoor-android-probe` (chantier 8)

## Niveaux de preuve atteints (honnêtes)

| Niveau | Statut | Preuve |
|---|---|---|
| 1 JVM | ✅ | suite complète `gradle test` (JDK 17) verte |
| 2 Compilation Android | ✅ | `assembleDebugAndroidTest` + `assembleRelease` : moteurs réels dexés (D8) dans l'APK de **test** `com.programmesport.outdoorprobe.test`, compileSdk 37, minSdk 34, aucune permission ajoutée par le module (seule `REORDER_TASKS`, apportée par androidx.test, dans l'APK de test) |
| 3 Robolectric | ✅ | 11 tests × SDK 34 et 36 = 22 exécutions vertes (JDK 21) ; sous JDK 17 seul SDK 34 tourne (dit dans la sortie) — XML dans `docs/grok/evidence/android-probe/` |
| 4 Émulateur instrumenté | ❌ **non exécuté** | KVM présent mais la création du vCPU fait **planter le noyau hôte** (`kernel BUG at arch/x86/kvm/x86.c:702`, KVM imbriqué de la machine de travail) ; émulateur resté `offline`. Preuve : `evidence/android-probe/emulator-kvm-failure-dmesg.txt`. Accès KVM temporaire rendu, émulateur arrêté. Les tests instrumentés sont **compilés, pas exécutés**. |
| 5 Appareil physique | ❌ | aucun appareil |
| 6 Galaxy du propriétaire | ❌ | hors de portée |
| 7 Intégré produit | ❌ | Work |

Candidat CI : `docs/grok/ci/android-emulator-probe.yml.candidate` — **inactif** (hors `.github/workflows`). Dépôt privé, aucune
workflow sur `main` (un `workflow_dispatch` n'est déclenchable que depuis la branche par défaut), facturation non vérifiable
(portée `user` absente du jeton, non demandée) → rien déclenché, `main` non modifiée.

## Versions

| Élément | Référence produit | Probe |
|---|---|---|
| AGP | 9.4.0 | **9.4.0** (Kotlin intégré d'AGP 9) |
| Kotlin | 2.4.20 | **2.4.20** (KGP racine) |
| compileSdk / minSdk | 37 / 34 | **37 / 34** (platform `android-37.0`, build-tools 37.0.0) |
| Gradle | — | 9.6.0 |
| Robolectric | — | 4.17 (SDK 37 non pris en charge → `robolectric.properties` sdk=34,36 ; SDK 36 exige Java 21) |
| androidx.test | — | runner/core 1.7.0, ext-junit 1.3.0 |
| Émulateur tenté | — | emulator 37.2.12, image `system-images;android-34;default;x86_64` (AOSP, sans Google APIs) |

Dépendances : uniquement AGP, Robolectric, androidx.test (tests). Aucun SDK Samsung, aucune clé produit (APK de test signé par la
clé debug générée localement par AGP, jamais versionnée), aucune application utilisateur (module **bibliothèque**).
`verification-metadata.xml` et verrous régénérés (`--write-verification-metadata sha256 --write-locks`), puis build en `strict`.

## Ce que testent les mêmes sources (Robolectric ⇄ instrumentation : `src/sharedTest/kotlin`)

- `AndroidGpxFiles` (adaptateur candidat Work) : lecture **via `ContentResolver`** bornée en flux (arrêt au plafond, jamais de
  chargement intégral), `Refused` (contenu) ≠ `IoFailure` (fichier absent, révoqué, flux coupé, toujours fermé) ; export **atomique**
  (`.part` + renommage, `fsync`).
- Aller-retour fichiers Android : nom CJK/grec/arabe/`<&>`, 2 tronçons, waypoint, géométrie (`geometryKey`) identique.
- Hostiles : DTD/entité externe, tronqué, NaN, vide, Latin-1, 5 Mo, absent.
- Heures reçues (+13:00 → UTC), 20 000 points, pipeline run52 et vélo 210 km, corridor hors ligne, comparaison, 6 000 voies,
  Tongariro `bicycle=no`, Taveuni ±180°.
- `CancellablePipeline` : annulation entre étapes, résultat **périmé jamais publié**, 30 exécutions successives sans croissance du tas.
- `RouteHostContractTest` : **contrat** pour l'hôte de Work (interface `RouteComputationHost` + implémentation de référence). Ce
  n'est **pas** une validation de RouteController.

## Mesures — Robolectric/JVM hôte (ce ne sont PAS des mesures Android)

| Opération | SDK 34 simulé | SDK 36 simulé |
|---|---|---|
| import GPX 20 000 pts via ContentResolver | 98 ms | 63 ms |
| profil + pentes 20 000 pts | 54 ms | 58 ms |
| ElevationQuality 20 000 pts | 14 ms | 13 ms |
| OutdoorPipeline run52 | 46 ms | 30 ms |
| OutdoorPipeline vélo 210 km | 428 ms | 373 ms |
| OfflineCorridor 210 km | 28 ms | 33 ms |
| IgnOsmMatcher 300 × 6 000 | 895 ms | 1 023 ms |
| tas avant/après 30 pipelines | 108,1 → 107,6 Mo | 108,6 → 108,1 Mo |

Les mêmes tests journalisent `PROBE-PERF [Android … API … modèle]` (tag logcat `OutdoorProbe`) quand ils tournent sur appareil.

## Constats du chantier 8

1. **Corrigé (doc, nous)** : nos documents disaient que `GpxImport` rend une trace « marche » ; c'est `RUN` (défaut du modèle).
   Conséquence pour Work : un GPX de randonnée importé est minuté/évalué comme une course tant que le mode n'est pas choisi.
2. **Constat (route-export-v2)** : l'altitude exportée est arrondie à 0,1 m (`decimal(it, 1)`), non écrit dans
   ROUTE-EXPORT-V2.md ; écart ≤ 5 cm prouvé, géométrie inchangée. `OutdoorPipeline.exportRoundTripStable` compare la trace
   *importée* à sa réexportation : il prouve l'idempotence, pas la conservation des décimales de la source.
3. **Défaut trouvé et corrigé (nous, nouveau code)** : la première version de `CancellablePipeline` comparait l'empreinte de la
   trace importée à celle de la demande → tout résultat « périmé ». Désormais jeton capturé à la soumission.
4. Robolectric 4.17 : SDK 37 non pris en charge ; SDK 36 exige Java 21 et `--add-exports java.base/jdk.internal.access`.

## Reste pour Work (Android produit)

Exécution instrumentée (niveau 4) via le candidat CI ou un poste avec KVM ; appareil réel et Galaxy ; vrai sélecteur SAF
(`ACTION_OPEN_DOCUMENT`) et fournisseurs distants (Drive) ; mort de processus et restauration d'état ; `onTrimMemory` ;
changement de configuration avec le vrai ViewModel ; passer `RouteHostContractTest` avec l'adaptateur RouteController ;
MapLibre (tuiles hors ligne, limites) ; GPS réel ; Baseline Profile / R8 sur l'APK produit.
