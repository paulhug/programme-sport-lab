# ACCEPTANCE — RÉCEPTION ET CALIBRATION D'UN AGENT RESPONSABLE DE DOMAINE
**Doctrine commune à Grok Bot et Mistral — 11/10/2026.** Appliquer avec la `MISSION.md` de **la branche actuelle**. Cette grille ne permet pas de toucher à d'autres branches ni de livrer l'APK.

> **Ce qui compte : un comportement fonctionnel démontré + des garanties préservées + une intégration techniquement préparée. Pas le nombre de minutes, fichiers, lignes, commits, cases ou tests existants rejoués.**

## 1. États de travail — ne jamais les confondre
| Déclaration | Sens autorisé | Ce qu'elle n'autorise pas |
|---|---|---|
| **Checkpoint N livré** | Sous-ensemble codé, éprouvé au niveau indiqué et sauvegardé | Pas « mission entière terminée » |
| **Cycle A/B/C clos** | Critères explicites de CE cycle vérifiés ; autres cycles identifiés | Pas arrêt si lacune accessible restante |
| **Session/quota interrompu** | Environnement arrêté, `HANDOFF.md` et travaux utiles sauvegardés | Pas « programme fini » |
| **Périmètre LAB candidat à Mistral Audit** | Matrice fonctionnelle couverte, contre-épreuves faites, limitations externes justifiées | Pas intégré Android ; audit indépendant puis intégration Cursor requis |
| **Intégré / testé Galaxy / livré** | Preuves d'intégration de Cursor et recette réelle sur Galaxy par le propriétaire | Un agent lab ne peut pas se l'attribuer |

## 2. Parcours d'acceptation d'UNE fonctionnalité
1. **Besoins réels :** rattacher l'élément à un scénario utilisateur et aux contrats source ; citer les fichiers/SHAs exacts. Montrer quelle lacune existait avant modification. Une classe ou un générateur vide n'est pas un résultat utilisateur.
2. **Chaîne complète :** faire fonctionner les entrées et événements successifs par **les vraies implémentations**, pas uniquement de faux stubs qui renvoient des résultats attendus. Pour ce qui exige réellement Android/HTTP/UX, isoler ces parties et prouver l'adaptateur/contrat exécutable de son ressort.
3. **Oracles indépendants :** confronter à une référence pertinente, à des invariants ou à une implémentation indépendante ; relever au moins les hypothèses critiques susceptibles d'être fausses, pas des tests écrits seulement pour confirmer le code.
4. **Échec et correction :** données manquantes, contradictoires, modifiées, import tardif, annulation/résultat périmé, volumes, licences/sécurité. Les inconnues restent inconnues ; une correction conserve le cas rouge original comme témoin.
5. **Compatibilité :** tests hérités pertinents, contrats, unités/provenance, comparaison des HEAD Cursor et Claude disponibles. Ne pas masquer une régression par changement de fixture ou de seuil sans justification. Donner résultats **par catégorie**, avec nouveaux tests séparés des tests hérités.
6. **Portage anticipé :** API/contrats/sources nécessaires à Cursor, états/explications pour Claude et échanges entre domaines (Grok↔Mistral). Fournir contre-tests et étapes de raccordement, pas « Cursor fera tout ».
7. **Preuve de plateforme exacte :** codé ≠ compilé ≠ JVM ≠ Robolectric ≠ instrumentation exécutée ≠ appareil ≠ Galaxy ≠ intégré produit. Indiquer runtime, SDK, machine, commandes et preuve ou impossibilité vérifiée.
8. **Prochaine lacune :** après ce checkpoint, examiner la `MISSION.md` complète et la matrice. **Si une lacune de son domaine reste utile et réalisable, commencer le prochain lot sans demander la permission.**

## 3. Matrice de couverture obligatoire
Maintenir dans `HANDOFF.md` ou les preuves de domaine un tableau vivant de cette forme :
`Parcours | modèle | algorithme | chaîne bout-à-bout | vraies données/références | contre-épreuves | Android (niveau) | portage Cursor/Claude/autre | statut / lacune / prochain acte`.

Statuts d'une exigence :
- **Réalisé et démontré** : preuve citée avec SHA, tests exécutés, limites exactes.
- **Partiel / prototype** : contrat ou modèle seul, bout-à-bout incomplet ; prochaine étape précise.
- **À faire — réalisable ici** : pas de raison d'arrêter ; prioriser/faire.
- **Bloqué extérieur** : décision, appareil, licence, fournisseur ou permission spécifique ; preuve du blocage et tâche parallèle.
- **Hors périmètre** : propriétaire du domaine nommé et relais précis ; pas d'accès forcé.

**Règle :** un bout-à-bout qui s'arrête au contrat candidat est au mieux partiel si le reste (hors Android final) pouvait être développé dans le lab. Ne pas cocher « achevé » parce qu'un format ou un test existe.

## 4. Indicateurs de montée en compétence (revue régulière)
Pour chaque domaine, donner une appréciation `non observé / partiel / démontré` avec **une preuve** :
- **Autonomie :** trouve et prend en charge une lacune importante non explicitement découpée par le propriétaire.
- **Diagnostic :** conserve le défaut initial, identifie la cause, teste une alternative justifiée.
- **Profondeur :** développe et vérifie le cycle complet, ses modifications/corrections et ses cas contradictoires.
- **Anticipation :** produit un contrat/adaptateur/fixture que Cursor/Claude/l'autre domaine peut effectivement utiliser.
- **Fiabilité :** sépare réalité, simulation, métriques inconnues, garanties et niveaux d'exécution ; pas de résultats exagérés.
- **Continuité :** n'arrête pas après un checklist interne, laisse `HANDOFF.md` à jour, ne perd pas de modifications.

La revue de compétence doit tenir compte de **la difficulté réelle** et des restrictions d'environnement. Ne pas viser artificiellement un nombre de commits, de minutes ou de tests. Le retour Cursor/Claude après portage constitue une épreuve externe importante, sans leur confier d'audit non demandé.

## 5. Revue avant « mission finie »
Avant toute déclaration de clôture, l'agent doit **relire `MISSION.md` entière** et répondre dans le HANDOFF à ces questions :
1. Quelles capacités sont encore seulement des modèles/squelettes ? Quelles chaînes complètes sont démontrées ?
2. Quelles lacunes fonctionnelles de mon domaine restent **réalisables** sans nouveau droit/outil ? Pourquoi ne sont-elles pas traitées ?
3. Quels cas adverses pourraient invalider mon implémentation ? Quelles preuves indépendantes les couvrent ?
4. Que reste-t-il à préparer pour éviter à Cursor/Claude de refaire ma recherche (formats, contrats, erreurs, tests, migration candidate) ?
5. Pourquoi ma proposition ne peut-elle pas être utilisée immédiatement dans le produit ? Le blocage vient-il réellement du domaine d'un autre agent ?
6. Quelle est la prochaine opération autonome prioritaire ? Si aucune, justifier **chaque** blocage restant.

Ne terminer que si **aucune progression utile propre au domaine n'est réalisable** dans l'environnement ou si la session/quota s'arrête. Dans ce dernier cas, **handoff de reprise, non rapport de mission achevée**.

## 6. Autorisations et coût
Les choix techniques réversibles du domaine sont délégués. Pas de secrets, données personnelles, paiement, serveur payant, nouveau fournisseur en production, changements de permissions, workflow Actions potentiellement facturable activé, modification `main` produit/lab, fusion, clé Preview, Release ou APK utilisateur sans décision adéquate.

Les tests « tous possibles » = pertinents, accessibles, reproductibles et proportionnés, pas une infinité d'essais. **Ne pas masquer le blocage KVM** ni affirmer le test sur Galaxy ; préparer un banc ciblé et un protocole de réception Cursor, puis poursuivre son propre domaine.
