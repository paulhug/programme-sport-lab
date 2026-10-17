# Protocole Cursor — écart visuel d'environ 200 m

12 octobre 2026. Branche labo `grok/outdoor-finalisation-2027`, SHA `5510c2d6feb788c1913c9ef9a18cc3592f6ddcfb`. Ne pas modifier cette branche. Ne pas fusionner.
Le classeur `PositionFidelity` ne remplace pas `OutdoorPositionDiagnostic`. Il dit seulement si deux points déjà connus sont le même endroit, un écart plus grand que le rayon, un ordre d'axes inversé, ou un décalage d'écran à un zoom donné.

## À mesurer sur Galaxy, sans inventer de référence

Mode développeur, diagnostic déjà en place. Inclinaison laissée à 0 (les gestes d'inclinaison sont déjà coupés). Suivi de caméra actif. Attendre un fix dont le diagnostic affiche un âge court.

1. Noter, sans les recopier dans un journal : coordonnées Android, coordonnées du marqueur, `markerDistanceM`, `projectionRoundTripM`, caméra, zoom, orientation, âge, rayon.
2. Classer :
   - `markerDistanceM` > 1 m : le renderer n'a pas reçu le fix. Rapporter les deux points. Ne pas les « corriger ».
   - `projectionRoundTripM` > 1 m : la projection écran de MapLibre ne s'inverse pas. Noter pixels, zoom, orientation.
   - Les deux écarts ≈ 0 et la caméra loin du fix : carte libre ou marge. Le centre de l'écran n'est pas la position. Ce n'est pas un GPS faux.
   - Les deux écarts ≈ 0, et une référence saisie par la personne (pas par le programme) est à ~200 m alors que le rayon est ~4 m : les coordonnées et le symbole concordent. Le désaccord est hors de cette projection. Le noter à part : fond de carte, autre objet (départ, étiquette, commune), ou fix GNSS. Le rayon de 4 m ne tranche pas.
3. Refaire au zoom 12, 15 et 18. Un écart qui diminue comme `1/2^zoom` est un décalage de pixels (étiquette, rayon de cercle). Un écart qui reste ~200 m est géographique.
4. Refaire orientation 0° puis 90°, suivi actif. Le cercle ancré sur le point ne doit pas changer de coordonnées. Une étiquette `icon-anchor: left` avec `icon-offset` n'est pas le point bleu.
5. Tuile : MapLibre compte le zoom sur 512 px, le canevas de repli sur 256 px. Huit pixels au zoom 12 valent environ 200 m en tuile 256 et environ la moitié en tuile 512, à la latitude 44,66°. Ne pas convertir un écart au doigt sans dire laquelle.
6. Ne pas comparer le point bleu au départ du parcours ni au centre d'une commune. Ne pas traiter le disque de 4 m comme la position vraie.
7. Ne pas lancer un nouvel appel IGN, BRouter ou OSM pour ce contrôle.

## Hors de ce protocole

Pas de correctif de datum dans le labo : aucun chemin NTF ou Lambert n'a été trouvé dans le calcul testé. Pas de seconde géométrie d'itinéraire. Le lot réseau `5bafb27` ne fournit pas un tracé de remplacement.
