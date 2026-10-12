# HANDOFF opérationnel — Mistral Sport / Experience 2027
> État de reprise vérifié sur GitHub le 12/10/2026. Vérifier HEAD distant, branche, upstream et fichiers locaux avant toute écriture. Ce document n'est ni une décision d'audit ni un journal historique.

## Identité et sources
- Dépôt : `paulhug/programme-sport-lab`. **Branche d'écriture de cette session : `mistral/sport-hardening-2027`**, PR [#6](https://github.com/paulhug/programme-sport-lab/pull/6). HEAD métier vérifié avant ce nettoyage : `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`. Ne pas faire de reset vers ce SHA documentaire.
- Anciennes candidates **intactes et distinctes** : `mistral/sport-2027` (PR #4, `881530f`) et `mistral/sport-extended-2027` (PR #5, `ee64333`). Aucune écriture ou fusion de ces branches depuis cette session.
- Ordre de lecture : `AGENTS.md` → `MISSION.md` → `ACCEPTANCE.md` → ce HANDOFF → code/contrats/rapports du lot. Lois et frontières : `docs/source/`. Le protocole actuel des livraisons et le registre indépendant sont sur [`handoff/experience-2027`](https://github.com/paulhug/programme-sport/tree/handoff/experience-2027/handoff).
- **Archives complètes des 39 checkpoints** : [ancien HANDOFF, commit immuable `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`](https://github.com/paulhug/programme-sport-lab/blob/2e6cba8acc3e7fcf65b050bd691ec587835d32d7/HANDOFF.md). Les preuves spécifiques demeurent dans `docs/evidence/`, `docs/contracts/`, Git et les PR ; ne pas réinjecter les 39 checkpoints ici.

## Acquis utiles
Moteur sportif déterministe, trajectoire multi-objectifs, course/force/grip, récupération, événements et calendrier, programmes HYROX, enchaînements multisport et adaptateurs/écrans candidats du lab. Source de vérité : implémentations réelles et matrices d'acceptation, pas un simple décompte de fichiers.
- Dernier candidat corrigé `2e6cba8a` : `SPORT-S-01/02` (encodage longueur-préfixe du digest, objectifs de charge et latéralité inclus), avec `DigestCollisionsTest`.
- Le commit auteur **annonce 1 514 tests exécutés, 0 échec** (1 415 engine-core, 96 domain-model, 3 content). Ce résultat n'est **pas encore une qualification indépendante**. Les anciens rapports de durcissement et le corps de la PR peuvent décrire une exécution antérieure non réalisée ; toujours identifier le SHA réellement testé.
- Rapport et scénario du cycle : [durcissement](docs/evidence/mistral-sport/DURCISSEMENT-12-FAMILLES-HANDOFF.md) et [matrice](docs/evidence/mistral-sport/DURCISSEMENT-12-FAMILLES-MATRICE.md). Leurs affirmations sont datées, pas un verdict sur le HEAD présent.

## Admission et obstacles
- `L-ML-01` : SHA `881530f`, audit **BLOQUÉ** (SPORT-S-01/02). `L-ML-02` : `ee64333`, **BLOQUÉ**. `L-ML-03` : audit antérieur `325a322`, **BLOQUÉ**.
- `L-ML-04` : `2e6cba8a` **livré, non réaudité et non intégré** au constat. Corriger sur sa branche ne lève pas automatiquement un verdict sur un ancien SHA.
- Compilation/tests Android et validation Galaxy du candidat : **non démontrés**. Ne pas prétendre avoir livré le moteur à l'utilisateur.

## Travail suivant et responsabilités
1. Examiner les nouveaux verdicts [Mistral Audit](https://github.com/paulhug/programme-sport/tree/handoff/experience-2027/handoff/audit) sur les SHA correspondants. Corriger les défauts réellement confirmés dans **cette** branche, avec tests et fiches datés ; sinon continuer les besoins métier démontrés par `MISSION.md` et `ACCEPTANCE.md`.
2. Fournir les contrats, adaptateurs et fixtures aux propriétaires : **Claude** pour UX/pédagogie, **Grok** pour géométries, **Cursor** pour convergence Android. Pas de branche d'autrui modifiée.
3. Livrer les fiches dans `handoff/mistral-lab/` selon le protocole documentaire, via PR dédiée ; **Mistral Audit qualifie**, **Cursor assemble seulement les SHA admis**. Distinguer JVM, Robolectric, instrumentation, émulateur, Galaxy.

Interdits : fusion produit prématurée, APK/Release/secret/clé, données de santé personnelles, commande Git destructive. Une clôture de session est un checkpoint, pas une validation de l'application.
