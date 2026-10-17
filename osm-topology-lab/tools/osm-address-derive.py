"""Dérive un pack d'adresses compact d'un extrait OSM .pbf (Geofabrik). Licence des données : ODbL 1.0
(© contributeurs OpenStreetMap) ; le TSV produit est une base dérivée => redistribuée sous ODbL.
Colonnes : osm_id  kind(addr|street)  housenumber  street  postcode  city  lat  lon
Usage : python osm-address-derive.py in.osm.pbf out.tsv"""
import sys, osmium
class H(osmium.SimpleHandler):
    def __init__(s): super().__init__(); s.rows = []; s.streets = {}
    def emit(s, oid, t, lat, lon):
        hn, st = t.get('addr:housenumber'), t.get('addr:street') or t.get('addr:place')
        if hn and st:
            s.rows.append((oid, 'addr', hn, st, t.get('addr:postcode', ''), t.get('addr:city', ''), lat, lon))
    def node(s, n):
        if n.location.valid(): s.emit(f'n{n.id}', n.tags, n.location.lat, n.location.lon)
    def way(s, w):
        pts = [(nd.lat, nd.lon) for nd in w.nodes if nd.location.valid()]
        if not pts: return
        lat = sum(p[0] for p in pts) / len(pts); lon = sum(p[1] for p in pts) / len(pts)
        s.emit(f'w{w.id}', w.tags, lat, lon)
        nm = w.tags.get('name')
        if nm and 'highway' in w.tags and w.tags['highway'] not in ('proposed', 'construction'):
            # Une rue = plusieurs ways : on garde un point représentatif par (nom), le plus central des ways rencontrés.
            s.streets.setdefault(nm, []).append((lat, lon, w.id))
h = H(); h.apply_file(sys.argv[1], locations=True)
with open(sys.argv[2], 'w', encoding='utf-8') as f:
    for r in h.rows: f.write('\t'.join(str(x).replace('\t', ' ') for x in r[:6]) + f'\t{r[6]:.7f}\t{r[7]:.7f}\n')
    for nm, ws in h.streets.items():
        lat = sum(w[0] for w in ws) / len(ws); lon = sum(w[1] for w in ws) / len(ws)
        best = min(ws, key=lambda w: (w[0] - lat) ** 2 + (w[1] - lon) ** 2)
        f.write(f'w{best[2]}\tstreet\t\t{nm}\t\t\t{best[0]:.7f}\t{best[1]:.7f}\n')
print(len(h.rows), 'adresses', len(h.streets), 'rues')
