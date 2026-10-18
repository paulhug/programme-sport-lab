# CONTRAT SPORT 51 — GARANTIES DE DURÉE ACTIVE PROPAGÉES AUX CONSOMMATEURS

Suite de Sport 50 (contrat SPORT50-DUREE-ACTIVE-MISTRAL.md) : les consommateurs
de données restants appliquent désormais les règles de durée admissible. Ce
contrat décrit les raccords, vérifiables par tests.

## 1. MultisportProgress.byDiscipline (progression par discipline)

- **Activités mono-discipline** (course, vélo, natation) : la durée comptée est
  la durée **ADMISSIBLE** (`ActiveDuration.admissibleSeconds`) — la durée
  d'effort mesurée prime sur le temps écoulé. Cas déterministe : sortie vélo de
  60 min dont 20 de pauses avec 40 min mesurées → la progression attribue
  **40 min**, jamais 60.
- **Sorties REJECTED** (périodes sans données, donnée incohérente, pauses sans
  mesure pour la course) : elles restent **consultables dans le journal** mais
  ne fabriquent **ni tendance ni progression** — elles n'entrent pas dans les
  faits de discipline.
- **Rétrocompatibilité** : les activités historiques `PAR_DEFAULT` sans durée
  active retombent sur le temps écoulé, comme toujours — leur histoire n'est
  pas réécrite.
- **Phases multisport** : inchangées — chaque phase alimente SA discipline à
  partir de ses séries réalisées ; **corriger une phase ne modifie aucune autre
  phase** (vérifié : la phase vélo reste identique après correction de la
  phase course).

## 2. CoachRecovery.review (reprise après interruption)

- Une activité d'**endurance** (course, vélo, marche, natation, ruck, randonnée)
  REJECTED par le verdict de durée active n'est **pas une exposition sportive
  démontrée** : elle ne déclenche ni ne crédite une reprise (la reprise reste
  « Référence à construire » si rien d'autre n'existe).
- Une activité **admise** (pauses avec durée d'effort mesurée, ou historique
  PAR_DEFAULT) reste une exposition légitime.
- Les activités prouvées par des **séries** (musculation, phases multisport
  réalisées) gardent leur exposition telle quelle : l'exposition y est dans les
  séries, pas dans une durée — les règles d'endurance ne s'y appliquent pas et
  l'histoire n'est pas réécrite.

## 3. GoalProgress

Consomme MultisportProgress : le raccord amont garantit que la valeur suivie
(durée réalisée par discipline) est la durée admissible — les faits rejetés ne
fabriquent aucune progression (vérifié : seules les sorties admissibles
construisent la série, à leur durée d'effort).

## 4. Vérification pour Work

Tests exécutés (`ActiveConsumersTest`, 7 contre-épreuves + régression complète
1496 tests, 0 échec) :
1. Vélo 60 min écoulées / 20 de pauses / 40 mesurées → progression = 40 min ;
2. DATA_GAPS : consultable, verdict explicite « exclue des références », aucune
   tendance (les faits ne contiennent que les sorties saines) ;
3. historique PAR_DEFAULT : comptage exact inchangé (aucune réécriture) ;
4. correction d'une phase multisport : les autres phases restent identiques, la
   phase corrigée alimente la reprise ;
5. sortie course DATA_GAPS : la reprise reste « Référence à construire » ;
   la même sortie admise (durée active mesurée) crédite la reprise ;
6. exposition musculation par séries sans durée : intacte ;
7. GoalProgress : seuls les faits admissibles construisent la progression.

## 5. Invariants conservés
- Une sortie avec pause ne devient jamais une course continue démontrée.
- Aucune vitesse, puissance, distance, charge ou performance inventée.
- Les phases multisport restent distinctes ; aucune conversion de discipline.
- Sport 48/49B (séances à la demande) intacts ; aucune interface Android modifiée.
