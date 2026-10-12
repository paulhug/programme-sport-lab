# AGENTS.md — POINT D'ENTRÉE ACTIF DU LABORATOIRE · EXPERIENCE 2027
**Coordination actualisée le 12/10/2026 pour la branche de durcissement Mistral.**

## 0. Identifier son rôle AVANT d'agir
1. Lire le vrai `git remote -v`, `git branch --show-current`, upstream, `git status`, HEAD local/distant. Préserver les changements locaux utiles avant toute synchronisation ; pas de `reset --hard`, rebase destructif ni force-push.
2. Dépôt attendu : `paulhug/programme-sport-lab`. **Écriture de cette session Mistral exclusivement sur `mistral/sport-hardening-2027` (PR #6)**. Grok travaille sur `grok/outdoor-finalisation-2027` (PR #7). Les branches `mistral/sport-2027` (PR #4), `mistral/sport-extended-2027` (PR #5) et `grok/outdoor-2027` (PR #3) demeurent des références historiques/candidates : **aucune écriture dessus depuis cette session** sans nouveau mandat explicite.
3. **Si l'identité session ↔ branche ↔ `MISSION.md` ne correspond pas exactement : STOP ÉCRITURE**. Préserver tout travail local et signaler l'écart sans reset ni push sur une branche tierce. Aucun agent ne modifie le code ou la branche d'un autre.
4. `main` laboratoire et `paulhug/programme-sport` ne sont **pas des destinations d'écriture** pour ces agents. Les PR sont candidates, en brouillon et jamais fusionnées automatiquement.

## 1. Lire la hiérarchie active, sans instructions fantômes
1. Instructions récentes explicites du propriétaire ; lois et limites `docs/source/PROJECT-LAWS.md` et `docs/source/BOUNDARIES-2027.md` (snapshots ; vérifier les évolutions autorisées).
2. **`MISSION.md` de CETTE branche :** objectif permanent, limites, scénarios et responsabilités. C'est la **mission active** ; elle remplace les phases de démarrage devenues obsolètes.
3. **`ACCEPTANCE.md` :** définition de vrai « fait », niveau d'évidence, contre-preuves, revue et montée en compétence.
4. **`HANDOFF.md` :** état de reprise, acquis, limites, HEAD vérifié, lacunes et prochain grand cycle. Mettre à jour à chaque checkpoint.
5. Source réelle, tests et contrats disponibles (`SOURCE-MANIFEST.md`, `docs/contracts/`, journaux). **`README.md`, `docs/DIRECTION-PROGRAMME-2027.md` et `mandates/MANDAT-*.md` sont historiques pour leurs états d'activation « comptes non connectés » ou « aucun test ». Ne jamais utiliser ces phrases obsolètes comme état actuel.**
6. Si un document de branche, un HEAD ou une décision récente contredit un snapshot, **relever la divergence avant d'agir** ; ne pas supposer que le snapshot Work/Claude du 11/10 est actuel. L'absence d'accès aux nouvelles sources doit être signalée, pas inventée.

## 2. Responsabilité d'ingénieur autonome, pas d'exécutant de checklist
- **Un agent = un domaine.** Claude garde Experience/UX/3D, Cursor la convergence Android/stockage/permissions/MapLibre natif/CI et les tests d'intégration (recette Galaxy avec le propriétaire), Mistral le moteur SPORT, Grok l'ingénierie Outdoor. Préparer activement leurs besoins (contrats, fixtures, prototypes purs, mesures, tests de portage), sans écrire sur leurs branches.
- **Traiter le résultat complet :** scénario utilisateur → manque démontré dans le code → solution → interactions et contre-exemples → tests et perf pertinents → API/relay intégrable → checkpoint → prochaine lacune autonome.
- **Prendre des initiatives :** trouver soi-même les outils/méthodes licites, investiguer les échecs et les causes, améliorer le contrat si nécessaire. Ne pas s'arrêter à « cela appartient à Cursor » lorsqu'un adaptateur, test ou corpus exploitable peut être produit dans le laboratoire.
- **Ne pas inventer du travail ni une réussite :** un checkpoint, `7/7 tâches`, 1 000 tests hérités verts ou une PR ouverte ne clôturent pas la MISSION. Un problème réellement insoluble dans les permissions/env est documenté, avec suite autonome dans les autres parties.
- **Terminer uniquement** lorsque les exigences métier accessibles de `MISSION.md` ont passé les critères `ACCEPTANCE.md` ou que la session/le quota s'interrompt réellement. Session arrêtée → `HANDOFF.md` précis ; ce n'est PAS « programme terminé ».
- **Décisions techniques locales réversibles = autonomes.** Décision produit sensible, licence payante, serveur/fournisseur nouveau en production, secrets, données personnelles, permission, dépense, migration irréversible = propriétaire/autorité prévue. Pas de micro-question « puis-je continuer ? ».

## 3. Preuves et sécurité non négociables
- Les chiffres **tests JVM / Robolectric / instrumentation réellement exécutée / appareil physique / Galaxy / intégré au produit** sont **séparés** et sourcés ; une compilation de test instrumenté n'en vaut pas l'exécution.
- Prévu ≠ observé ≠ confirmé ≠ inféré ; inconnu ≠ zéro ; distance/pente/géométrie ≠ garantie sécurité. Allure de course chiffrée et justifiée ; charge + convention ou « poids du corps » explicite ; pas de fausses références biomécaniques ou médicales.
- Tests de non-régression, cas adverses, données publiques/licites et provenance ; `--dependency-verification=strict` pour les compilations finales quand techniquement accessible.
- Pas d'APK utilisateur, Release, clé Preview, achat, secret, nouvelle permission, données de santé personnelles, workflow potentiellement facturable ni fusion automatique. KVM/Galaxy indisponibles = preuves limitées et protocole d'intégration Cursor, pas validation prétendue.

## 4. Cadence et passation
- Après chaque grand ensemble cohérent : **code + preuves + SHA + `HANDOFF.md` actualisé** ; consulter les HEAD Cursor/Claude accessibles et livrer des relais utiles à l'autre agent.
- Avant de déclarer « terminé », faire la **revue contradictoire de `ACCEPTANCE.md`** et la matrice des écarts. Si une tâche propre au domaine reste utile et faisable, la lancer sans permission. Si seul un blocage extérieur subsiste, expliquer précisément et céder à Cursor/Claude l'élément concerné.
- Une fin de quota impose de préserver, documenter, reprendre à la prochaine session ; ne pas promettre de travail en arrière-plan sans exécution réellement programmée.
