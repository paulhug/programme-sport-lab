# Étude de faisabilité — TCX, FIT, Garmin, Samsung (aucune dépendance ajoutée, rien activé)

Mandat §3.C : « TCX cours à timestamps artificiels, FIT SDK, synchronisation directe Garmin/Samsung nécessitent une décision/licence/API adéquate ; ne pas activer seuls ».

- **TCX (Garmin Training Center Database v2)** : dans le schéma public `https://www8.garmin.com/xmlschemas/TrainingCenterDatabasev2.xsd` (consulté le 11/10/2026), `Trackpoint_t` impose l'élément `Time` (`xsd:dateTime`, sans `minOccurs="0"`). Un parcours prévu exporté en TCX exigerait donc des **heures fabriquées**, contraire au mandat (« ne doit pas recevoir une fausse heure de passage »). Faisable techniquement sans dépendance (XML), **bloqué par la règle produit** : décision Claude/propriétaire si l'on accepte des heures explicitement fictives et signalées.
- **FIT** : format binaire Garmin ; le SDK officiel est distribué sous la licence propre de Garmin (FIT Protocol License) — décision licence propriétaire avant toute intégration ; une écriture maison du format est possible mais doit être validée sur montres réelles (Work).
- **Garmin Connect (cours)** : envoi direct par API réservé aux programmes partenaires Garmin — nouveau fournisseur, comptes et autorisations : propriétaire.
- **Samsung Health / Health Connect** : Health Connect expose des itinéraires d'**exercices réalisés** (`ExerciseRoute`) ; y écrire un parcours prévu le ferait passer pour une activité réalisée — contraire au mandat. Pas de voie identifiée pour un « parcours à suivre » ; à confirmer par Work.
- **Recommandation** : rester sur GPX 1.1 (+ GeoJSON) via `route-export-v2` ; ouvrir une décision propriétaire seulement pour FIT (licence) si un besoin montre est confirmé.
