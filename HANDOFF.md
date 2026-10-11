# HANDOFF — MISTRAL VIBE · SPORT INTELLIGENCE 2027
**Reprise opérationnelle — préparée par la coordination le 11/10/2026.** État fondé sur GitHub **distant** ; la coordination n'a pas inspecté le workspace local Mistral. **À mettre à jour par Mistral après chaque grand cycle.**

## Identité et règle de reprise
- Repo : `paulhug/programme-sport-lab` ; **branche exclusive d'écriture `mistral/sport-2027`**. PR #4 vers `main` du LAB, en brouillon, jamais fusionnée automatiquement.
- Dernier commit **fonctionnel** vérifié lors de cette passation : `3ee3d122ca709b598ec5fd657d200bec83fda705` (cycles C-D Sport Intelligence, pack 1.7.0). Plusieurs commits documentaires peuvent suivre : **ne jamais faire de reset vers ce SHA**. Vérifier branche/HEAD/upstream/état local/remotes ; sauvegarder les modifications non publiées avant de synchroniser avec GitHub.
- Lire `AGENTS.md`, `MISSION.md`, `ACCEPTANCE.md`, **ce HANDOFF**, puis vrais contrats/code. `mandates/MANDAT-MISTRAL-SPORT-2027.md`, `README.md` et documents de lancement = provenance historique ; états « non connectés » sont caducs. Se conformer aux lois et frontières produit dans `docs/source`, aux contrats Claude de `docs/contracts` (snapshots datés).
- Work et Claude peuvent avancer pendant le travail. Lire leurs derniers HEAD/raccords via accès autorisé, ne pas prétendre que le snapshot du lab est le dernier produit.

## Acquis SPORT du LAB à conserver
- Moteurs de course, force, grip, objectifs, historiques du snapshot + `HyroxPrograms`, `GripPrograms`, règles de progression et exposition, raccord multi-objectifs `Coach.build`. `CoachRecovery`, `Progression.advise`, `Engine.replay` restent source commune, pas de deuxième Coach.
- `MultisportContract`, `BrickPrograms`, intégration de premiers enchaînements au Coach ; phases/identités/transition, charge et allure avec convention, décisions prudentes. Pack `content` 1.7.0 : `swim_freestyle` **en piscine surveillée**, pas preuve natation eau libre. TRIATHLON swim→bike→run, swimrun S,R,S,R, composition libre sur fondation SPORT ; contrats géométrie vers Grok et persistance vers Work.
- Cycles C-D dernier SHA code `3ee3d122` : scénarios 550 jours (natation, vélo, course, arrêt 9 semaines), test natation absent → pas d'allure inventée ; prescriptions/mesures par phase, corrections et import tardif, notion de journal sans dette.
- Derniers niveaux déclarés par Mistral : `engine-core` **1 091 tests** (dont 60 nouveaux par rapport au snapshot initial 1 031), **17 tests Robolectric exécutés**, **4 tests Android instrumentés compilés mais NON exécutés** faute de KVM. Les résultats réels du Galaxy/Work sont absents. Garder les preuves dans `docs/evidence/mistral-sport/`.
- `Activity.targets` doit conserver la prescription originale afin qu'une exposition soit complète/comparable ; doc `CONTRATS-INTEGRATION-WORK.md`, `CONTRAT-MULTISPORT-GROK-WORK.md`, `CHECKPOINT-9-ANDROID-PROBE.md` et checkpoints 10–12.

## Lacunes à traiter tant que faisables dans le domaine SPORT
1. **Trajectoire sportive pleinement adaptative** : objectifs concurrents endurance/tests/force/grip/HYROX/triathlon, natation et sports de club, suivi de charge et récupération prudente, absence de semaines forcées/dette. Scénarios multi-mois/pluriannuels avec changements d'échéances, matériel et épreuves.
2. **Références par discipline** : preuves de pace course, natation min/100 m (si test valide), vélo km/h/watts (si mesure comparable), charges avec conventions ou poids du corps ; tests périmés, multi-sport enchaîné, progression vérifiable, pas de conversion implicite natation↔course.
3. **Boucle réalisée et progression** : prescription par phase → événement réalisé et daté → corrections/import tardif → `Engine.replay` / `GoalProgress` / `Progression.advise` → nouveaux objectifs, sans double comptage ni disparition de prescriptions d'origine. Éprouver une correction sur **une phase** et préserver les autres.
4. **Qualité/sécurité** : détails de séance (échauffement, technique, repères, séries/charges/repos, étirements), restrictions/douleurs/red flags, absence de références, reprises longues, échéances civiles et conflits. Règles de prudence déclarées ≠ validation médicale ou coefficient physiologique prouvé.
5. **Contrat et preuve Android** : `sport-android-probe` compare vrais modules Kotlin ; ne pas renommer les 17 Robolectric en instrumentation Android. Instruments présents compilés non exécutés ; préparer les vrais tests et contrats de publication tardive/persistance/annulation que Work pourra exécuter, sans reconstruire son runtime.

Ce ne sont pas cinq microtickets finaux : chaque cycle examine le mandat entier et développe ce qui manque réellement. Interdire les jeux de tests qui déclarent la totalité réussie après un simple plan `TRIATHLON` sans réalisation/progression démontrée.

## Relations et contraintes
- **Grok** fournit les géométries multisport, distances et transitions, pas les références sportives ; vérifier régulièrement `docs/grok/GEO-CONTRACT-MISTRAL.md` si visible par la branche ou via GitHub. Documenter les correspondances et contradictions plutôt que supposer deux modèles identiques.
- **Claude** définit l'expérience et les explications ; **Work** intègre les sources/sauvegardes/Samsung/Health Connect et qualifie Android/Galaxy. Préparer entrées/sorties stables, fixtures et changements de comportement ; ne pas modifier leur code/branches.
- Les seuils d'exposition/retour et dose ont une dimension heuristique ; leur origine/validité doit être explicite. Pas de secrets, achat, permission santé nouvelle, diagnostic médical, APK, Release ou merge.
- L'ancien incident de mauvaise branche est documenté dans `docs/coordination/REPRISE-SURE-MISTRAL-SPORT-2026-10-11.md`. **Toujours contrôler branche et cible de push explicitement**, ne jamais toucher Grok.

## Modèle de mise à jour À CHAQUE CHECKPOINT
```text
HEAD réel / branche / upstream / fichiers locaux préservés :
Manque métier démontré + référence dans MISSION.md :
Code et tests réellement changés, SHA exact :
Scénario objectif→référence→prescription→réalisé→correction→progression :
Contre-tests, non-régression et distinction tests hérités/nouveaux :
Preuve : JVM | Robolectric | instrumenté réel | appareil | Galaxy | intégré :
Interdits/non-prétentions, limitations, règles heuristiques explicites :
Contrats/adaptateurs pour Work/Claude/Grok :
Lacunes encore réalisables et PROCHAIN CYCLE CHOISI AUTONOMEMENT :
En cas d'interruption : sauvegardes et reprise exacte :
```
**Terminer une liste locale ou une session n'est pas terminer Sport Intelligence.** Une clôture de programme répond aux six questions d'`ACCEPTANCE.md` ; aucun « PR prête à fusionner » sans revue Work.
