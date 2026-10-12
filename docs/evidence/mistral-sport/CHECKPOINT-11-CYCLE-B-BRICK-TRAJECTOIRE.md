# Checkpoint 11 (SPORT INTELLIGENCE 2027) — Cycle B : enchaînements dans la trajectoire commune + banc Android multisport

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base : `08d3366`.

## Raccord Coach.build (cycle B)

`Coach.build` intègre désormais les encha\u00eenements : chaque objectif course actif re\u00e7oit une
proposition `BrickPrograms` en plus des s\u00e9ances course pures — m\u00eame pool, m\u00eames garde-fous
(\u00e9quipement, s\u00e9curit\u00e9 par \u00e9tape, `Validator`, r\u00e9cup\u00e9ration, budget), m\u00eame scoring. Les
blocages deviennent des notices pr\u00e9fix\u00e9es du nom de l'objectif (ex. « Course · 10 km :
V\u00e9lo : confirmez un v\u00e9lo… »). Aucune s\u00e9ance invent\u00e9e pour couvrir un objectif.

## Tests du raccord (2 nouveaux dans `CoachTrajectoryFamiliesTest`, 6 au total) — verts

- brick v\u00e9lo\u2192course **pr\u00e9sent dans la trajectoire** pour un objectif course ;
- v\u00e9lo non confirm\u00e9 : **pas de brick, notice lisible, la course pure reste disponible**.

## Banc Android multisport (Robolectric API 34, 3 nouveaux — 17 au total sur le banc) — verts

- `BrickPrograms` sur Android : phases discipline par discipline, v\u00e9lo **sans vitesse
  invent\u00e9e**, course avec allure chiffr\u00e9e, transitions inconnues dites, plan `Validator` propre ;
- triathlon incomplet : natation **refus\u00e9e honn\u00eatement** (aucune fiche), le brick
  v\u00e9lo-course reste prescriptible — le refus est cibl\u00e9, pas global ;
- trajectoire commune Android : course + brick + hybride coexistent, z\u00e9ro dette.

## Non-r\u00e9gression

- engine-core : **1 082 tests, 0 \u00e9chec** (1 067 base + 15 nouveaux des cycles A-B).
- sport-android-probe : 17 Robolectric verts + 4 instrument\u00e9s compil\u00e9s (non ex\u00e9cut\u00e9s : pas
  de KVM — niveau de preuve exact maintenu).
- `--dependency-verification=strict` partout.

## Suites (Cycle C)

- Objectif « triathlon » comme pr\u00e9paration multisport (lien `GoalProgress` par phase) ;
- m\u00e9triques v\u00e9lo fond\u00e9es (r\u00e9f\u00e9rences de sortie mesur\u00e9e d\u00e9clar\u00e9es) ;
- simulation longue dur\u00e9e avec encha\u00eenements r\u00e9guliers + corrections ;
- sc\u00e9narios contradictoires du chantier F (restrictions multiples + donn\u00e9es partielles).
