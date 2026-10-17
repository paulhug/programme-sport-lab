# CHECKPOINT 47 — PERSONNALISATION RÉELLE DES SÉANCES

Réponse à la mission 47 : le moteur ne propose plus une seule structure de
musculation générique. Le TYPE de séance et le MATÉRIEL sont des choix distincts
de la discipline, et chaque type produit une composition **réellement différente**
— jamais un Full Body renommé.

## SHA

- Base : `9e458f99d60a68ca062bcb9371cf703e536c808f` (checkpoint 46, vérifié HEAD réel
  au départ, workspace propre, upstream à jour).
- SHA du lot : HEAD de `mistral/sport-2027` après le push de ce checkpoint
  (annoncé dans la PR #4, section Checkpoint 47).

## Capacités nouvelles

### 1. Types de séances — `SessionFocus` (choix DISTINCT de la discipline)

`SessionFocus` : FULL_BODY (défaut = comportement cp46 exact), UPPER_BODY,
LOWER_BODY, PUSH, PULL, GENERAL_STRENGTH. La sélection (`focusSkeleton`) est fondée
sur les **zones et transferts réels** des fiches du catalogue :

- un focus « haut du corps » ne contient AUCUN exercice de jambes (testé) ;
- un focus « bas du corps » ne contient AUCUNE poussée/tirage (testé) ;
- « poussée » contient du push et zéro pull ; « tirage » l'inverse (testé) ;
- si le catalogue ne peut pas couvrir le type avec le matériel disponible, le
  moteur **refuse honnêtement** (bloqueur nommé) au lieu de dériver vers un
  Full Body silencieux.

Lois inchangées : les exercices **hard** (pullup, pushup — détection tirée du pack
lui-même : `hard` est une propriété des steps de templates) n'entrent qu'avec une
exposition MAIN réelle de moins de 28 jours (« référence spécifique à construire ») ;
doses prudentes 2 × 8-10, RIR 3 ; plafonds de séries démontrées via `compose`/`sessionCap`.

### 2. Matériel choisi POUR LA SÉANCE COURANTE — `sessionEquipment`

`SessionOnDemandRequest.sessionEquipment: Set<String>` (ids du catalogue). La
disponibilité effective est l'**inventaire confirmé ∩ matériel déclaré** :

- le choix ne modifie JAMAIS l'inventaire permanent (testé : l'inventaire est
  inchangé avant/après) ;
- « avec haltères » n'est PAS « salle équipée » : un focus haut du corps avec
  {dumbbells} ne contient AUCUN exercice à barre ni machine (testé) ;
- matériel déclaré non confirmé → notice honnête, non mobilisé ;
- aucune intersection → repli explicite sur le poids du corps avec notice ;
- machine indisponible → alternative réellement compatible du même type (le tirage
  sans barre se construit sur poulie/machines, testé) — jamais de substitution
  silencieuse.

`filterEquipment` et `respectsRestrictions` utilisent la même disponibilité
effective : un exercice n'entre que si TOUT son matériel requis est disponible
POUR CETTE séance.

### 3. Conversation (rétrocompatible)

`OnDemandConversationState` porte `focus` et `sessionEquipment`. Reconnus :
« haut du corps », « bas du corps », « poussée », « tirage », « renforcement
général », « haltères », « barre (et disques) », « kettlebell », « banc »,
« machines » (mapped vers les ids machines du pack). Règles :

- un focus exprimé sans discipline porte sa discipline (STRENGTH) — « je veux
  travailler le haut du corps » ne demande pas la discipline ;
- une modification explicite (« finalement le bas du corps ») MET À JOUR la
  proposition (testé) ;
- « au poids du corps » vide le matériel de séance (le changement prime sur
  l'acquis) ;
- l'énumération « machines et haltères » déclare l'UNION des deux (le test cp46
  « gym access » reste vert : le tirage machine y survit).

### 4. Charges et conventions (cp46 préservé)

`LoadKind.EQUIPMENT_UNKNOWN` inchangé : kg null, équipement identifié, saisie
réelle exigée. Testé dans la mission : chaque exercice équipé porte sa charge
inconnue TYPÉE par son équipement (`dumbbells` → haltères), le poids du corps reste
explicite, jamais 0 kg. Les conventions par haltère/paire/barre totale/machine
restent celles du modèle (`Load.label()`), l'apprentissage ne vient que des
résultats réellement confirmés (`ResultValidation`).

## Tests réellement exécutés (JVM) — 1420 tests, 0 échec

`:engine-core:test :domain-model:test :content:test` (JDK 17 Temurin, Gradle 9.6.0
via wrapper) : **1420 tests, 0 échec, 0 erreur** — dont les 1406 du checkpoint 46
(non-régression intégrale, aucun test rendu vert par un changement de libellé) et
**14 nouveaux** :

- `SessionFocusTest` (12) : compositions réellement différentes par focus (≥ 4
  distinctes, Full Body = cp46 exact) ; haut du corps sans jambes ; bas du corps
  sans poussée/tirage ; push sans pull et inversement ; matériel de séance bornant
  la sélection SANS toucher l'inventaire permanent ; barre indisponible → tirage
  réel sur machines ; aucune intersection → repli poids du corps honnête ; durées
  20/30/45/60/90/120 toutes honnêtes (blocs complets, écart dit avec les deux
  nombres) ; historique riche → hard démontrable, sans historique → aucun hard ;
  douleur épaule respectée ; rétrocompatibilité cp46 (avec et sans gymSetup) ;
  conventions de charge par exercice.
- `SessionOnDemandConversationTest` (+2) : « haut du corps avec les haltères,
  45 minutes » → séance upper-body haltères complète au premier tour, conservée
  au tour suivant ; changement explicite de type → proposition refaite sur le
  bas du corps réellement travaillé.

## Limites assumées

- **Focus non applicable à la course et la mobilité** : ces disciplines gardent
  leur comportement cp46 (volume course plafonné par la sortie démontrée × 1,25,
  30 min prudentes sans historique ; mobilité à dose du catalogue). Un focus
  exprimé sur ces disciplines est ignoré — les types réellement utiles y étaient
  déjà la durée et l'allure ; aucune extension artificielle.
- **Élastiques** : reconnus dans la conversation mais AUCUN exercice du catalogue
  n'en requiert — le moteur ne peut pas composer d'exercice élastique sans
  inventer ; l'écart est documenté ici plutôt que comblé.
- La durée demandée sans historique reste plafonnée par les doses prudentes du
  catalogue (écart toujours DIT avec les deux nombres, jamais rempli) — lois
  cp43/46 inchangées.
- `sport-android-probe` toujours non exécutable dans cet environnement (SDK
  Android absent) ; aucun changement requis dans ce module.

## Contrat d'intégration minimal (Work / Cursor)

**Aucune signature existante ne change.** Ajouts typés, tous optionnels :

```kotlin
// Type de séance + matériel de séance, tout le reste inchangé :
val proposal = SessionOnDemand.propose(pack, input, now, SessionOnDemandRequest(
    kind = SessionKind.STRENGTH,          // discipline (existant)
    minutes = 45,                          // durée (existant)
    bodyweightOnly = false,                // (existant)
    gymSetup = false,                      // (cp46, existant)
    focus = SessionFocus.UPPER_BODY,       // NOUVEAU, null = Full Body cp46
    sessionEquipment = setOf("dumbbells"), // NOUVEAU, vide = inventaire confirmé
    excludedSports = emptySet(),           // (existant)
    at = now,
))
// Rendu complet inchangé : blocs, doses, repos, RIR, charges (inconnues typées
// dites), allures min/km, écart de durée honnête. La conversation propage
// focus/sessionEquipment automatiquement (aucun appel à changer).
```

Choix d'UI recommandé pour Cursor : deux sélecteurs distincts (discipline, type)
plus un multi-sélecteur de matériel pour la séance — les valeurs admises de
`SessionFocus` sont son enum ; les ids de matériel viennent du pack.
