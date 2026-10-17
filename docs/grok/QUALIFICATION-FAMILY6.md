# Préqualification adversariale famille 6 (Grok, 11/10/2026, 21:52–22:50 Paris)

**HEAD qualifiée :** voir la ligne « HEAD finale » du HANDOFF (G15). Départ `64aaee4`. Correctifs dans `ceab95a`. Le dossier est dans le commit suivant.
**Périmètre :** moteur JVM et sonde Robolectric uniquement. **Aucun test physique, GPS réel, rendu MapLibre ni Galaxy n'a été exécuté.** Les défauts vie privée v6 restent des propositions non approuvées.

## 1. Défauts trouvés et corrigés (reproduction, cause, correctif, régression)
| ID | Origine | Symptôme reproduit sur 64aaee4 | Cause | Correctif | Régression |
|---|---|---|---|---|---|
| GEO-STORE-04 | **Work** (PR #3, 21:59) | `.part` / `manifest.json.tmp` préexistants en lien symbolique : témoin hors magasin écrasé, résultat `Installed` | `File.outputStream()` suit les liens | `SafeFiles` : suppression de l'entrée puis `CREATE_NEW` + `NOFOLLOW_LINKS` + `force` + renommage atomique ; manifeste-lien ignoré (erreur typée) | `qualif/TemporaryFilesQualifTest` (6 tests, 4 rouges avant) : index, cartes, reprise, heures reçues |
| D-STORE-04 | Grok, campagne C | 8 instances sur un même dossier : `NoSuchFileException` sur `manifest.json.tmp`, installations perdues | `@Synchronized` par instance ; lecture-modification-écriture du manifeste non verrouillée | `StoreLock` : verrou JVM par chemin canonique + verrou de fichier `root/.lock` (entre processus) | `StoreConcurrencyQualifTest` (3, rouges avant) ; `ArchiveAndLockQualifTest` : vrai second processus qui tient le verrou ⇒ installation bloquée ≥ 2 s |
| GEO-S-01 | **Work S** (PR #3, 11/10 23:32 UTC, run 38183781673) | Symptôme reproduit sur `0a588e9` (17/10) : `root/.lock` lien symbolique vers une cible absente d'une autre racine ⇒ installation réussie et fichier extérieur créé, sur les 3 magasins (index, cartes, activités) | `StoreLock.acquire()` ouvrait `RandomAccessFile(..., "rw")`, qui suit les liens et crée la cible | `StoreLock.openNoFollow` : `FileChannel.open(CREATE, READ, WRITE, NOFOLLOW_LINKS)` (refus atomique `O_NOFOLLOW`), refus des liens et des entrées non ordinaires, fichier jamais supprimé ni recréé (inode stable) | `qualif/StoreLockLinkQualifTest` (5 tests, 4 rouges avant : lien vers cible absente ×3 magasins, lien vers témoin existant ; inode stable) ; `ArchiveAndLockQualifTest` (vrai second processus) reste vert |
| D-NAV-01 | Grok, campagne A | Raccourci de 2 km puis reprise sur le tracé : `OFF_ROUTE` pour toujours, progression figée à 999 m | Fenêtre de continuité seule ; aucun ré-accrochage | Ré-accrochage après 3 positions cohérentes sur la géométrie, alerte `REJOINED` ; le raccourci n'entre pas dans `movingM` | `NavRejoinQualifTest` + contre-épreuves (saut isolé, positions éparses : jamais de ré-accrochage) |
| D-NAV-02 | Grok, campagne A | Demi-tour réel de 600 m sur le tracé : état `OFF_ROUTE`, `alongM` bloqué à 2000, restant faux | `along = max(np, prev)` | `alongM` = position vraie ; à distance égale (aller-retour, croisement), préférence au sens du parcours | idem ; l'aller-retour existant reste vert |
| D-PRIV-01 | Grok, campagne E | `Fix.toString()` contenait lat/lon (risque de journalisation) | `data class` par défaut | `toString` masqué | `NavRejoinQualifTest` |

Les sondes ayant révélé D-NAV-01/02 et D-PRIV-01 ont été exécutées sur `64aaee4` : `OFF_ROUTE along=999`, `OFF_ROUTE along=2000 remaining=3000`, `Fix(lat=44.123456, lon=6.654321, …)`.

## 2. Matrice de couverture des campagnes
| Campagne | Exécuté (preuves) | Résultat |
|---|---|---|
| A itinéraires complexes | raccourci, demi-tour, aller-retour, circuit 3 tours, boucle « revenir/continuer », 253 km/36 275 positions, zigzag de 30 000 points | 2 défauts corrigés |
| B GPX/corruption | fuzz 300 cas (graine 2026) : troncature, coordonnée 999, `<<` injecté, point dupliqué, altitude retirée → `GpxSalvage` ; aucun point inventé (ensemble ⊆ original au µ°), pertes toujours expliquées, réexport puis réimport fidèle (177 récupérés, 1 irrécupérable, le reste intact) | 0 défaut |
| C stockage | liens symboliques sur tous les temporaires, manifeste-lien, 8 instances concurrentes × 5 tours × 2 magasins, installation/retour arrière concurrents, verrou entre processus ; GEO-STORE-01..03 déjà prouvés (`GeoStoreRedTest`) | 2 défauts corrigés |
| D géographie/calculs | 8 géométries limites × 5 composants (points identiques, 5 m, 84,9° N, 84,9° S à ±180°, aller-retour immédiat, tronçon d'un point, 30 000 points) : aucune exception, aucun NaN ou infini | 0 défaut |
| E vie privée | grep `println`/`Log`/`printStackTrace` (aucun) ; interpolations de coordonnées seulement dans le contenu GPX et les clés hachées ; refus, révocation et absence de session déjà couverts (`PrivacyDefaultsTest`) | 1 défaut corrigé |
| F carte/guidage | scénario bout en bout run52 (§3), surcouche sans NaN, style validé (`MapStyleTest`), hystérésis | 0 défaut ; 4 mutants survivants tués par de nouveaux tests |

## 3. Scénarios bout en bout (`EndToEndQualifTest`, trek public run52, altitudes RGE ALTI)
1. Export GPX → réimport : mêmes tronçons et points (< 1e-6°), altitude arrondie au décimètre, mêmes étapes, **même `geometryKey`**. Guidage simulé sur le réimport, interrompu à mi-parcours, instantané persisté (`ResumeSnapshotStore`), reprise sur l'original, `FINISHED`, chaque étape signalée une seule fois au total, instantané purgé à l'arrivée.
2. GPX abîmé → récupération → pertes affichées → réexport → rien d'inventé : fuzz ci-dessus.

## 4. Tests de mutation (mutants manuels ciblés, `/tmp/mut.sh` décrit en §8)
- **Tués d'emblée (17) :** ré-accrochage, ETA, arrivée, étapes, précision, clé de reprise, sens du parcours, recherche de tuile, zone de données, licence ODbL, verrou JVM, origine GPX, horloge future, absence de session, arrière-plan.
- **Survivants puis tués par de nouveaux tests (7) :** nombre et durée d'entrée hors itinéraire, seuil de sortie, conseil de retour, identifiants non croissants, bombe de décompression, verrou de fichier entre processus.
- **Survivants jugés équivalents (3, justifiés) :**
  - `floorMod` contre borne à lon = 180,0 exactement : point frontière, deux tuiles adjacentes acceptables.
  - Contrôle de confinement `TilePackStore.safeDelete` : redondant avec la regex du nom et le refus des liens.
  - `old != f` au retour arrière : versions strictement croissantes, cas impossible.

## 5. Exécuté / non exécuté
- **Exécuté :** suites complètes fraîches.
  - JVM : 1457 tests, 0 échec.
  - Robolectric : 48 tests, 0 échec.
  - Instrumentés : **compilés seulement**.
- **Non exécuté :**
  - GPS réel, révocation de permission par l'OS, rendu MapLibre, mémoire et énergie sur appareil, Galaxy.
  - Verrou de fichier sur le système de fichiers Android (sémantique `FileChannel.lock` documentée, non mesurée).
  - pitest : non installé ; remplacé par les mutants manuels.

## 6. Performances mesurées (box 8 cœurs, JVM 17, aucun appareil)
- Guidage, 253 km, 36 275 positions : construction 27 ms, 11,0 µs par position. Les ré-accrochages ne changent pas l'ordre de grandeur.
- Fuzz de récupération GPX, 300 cas : 1,5 s.
- 8 installations concurrentes : 0,05 à 0,2 s.
- Mesures antérieures inchangées : STUDY-OFFLINE-TILES, CLOSURE-MATRIX.

## 7. Limites connues et risques résiduels
- Ré-accrochage : il faut 3 positions cohérentes, soit environ 9 s à 3 s d'intervalle. Sur un tracé qui se superpose à lui-même, le passage retenu est le plus proche de la dernière position connue ; si deux passages sont à égale distance, l'ambiguïté reste.
- `alongM` peut reculer de quelques mètres sous l'effet du bruit GPS : l'interface doit lisser l'affichage si elle le souhaite.
- La durée de vie de 7 jours de l'instantané court depuis la DERNIÈRE sauvegarde.
- `GeoPoint` (modèle produit, hors de notre périmètre) imprime toujours ses coordonnées dans `toString` : Work ne doit pas journaliser de `GeoPoint`.
- Le verrou de fichier dépend du système de fichiers. Sur Android (stockage interne de l'application), il est attendu fonctionnel mais n'a pas été mesuré.

## 8. Scénarios Android prioritaires pour Work (rien n'a été exécuté par Grok)
| P | Scénario | Préconditions | Étapes | Attendu | Symptômes d'échec |
|---|---|---|---|---|---|
| 1 | Raccourci puis reprise | itinéraire ≥ 5 km, guidage lancé | couper un virage de plus de 300 m, revenir sur le tracé | `OFF_ROUTE` puis `REJOINED` en ≤ 15 s, restant recalculé | reste hors itinéraire, progression figée |
| 2 | Demi-tour sur le tracé | idem | rebrousser chemin 500 m | aucune alerte hors itinéraire, restant qui augmente | alerte erronée |
| 3 | Révocation de la permission en cours de session | guidage actif | retirer la localisation dans les Réglages | `LocationPolicy` ⇒ arrêt des positions, carte et itinéraires utilisables | plantage, collecte en arrière-plan |
| 4 | Interruption puis reprise | guidage à mi-parcours | tuer l'application, la relancer en moins de 7 jours | reprise au même point, étapes non répétées | redémarrage à 0, étapes en double |
| 5 | Installation de pack concurrente | deux composants (activité et service) | installer 2 packs en même temps | les 2 présents dans le manifeste | pack perdu, exception |
| 6 | Pack de cartes et rendu | pack Monaco installé | ouvrir la carte hors ligne avec `outdoor-style.json` | sentiers, voies cyclables, attribution OSM | couches vides, police manquante |
| 7 | Journaux | guidage de 10 min | examiner logcat | aucune coordonnée | lat/lon visibles |

## 9. Reproduction
```
export JAVA_HOME=~/tools/jdk17; gradle --dependency-verification=strict :osm-topology-lab:test --tests '*qualif*' -i
# mutant manuel : /tmp/mut.sh <fichier> '<texte original>' '<texte muté>' '--tests <filtre>'  (copie, remplace, lance les tests, restaure)
```
Fichiers : `osm-topology-lab/src/test/kotlin/com/programmesport/qualif/*` (7 classes).

## 10. Extension Android (12/10/2026, 00:00–00:45 Paris) : émulateur LOGICIEL, sans KVM
- **Environnement.**
  - Noyau hôte 6.12.94+, le même que lors du plantage KVM précédent : KVM n'a donc pas été retenté. `/dev/kvm` est inaccessible à notre utilisateur.
  - Émulateur 37.2.12 lancé avec `-accel off` (TCG, preuve dans `accel-off-proof.txt`) sur l'AVD `probe34` : image `system-images/android-34/default/x86_64`, Android 14, API 34, userdebug, 3 Go de RAM, 6 cœurs.
  - Hôte : 8 vCPU Xeon, 15 Go de RAM.
  - Démarrage complet en moins de 14 min ; aucune erreur noyau pendant l'essai.
  - Toujours viser `ANDROID_SERIAL=emulator-5554` : le serveur adb est partagé, et `emulator-5560` (`pilot34`, KVM) appartient à un autre agent et n'a jamais été touché.
- **Instrumentés EXÉCUTÉS** (`am instrument`, sous-ensemble famille 6, preuves dans `evidence/android-emulator/`) : 5 lancés, 4 verts, 1 rouge.
  - Verts : `GuidanceProbeTest`, `TilePackProbeTest` (PMTiles Monaco), `RobustTracksProbeTest`, `permission_refusee_moteur_utilisable_sans_position`.
  - Ce dernier a été lancé une 2ᵉ fois après `pm revoke` des localisations fine et approximative : vert, avec le guidage sans position et l'import GPX fonctionnels.
  - **Rouge : `guidage_par_LocationManager_…`.** Les positions injectées par un fournisseur de test (`addTestProvider` + `setTestProviderLocation`, `appops mock_location allow`) n'ont été reçues ni par le `LocationListener` (rien en 20 s par position au 1er essai) ni par `getLastKnownLocation` : 0 reçue. Pourtant, `dumpsys location` montre bien la dernière position fictive du côté du système.
  - **Cause non établie.** Hypothèse : restrictions de localisation pour un processus d'instrumentation sans service de premier plan. Cela rejoint la décision v8, mais ce n'est pas prouvé.
  - Le moteur n'est pas en cause : il n'a reçu aucune position.
- **Mesures sur TCG** (environ 10 à 100 fois plus lent qu'un appareil, indicatif seulement) :

  | Opération | Durée |
  |---|---|
  | `startGuidance` run52 | 4,9 s |
  | 310 positions | 33,8 s |
  | installation PMTiles Monaco | 1,4 s |
  | `salvageGpx` | 32 s |
  | `alignTrack` | 131 s |

  Tas Java ≤ 3,7 Mo.
- **`adb emu geo fix`** : 3 points le long de run52 acceptés (`OK`). Aucune lecture applicative de ces points n'a été prouvée.
- **Suite instrumentée complète du module** : lancée vers 22:50 avec `connectedDebugAndroidTest`, interrompue après 2 tests terminés. Trop lente en TCG : 10 min pour le pipeline 210 km, plus de 25 min pour « milliers de voies ». **Non terminée.**
- **NON FAIT :**
  - profil de type Galaxy S25+ (1440x3120, ~500 dpi) ;
  - rotation, arrière-plan, mémoire basse, arrêt forcé pendant une session ;
  - rendu MapLibre (aucune dépendance MapLibre ajoutée) ;
  - service de premier plan ;
  - tout appareil physique, One UI ou Samsung.
- **GitHub Actions** : dépôt privé, quota non vérifiable (l'API de facturation exige le scope `user`), donc **rien n'a été déclenché**. Le candidat `docs/grok/ci/android-emulator-probe.yml.candidate` reste prêt.
- **Reprise** : faire recevoir les positions par une activité ou un service de premier plan dans l'APK de test (ou par `geo fix` avec le fournisseur `gps`), puis relancer `EmulatorLocationCampaignTest` ; lancer ensuite la suite complète classe par classe, avec des délais de plusieurs heures.
