# Preuves — exceptions contradictoires d'engagement (SportPlanner.plan, P2)

Base : `463ac5df0bc052d2c794cba7483c261fe885c80e` (PR #31). Données 100 % synthétiques. JDK 17, `--dependency-verification=strict`, `--rerun-tasks`.

Le même fichier `SportPlannerContradictoryExceptionsTest` (API antérieure seulement) a été exécuté sur la base (`avant/`), puis sur la branche (`apres/`). Les constats bruts de la base, obtenus avec une sonde non versionnée, sont dans `avant/constats-base.txt`.

| Cas | Avant (base #31) | Après |
|---|---|---|
| C1 annulé + déplacé (jeu 18:00 → ven 18:00) | ÉCHEC : occurrence « annulée » portant un `movedTo` ; vendredi occupé, jeudi libre ; course proposée jeu 18:00 ; rien n'est dit | OK : occurrence non placée, jeudi et vendredi bloqués, contradiction dite avec ids |
| C2 deux déplacements (ven / sam) | ÉCHEC : le 1er de la liste gagne en silence ; séance posée sur l'autre cible ; l'ordre de la liste change le résultat | OK : aucune cible choisie, les 3 créneaux bloqués, résultat indépendant de l'ordre |
| C3 doublons identiques (3 annulations ; 2 déplacements identiques) | OK | OK : dédoublonnés, aucune contradiction inventée |
| C4 déplacé puis annulé (aucun horodatage dans le modèle) | ÉCHEC : rien n'est dit, cible occupée | OK : même plan dans les deux ordres, contradiction dite |
| C5 origine hors horizon, déplacée dedans + annulée | ÉCHEC : occurrence « annulée + déplacée » exposée | OK : contradiction unique, cible bloquée ; déplacement seul inchangé (#28) |
| C6a cible ambiguë 25/10/2026 02:30 + annulation | ÉCHEC : origine sam 18:00 libre, course proposée | OK : origine + intervalle d'incertitude 00:30Z–02:30Z bloqués |
| C6b cible inexistante 28/03/2027 02:30 vs dim 18:00 | ÉCHEC : 2e déplacement ignoré ; séance posée dim 18:00, sur sa cible | OK : tout bloqué, contradiction dite |
| C7 exceptions anciennes restaurées (aller-retour JSON Codec) | ÉCHEC | OK : exceptions intactes, traitées comme C1 |
| C8 correction : rétablir la date puis annuler OU déplacer | OK | OK : comportement normal |

Avant : 9 tests, 7 échecs. Après : 9/9, plus `SportPlannerContradictionsStructureTest` 3/3 (sortie structurée `Plan.contradictions`, absente de la base).
