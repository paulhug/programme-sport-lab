# Pour Cursor

Ne pas intégrer avant la qualification Mistral. Pas d'APK dans ce lot.

## À raccorder

- Afficher un `CoursePlan` et appeler `addStage`, `removeStage`, `replacePoint`, `insertPoint`, `removePoint`.
- Lancer `ActivityRecorder.start` seulement sur une action explicite. Envoyer les fixes Android tels quels, avec leur précision et leur altitude si le fournisseur en donne une.
- Persister avec `OutingStore`. Ne pas ajouter de purge. La suppression passe par `deleteRecording` ou `deletePlan`.
- En cas de processus tué, relire `readJournal` puis `restore`.
- Afficher `CourseFollow.Progress` à côté de la trace réelle. Ne pas remplacer le plan par cette trace.
- Importer et exporter avec `GpxExchange`. Si `alreadyImported` est vrai, ne pas créer une seconde séance.
- Avant d'écrire une statistique, lire `FamilyLink.statFamily`. Un vélo ne va pas dans la course.
- La localisation Android reste `LocationPolicy` : session `RECORDING` ou `GUIDANCE`, service de premier plan, rien en dehors.

## Dépendances

Le module est `osm-topology-lab`, paquet `com.programmesport.outing`. Il utilise `GeoPoint` et `RouteMath.destination` seulement dans les tests. Aucune clé, aucun fournisseur payant, aucune tuile téléchargée.

## Tests à relancer après intégration

`gradle :osm-topology-lab:test --tests com.programmesport.outing.OutingTest`

Puis la suite du module, Robolectric et les instrumentés, qui n'ont pas été rejoués ici.
