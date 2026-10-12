# HANDOFF opérationnel — Mistral Sport / Experience 2027
> État de reprise vérifié sur GitHub le 12/10/2026 (19:32 UTC, horodatages des commits réels). Vérifier HEAD distant, branche, upstream et fichiers locaux avant toute écriture. Ce document n'est ni une décision d'audit ni un journal historique.

## Identité et sources
- Dépôt : `paulhug/programme-sport-lab`. **Branche d'écriture de cette session : `mistral/sport-hardening-2027`**, PR [#6](https://github.com/paulhug/programme-sport-lab/pull/6). **HEAD métier actuel : L-ML-10 (`525746d2`)** — précisément : L-ML-08 (`68316e9`, progression longitudinale course), L-ML-09 (`321195f`, traçabilité des activités 7 états), L-ML-10 (`525746d2`, contre-tests réception Android + parcours hebdo). Précédent : sécurisation L-ML-06 (`1a3c230`), L-ML-06 (`3d87993`), MA-08 (`de18852`), SPORT-S-01/02 (`2e6cba8`). Ne pas faire de reset vers un SHA documentaire.
- Anciennes candidates **intactes et distinctes** : `mistral/sport-2027` (PR #4, `881530f`) et `mistral/sport-extended-2027` (PR #5, `ee64333`). Aucune écriture ou fusion de ces branches depuis cette session.
- Ordre de lecture : `AGENTS.md` → `MISSION.md` → `ACCEPTANCE.md` → ce HANDOFF → code/contrats/rapports du lot. Lois et frontières : `docs/source/`. Le protocole actuel des livraisons et le registre indépendant sont sur [`handoff/experience-2027`](https://github.com/paulhug/programme-sport/tree/handoff/experience-2027/handoff).
- **Archives complètes des 39 checkpoints** : [ancien HANDOFF, commit immuable `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`](https://github.com/paulhug/programme-sport-lab/blob/2e6cba8acc3e7fcf65b050bd691ec587835d32d7/HANDOFF.md). Les preuves spécifiques demeurent dans `docs/evidence/`, `docs/contracts/`, Git et les PR ; ne pas réinjecter les 39 checkpoints ici.

## Acquis utiles
Moteur sportif déterministe, trajectoire multi-objectifs, course/force/grip, récupération, événements et calendrier, programmes HYROX, enchaînements multisport et adaptateurs/écrans candidats du lab. Source de vérité : implémentations réelles et matrices d'acceptation, pas un simple décompte de fichiers.
- Dernier candidat corrigé `2e6cba8a` : `SPORT-S-01/02` (encodage longueur-préfixe du digest, objectifs de charge et latéralité inclus), avec `DigestCollisionsTest`.
- Le commit auteur **annonce 1 514 tests exécutés, 0 échec** (1 415 engine-core, 96 domain-model, 3 content). Ce résultat n'est **pas encore une qualification indépendante**. Les anciens rapports de durcissement et le corps de la PR peuvent décrire une exécution antérieure non réalisée ; toujours identifier le SHA réellement testé.
- Rapport et scénario du cycle : [durcissement](docs/evidence/mistral-sport/DURCISSEMENT-12-FAMILLES-HANDOFF.md) et [matrice](docs/evidence/mistral-sport/DURCISSEMENT-12-FAMILLES-MATRICE.md). Leurs affirmations sont datées, pas un verdict sur le HEAD présent.


## Livraisons récentes (auteur)

- **L-ML-10** (HEAD courant) : réception Android L-ML-09 + parcours hebdomadaire multi-objectifs. Fiches L-ML-08/09 publiées dans `handoff/experience-2027` (PR documentaire programme-sport#32) — SHA inchangés. 6 contre-tests de compatibilité journal (sauvegarde chiffrée, import tardif sur PARTIAL préservé, états jamais fusionnés, records, prescription suivante, statistiques) + 4 tests de non-régression du parcours hebdo (course/grip/force/natation/clubs) ; aucune lacune moteur démontrée sur ce parcours. **1 596 tests JVM, 0 échec.** Rapport `docs/evidence/mistral-sport/RECEPTION-ANDROID-PARCOURS-HEBDO-L-ML-10.md`. **Qualification indépendante en attente.**

- **L-ML-09** (HEAD courant) : traçabilité des activités. Défaut démontré : `SessionReducer.activity()` journalisait une séance ABANDONED en `COMPLETED` — elle comptait comme réalisée partout. Correction : `ActivityState` étendu aux 7 états (PLANNED/PROPOSED/STARTED/COMPLETED/PARTIAL/ABANDONED/CANCELLED), `Activity.corrected` (rétro-compatible, prouvé), sémantique unique `ActivityFacts` (PARTIAL = séries faits mais séance non réussie ; ABANDONED = rien compté), 14 consommateurs migrés, 7 tests `ActivityTraceabilityTest`. **1 586 tests JVM, 0 échec.** Rapport `docs/evidence/mistral-sport/TRACABILITE-ACTIVITES-L-ML-09.md`. **Qualification indépendante en attente.**

- **L-ML-07** (`f6b78da`) : sortie longue 30/42 km suit le RÉEL démontré (cap dur 150 min), GripPrograms accepte hang_max sans attempt, 9 tests LongRunProgressionTest, 1 536 tests verts annoncés — **qualification indépendante en attente**.
- **L-ML-08** (HEAD courant) : progression longitudinale course. Frontière objectif long abaissée à 21 km (15 km garde le plafond 60 min) ; base = plus longue sortie DÉMONTRÉE (la plus récente ne rabaisse jamais un fait plus long, raison explicite). 8 simulations LongitudinalRunningProgressionTest (semi 10 sem, marathon 12 sem, interruption 2 sem, semaine contrainte natation/club/musculation, échéance rapprochée, débutant, calibration +10 %/110 %, prescription non réalisée jamais comptée). Exécution réelle : **1 579 tests JVM, 0 échec** (1 563 hérités + 16 nouveaux/revus ; modules domain-model, engine-core, content, map-v2, route-safety-v2, route-export-v2). Android non exécuté (SDK absent) — ne pas confondre. **Qualification indépendante en attente.**

## Verdicts récents (12 octobre 2026)

- **L-ML-04** (`2e6cba8`) : **PRÊT À INTÉGRER sous conditions** — Mistral Audit a exécuté 1 566 tests indépendants, zéro échec ; SPORT-S-01/02 clôturés par l'audit.
- **L-ML-05** (`de18852`) : MA-08 corrigé (fixture run52 reproductible, 1 549 tests exécutés par l'auteur) — PR documentaire #20, **qualification indépendante en attente**.
- **L-ML-06** (`3d87993`) : boucle sportive de bout en bout (11 scénarios, 1 560 tests) — PR documentaire #23, **qualification indépendante en attente**.
- **Sécurisation L-ML-06** (HEAD courant) : frontière banc/production clarifiée, séances effectuées distinctes des commencées/abandonnées, abandon sans série = commencée seulement, séries réelles conservées, import tardif = différence de qualités démontrée, test périmé = refus du spécifique + notice, natation/club = contraintes planification (sans bassin : aucune séance swim). 13 scénarios SportLoopTest, 1 527 tests verts.

## Admission et obstacles
- `L-ML-01` : SHA `881530f`, audit **BLOQUÉ** (SPORT-S-01/02). `L-ML-02` : `ee64333`, **BLOQUÉ**. `L-ML-03` : audit antérieur `325a322`, **BLOQUÉ**.
- `L-ML-04` : `2e6cba8a` **livré, non réaudité et non intégré** au constat. Corriger sur sa branche ne lève pas automatiquement un verdict sur un ancien SHA.
- Compilation/tests Android et validation Galaxy du candidat : **non démontrés**. Ne pas prétendre avoir livré le moteur à l'utilisateur.

## Travail suivant et responsabilités
1. Examiner les nouveaux verdicts [Mistral Audit](https://github.com/paulhug/programme-sport/tree/handoff/experience-2027/handoff/audit) sur les SHA correspondants. Corriger les défauts réellement confirmés dans **cette** branche, avec tests et fiches datés ; sinon continuer les besoins métier démontrés par `MISSION.md` et `ACCEPTANCE.md`.
2. Fournir les contrats, adaptateurs et fixtures aux propriétaires : **Claude** pour UX/pédagogie, **Grok** pour géométries, **Cursor** pour convergence Android. Pas de branche d'autrui modifiée.
3. Livrer les fiches dans `handoff/mistral-lab/` selon le protocole documentaire, via PR dédiée ; **Mistral Audit qualifie**, **Cursor assemble seulement les SHA admis**. Distinguer JVM, Robolectric, instrumentation, émulateur, Galaxy.

Interdits : fusion produit prématurée, APK/Release/secret/clé, données de santé personnelles, commande Git destructive. Une clôture de session est un checkpoint, pas une validation de l'application.
