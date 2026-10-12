# INCIDENT DE LANCEMENT — REPRISE SÛRE MISTRAL SPORT 2027
Date : 11 octobre 2026. Document de coordination ajouté uniquement sur la branche `mistral/sport-2027`.

## 1. Constat et portée
Le propriétaire signale que la session Mistral a reçu par erreur le prompt Grok Outdoor et s'est placée sur `grok/outdoor-2027`. Ce signalement concerne la session de l'agent ; il ne prouve pas à lui seul que des commits Mistral ont été poussés. Dernier contrôle GitHub lors de la réparation : la branche Mistral était encore identique au `main` du laboratoire à `3cfd577d28c17a911b811dd6f84a0f0fea2f808c`.

La branche `grok/outdoor-2027` appartient exclusivement à Grok Bot. Le coordinateur a créé une sauvegarde non destructive `safety/2026-10-11-outdoor-pre-repair`, pointant sur `4a9067a9dd69896fa9e6a84a63254e901393251e`. Cette sauvegarde couvre les commits présents à cet instant, pas le travail local non publié.

## 2. ARRÊT DE SÉCURITÉ avant toute modification
1. Afficher la branche active, les remotes, l'état local et les derniers commits (lecture seule). Vérifier que le dépôt est `paulhug/programme-sport-lab`.
2. Si la branche active est `grok/outdoor-2027` : **ne pas écrire, ne pas faire de push, ne pas fusionner, ne pas réinitialiser cette branche**. Ne pas poursuivre la mission Outdoor.
3. Si des travaux Mistral existent localement et ne sont pas publiés, les conserver d'abord hors de la branche Grok dans une branche de secours distincte (ex. `rescue/mistral-wrong-branch-2026-10-11`) après inspection des fichiers et des secrets. En cas de doute, arrêter sans opération destructive et fournir le statut exact au propriétaire. Un simple `git stash` non poussé n'est pas une sauvegarde durable dans un environnement éphémère.
4. Si des commits ont déjà été poussés par erreur sur Grok, relever leurs SHA et les fichiers, mais **ne pas les annuler**. Le coordinateur arbitrera une éventuelle extraction sélective après revue. Aucun `reset --hard`, rebase forcé, `push --force` ou suppression.
5. Pour reprendre : `git fetch origin`, puis `git switch mistral/sport-2027` et `git pull --ff-only origin mistral/sport-2027` seulement si l'arbre de travail est propre et la sauvegarde du travail utile a été effectuée. Contrôler immédiatement `git branch --show-current`, l'upstream et les remotes.
6. À chaque push Mistral, vérifier et viser explicitement `origin HEAD:refs/heads/mistral/sport-2027`. Ne jamais viser une autre branche.

## 3. MANDAT CORRECT — SPORT EXCLUSIVEMENT
La source du mandat complet est `mandates/MANDAT-MISTRAL-SPORT-2027.md`, associée à l'issue https://github.com/paulhug/programme-sport-lab/issues/1.
Mistral mène le grand chantier de **moteur de préparation sportive adaptative** : objectifs multiples et priorités, tests Luc Léger et Cooper, préparation des courses 5/10/15/21/30/42 km et distances personnalisées selon les contrats, charge et force, tractions/pompes/grip, HYROX, récupération, douleurs/restrictions, matériel, historique et confiance des observations.

**Ne pas créer un second coach ou une application concurrente.** Réutiliser le vrai code `domain-model/`, `engine-core/`, `content/`, ainsi que `Coach`, `RunningPrograms`, `GoalPrograms`, `GoalProgress`, `SessionReducer` et les contrats de Claude déjà présents.
Une séance doit permettre de relier objectif -> référence réelle -> prescription complète -> séance effectuée -> progression mesurée sans confondre prévu et réalisé. Toute course : plage/cible d'allure explicite ou incapacité de prescrire explicitée. Tout exercice chargé : charge et unité/convention précises, sans invention ; sans charge externe : préciser « poids du corps ». Échauffements, mobilité et retours au calme réellement développés.

Claude garde l'UX/UI, l'éditorial et la 3D. Work garde Android, Samsung/Health Connect, sécurité, CI, intégration et Galaxy. Grok garde Outdoor ; Mistral n'y intervient plus.
Travail exclusif sur `mistral/sport-2027`. PR candidate vers `main` du **labo** seulement, jamais fusion automatique. Pas d'accès aux secrets ou données de santé personnelles, pas d'APK, pas de publication.

## 4. RÉCEPTION ET CONTRÔLES
Avant le développement : confirmer en quelques lignes `repo`, `branch`, `HEAD`, `upstream`, `git status`, existence ou absence de travail local issu de l'erreur, et les contrats lus.
Ensuite : construire/tester les modules Kotlin/JVM avec JDK 17 et Gradle 9.6 officiel, `--dependency-verification=strict` si possible ; publier de vrais jalons fonctionnels SPORT, preuves, tests, limites et notes de portage Work. Tests JVM ≠ Android ≠ Galaxy.
Faire de grands lots cohérents ; ne pas s'arrêter après une micro-correction, ne pas générer de micro-bêta.
Le propriétaire est le seul arbitre des changements de rôles, secrets, permissions, achats ou publication.
