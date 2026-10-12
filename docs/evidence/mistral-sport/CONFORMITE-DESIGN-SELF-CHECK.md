# Auto-contrôle de conformité au design system — avant audit indépendant

> Référence auditée par Mistral Audit : `mistral/sport-hardening-2027` @ `325a322`
> (PR #6 du lab). Ce document ne MODIFIE rien dans les moteurs/scènes : il consigne
> les vérifications objectives faites en préparation, pour faciliter le contrôle.
> Correction mineure résultante : clavier du champ date dans `GoalForm2027` (voir §3).

## 1. Vérifications objectives (critères §15 du kit, vérifiables par grep)

| Contrôle | Résultat |
|---|---|
| Couleurs hexadécimales en dur dans les 7 écrans | **0** (tout via `MaterialTheme.colorScheme.*`) |
| `Color.` hors jetons | **0** |
| Cibles ≥ 48 dp | portées par `heightIn(min = 48.dp)` sur chaque bouton/interrupteur ; `ListRow`/`Page` portent la leur au niveau du kit |
| Règle sportive dans un composable | **0** : chaque écran reçoit une scène calculée (moteurs : `SportHistory`, `DataGuard`, `ConnectorRegistry`, `Equipment`, `RunTrainingZones`, pack) |
| Formatage des durées | `HumanDuration.Precision.EXACT` dans les scènes (jamais de « 90 s » maison) |
| Formatage des prescriptions | Aucun réécrit : `Step.label()`/doses viennent des moteurs ; l'écran `Trajectory2027` affiche `DoseLine.doseFr` tel quel |
| `SubcomposeLayout` dans `LabelAndTrailing` | non utilisé |
| Paramètres nouveaux sans valeur par défaut | aucun composant partagé modifié ; aucun paramètre ajouté |
| États §7 | vide (`EmptyState`), prudence (encart `tertiaryContainer` : sauvegarde corrompue, staleFr, calibration), blocage (couleur `error` réservée aux saisies invalides du formulaire), jamais d'`error` pour une attente |
| Mouvement | aucun ajout (§10 : mouvement réduit = rien ne bouge) |

## 2. Vérifications statiques des scènes (détail par suite)

- `JournalScenesTest` (7) : vide honnête, planifiée ≠ réalisée, absence ≠ zéro,
  provenance/état dits, records = faits sourcés, déterminisme.
- `DataGuardScenesTest` (9) : jamais demandé ≠ refusé, conflits jamais tranchés,
  effacement dit + réversibilité tombstone, ids dupliqués refusés.
- `GoalFormScenesTest` (7) : validation jamais corrigée en silence, échéance passée
  refusée avec sa raison, priorité = programmation jamais intensité, reçu après effet.
- `EquipmentSourcesScenesTest` (6) : confirmé vs déclaré, paliers jamais par défaut,
  connecteurs disent pourquoi (jamais « non configuré »), fuseau/confidentialité dits.
- `RunTestScenesTest` (6) : protocoles réels du pack (`cooper_720`, `leger_20m`),
  comparabilité dite avec conséquence, zones FC depuis FC max MESURÉE uniquement,
  formules d'âge refusées.
- Aucun test exécuté (sandbox sans JDK/Gradle — revérifié).

## 3. Correction issue de l'auto-contrôle (commit séparé)

`GoalForm2027` : le champ échéance AAAA-MM-JJ utilisait `KeyboardType.Number`
(tirets inaccessibles) — corrigé vers `Text`, conformément à la règle des claviers
adaptés (`tools/check_field_keyboards.py`). Objectif, non esthétique.

## 4. Éléments signalés à l'audit, à ne pas compter comme oublis

R8/R9 (D1), R14 (D2), R17 (D4), R19 (D5) : décisions esthétiques Claude non publiées
(§14.2 du kit, matrice `FINALISATION-UI-2027-MATRICE.md`) — non commencés par
conformité, disponibles dès arbitrage.

## 5. Rappel des statuts — vocabulaire distinct

Développé (moteurs, scènes, écrans) · vérifié statiquement (grep + lectures de code
réel, signatures `Forms.kt`/`DecisionScene`/`DoseLine`/pack) · tests écrits (35 en UI,
170+ au total sur mes familles) · tests exécutés : NON ici (JVM/Gradle indisponibles) ·
banc desktop : non exécuté (outillage sandbox absent) · Robolectric/ART/Galaxy :
Cursor · relecture esthétique : Claude (3 arbitrages mineurs soumis) · audit
indépendant : EN COURS d'ouverture — ce document en est l'entrée.
