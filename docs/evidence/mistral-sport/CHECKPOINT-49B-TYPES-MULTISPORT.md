# CHECKPOINT 49B — EXTENSION DES SÉANCES LIBRES MULTISPORTS : TYPES

Poursuite de la mission 49 sur la même branche `vibe/multisport-49-ef47ff`
(PR #10) : l'utilisateur choisit désormais aussi le **TYPE** de séance
multisport. Sport 48 (types course) intact — testé explicitement.

## SHA
- Base : `c1c7a33b68456d7ef21a8e6836a8c2f6bc2c755e` (checkpoint 49, vérifié).
- SHA du lot : HEAD de la branche après push (section mise à jour de la PR #10).

## Capacités — `MultisportOnDemand.MultisportSessionKind`

- **ENDURANCE** (défaut, null compris) : comportement cp49 **exact** (testé
  structure identique) ;
- **INTERVALS** (marche, vélo, ruck) : fractionné par **DURÉES** — efforts 2-4 min
  / récupération 1-2 min, séries bornées par le volume démontré (3-8 marche,
  3-6 vélo), intensité par **perception** (conversation hachée), AUCUNE vitesse
  ni puissance inventée — la notice et l'instruction le disent ; le ruck garde
  sa convention de charge (démontrée ou inconnue, dans l'étape d'effort) ;
- **HILLY_WALK** (randonnée vallonnée) : relief réel inconnu — intensité bornée
  par perception (montée : conversation difficile acceptée ; descente : appuis
  sûrs), **aucun dénivelé inventé ni requis** (le GEO n'est jamais requis) ;
- **Natation** : le fractionné est **REFUSÉ honnêtement** (aucune référence
  d'allure aquatique au catalogue) avec la voie réelle ; l'endurance natation
  cp49 reste proposable — testé.

## Conversation

« Plutôt fractionné » se pose sur la discipline multisport déjà établie
(vélo/marche/ruck) ; « randonnée vallonnée » porte sa discipline (WALK) ; le
dernier choix explicite remplace l'acquis. « Fractionné » reste **contextuel** :
avec la course (mot spécifique type « fractionné court »), c'est le type course
du cp48 — aucune ambiguïté silencieuse. Testé conversationnellement.

## Tests — 1473 exécutés, 0 échec

`MultisportSessionTypeTest` (10 nouveaux) : structures réellement distinctes
(continu vs efforts sériés), aucune puissance/vitesse/dénivelé inventé (asserts
négatifs + notices positives), natation refusée avec voie réelle et endurance
intacte, rétrocompatibilité null=ENDURANCE=cp49, **Sport 48 intact** (tempo
course re-vérifié), non-fuite du type multisport sur course/musculation,
conversation (dernier choix conservé, discipline portée), ruck fractionné avec
convention de charge, volume borné par le démontré. Régression complète :
`:engine-core:test :domain-model:test :content:test` = **1473, 0 échec**.

## Contrat Work (minimal, tout optionnel)

```kotlin
SessionOnDemandRequest(kind = SessionKind.BIKE, minutes = 45, ...,
    multisportKind = MultisportOnDemand.MultisportSessionKind.INTERVALS) // null = cp49
```
Aucune signature existante ne change ; `runKind` (cp48) et `focus`/`sessionEquipment`
(47/47B) inchangés et indépendants.

## Limites
- Le fractionné multisport est borné par durées/perception : sans références de
  vitesse personnelles au catalogue pour vélo/marche, aucune fenêtre chiffrée
  n'est possible — c'est dit, rien n'est inventé.
- La natation reste en endurance uniquement (aucune fiche d'allure aquatique).
