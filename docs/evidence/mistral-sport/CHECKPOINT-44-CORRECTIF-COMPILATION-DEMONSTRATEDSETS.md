# CHECKPOINT 44 — CORRECTIF CIBLÉ : ERREUR DE COMPILATION demonstratedSets

Correctif du rapport Work (`paulhug/programme-sport`,
`docs/evidence/work/SPORT-LAB43-20261014.md`, preuve `a4e3f25`) : qualification du
checkpoint 43 bloquée par une erreur de compilation Kotlin — **aucun test n'avait pu
être exécuté**.

## Défaut exact

`SessionOnDemand.kt`, `demonstratedSets` : la lambda `.map { r to a.id }` référençait
`r` **hors de sa portée** — `r` est le paramètre de la lambda `filter` précédente, il
n'est visible que dans cette lambda. Résultat : `unresolved reference: r`.

## Correctif (minimal, une ligne)

```kotlin
}.map { filtered -> filtered to a.id }
```

Le paramètre est déclaré dans SA propre portée. **La sélection des séries et leur
association à l'activité source sont préservées à l'identique** : mêmes filtres
(MAIN, ≤ 28 j, contexte ni douleur ni maladie ni allégement, technique non échouée),
même `Pair<SetResult, String>` vers le même `groupBy { it.second }` et le même
`maxByOrNull` — la sémantique du checkpoint 43 est inchangée.

## Vérifications faites

- Balayage du fichier pour la même classe d'erreur (identifiant utilisé hors de sa
  lambda) : aucune autre occurrence.
- Équilibre accolades/parenthèses/crochets vérifié sur les deux fichiers touchés.
- Aucune modification de la politique de volume, des règles de sécurité, du catalogue
  ou du contrat public (`propose`/`accept`/`decline`, `SessionOnDemandRequest`,
  `filterHardWork` inchangés).

## Seconde anomalie métier éventuelle

Aucune découverte lors de ce correctif. Rien à documenter séparément.

## Tests

**Aucun test exécuté dans cette session** — l'environnement ne dispose toujours pas de
JDK. Aucune validation revendiquée. Le banc déjà préparé par Work rejoue :
`SessionOnDemandTest` (39), `SessionOnDemandQualificationTest` (3),
`SessionOnDemandVolumeTest` (4).

## SHA

- SHA corrigé : le HEAD de `mistral/sport-2027` publiant ce checkpoint (SHA complet
  annoncé dans la PR #4, section Checkpoint 44).
