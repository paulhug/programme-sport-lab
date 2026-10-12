# MATRICE DE DURCISSEMENT — 12 FAMILLES MISTRAL SPORT LAB

> Grand cycle de durcissement, branche `mistral/sport-hardening-2027` (créée depuis
> `ee64333`, SANS modifier la branche auditée `mistral/sport-extended-2027`).
> Statuts distingués systématiquement : **D**éveloppée · **Vs** vérifiée statiquement ·
> **Te** tests écrits · **Tx** tests exécutés · **Au** auditée indépendamment ·
> **In** intégrée Android. Le sandbox Mistral n'a ni JDK ni Gradle : aucun test
> n'y est exécuté ; l'exécution appartient à l'Audit/Cursor (commandes fournies).

| Famille | Moteurs (1-5 : branche PR #4, cp39) | Fonctionnalités clés | Risques principaux couverts | Statut |
|---|---|---|---|---|
| 1 Coach | `Coach`, `Engine`, `StructuredAvailability`, `AthleteProfile` | trajectoire glissante multi-objectifs, arbitrages, disponibilités | multi-objectifs simultanés, préférences, sans dette | D Vs Te — 1 245 tests verts à cp39 (Work), In non |
| 2 Course | `RunSessions`, `RunTrainingZones`, `RunningPrograms`, `BenchmarkEngine` | zones test-fondées, tests standardisés, allures chiffrées | allure sans référence = refus ; échauffement avec allure obligatoire | D Vs Te — idem |
| 3 Force | `Progression`, `PlateauResponse`, `WeightedPullups`, `GripPrograms` | paliers discrets, plateau, substitution par douleur, lesté | poids du corps vs lesté ; douleur causale ; matériel confirmé | D Vs Te — idem |
| 4 HYROX | `HyroxPrograms`, `WorkReference`, `ShuttleBenchmark` | stations guidées par l'historique, alternance anatomique | doses reprises jamais empilées ; stations sans preuve = refus | D Vs Te — idem |
| 5 Multisport | `MultisportContract`, `BrickPrograms`, `LongDistanceCalibration`, `BikeReferences` | triathlon/swimrun/bike-run, transitions, calibrage long | eau libre jamais implicite ; mesure vs annoncé ; palier unique | D Vs Te — idem |
| 7 Récupération | `RecoveryAdvisor` | charge 7j/28j, aigu/chronique, signaux physio optionnels, recommandations explicables | sans montre ; contradictions conservées ; redFlag = suspendre+avis médical ; pas de diagnostic | D Vs Te (17), durcie cp `ba1fc85` |
| 8 Santé connectée | `MultisourceActivities` + `SyncCore`/`HealthImport`/`ActivityFusion` | métriques unifiées avec provenance, correspondance à preuve suffisante, fusion avec journal | absent jamais fabriqué ; fusion à preuve insuffisante refusée ; valeurs écartées citées | D Vs Te (7) |
| 9 Séances en direct | `SessionReducer` + `LiveSessionResume` | exécution complète, reprise idempotente, résumé prévu/réalisé | identité depuis les actions ; reprise répétée sans duplication ; abandon verrouillé | D Vs Te (16), durcie cp `ba1fc85` |
| 10 Calendrier | `TrainingCalendar` | ordonnancement multi-objectifs, repos préservés, replanification | semaine toute en repos = refus ; re-proposition jamais dans le passé ; réalisées jamais re-proposées | D Vs Te (17), durcie cp `ba1fc85` |
| 12 Pédagogie | `TeachingEngine` + pack (202 ex., 109 termes, Claude UI) | briefing complet, 13 concepts × 3 niveaux, fiches | allures min/km obligatoires ; poids du corps explicite ; pack LU jamais modifié | D Vs Te (8) |
| 13 Stats/journal | `SportHistory` | volumes, records, progression, comparaisons, prévu/réalisé | imports dédupliqués (compteur corrigé ce cycle) ; corrections rétroactives suivies ; inconnu ≠ zéro | D Vs Te (18), correction ce cycle |
| 15 Sécurité données | `DataGuard` + `EncryptedBackup`/`Journal` | intégrité, restauration non destructive, migrations, rédaction, tombstone | corruption refusée ; écrasement silencieux impossible ; migrations restituables | D Vs Te (10) |

## Correction de ce cycle de durcissement (commit à venir)

- **13 — sémantique du compteur d'imports dédupliqués** : `coverage.deduplicatedImports`
  comptait toute fusion (y compris deux saisies manuelles proches). Corrigé : ne compte
  que les groupes fusionnés contenant réellement un import (identifiés via
  `rawObservationIds`). Test de non-régression : scénario B du durcissement.

## Scénarios inter-familles ajoutés (`HardeningScenariosTest`, 8 scénarios)

- **A — Ajout d'objectif HYROX sur un 5 km** : coach/calendrier/récupération/stats
  restent cohérents, aucune dette, aucun objectif perdu.
- **B — Import double (Samsung + Health Connect)** : record partagé = fusion justifiée ;
  activité différente = jamais fusionnée ; stats sans double comptage.
- **C — Programme interrompu** : pause, « redémarrage », reconstruction d'état, reprise,
  résumé et historique statistique cohérents avec les séries réellement réalisées.
- **D — Sauvegarde puis restauration antérieure** : conflit détecté (local plus récent
  jamais écrasé), archive corrompue refusée, aucune perte silencieuse.
- **E — Historique volumineux** (2 200 activités générées déterministes) : totaux
  cohérents, fusion ≤ compte brut, déterminisme, charge de récupération calculable.
- **F — Contraintes multiples** (course + musculation + natation + club + repos imposé) :
  aucune séance perdue, séances fixes préservées, dimanche sanctuarisé, surcharge DITE.
- **G — Suppression d'une séance planifiée** : stats sans total résiduel, annulation
  sans dette.
- **H — Changement de fuseau** : mêmes faits, frontières locales cohérentes, identités
  de séances préservées dans le calendrier.

## Exécution — distinction stricte

- Tests **écrits** : 12 familles couvertes (1-5 : héritage cp39 ; 7/9/10/13 : 78 + fix ;
  8/12/15 : 25 ; durcissement : 8 scénarios inter-familles + compteur corrigé).
- Tests **exécutés** : AUCUN dans le sandbox Mistral (ni JDK ni Gradle, ni root ni
  réseau). Les résultats cp39 (1 245 tests verts) sont l'exécution historique Work,
  pas la nôtre.
- Commandes de rejeu : `./gradlew :engine-core:test` + suites ciblées (voir HANDOFF).

## Frontières respectées

- `mistral/sport-extended-2027` (= SHA `ee64333`) : INTACTE — l'audit continue de
  l'examiner sans que son contenu change.
- Aucune branche d'un autre agent touchée ; pack de contenu intact ; aucune UI ;
  aucun assemblage Android ; aucune nouvelle famille.
