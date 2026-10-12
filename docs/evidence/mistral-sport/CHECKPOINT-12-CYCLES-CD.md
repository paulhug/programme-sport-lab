# Checkpoint 12 (SPORT INTELLIGENCE 2027) — Cycles C-D : triathlon réel, swimrun, composition libre, banc 18 mois

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base vérifiée : `990f2e3`.

## Cycle C — lacunes constatées puis corrigées (vérifiées sur HEAD avant correction)

| Lacune constatée par la direction | Correction |
| --- | --- |
| Catalogue incapable de prescrire la natation | `swim_freestyle` ajouté au pack **1.7.0** (fiche technique complète : setup, exécution, étapes, checks, respiration, erreurs, plus facile, sécurité « bassin surveillé uniquement, pas d'eau libre », progression « une variable à la fois », source) + équipement `pool` (« accès à un bassin, à confirmer »). Empreinte SHA-256 régénérée ; `ContentPack.parse` valide toujours le contenu. Prescription en **durée** ; aucune allure min/100 m sans test natation (dit dans la consigne). |
| Vélo sans vitesse/puissance fondées | inchangé et dit : durée seule — la métrique km/h/watts existe dans `PhaseMetrics` mais reste null tant qu'aucune référence mesurée n'est déclarée. |
| SWIMRUN = 2 phases | composition **S,R,S,R** (4 phases, ordres 1-4, répétitions dites dans les raisons). |
| CUSTOM prédéfini | `customPhases: List<String>?` : **composition libre** (répétitions et ordre quelconques) ; refus propre d'une seule discipline ou d'une discipline inconnue. |
| TRIATHLON inexistant | `Kind.TRIATHLON` : **swim→bike→run** prescrit avec piscine confirmée ; refus ciblé sans piscine, le brick vélo-course reste disponible. |
| Restriction natation | douleur épaule/dos (`zone`) → phase natation bloquée avec raison ciblée. |

## Chaînes réelles éprouvées (pas des fonctions isolées)

- **Réalisation d'une phase natation** → expositions `swim_freestyle` avec `phaseId` (zéro double comptage) ; prescription d'origine (`targets`) → repère complet (`WorkReference.issues` vide) ; **correction** d'une série lue sans rien fabriquer.
- **Import tardif** : date de **réalisation** conservée ; **aucun transfert natation→course** fabriqué (reprise reste « Référence à construire ») — le moteur ne convertit rien.
- **Absence ≠ zéro** : activité sans séries → aucune exposition.

## Cycle D — banc 18 mois (`LongitudinalRobustnessTest`, 6 tests)

Préparation triathlon simulée sur **550 jours** (natation/vélo/course + tests périodiques, **interruption de 9 semaines**) :

1. avant l'interruption : trajectoire saine ;
2. **pendant** : « Reprise progressive : travail difficile ou spécifique **suspendu** », test trop ancien dit, volume plafonné — aucune dette ;
3. fin : le test périmé supprime le spécifique, l'endurance reste ;
4. import tardif : date de réalisation conservée ;
5. correction : le volume proposé ne peut pas augmenter ;
6. déterminisme à chaque étape.

## Tests et non-régression

- `MultisportContractTest` : **21 verts** (dont 8 nouveaux : triathlon, piscine, swimrun, compositions, restriction, réalisation+correction, import tardif).
- Banc Android : **17 Robolectric verts** (triathlon natation prescrite en durée, aucune allure inventée).
- **engine-core : 1 091 tests, 0 échec** (1 067 base + 24). `--dependency-verification=strict`.
- Preuves Android — niveaux exacts inchangés : compilation ✓, Robolectric ✓ (17), instrumentés **compilés** (4), émulateur ✗ (KVM), appareil/Galaxy ✗ (Work).

## Suites (prochain cycle)

Objectif « triathlon » dédié avec `GoalProgress` par phase ; références vélo fondées ;
contre-épreuves d'adjacence des transitions et bornes de métriques ; club + indisponibilités simultanées.
