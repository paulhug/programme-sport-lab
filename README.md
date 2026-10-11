> **Statut de ce document : provenance historique du laboratoire (avant lancement des agents).** Les phrases « agents non encore lancés » et « tests non exécutés » sont obsolètes. **Pour travailler aujourd'hui sur cette branche, lire [AGENTS.md](AGENTS.md), [MISSION.md](MISSION.md), [ACCEPTANCE.md](ACCEPTANCE.md), [HANDOFF.md](HANDOFF.md).** Ne pas réinitialiser des travaux existants.

# Programme Sport Lab — laboratoire multi-agents (privé)

**Opérationnel pour la préparation et la connexion ; agents externes non encore lancés.** Ce dépôt distinct contient de vrais modules et tests Kotlin de Programme Sport, un plan directeur, deux mandats de grands chantiers et les contrats Claude nécessaires. Il ne doit jamais remplacer le produit Android.

## Commencer
1. **Provenance et limites** : [SOURCE-MANIFEST.md](SOURCE-MANIFEST.md) — **334 fichiers originaux copiés à l'identique** et SHA de chaque arbre Git revérifié.
2. **Gouvernance** : [docs/DIRECTION-PROGRAMME-2027.md](docs/DIRECTION-PROGRAMME-2027.md) et [AGENTS.md](AGENTS.md).
3. **Mistral** : [mandates/MANDAT-MISTRAL-SPORT-2027.md](mandates/MANDAT-MISTRAL-SPORT-2027.md). Travail sur la branche `mistral/sport-2027` uniquement.
4. **Grok** : [mandates/MANDAT-GROK-OUTDOOR-2027.md](mandates/MANDAT-GROK-OUTDOOR-2027.md). Travail sur la branche `grok/outdoor-2027` uniquement.
5. **Build et tests** : [docs/BUILD-LAB.md](docs/BUILD-LAB.md). Gradle 9.6/JDK17 ; les tests du laboratoire **n'ont pas encore été exécutés** dans la session de préparation.

## Matériel disponible

- `domain-model/`, `engine-core/`, `content/` : vraies définitions, moteurs sportifs, objectifs, course, journaux et catalogue ; tests de référence inclus.
- `map-v2/`, `route-safety-v2/`, `route-export-v2/` : véritables moteurs géographiques purs, validation de praticabilité et exports ; jeux de traces publiques d'origine présents dans `engine-core/src/test/resources`.
- `docs/contracts/` : copies **datées** des contrats de Claude, distinctes du code Work.
- `docs/source/platform/` : trois connecteurs Work en **référence non compilée** pour éviter de créer une plateforme Android concurrente.
- `docs/evidence/assistant-benchmark/` : fixtures enregistrées utilisées par la suite `engine-core`.

Les dossiers originaux présents ont la même empreinte de tree Git que leurs homologues du produit Work au SHA `103205be27c1d6afe764ee242d492ff8febf9b2c`. Il n'y a ni clé Preview, ni données de santé privées, ni application Android signable.

## Travail autonome, retour maîtrisé

Chaque agent assume **un programme complet**, peut organiser ses sous-chantiers, développer, tester, documenter et publier des checkpoints, sans se limiter à des micro-tâches. Il ne dispose pas d'un droit d'intégration dans `paulhug/programme-sport`. Une PR du laboratoire est un **candidat technique**, relu puis porté sélectivement par Work ; Claude décide toujours les choix Experience.

**Mise en route :** le propriétaire doit connecter les comptes Mistral/Grok uniquement à ce dépôt privé. Aucune connexion n'est accordée par le simple fait que ces fichiers existent. Pas de Copilot Pro requis, pas de workflow Actions ni de nouvelle bêta créés ici.

Suivi : [Direction générale #3](https://github.com/paulhug/programme-sport/issues/3) · [Mistral #4](https://github.com/paulhug/programme-sport/issues/4) · [Grok #5](https://github.com/paulhug/programme-sport/issues/5).
