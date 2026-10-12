# PROGRESSION FONCTIONNELLE — chaîne course et tests sportifs (L-ML-07)

**Date :** 12 octobre 2026 · **Base :** `1a3c230` (aucune réécriture, corrections ciblées).

## Méthode : vérifier le code réel AVANT de corriger

Conversions d'allure relues ligne par ligne (`RunningPrograms.specificPlan`) et validées :
- **RUN_TIME** (5–42 km) : `value × 1000 / distanceM` → s/km — un 10 km en 2400 s donne
  240 s/km (4:00/km) ✓ ;
- **RUN_DISTANCE / Cooper** : `seconds × 1000 / distanceM` — 12 min pour 2500 m donne
  288 s/km (4:48/km) ✓ ;
- **SHUTTLE / Luc Léger** : `3600 / vitesse du palier` ✓ ;
- plafond de cohérence 120–1200 s/km conservé ; `paceHigh = pace + 20` respecte la
  convention moteur (paceLow = borne la plus rapide).

Aucune correction inutile : les conversions sont **correctes**, prouvées par lecture et
par les suites existantes (RunningProgramsTest, RunTrainingZonesTest).

## Défaut 1 — démontré par SONDE avant correction : plafond 60 min interdisait toute sortie longue

Un coureur avec un footing continu RÉCENT de **100 min** préparant un **42 km** se voyait
proposer **48 min** de course principale (plafond `coerceAtMost(3600)` indépendant de
l'objectif ET du réalisé). Aucune progression de sortie longue n'était possible, pour
30 km et 42 km surtout.

**Correction (fondée sur le réalisé, jamais extrapolée)** : le plafond reste **60 min**
pour les protocoles < 30 km ; pour un objectif **RUN_TIME ≥ 30 km** il monte au **RÉEL
le plus long démontré**, cap dur **150 min**. Sans réalisé long, rien n'est inventé
(le plafond reste le réalisé). La réduction d'échéance (≤ 3 jours) s'applique au nouveau
plafond — la prudence d'échéance n'est pas perdue.

Tests discriminants (6) : 42 km avec 100 min réels → sortie longue suit le réalisé ;
150 min réels → cap dur 150 min ; **sans** réalisé long → aucune invention ; 10 km →
plafond 60 min conservé (non-régression des distances courtes) ; frontière exacte 30 km
(21 km reste plafonné) ; échéance proche → réduction de moitié conservée.

## Défaut 2 — démontré par SONDE : GripPrograms ignorait un test canonique valide

Un `hang_max` **standardisé** sans champ `attempt` (forme valide selon le validateur
canonique `BenchmarkReducer.validResult` : attempt=null accepté) était **refusé** par
GripPrograms qui exigeait `attempt == r.id` — la notice disait « attend un résultat
standardisé » alors que le test ÉTAIT fourni. **Conséquence en cascade : un objectif grip
valide avec référence valide n'était jamais servi par `Coach.build`.**

**Correction** : alignement sur le validateur canonique — `(attempt == null || attempt == r.id)` ;
attempt renseigné reste tenu à `== id` (l'exigence de conditions valides vient du
canonique, inchangé).

Tests discriminants (3) : test sans attempt → séance prescrite, dose 50 % de 60 s = 30 s
(sous-maximale, jamais extrapolée) ; attempt incohérent → toujours refusé ; **parcours
simultané course + force + grip** : les trois objectifs servis avec leurs références,
aucune séance sans raisons, aucune dette.

## Parcours simultané éprouvé (Coach.build, références valides pour chaque famille)

10 km (test standardisé récent) + force générale + grip (`hang_max` standardisé) :
la course est servie (brick + easy + support), **le grip est désormais servi** (défaut
corrigé), la force via `foundation` — chaque séance porte ses raisons.

## Tests exécutés (JVM, JDK Temurin 17.0.9+9, Gradle 9.6.0, --no-daemon)

`./gradlew :engine-core:test :domain-model:test :content:test` →
**1 536 tests, 0 échec** — dont 9 nouveaux (`LongRunProgressionTest`), 1 527 hérités
rejoués verts. Aucune régression.

## Conventions conservées

Charges : convention explicite ou « poids du corps » (dead_hang accepte toute charge
externe : aucun). RIR/RPE, intensités, récupération, provenance : inchangés. Aucune
valeur sportive inventée pour compléter quoi que ce soit.

## Limites

- La natation reste bassin surveillé uniquement (pack) ; le sport en club est arbitré
  via les objectifs hybride et les contraintes planifiées — sans évolution ce cycle
  (le comportement existant, prouvé par SportLoopTest natation/club, est correct).
- Les sorties longues restent plafonnées au réalisé : aucune extrapolation vers une
  cible de marathon — la progression se fait par paliers réels successifs.
