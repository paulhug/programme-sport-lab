# CHECKPOINT 50 — DURÉE ACTIVE, PAUSES ET PROGRESSION MULTISPORT RÉELLE

Réponse à la dépendance métier identifiée par Work
(docs/contracts/OUTDOOR-JOURNAL-WORK-20261018.md) : la durée totale
départ→arrêt inclut les pauses ; les intervalles GPS de déplacement ne prouvent
pas une durée d'effort continue ; certaines sorties avec pause restaient exclues
des références automatiques pour éviter les résultats fictifs.

## SHA et périmètre
- Base : `33e7a90e469ccf73c845bb34572e33d8873b45df` (checkpoint 49B, vérifié).
- Branche indépendante `vibe/active-duration-50-ef47ff` — Sport 48/49B non
  retouchés (régression complète verte), PR #10 intacte.

## Livré
- **Modèle** : `Activity.activeDuration` (durée d'effort mesurée, pauses
  exclues) et `Activity.effortContinuity` (PAR_DEFAULT / CONTINUOUS /
  PAUSES_DECLARED / DATA_GAPS) — deux champs optionnels en FIN de constructeur :
  la rétrocompatibilité des appels positionnels d'Android est exacte.
- **Moteur** : `ActiveDuration` (module pur) — verdicts explicites par sortie :
  temps écoulé, durée active, continuité, admissibilité
  (ADMITTED_CONTINUOUS / ADMITTED_EFFORT_VOLUME / ADMITTED_ELAPSED_VOLUME /
  REJECTED), durée admissible, effort continu démontré (seulement justifié),
  raison affichable. Règles par discipline : la course exige un effort continu
  (pauses sans mesure → rejet ; pauses avec mesure active → volume d'effort,
  jamais une course continue) ; marche/randonnée/ruck/vélo/natation tolèrent
  les pauses en volume, durée active prioritaire, continuité non prétendue ;
  DATA_GAPS rejetés partout ; incohérence (active > écoulée × 1,05) rejetée,
  jamais corrigée.
- **Branchement** : EnduranceProgress (allure sur durée admissible — le temps
  de pause ne gonfle plus l'allure, les sorties rejetées ne nourrissent rien),
  RunSessionsOnDemand (sortie longue : base sur durée admissible ; refus sur
  temps écoulé gonflé), MultisportOnDemand (volumes démontrés et charge ruck
  sous condition de durée admissible), SessionOnDemand (course facile).
- **Contrat Work** : `docs/contracts/SPORT50-DUREE-ACTIVE-MISTRAL.md` — ce que
  la source doit fournir (durée active mesurée, continuité documentée,
  attestation PAS un guess), ce que le moteur ne fait jamais.

## Tests — 1489 exécutés, 0 échec
15 cas limites (`ActiveDurationTest`) + régression complète
(`:engine-core:test :domain-model:test :content:test`) : aucune invention
(vitesse, puissance, distance, charge, VMA), une sortie avec pause ne devient
jamais une course continue démontrée, comportement historique PAR_DEFAULT
exact (sorties 46-49B inchangées), garanties 48/49B conservées.

## Limites
- `CONTINUOUS` est une ATTESTATION de la source : le moteur la respecte mais ne
  la déduit pas ; en cas de doute, Work doit envoyer PAR_DEFAULT.
- La durée active reste une mesure de source : sans elle, aucune référence
  d'allure continue pour la course avec pauses — c'est dit, c'est honnête.
