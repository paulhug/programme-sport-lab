# Lot SEC-01 — pré-audit sécurité

Date : 2026-10-12. Branche : `grok/outdoor-finalisation-2027`.
Aucun rapport Mistral Audit P0 ou P1 n'était disponible dans les dépôts accessibles.

## Examiné

| Zone | Résultat |
|---|---|
| Secrets dans le labo | Aucun jeton réel. Deux mots de passe de test, marqués synthétiques. |
| `GpxImport` et `SafeXml` | Entités externes déjà refusées. |
| `MultisportGpx.read` avec DTD fichier | Le marqueur local n'est pas ressorti. `GpxImport` refuse le DTD avant le second lecteur. Non confirmé comme fuite sur JDK 17. |
| Journal d'enregistrement | Défaut confirmé, corrigé ici. |
| Texte des positions | Défaut confirmé, corrigé ici. |
| Familles Mistral, Claude, Cursor, Android | Non modifiées. Pas de relecture appareil. |

## Défauts confirmés et corrigés

1. **P2 — journal interrompu.** Une dernière ligne incomplète faisait échouer toute la relecture. Les lignes complètes précédentes sont maintenant conservées. La ligne cassée est ignorée, pas réparée.
2. **P2 — positions dans le texte de diagnostic.** `GpsSample.toString()` affichait latitude et longitude. Le texte masque maintenant la position, comme les autres types du labo.
3. **P2 — lien symbolique.** L'ajout au journal suit désormais le fichier sans suivre un lien.

## Non confirmé

Le second lecteur SAX de `GpxReceivedTimes` ne répète pas les drapeaux de `GpxImport`. Sur le chemin public `MultisportGpx.read`, le fichier hostile a été refusé avant. Pas de correctif élargi sans preuve d'exploitation.

## Tests exécutés

`HostileInputTest` et `OutingTest`, JVM, JDK 17.
Non exécutés : suite complète, Robolectric, instrumentés, appareil.

## Résiduel

Pas de mesure mémoire sur un historique de plusieurs années. Pas d'essai de charge concurrente multi-processus sur le nouveau journal. La cartographie TOP25 et le routage restent absents, ce n'est pas une faille.
