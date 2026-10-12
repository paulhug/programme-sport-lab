# PROVENANCE — fixture `run52-public-trek` (anomalie MA-08)

## Ce que c'est

Réponses de l'API publique **Géoportail / IGN** (`data.geopf.fr/navigation/itineraire`,
ressource `bdtopo-pgr`, profil `pedestrian`), collectées le **4 octobre 2026** et archivées
par Work puis publiées dans le lab par Grok (commit `a588f00`, branche `grok/outdoor-2027`).
Itinéraire public réel : Guillestre → Ceillac → Lac Miroir → Lac Sainte-Anne →
Saint-Véran → Ceillac, 5 tronçons, aucune altitude (relief non téléchargé).

## Droits

Données **IGN / BDTOPO sous Licence Ouverte 2.0 (Etalab)** — réutilisation libre,
y compris commerciale, avec mention de la paternité. Les fichiers `leg-*.json` sont les
réponses brutes ; cette mention en est la patrimonialité. Aucune donnée personnelle :
itinéraire de cols publics, aucune trace utilisateur.

## Pourquoi cette copie existe (MA-08)

Les suites `map-v2` et `route-export-v2` (`PublicTrek.kt`) et `route-safety-v2`
(`SafetyReport.kt`, `SegmentConfidenceTest.kt`) lisent
`connectors/src/test/resources/run52-public-trek` **par remontée de répertoire depuis
`user.dir`** — une ressource locale implicite hors de leurs modules. La fixture ne vit
naturellement que sur les branches Grok (lab `grok/outdoor-2027`) et le dépôt principal
(`cursor/android-convergence-2027`, `chatgpt/samsung-health-android-043`) : sur
`mistral/sport-hardening-2027`, tout test la consommant échouait avec
`NoSuchElementException` (MA-08 : dépendance non reproductible).

Cette copie rend la dépendance **reproductible sur la branche de cette session** sans
fusion entre branches : import des 7 fichiers **à l'identique octet pour octet** depuis
`origin/grok/outdoor-2027` (commit `a588f00` de Grok, propriétaire de la famille Outdoor —
aucune écriture sur sa branche), intégrité vérifiée ci-dessous contre le manifest
`downloads.json` qui accompagne la fixture.

## Intégrité (vérifiée le 12/10/2026, post-import)

| Fichier | SHA-256 (manifest = calculé) | Octets |
| --- | --- | --- |
| leg-0.json | 492c6a956c3bf430e59d4d9304e62de727740f59070d2321b1575b45861dfa0e | 66 550 |
| leg-1.json | 92c56d30cd76e2da… | 30 616 |
| leg-2.json | e7d7c3014f25b0b4… | 19 067 |
| leg-3.json | 7849417b60d7ae95… | 123 193 |
| leg-4.json | 430086d930f6b653… | 92 850 |

Sources de vérité alternatives (sans cette copie) :
`git show origin/grok/outdoor-2027:connectors/src/test/resources/run52-public-trek/<fichier>`
ou, sur le dépôt principal, la même arborescence sur `cursor/android-convergence-2027`.

## Reproduction du contrôle

```bash
python3 - <<'EOF'
import json, hashlib, glob
d = json.load(open('connectors/src/test/resources/run52-public-trek/downloads.json'))
ok = all(hashlib.sha256(open(f"connectors/src/test/resources/run52-public-trek/leg-{x['leg']}.json","rb").read()).hexdigest() == x["sha256"] for x in d)
print("MA-08 intégrité fixture:", "OK" if ok else "ÉCHEC")
EOF
```
