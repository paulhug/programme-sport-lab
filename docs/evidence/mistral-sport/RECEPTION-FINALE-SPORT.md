# RÉCEPTION FINALE DU DOMAINE SPORT — EXPERIENCE 2027

Dernier SHA fonctionnel : HEAD de `vibe/sport-reception-ef47ff` (branche propre
créée depuis l'état qualifié `72880c9` de `vibe/battery-54-ef47ff`, PR #19 ;
`mistral/sport-2027` reste figé à `1085cd2`/47B pour l'intégration Work —
divergence relevée et documentée).

## 1. Boucle métier complète — démontrée sur UN journal
`SportReceptionLoopTest` (10 étapes, preuve distincte des tests hérités) :
objectifs multiples (course priorité 1.2 > force 1.0) → évaluation de départ
(batterie partielle : Léger réalisé = référence VMA admissible à sa date,
tractions manquante = ni échec ni zéro) → Coach multisport (une trajectoire,
aucun programme empilé) → séance prescrite → activité réalisée (60 min
écoulées / 45 actives, pauses déclarées) → CHARGE (Engine.replay : la fatigue
vaut exactement celle de la jumelle 45 min continues — le temps de pause n'ajoute
rien) → RÉCUPÉRATION (CoachRecovery crédite la sortie admise) → PROGRESSION
(EnduranceProgress : allure 270 s/km sur la durée active, jamais gonflée) →
séances suivantes adaptées (re-prescription sur l'historique enrichi, sans
dette). Plus : club sans charge ni écriture, correction sans double comptage,
arrêt 40 jours → reprise prudente sans dette, matériel indisponible / douleur /
référence VMA manquante → refus honnêtes avec voies réelles, triathlon aux
allures chiffrées, facade SportDirector cohérent sur le même journal.

## 2. Revue contradictoire — oracles purifiés, aucun défaut moteur révélé
Trois attentes de test initiales étaient FAUSSES (allure corrigée 300 s/km et
non 180 ; fenêtre VMA évaluée à la date de la batterie ; oracle de fatigue
comparant des durées actives différentes) — corrigées avec leur justification.
Le moteur était cohérent à chaque étape : ce sont les oracles qui ont été
raffinés, pas les seuils. Aucune garantie modifiée pour faire passer un test.

## 3. Compatibilité Codex — preuves
- **Robolectric : 17 tests verts** sur le banc `sport-android-probe` réel,
  exécutés sur CETTE branche avec Sport 48-54 complet — compatibilité binaire
  des modèles prouvée (constructeurs positionnels Android intacts).
- `SportDirector` (facade) : UN appel `overview(...)` — Guide
  `docs/contracts/SPORT-INTEGRATION-GUIDE.md` (facade, contrats 46-54,
  invariants, exemples d'appel, limites).
- Points d'attention Codex déjà couverts par contrats/tests : stabilité des
  constructeurs (champs 50-54 en fin, défauts), null/données inconnues
  (EQUIPMENT_UNKNOWN, PAR_DEFAULT), fuseaux (timeZoneId + fuseau par
  engagement), durée active/continuité (contrat SPORT50), corrections sans
  double comptage (étape 6), absence de dette (étape 7), comparaisons de tests
  (mêmes protocoles uniquement, contrat SPORT54).

## 4. Limites de plateforme — honnêtes et transférées
- **Tests instrumentés (androidTest)** : compilés, NON exécutés — aucun
  appareil/émulateur dans cet environnement. Robolectric = preuve maximale
  ici ; exécution sur appareil = responsabilité Work/Galaxy (contrat existe).
- **Escalade** : prescription refusée (aucune fiche technique au catalogue) —
  pratique libre enregistrable ; extension = contenu catalogue, pas moteur.
- **Aerobic non arbitré** dans le planning : `disciplineProvider` explicite
  fourni — décision UI, documentée.
- **Récurrences multi-semaines** : non gérées (hebdomadaire seul) — extension
  future documentée, aucun parcours utilisateur cassé.
- **Natation** : endurance en piscine surveillée uniquement ; eau libre hors
  validation (règle pack inchangée).

## 5. Recommandations de réception
1. Codex intègre depuis cette branche (ou merge battery-54 → sport-reception) ;
2. renseigner `Settings.timeZoneId` depuis l'appareil au premier lancement ;
3. exécuter `:sport-android-probe:testDebugUnitTest` sur l'environnement Work
   (SDK requis, `local.properties` ignoré) — les 17 tests doivent rester verts ;
4. exécuter les androidTest sur appareil/Galaxy (niveau de preuve suivant) ;
5. en cas de défaut remonté : reproduction sur cette branche → correctif + test
   témoin + SHA exploitable (processus déjà appliqué au complément Sport 54).
