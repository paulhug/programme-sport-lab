# CHECKPOINT 47B — CORRECTION CIBLÉE DE LA SÉLECTION DU MATÉRIEL

Correctif de la lacune du checkpoint 47, livré **avant** le raccord Android pour
que l'intégration porte sur un moteur réellement exploitable. Aucun nouveau
chantier : le périmètre est exactement la sélection du matériel de séance.

## SHA

- Base : `e938d5dc6e1641b32bfa335c75bf426cfe0dd349` (checkpoint 47, HEAD réel
  vérifié au départ, workspace propre).
- SHA du lot : HEAD de `mistral/sport-2027` après push (annoncé dans la PR #4).

## Défauts constatés et corrigés (tels que décrits, confirmés dans le code)

1. **`focusSkeleton` classait les exercices sans matériel avant les équipés, puis
   `take(4)`** → une séance « avec haltères » pouvait devenir silencieusement une
   séance au poids du corps. CORRIGÉ : pour chaque qualité ciblée par le focus,
   l'exercice ÉQUIPÉ du matériel demandé est retenu en priorité (meilleur
   transfert vers la qualité, id en départage stable) ; le poids du corps ne
   vient qu'en complément de variété.
2. **Le test cp47 ne garantissait pas l'usage effectif du matériel** → contre-
   épreuves 47B à assertions POSITIVES (aucun test ne peut réussir parce que la
   liste d'exercices équipés est vide).
3. **Le Full Body ignorait `sessionEquipment`** (squelette ancien conservé même
   avec sélection explicite). CORRIGÉ : une sélection explicite mobilise le
   squelette focus (Full Body = push + pull + legs, couverture honnête) ; SANS
   sélection et SANS focus, le squelette foundation du cp46 reste **exactement**
   celui d'avant (testé).
4. **Le matériel de séance était intersecté avec l'inventaire permanent confirmé**
   → exigeait une écriture permanente pour utiliser une machine du jour. CORRIGÉ
   (contrat raccord Work 46) : la sélection de séance est une **confirmation
   valable pour cette séance uniquement** — aucun id inconnu du catalogue n'est
   jamais inventé ni mobilisé ; le reste de l'inventaire permanent est écarté
   pour la séance ; le profil permanent n'est jamais écrit (pure fonction,
   testé octet pour octet) ; la vue de validation CONFIRME le matériel déclaré
   en conservant ses caractéristiques réelles (valeurs/tare/bandes) — une
   confirmation de séance n'invente jamais de capacité.

## Contre-épreuves réellement exécutées — `SessionEquipmentSelectionTest` (10)

Toutes à assertions positives sur le contenu effectif, avec un inventaire
permanent **entièrement non confirmé** (le matériel ne vient que de la séance) :

1. Full Body + haltères : ≥ 1 exercice haltères, charges EQUIPMENT_UNKNOWN typées.
2. Haut du corps + haltères : haltères réellement utilisés, AUCUN exercice de jambes.
3. Bas du corps + machines (presse/curl/extension) : exercices compatibles, genou
   travaillé, aucune poussée/tirage.
4. Séance seule : haltères utilisés SANS confirmation permanente, notice « valable
   pour cette séance », profil permanent inchangé, zéro décision/activité écrites.
5. Id inconnu (« machine_inexistante ») : notice « inconnu du catalogue », refus
   justifié ou repli poids du corps — aucune prétention de satisfaction.
6. Poids du corps explicite : aucun exercice chargé, tout en BODYWEIGHT.
7. Sans historique : charges inconnues typées, kg null, jamais « 0 », saisie dite.
8. Avec historique : charge démontrée reprise (PAIR 2×22,5 kg), « reprise de
   votre dernière exposition », matériel confirmé pour la séance.
9. Rétrocompatibilité cp46 EXACTE : sans focus ni matériel → socle foundation
   (wall_pushup/squat/bridge/calf) ; gymSetup → socle salle cp46 identique.
10. Le matériel de séance ne réintroduit jamais un exercice douloureux (épaule).

Régressions : `:engine-core:test :domain-model:test :content:test` =
**1430 tests, 0 échec** (dont 1420 du cp47 et les suites cp46/cp45 intactes).
Deux tests du cp47 ont été mis à jour car leurs assertions fixaient l'ANCIEN
comportement défectueux (notice d'« intersection permanente », exercice machine
précis) — la mission 47B change précisément cette sémantique ; les nouvelles
assertions sont plus fortes (usage effectif du matériel déclaré).

## Contrat d'intégration Android (Work / Cursor, PR #86)

**Aucune signature ne change.** Le raccord Work 46 « sélection de matériel
appliquée temporairement au contexte sans modifier l'inventaire permanent » est
EXACTEMENT la sémantique 47B :

```kotlin
SessionOnDemandRequest(
    kind, minutes, bodyweightOnly, gymSetup,
    focus = SessionFocus.FULL_BODY,     // ou null / un autre focus — inchangé
    sessionEquipment = setOf("dumbbells", "lat_machine"),  // ids DU CATALOGUE
    excludedSports, at,
)
```

Règles contractuelles :
- `sessionEquipment` vide = comportement cp46/cp47 exact (inventaire permanent) ;
- non vide = confirmation **pour cette séance uniquement** : le moteur utilise ce
  matériel en priorité, écarte le reste de l'inventaire pour la séance, n'écrit
  JAMAIS dans le profil ; l'UI peut proposer la sélection sans écran d'inventaire ;
- les ids doivent exister au catalogue (`pack.equipment`) ; les ids inconnus
  produisent une notice et ne sont pas mobilisés — l'UI devrait lister les ids
  du pack uniquement ;
- la notice « sans confirmation permanente » signale le matériel utilisé hors
  inventaire confirmé : suggestion d'UI (bouton « confirmer durablement »
  facultatif, via le flux Matériel existant) ;
- `Equipment.values` (chargeurs d'haltères/machines) restent ceux de l'inventaire
  permanent : une confirmation de séance n'invente pas de nouvelles charges.

## Incompatibilités connues avec le raccord 46

- **Sémantique du paramètre** : au cp47, `sessionEquipment` était intersecté avec
  l'inventaire confirmé (silencieusement réducteur). Tout raccord qui filtrait
  déjà la sélection côté UI pour ne présenter que du matériel confirmé permanent
  reste fonctionnel (les ids déclarés restent mobilisables), mais l'intersect
  n'est PLUS requis — présenter tout le matériel du catalogue est désormais le
  comportement correct.
- Aucune autre signature ni contrat n'a bougé : `SessionOnDemandBridge`,
  conversation, `FirstAssessment` et rendu `facts`/`summary` sont inchangés.

Après ce correctif, le moteur est **stable** : aucune mission 48 n'est démarrée,
le moteur attend son intégration.
