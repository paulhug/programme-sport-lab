#!/usr/bin/env python3
"""Dérive des TSV compacts depuis les dumps GeoNames (CC BY 4.0) téléchargés UNE fois dans ~/data/geonames.
Sortie : base (cities500 mondial) et packs régionaux (pays : classes P, A, T, H, L).
Colonnes : id name lat lon fclass fcode cc admin1 admin2 admin4 pop wikidata altnames
altnames = 'lang:nom' séparés par '|' (lang vide si non étiquetée). Codes non-linguistiques (post, link, iata...) exclus."""
import sys, zipfile, io, os, collections
D = os.path.expanduser('~/data/geonames')
NONLANG = {'post', 'link', 'iata', 'icao', 'faac', 'tcid', 'abbr', 'wkdt', 'unlc', 'fr_1793', 'phon', 'piny'}
def rows(path):
    with open(path, encoding='utf-8') as f:
        for line in f:
            c = line.rstrip('\n').split('\t')
            if len(c) >= 19: yield c
places = {}  # id -> (pack, cols)
for c in rows(f'{D}/cities500.txt'): places[c[0]] = ('base', c)
for cc in sys.argv[1:]:
    for c in rows(f'{D}/{cc.lower()}/{cc}.txt'):
        if c[6] in 'PATHL' and c[0] not in places: places[c[0]] = (cc, c)
alt = collections.defaultdict(list); wk = {}
with zipfile.ZipFile(f'{D}/alternateNamesV2.zip') as z:
    with z.open('alternateNamesV2.txt') as f:
        for line in io.TextIOWrapper(f, encoding='utf-8'):
            a = line.rstrip('\n').split('\t')
            gid = a[1]
            if gid not in places: continue
            lang = a[2]
            if lang == 'wkdt': wk[gid] = a[3]; continue
            if lang in NONLANG or len(a[3]) > 120: continue
            # Nom historique (isHistoric=1, ex. Bombay -> Mumbai) : conservé sous la langue « hist » pour être trouvé,
            # jamais retenu comme nom français affiché.
            if len(a) > 7 and a[7] == '1': lang = 'hist'
            alt[gid].append(f"{lang}:{a[3]}")
out = {}
for gid, (pack, c) in places.items():
    names = alt.get(gid, [])
    seen = set(); keep = []
    for n in names:
        k = n.split(':', 1)[1]
        if k not in seen and k != c[1]: seen.add(k); keep.append(n.replace('|', ' ').replace('\t', ' '))
    out.setdefault(pack, []).append('\t'.join([gid, c[1], c[4], c[5], c[6], c[7], c[8], c[10], c[11], c[13], c[14] or '0', wk.get(gid, ''), '|'.join(keep[:200])]))
for pack, lines in out.items():
    with open(f'{D}/derived-{pack}.tsv', 'w', encoding='utf-8') as f: f.write('\n'.join(lines) + '\n')
    print(pack, len(lines))
