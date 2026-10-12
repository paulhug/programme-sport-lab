# RÉCEPTION ANDROID L-ML-09 + PARCOURS HEBDOMADAIRE MULTI-OBJECTIFS (L-ML-10)

**Date :** 13 octobre 2026 · **Base :** `321195f` (L-ML-09, aucune modification fonctionnelle des SHA L-ML-08/09).

## 1. Transmissions (priorité 0 — traitée)

Les fiches L-ML-08 et L-ML-09 manquaient dans `handoff/experience-2027`. Publiées
selon le protocole (une fiche par commit, dossier `handoff/mistral-lab/livrables/`
uniquement) : PR documentaire paulhug/programme-sport#32, branche
`handoff/mistral-lab-l08-l09`. Les SHA L-ML-08 (`68316e9`) et L-ML-09 (`321195f`)
sont inchangés — **aucune modification fonctionnelle ajoutée avant qualification**.

## 2. Compatibilité du journal (priorité 1) — 6 contre-tests exécutés

`JournalReceptionLml09Test` (niveau JVM) :

1. **Sauvegarde chiffrée** : cycle encrypt/decrypt complet — les états PARTIAL/
   ABANDONED et `corrected` survivent, octets identiques, aucune migration
   silencieuse.
2. **Import tardif sur une PARTIAL** (Samsung Health après coup) : une seule
   activité canonique, l'état PARTIAL est **préservé**, les séries ne doublonnent
   pas, une fusion n'est pas une correction.
3. **États différents jamais fusionnés** : une PARTIAL et une COMPLETED proches
   restent deux faits distincts.
4. **Records** : la série réelle d'une PARTIAL peut produire un record (fait
   réel) ; une ABANDONED n'en produit aucun.
5. **Prescription suivante** : après une course PARTIAL, la prescription s'appuie
   sur le réalisé sans rattrapage ; une ABANDONED sans réalisé n'influence rien.
6. **Statistiques** : PARTIAL dans les volumes/journal observations, pas dans les
   compteurs de séances réussies ; statut exact « Partiellement réalisée ».

**Contre-tests encore manquants (à la charge de Cursor, matériel requis)** :
migration d'une base Android réelle (Robolectric/instrumenté), restauration sur
appareil, imports Santé sur Galaxy. Côté moteur, tout est prouvé JVM.

## 3. Parcours hebdomadaire réel (priorité 2)

Sonde sur la semaine complète (21 km + force + grip + natation + handball +
basket, disponibilité contrainte) via `Coach.build` :

- **Faits constatés** : le parcours canonique produit des séances exploitables —
  sortie longue course fondée sur la plus longue sortie démontrée (70 min),
  dose grip 2×22 s fondée sur le test hang_max standardisé (50 % du mesuré),
  arbitrage multi-objectifs documenté, chaque objectif servi **ou** explicitement
  suspendu avec notice (« référence à construire » = comportement contractuel,
  jamais un silence).
- **Aucune lacune moteur démontrée** sur ce parcours : aucune correction
  fonctionnelle nécessaire. La seule correction apportée est au test lui-même
  (littéral NFD/NFC — le moteur émet des accents décomposés).
- Non-régression verrouillée : `WeeklyMultiGoalJourneyTest` (4 tests) — sortie
  longue > 60 min, dose grip exacte, aucun objectif ignoré, indisponibilité
  force respectée.

## Exécution réelle

`./gradlew :domain-model:test :engine-core:test :content:test :map-v2:test :route-safety-v2:test :route-export-v2:test --rerun-tasks`
→ **1 596 tests, 0 échec, 0 erreur** (10 nouveaux : 6 réception + 4 parcours).

## Contrats pour Cursor (réception L-ML-09)

- Aucune migration de stockage requise : `Activity.corrected` a un défaut
  (false) et les nouveaux états ne viennent que du producteur `SessionReducer`.
- Filtrage : volumes → `ActivityFacts.setsAreFacts` ; compteurs de séances →
  `isCompleted` ; lignes journal → `isObserved` ; intentions → `isIntent`.
- `PlannedVsActual.status` : +4 libellés (« Proposée », « Commencée »,
  « Partiellement réalisée », « Abandonnée ») — prévoir l'affichage.
- La fusion d'imports préserve l'état et `corrected` (prouvé) : aucun
  recalcul côté Android.

## Statut

**Qualification indépendante en attente** pour les SHA L-ML-08/09 (inchangés)
et le présent lot L-ML-10. Aucun verdict auto-attribué.
