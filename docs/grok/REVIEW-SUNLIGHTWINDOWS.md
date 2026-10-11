# Revue Grok — `SunlightWindows` (commit `b176c31`, auteur Mistral)

Date : 11/10/2026, ~13 h 40 (Europe/Paris). Code de Mistral **non modifié, non retiré**. Décision d'intégration : Work (technique) et Claude (expérience).

## 1. Incident et séparation des branches (vérifié par `git log` sur `origin`)
- `b176c31` (`SunlightWindows`, 3 fichiers) : auteur « Vibe Nuage Agent <vibe@mistral.ai> », 11:06 UTC, sur `grok/outdoor-2027` par erreur de mandat (directive du coordinateur, commentaire 6108524525).
- **`a588f00` (build lab, 10:46 UTC) est aussi de Mistral** et précède les commits Grok sur cette branche ; il n'avait pas été signalé jusqu'ici.
- Après `b176c31`, seuls des commits « Grok Bot » sont sur `grok/outdoor-2027` (jusqu'à `4a9067a`, sauvegardé dans `safety/2026-10-11-outdoor-pre-repair`).
- `mistral/sport-2027` porte désormais les commits Mistral (`1b153aa`, 11:24 UTC). Une branche `rescue/mistral-wrong-branch-2026-10-11` pointe sur `b176c31`.

## 2. Exactitude astronomique — mesurée contre une référence indépendante
Référence : `engine-core/src/test/.../review/NoaaSolarReference.kt`, réécriture des équations publiées du **NOAA Solar Calculator** (domaine public), avec recherche des passages d'horizon **à la minute** (indépendante du balayage horaire et de la bissection de Mistral). Test : `SunlightWindowsReviewTest`.

| Contrôle | Résultat |
|---|---|
| 16 lieux (Paris, Greenwich, Quito, Nairobi, Sydney, Ushuaia, Suva, Taveuni 179,95° O, Honolulu, Tokyo, Anchorage, Reykjavik, Tromsø, Longyearbyen, McMurdo, La Paz) × 73 jours de 2026 | **écart max 1,02 min**, 0 écart > 2 min, 0 divergence de présence lever/coucher (y compris débuts/fins de jour et nuit polaires) |
| 21 nuits de moins d'une heure (65,5–66,5° N, juin) | 0 manquée |
| Antiméridien ±179,95° | mêmes instants à la minute près |
| Changement d'heure (Paris, 25/10) | aucun effet : API en UTC seulement, correct |

Conclusion : le **calcul astronomique est juste** dans ces cas (bien mieux que ±4 min).

## 3. Défauts et risques
1. **DÉFAUT (plan)** : départ **après le coucher** → le « coucher » retenu est celui du **lendemain**, donc `finishesInDaylight = true` et la note dit « Fin estimée avant le coucher du soleil » pour une sortie entièrement de nuit (Paris 21/12, départ 18:00 UTC, 2 h). La note ajoute bien « sortie de nuit dès le départ », d'où un message contradictoire. Test `DEFAUT plan - depart apres le coucher...` (vérifie la présence du défaut ; à inverser après correction).
2. Risque théorique : le balayage horaire peut manquer deux passages d'horizon séparés de moins d'une heure ; non observé sur 21 nuits courtes de la référence.
3. Relief ignoré : horizon de montagne non pris en compte (dit dans le checkpoint Mistral) ; important en vallée alpine, andine, himalayenne.
4. `dayWindow(instant)` choisit le jour **solaire** le plus proche de l'instant : Work doit passer le midi local du jour civil voulu, sinon un instant proche de minuit local peut désigner la veille ou le lendemain.

## 4. Tests de Mistral
9 tests, justes mais peu nombreux (6 lieux, dates choisies) ; tolérance ±4 min. **Provenance incohérente** : le test dit « valeurs NOAA réimplémentées en Python », le checkpoint dit « suncalc.js exécuté en Node », l'en-tête du code dit « ±1 min sur sept cas ». **Aucun script de référence n'est versionné** : les valeurs attendues ne sont pas reproductibles depuis le dépôt (la référence NOAA ajoutée ici y remédie).

## 5. Provenance et licence du code
- Coefficients Meeus (*Astronomical Algorithms*) : formules publiées, pas de code copié identifiable.
- Construction du transit (`0.0009`, `J0`, `floor(x + 0,5)`) **reprise de suncalc.js** (BSD-2-Clause, © Vladimir Agafonkin). Fragment très court, mais si Work le considère comme dérivé, la mention BSD-2 doit figurer dans les notices de licence. **À arbitrer par Work / propriétaire.**

## 6. Recouvrement avec `OutdoorPreparation` (Claude)
- Le contrat `OUTDOOR-2027.md` (§7, l. 146–159) annonce `OutdoorPreparationTest` avec « coucher du soleil à ±4 min et jour polaire ».
- **La source de `OutdoorPreparation` n'est pas dans le laboratoire** : doublon ni prouvé ni exclu.
- Apports propres de `SunlightWindows` si Claude n'a pas d'équivalent : antiméridien traité par jour solaire, nuit polaire, `latestDepartureUtcMillis`, refus de conclure sans durée.
- Recommandation : garder comme **candidat** ; Claude compare avec sa source ; Work choisit **une seule** implémentation et la corrige (défaut 3.1). Retrait sélectif éventuel plus tard, rien de destructif maintenant.

## Correctif CE4 — 11/10/2026 (Grok, sur autorisation explicite du propriétaire)
Code d'origine de Mistral (`b176c31`) conservé dans l'historique ; correctif en commit séparé, sans réécriture.
- **Défaut** (aussi reproduit par Work, CE4) : un départ de nuit était comparé au **prochain** coucher (celui du lendemain),
  donc « fin avant le coucher » pour une sortie entièrement nocturne (Paris 22:00 UTC, 30 min).
- **Correctif** : pour un départ de nuit, arrivée « de jour » ⇔ après le prochain lever ET avant le coucher qui le suit ;
  heure limite de départ non définie (null) ; notes FR distinctes (entièrement de nuit / lever traversé / coucher suivant dépassé
  / aucun lever sous 48 h). Départs de jour, jour et nuit polaires : comportement inchangé.
- **Preuves** (JVM) : test de revue inversé (DÉFAUT → CORRIGÉ) ; CE4 Work en assertion réelle ; `SunlightNightDepartureTest` :
  oracle NOAA sur 600 départs nocturnes aléatoires dans 8 lieux (Paris, Sydney, Ushuaïa, Reykjavik, Singapour, Fidji ±180°,
  Tokyo ; cas à ±4 min d'un passage écartés), nuit/jour polaires (Tromsø), hémisphère sud avec traversée du lever, antiméridien,
  nuit du passage à l'heure d'été + 4 fuseaux par défaut (aucun effet), bornes ±10 min du lever NOAA. Comparaisons NOAA
  existantes toujours vertes.
