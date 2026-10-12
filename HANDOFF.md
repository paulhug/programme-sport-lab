# HANDOFF — reprise Outdoor

Document de reprise seulement. Les cycles G1 à G17 ne sont plus recopiés ici.

Version historique, figée avant ce nettoyage :
https://github.com/paulhug/programme-sport-lab/blob/50c70cfc9356d6cb0dbfdbf63db278a602cf1721/HANDOFF.md

Les mêmes faits restent dans les commits de `grok/outdoor-2027`, dans `docs/grok/OUTDOOR-2027-JOURNAL.md`, `QUALIFICATION-FAMILY6.md`, `CLOSURE-MATRIX.md`, `CONTRACT-WORK-OUTDOOR.md` et les études du même dossier.

## Où écrire

- Dépôt : `paulhug/programme-sport-lab`
- Branche de ce travail : `grok/outdoor-finalisation-2027`
- PR : [#7](https://github.com/paulhug/programme-sport-lab/pull/7), brouillon, base `grok/outdoor-2027`, non fusionnée
- `grok/outdoor-2027` et sa PR #3 ne sont pas déplacés
- Aucune fusion vers `main`, aucune APK

`AGENTS.md`, `MISSION.md` et `ACCEPTANCE.md` ont été synchronisés avec la branche de finalisation et la chaîne Mistral Audit → Cursor, sur autorisation explicite du propriétaire. Les branches historiques restent intactes.

## HEAD

Vérifié par Grok le 12 octobre 2026 avant nettoyage : code métier `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` ; nettoyage documentaire Grok au commit `af25645e736ea747dab255bb6ccfed6dc4ee22b6`. **Ne jamais traiter ces SHA comme le HEAD actuel sans nouveau fetch.**

| SHA | Rôle |
| --- | --- |
| `0a588e9df14ab3cabaedb0c4d843ce137796f4f9` | Base, branche `grok/outdoor-2027`, non réécrite |
| `31be421d049dd0f527a3abfaf40bff9ddabfff41` | Dernier SHA lu par Mistral Audit |
| `bb26a0716a1f987a8c41f5cfddb6d3a90fb73c04` | MA4-01 et MA4-03, non réaudité |
| `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` | Dernier SHA métier de ce bilan ; GEO-S-01 dans le code, non réaudité |

Un descendant n'hérite pas du verdict de son ancêtre.

## Fonctions disponibles

Héritées de `0a588e9`, non réécrites ici : recherche de lieux, parcours, GPX, hors ligne, guidage, tuiles, façade `OutdoorFacade`. Le détail est dans `docs/grok/CONTRACT-WORK-OUTDOOR.md`.

Ajoutées sur cette branche, paquet `com.programmesport.outing` :

- `CoursePlan` et `CourseFollow` : boucles explicites, suivi séparé du plan
- `ActivityRecorder` et `OutingStore` : enregistrement volontaire, journal sans purge automatique
- `GpxExchange` : échange GPX sans altitude inventée
- `FamilyLink` : lien vers calendrier et statistique, sans écrire dans ces familles

Contrats : `docs/grok/outing/CONTRACT.md`, `HANDOFF-MISTRAL.md`, `HANDOFF-CURSOR.md`.

Cette branche n'a pas d'écran. Les écrans R10 à R12 sont dans `paulhug/programme-sport`, pas ici.

## Tests réellement exécutés sur cette branche

| Test | Niveau | Résultat |
| --- | --- | --- |
| `OutingTest` | JVM, JDK 17 | 15/15, 0 échec |
| `HostileInputTest` | JVM, JDK 17 | 4/4, 0 échec |
| `StoreLockSymlinkTest` | JVM, sur `50c70cfc` | 2/2, 0 échec |
| `ArchiveAndLockQualifTest` | JVM, sur `50c70cfc` | 3/3, 0 échec |

Non exécutés sur ce HEAD : suite JVM complète, Robolectric, tests instrumentés, émulateur, Galaxy. `MapStyleTest` a été modifié pour MA4-01. Il n'a pas été relancé après ce changement.

Les totaux des cycles G1 à G16 (plus de 1 400 tests JVM, campagnes Robolectric) sont ceux de `grok/outdoor-2027`. Ils ne sont pas un résultat de ce HEAD.

## Verdicts d'audit

- `31be421` : Mistral Audit, cycle 4. Phrase : « conforme avec réserves, après verrouillage MA4-01 ». Le registre commun retient CORRECTIONS DEMANDÉES pour MA4-01. Ce n'est pas PRÊT À INTÉGRER.
- `0a588e9` : BLOQUÉ. GEO-S-01 et localisation instrumentée rouge. Preuve de la campagne : `docs/grok/evidence/android-emulator/`.
- `bb26a071` et `50c70cfc` : livrés, non audités.

## Obstacles encore ouverts

- **GEO-S-01.** Sur `0a588e9`, un `.lock` qui est un lien crée sa cible. `50c70cfc` refuse le lien et rouvre un fichier ordinaire. L'audit n'a pas nommé ce SHA. Le défaut reste ouvert jusqu'à ce mot.
- **MA4-01.** Sans l'archive Andorre, le test de style ne doit plus prendre Monaco comme oracle. C'est le changement de `bb26a071`. Non réaudité.
- **MA4-03.** La note « kit absent » est retirée de `docs/grok/DESIGN-KIT-CHECK.md`. Le kit v1.1 est `637c6d5` sur la branche Claude. Cela ne qualifie pas les écrans.
- **Localisation instrumentée.** 0 position reçue sur la campagne de l'ancêtre. Non rejouée ici. Cause non établie.
- **MA4-02.** Non mesuré.
- Pas de Galaxy. Pas de routage routier ni de TOP25 dans ce lot. Pas de navigation vocale.

## Dépendances

- **Mistral Audit** nomme `50c70cfc` avant toute intégration. Le compte rendu de ce fichier ne suffit pas.
- **Cursor** assemble seulement après le mot PRÊT À INTÉGRER. Il ne modifie pas cette branche. Les écrans R10 à R12 déjà assemblés viennent d'un autre SHA, `c25aff04`, pas de celui-ci.
- **Claude** garde les textes, les couleurs et les gestes. Les écrans d'enregistrement, de suivi et d'import GPX listés dans `DESIGN-KIT-CHECK.md` n'existent pas dans ce dépôt.

## Prochaine action

Attendre le réaudit de `50c70cfc`. Ne pas réécrire `grok/outdoor-2027`. Ne pas lancer R13 ni une nouvelle campagne tant que ce SHA n'est pas nommé.

## Reprise

```text
git fetch origin grok/outdoor-finalisation-2027
git status
git rev-parse HEAD
```

Le HEAD courant peut être plus récent que le dernier SHA métier cité ci-dessus : vérifier `origin` avant d'agir. Ne pas effacer les fichiers locaux non suivis ni réécrire l'historique.
