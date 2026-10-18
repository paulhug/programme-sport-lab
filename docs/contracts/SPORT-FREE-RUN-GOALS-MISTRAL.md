# CONTRAT — OBJECTIFS DE COURSE LIBRES : BOUCLE RÉELLE DE PROGRESSION

Complément au domaine Sport acquis (48-54 + réception). Branche indépendante,
sans toucher à la réception qualifiée.

## 1. Défaut initial démontré (avant correction)
Un objectif chronométré libre (ex. 17,4 km via `RunningGoals.timedGoal`) ne
pouvait être progressé NI par un test standardisé (exclusion volontaire et
CONSERVÉE de `RunningGoals.eligible` pour les protocoles personnalisés — elle
protège la validité des huit protocoles standardisés), NI par une course
réellement réalisée : `GoalProgress.series` n'acceptait que des TestResult ou
des Observations MANUELLES — les courses mesurées (Activity) n'y entraient
jamais. La boucle exigée (réaliser une course admissible sur la distance de
l'objectif → progression fiable → séances suivantes adaptées) était
INTERROMPUE pour toute distance libre.

## 2. Correction — traitement commun, aucun cas spécial
- **`RunningGoals.realizedObservations(pack, activities, goal, now)`** : une
  course RÉELLEMENT effectuée et mesurée, sur EXACTEMENT la distance de
  l'objectif (tolérance 0,5 m — jamais d'arrondi de commodité), devient une
  **OBSERVATION DE RÉALISATION** : valeur = durée ADMISSIBLE (verdict
  `ActiveDuration` : durée d'effort mesurée en priorité, Sport 50), contexte
  `"realized"`, provenance GPS/temps réel conservée. Règles communes à TOUTES
  les distances (catalogue 10k ET libre 12 km/17,4 km/décimales) :
  - activités COMPLÉTÉES du sport course uniquement (planifiée/annulée/GPX
    sans preuve d'activité : ne compte pas — un itinéraire n'est pas une
    performance) ;
  - sortie REJETÉE par le verdict (pauses sans mesure, périodes sans données,
    donnée incohérente) : JAMAIS de faux record chronométré ;
  - distance absente ou différente : rien.
- **`GoalProgress.series`** : nouvelle série `realized:run` (« Courses
  réalisées ») — DISTINCTE des relevés manuels et des tests standardisés ;
  le canal d'analyse accepte le contexte `realized` uniquement via son
  sourceKey dédié (aucune fuite vers les séries manuelles).
- **Aucune conversion en test standardisé** : l'exclusion de `eligible` est
  conservée à l'identique ; une performance réalisée reste une observation
  utile, jamais un score de test.
- **Aucun second système** : `RunningGoals`, `GoalProgress`, `ActiveDuration`
  existants étendus au point exact du chaînon manquant.

## 3. Distinctions strictes préservées (toutes testées)
| Nature | Entrée dans la progression | Record chronométré ? |
|---|---|---|
| Test standardisé (8 protocoles) | série tests `eligible` | OUI, conditions standardisées |
| Course réellement réalisée et mesurée | série `realized:run` (durée admissible) | OUI comme observation de réalisation, distincte |
| Observation manuelle | série relevés | NON (déclaré, dit comme tel) |
| Estimation | exclue (Origin.ESTIMATED) | NON |
| Itinéraire planifié / GPX sans preuve | RIEN | NON |
| Sortie rejetée (pauses sans mesure, DATA_GAPS) | RIEN | NON |

## 4. Contre-épreuves exécutées — `FreeRunGoalProgressTest` (11)
Parcours principal complet : création 17,4 km (cible 5 400 s, échéance) →
réalisations admises (3 courses : trend favorable réel, la règle existante des
3 relevés est conservée) → correction sans double comptage → modification de
cible/échéance → cohérence Coach (trajectoire unique digère l'objectif
modifié) ; distances 12 km, 12,3 km décimal (une course de 12 000 m ne nourrit
PAS l'objectif 12,3 km), 10k catalogue (règle commune, aucune conversion
custom) ; pauses déclarées sans durée active, DATA_GAPS, distance incorrecte,
GPX sans preuve (annulée), planifiée : aucun faux record ; tests customs
jamais standardisés (exclusion conservée, review.comparableCount = 0) ;
rétrocompatibilité exacte (sans course réalisée, séries identiques à avant) ;
objectif hybride non affecté (sa qualité n'est pas « run »).

## 5. Preuves d'exécution
- **1580 tests au total, 0 échec** : 1563 JVM (dont 11 nouveaux) + 17
  Robolectric sur le banc Android réel — rétrocompatibilité et absence de
  régression prouvées (projections, progression multisport, Coach).
- Trend : la règle existante « 3 relevés récents » s'applique aux réalisations
  comme aux relevés — aucun assouplissement de seuil.

## 6. Contrat de portage Android (Codex)
- Aucune signature existante ne change : `realizedObservations` est une
  NOUVELLE fonction pure optionnelle ; `GoalProgress.series` expose la série
  `realized:run` automatiquement depuis `input.activities` — l'UI n'a RIEN à
  calculer, elle affiche la série comme les autres (`id`, `label`,
  `review.facts`, `review.trend`).
- Pour l'écran objectif : afficher la série « Courses réalisées » à côté des
  relevés et des tests ; le `trend` et les `facts` sont affichables tels quels.
- Les courses réalisées proviennent du journal normal (`Activity`) : aucun
  schéma de persistance nouveau.

## 7. Limites
- Une distance « proche » (17,0 km pour un objectif 17,4 km) ne compte PAS :
  la comparabilité exige la distance exacte — c'est une garantie, pas un bug.
- Le trend favorable exige 3 relevés récents (< 28 j) : règle existante
  conservée pour tous les canaux.
- Les allures prescrites ne sont jamais déduites de l'objectif : la séance à
  la demande conserve ses allures sourcées ou son refus explicite (Sport 48).
