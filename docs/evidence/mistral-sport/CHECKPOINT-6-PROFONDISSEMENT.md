# Checkpoint 6 (Mistral SPORT) — progression des charges HYROX, robustesse longitudinale, contrats d'intégration

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base : `29f5a82` (vérifié identique
local/distant avant toute modification).

## Chantier A — progression des charges de stations HYROX (`Progression.advise` au raccord)

Preuve d'absence : `Progression.advise` (un seul palier mat\u00e9riel apr\u00e8s **deux s\u00e9ances
comparables r\u00e9ussies**, `maxLoadJump` \u2264 10 %, restriction \u2192 aucune hausse, poids du corps
hors scope) existait et servait `PrescriptionPlanning` — mais jamais les stations HYROX, dont
la charge restait fixe (dose reprise ou d\u00e9faut, sans jamais progresser).

Correction : les stations charg\u00e9es passent par `Progression.advise` avec l'inventaire du
mat\u00e9riel concern\u00e9 et les restrictions actives (`no_heavy`, zone anatomique, overhead) ;
une hausse devient un `PrescriptionAdjustment` trac\u00e9 (`AdjustmentValidation` respect\u00e9) et la
raison est journalis\u00e9e dans le plan. 2 tests nouveaux (`HyroxProgramsTest`, 15 au total) :

- une seule exposition \u2192 charge conserv\u00e9e ; deux expositions comparables r\u00e9ussies \u2192 la
  r\u00e8gle `maxLoadJump` tranche (16\u219217 kg accept\u00e9, 16\u219220 kg refus\u00e9 \u2014 v\u00e9rifi\u00e9) ;
- restriction `no_heavy` active \u2192 aucune hausse.

## Chantier B — robustesse longitudinale (`LongitudinalRobustnessTest`, 4 tests)

Banc multi-semaines du moteur complet (`Coach.build`), exig\u00e9 par le message de reprise (\u00a74D,
\u00a77) :

1. **12 semaines simul\u00e9es** (3 footings/semaine, tests p\u00e9riodiques) : la trajectoire reste
   stable (r\u00e9organisations born\u00e9es), aucun rattrapage, et le **test expir\u00e9 (> 28 j)
   supprime le sp\u00e9cifique avec notice** sans toucher l'endurance ni l'historique.
2. **Interruption de 10 semaines** : le moteur passe en « Rep\u00e8res \u00e0 renouveler », **suspend
   le travail difficile/sp\u00e9cifique**, propose une endurance plafonn\u00e9e, aucune dette.
   (Le banc a confirm\u00e9 le comportement voulu : gap \u2265 28 j \u2192 volumePercent null \u2192 dose
   prudente — la doctrine du produit, pas un bug.)
3. **Journal volumineux** (100 activit\u00e9s + 50 tests) : d\u00e9terminisme (m\u00eame journal \u2192 m\u00eame
   trajectoire, structure compl\u00e8te compar\u00e9e) et co\u00fbt mesur\u00e9 (banc JVM \u226a seuil de
   surveillance 5 s ; indicatif, pas une mesure Android).
4. **Correction d'historique** (retrait d'un footing r\u00e9cent) : recalcul sur les observations
   restantes ; le volume propos\u00e9 ne peut pas augmenter quand on retire une exposition.

## Chantier C — contrats d'int\u00e9gration Work & Claude (`CONTRATS-INTEGRATION-WORK.md`)

R\u00e8gle du \u00ab d\u00e9passement fonctionnel intelligent \u00bb appliqu\u00e9e : document technique qui
anticipe le raccord sans toucher aux branches des autres :

- interfaces stables (`CoachTrajectory`, `TrajectorySession` : priority \u2260 intensit\u00e9,
  `stability` dit si un cr\u00e9neau peut bouger), API des trois g\u00e9n\u00e9rateurs ;
- **typologie des raisons** avec exemples reproductibles et contre-exemples (calibration,
  pr\u00e9visionnel, `excluded` = diagnostic, pas des \u00e9checs utilisateur) ;
- ce que Work doit fournir (donn\u00e9es existantes, cas d'absence accept\u00e9s) — avec le point
  critique : **persister `Activity.targets` (la prescription d'origine) avec l'activit\u00e9**,
  sans quoi aucune exposition ne peut devenir un rep\u00e8re de travail complet ;
- contrat m\u00e9tier minimal pour Samsung Health (poids estim\u00e9 \u2260 mesure, imports tardifs,
  corrections) ;
- performance indicative et sc\u00e9narios de recette r\u00e9utilisables (table des tests).

## Non-r\u00e9gression

**engine-core : 1 064 tests, 0 \u00e9chec** (1 031 base + 33 nouveaux sur les cycles 2), dont
tous les sc\u00e9narios h\u00e9rit\u00e9s de `Coach`, `PrescriptionPlanning`, `Progression`. Les 13 tests
Hyrox existants restent verts avec la progression branch\u00e9e. `--dependency-verification=strict`.

## Incident de d\u00e9veloppement (honn\u00eatet\u00e9)

Une manipulation de patch a bri\u00e8vement supprim\u00e9 `selectStations` du fichier ; le fichier a
\u00e9t\u00e9 restaur\u00e9 depuis git (`git checkout --`), le patch rejou\u00e9 proprement en une passe
avec ancres exactes. Aucun commit interm\u00e9diaire n'a \u00e9t\u00e9 publi\u00e9 dans cet \u00e9tat.

## Suites identifi\u00e9es (cycle suivant)

- Alternance anatomique des stations HYROX (haut/bas) au moment de la s\u00e9lection ;
- suivi de progression des **r\u00e9p\u00e9titions** des stations au poids du corps (la charge \u00e9tant
  hors scope par r\u00e8gle) ;
- simulation longue dur\u00e9e avec objectifs **suspendus/archiv\u00e9s** en cours de route ;
- fen\u00eatre glissante c\u00f4t\u00e9 h\u00f4te pour journaux pluriannuels (contrat \u00a75 du document Work).
