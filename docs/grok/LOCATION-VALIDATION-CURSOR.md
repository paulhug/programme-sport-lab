# Localisation — protocole pour Cursor

12 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Ce document ne valide aucune navigation réelle.

## Ce que la campagne du 12 octobre a montré

Preuves : `docs/grok/evidence/android-emulator/logcat-OutdoorProbe-TestRunner-20261012.txt` et `QUALIFICATION-FAMILY6.md` §10.

| Fait | Lecture |
| --- | --- |
| Permission fine accordée | le test a passé `checkSelfPermission` avant la boucle. Ce n'est pas un refus de permission |
| `dumpsys location` voyait la position du fournisseur de test | le fournisseur a accepté `setTestProviderLocation` |
| `LocationListener` : 0 livraison. `getLastKnownLocation` : 0 | l'application n'a rien reçu |
| Le moteur a reçu 0 position | `GuidanceProbeTest`, le même jour, a alimenté le moteur avec des positions synthétiques et a fini vert. Le moteur n'est pas la cause du rouge |
| Aucune activité, aucun service de premier plan | le manifeste de test n'avait que les deux permissions de localisation. Le test se déclarait au premier plan (`appInForeground = true`) sans l'être |
| `adb emu geo fix` a répondu OK | aucune lecture applicative de ces points n'a été prouvée |

Cause retenue : le processus d'instrumentation n'était pas au premier plan et ne tenait pas le service exigé par `LocationPolicy` dès que l'écran n'est pas au premier plan. Ce n'est pas un défaut du moteur de guidage. Ce n'est pas un GPS physique.

Le cycle 5 de Mistral Audit laisse ce rouge ouvert et demande un rejeu avec service de premier plan. GEO-S-01 et MA4-01 sont clos sur `50c70cfc`. Ce n'est pas ce lot.

## Trois niveaux, à ne pas confondre

| Niveau | Ce que c'est | Ce que ça ne prouve pas |
| --- | --- | --- |
| JVM | `LocationIntakeTest`, `OutdoorProgressTest`. Positions fabriquées en mémoire | ni Android, ni un capteur |
| Instrumentation | `EmulatorLocationCampaignTest` sur un émulateur ou un appareil. Fournisseur de test ou `geo fix`. La sonde démarre `ProbeLocationService`, APK de test seulement | pas un ciel GNSS, pas un Galaxy |
| Terrain | une personne dehors, session volontaire, service de premier plan visible, permission accordée dans les réglages | rien d'autre que l'appareil et le lieu de la sortie |

Aucun de ces niveaux n'est Validé Galaxy.

## Rejeu instrumenté

Dépôt `paulhug/programme-sport-lab`, branche `grok/outdoor-finalisation-2027`. Module `outdoor-android-probe`. Pas d'APK produit.

```text
adb shell appops set com.programmesport.outdoorprobe.test android:mock_location allow
adb shell pm grant com.programmesport.outdoorprobe.test android.permission.ACCESS_FINE_LOCATION
adb shell pm grant com.programmesport.outdoorprobe.test android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant com.programmesport.outdoorprobe.test android.permission.POST_NOTIFICATIONS
```

Puis la classe `com.programmesport.probe.EmulatorLocationCampaignTest` seulement. Viser un seul appareil. Ne pas toucher un émulateur qui n'est pas celui de la sonde.

Lecture du résultat :

- Le message commence par « Plateforme » et parle du service : `startForegroundService` a été refusé, ou `startForeground` n'a pas été atteint en 5 s. Le moteur n'a pas tourné.
- `reçues=0` et le message « Plateforme : 0 position acceptée » : le service a démarré, Android n'a pas livré de position acceptée. Noter `dumpsys location`, `absentes` et `refusées`. Ne pas écrire que le guidage a échoué.
- `reçues>0` puis une assertion d'alerte : là seulement, le moteur a été alimenté par des positions **simulées**.
- Permission révoquée : `pm revoke` des deux localisations, puis `permission_refusee_moteur_utilisable_sans_position`. Déjà vert le 12 octobre. À refaire après ce correctif de sonde, pas à tenir pour acquis.

`FOREGROUND_SERVICE` et `FOREGROUND_SERVICE_LOCATION` sont déclarés dans le manifeste de **test**. Ils ne sont pas ajoutés à l'application.

## Terrain

À faire par Cursor, sur un appareil, hors émulateur.

1. Session lancée par la personne. `LocationPolicy.Session` n'est pas `NONE`.
2. Notification du service de premier plan visible. Type `location`.
3. Permission précise accordée. Si elle est approximative, `LocationIntake` répond `UNCERTAIN` : distance possible, pas une progression.
4. Révoquer la permission en cours de sortie : plus aucune position affichée (`PERMISSION_REVOKED`).
5. Rester immobile au-delà de la fraîcheur (30 s d'horloge monotone) : `STALE`, pas une position vivante.
6. Couper la localisation du téléphone : `ABSENT`. La carte, l'import GPX et le guidage sans position restent utilisables.
7. Mettre l'application en arrière-plan : le service continue seulement pendant la session, et s'arrête à la fin.
8. Noter le modèle, la version Android, le lieu approximatif sans coller de latitude dans le journal, et l'heure. Une seule sortie ne fait pas une validation.

## Mistral

Branche Mistral non modifiée. L'Outdoor ne lui envoie pas de position.

- `FamilyLink` associe une sortie à une séance par jour et par type (pied, vélo, autre). Un GPS absent ne crée pas une séance.
- `docs/grok/GEO-CONTRACT-MISTRAL.md` : distances mesurées, D+ null, transitions sans durée. Rien de tout cela n'est une charge d'entraînement.
- Une position `UNCERTAIN`, `STALE` ou `ABSENT` ne doit pas devenir une allure ni une distance parcourue côté sport.

## Non exécuté ici

Pas d'émulateur dans cet environnement (`emulator` absent, `/dev/kvm` réservé à root). `LocationIntakeTest` est le seul niveau relancé pour ce lot. L'instrumentation et le terrain restent à Cursor.
