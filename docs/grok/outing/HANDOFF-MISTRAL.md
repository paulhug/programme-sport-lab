# Pour Mistral Audit

Dépôt `paulhug/programme-sport-lab`.
Branche `grok/outdoor-finalisation-2027`.
Base de la PR : `grok/outdoor-2027` au SHA `0a588e9df14ab3cabaedb0c4d843ce137796f4f9`, laissé intact.
Aucun rapport P0 ou P1 Outdoor n'était disponible au moment de ce lot.

## À contrôler

1. Une boucle répétée trois fois a une distance triple, et une seule copie de la géométrie.
2. Un aller-retour double un chemin fourni. Deux points sans chemin n'ont pas de distance inventée.
3. Un saut GPS, un trou de plus de 30 s, une précision > 40 m et un point hors ordre ne créent pas de vitesse ni de distance.
4. Une pause d'une heure n'entre pas dans le temps en mouvement. Un fuseau différent sur le même instant ne change pas la durée.
5. Le journal relu après un nouvel objet reprend la distance, puis `deleteRecording` retire le résumé et le journal.
6. Le suivi hors parcours ne modifie pas la géométrie prévue.
7. Un GPX réimporté a la même empreinte. Un vélo n'est pas relié à une séance de course.

## Preuve exécutée

JVM : `OutingTest`, 15 tests, 0 échec.
Commande : `gradle :osm-topology-lab:test --tests com.programmesport.outing.OutingTest`
JDK 17. Hors ligne après le premier téléchargement des dépendances.

## Non exécuté

- Suite JVM complète du module (plus de 1 400 tests) : non relancée.
- Robolectric : non exécuté.
- Tests instrumentés Android : non exécutés.
- Aucun appareil, aucun Galaxy, aucune position GPS réelle.

## Limites

Pas de routage routier, pas de TOP25, pas de courbes inventées, pas de navigation vocale. Les plafonds de vitesse sont des garde-fous, pas des performances mesurées sur le terrain.
