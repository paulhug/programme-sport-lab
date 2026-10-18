# CHECKPOINT 49 — SÉANCE LIBRE MULTISPORT

Le catalogue reconnaît walk, bike, swim, climb, hyrox, ruck — la demande libre
devait pouvoir les choisir. Cette mission élargit RÉELLEMENT la séance à la
demande aux autres disciplines reconnues, sans deuxième architecture de
programmation : chaque sport produit un contenu réellement différent, sûr et
exploitable, ou un refus honnête avec la voie réelle.

## SHA et périmètre

- Base : `07afe55449af00f83763f411560d1ca02c8b488e` (checkpoint 48, HEAD réel
  vérifié au départ ; PR #8 et la branche stable 47B `mistral/sport-2027` ne
  sont PAS touchées).
- **Branche indépendante `vibe/multisport-49-ef47ff`** créée depuis le
  checkpoint 48 vérifié.
- SHA du lot : HEAD de la branche après push (annoncé dans la PR dédiée).

## Capacités

### `SessionKind` étendu (membres optionnels, rétrocompatibles)

WALK, BIKE, SWIM, HYROX, RUCK, CLIMB — STRENGTH/RUN/MOBILITY/CALISTHENICS
inchangés. Les `when` exhaustifs de `propose` routent chaque nouveau sport vers
son moteur ; le squelette focus (matériel de séance compris) est désormais
**borné à la musculation** — correctif découvert par contre-épreuve : une
sélection de matériel ne déroute plus une discipline non-musculation.

### Contenu réellement distinct par discipline (`MultisportOnDemand`, pur)

- **Marche / randonnée** : `walk` réel chiffré en durée, volume borné par le
  démontré (× 1,25, plafonné budget − 12 min) ou prudent sans historique (30
  min) ; terrain inconnu = consigne prudente DITE (« aucun terrain simulé ») ;
  échauffement chevilles + mobilité hanche + retour au calme respiration.
- **Ruck / marche avec charge** : même base marche + charge portée —
  DÉMONTRÉE (carriedKg du dernier ruck ≥ 30 min, repris tel quel,
  « aucune extrapolation », comparabilité EnduranceProgress conservée) ou
  INCONNUE (méthode de choix prudente : ~20 % du poids du corps max, saisie
  réelle exigée, jamais 0 kg) ; douleur dos/épaules → refus nommé.
- **Vélo** : `bike_easy` exige un vélo confirmé (permanent OU déclaré pour la
  séance — sémantique 47B honorée) ; endurance chiffrée en durée bornée par le
  démontré ; intensité conversation ; **aucune puissance ni vitesse inventée** —
  le catalogue ne définit aucune zone vélo, le travail ciblé vélo est REFUSÉ
  honnêtement avec la distinction pratique libre enregistrable.
- **Natation** : `swim_freestyle` en **piscine surveillée confirmée**
  (permanent ou séance) uniquement ; durée prudente (20 min sans historique)
  ou bornée par le démontré ; **aucune distance ni compétence aquatique
  inventées** ; douleur épaules/dos → refus ; sans bassin → refus avec la
  pratique libre explicitement distinguée.
- **HYROX / hybride** : réutilisation PURE de `HyroxPrograms.build` — stations
  réelles, alternance course/force, standards jamais extrapolés ; l'objectif
  hyrox actif est requis (aucun deuxième programme empilé, aucune séance
  fictive ; le refus le dit).
- **Escalade** : le catalogue n'a AUCUNE fiche technique d'escalade —
  prescription structurée REFUSÉE honnêtement ; la **pratique libre
  enregistrable** est explicitement distinguée ; aucune compétence d'escalade
  inventée.

### Conversation

« randonnée », « marche », « vélo », « cyclisme », « natation », « nager »,
« hyrox », « hybride », « ruck », « rucking », « marche avec charge »,
« escalade », « grimpe » reconnus (désaccentuation existante). « sortie » seul
n'est plus mappé à la course — il reste ambigu et les types course portent leur
discipline (« sortie longue » fixe course via mission 48).

## Tests réellement exécutés — 1463 tests, 0 échec

`MultisportOnDemandTest` (20 nouveaux) + régression complète
(`:engine-core:test :domain-model:test :content:test`) : parcours complets —
première séance sans historique (marche 30 min prudente, complète), volumes
bornés par le démontré (60 → 75 min ; adaptation après réalisation : 40 min
démontrées puis 60 min récentes → 75 min), ruck charge démontrée reprise dans
la convention (15 kg, instruction exacte) et charge inconnue dite (méthode +
saisie, jamais 0), vélo sans puissance inventée et sans vélo confirmé → refus,
natation avec/sans bassin (permanent ET déclaration de séance seule —
sémantique 47B testée sur un sport non-musculation), douleurs (genou, dos,
épaule) refus nommés, HYROX avec objectif (stations réelles dont la course) et
sans objectif (refus), escalade refusée avec pratique libre distinguée, contenu
réellement distinct par sport (exercices et charges vérifiés), conversation
multisport, rétrocompatibilité exacte 46/47B/48.

## Limites

- Le ruck sans démonstration ne prescrit pas de charge : la charge portée est
  une donnée d'**activité** (`carriedKg`) — le step reste au poids du corps
  avec convention explicite (le Validator commun refuse à juste titre un lest
  sans équipement au catalogue ; aucune loi contournée).
- Vélo : pas de travail ciblé tant que le catalogue ne définit pas de zones de
  puissance — refus honnête, pratique libre enregistrable.
- Escalade : aucune prescription tant qu'aucune fiche technique réelle n'existe
  au catalogue.
- HYROX libre exige un objectif hyrox actif (réutilisation pure, pas de
  duplication).

## Contrat d'intégration Android minimal (Work / Cursor)

**Tout est optionnel — aucune signature existante ne change.**

```kotlin
// Séance libre multisport : la discipline étendue se choisit comme les autres.
val proposal = SessionOnDemand.propose(pack, input, now, SessionOnDemandRequest(
    kind = SessionKind.RUCK,   // WALK, BIKE, SWIM, HYROX, RUCK, CLIMB disponibles
    minutes = 60, ...,          // paramètres existants inchangés
))
// Refus (CLIMB, HYROX sans objectif, SWIM sans bassin...) : afficher blockers
// tels quels — la voie réelle y est écrite. Le matériel de séance (47B)
// s'applique aussi aux sports équipés (vélo, bassin) : déclarer "bike"/"pool"
// dans sessionEquipment suffit, sans écriture permanente.
```

`SessionOnDemandBridge`, conversation, `RunSessionsOnDemand` et tous les
contrats 46/47B/48 inchangés.
