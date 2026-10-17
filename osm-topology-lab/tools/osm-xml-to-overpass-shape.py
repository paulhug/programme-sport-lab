#!/usr/bin/env python3
"""Conversion déterministe utilisée pour la fixture : OSM API 0.6 /map (XML) -> forme JSON Overpass `out geom`
(voies highway=* avec nodes+geometry, relations route=hiking|foot avec members). Usage : script.py in.osm out.json"""
import sys, json, xml.etree.ElementTree as ET
t = ET.parse(sys.argv[1]).getroot()
nodes = {n.get('id'): (float(n.get('lat')), float(n.get('lon'))) for n in t.findall('node')}
out = []
for w in t.findall('way'):
    tags = {x.get('k'): x.get('v') for x in w.findall('tag')}
    if 'highway' not in tags: continue
    nd = [x.get('ref') for x in w.findall('nd')]
    out.append({"type": "way", "id": int(w.get('id')), "nodes": [int(n) for n in nd],
                "geometry": [{"lat": nodes[n][0], "lon": nodes[n][1]} for n in nd], "tags": tags})
for r in t.findall('relation'):
    tags = {x.get('k'): x.get('v') for x in r.findall('tag')}
    if tags.get('route') not in ('hiking', 'foot'): continue
    out.append({"type": "relation", "id": int(r.get('id')), "tags": tags,
                "members": [{"type": m.get('type'), "ref": int(m.get('ref')), "role": m.get('role')} for m in r.findall('member')]})
json.dump({"version": 0.6, "generator": "lab conversion of OSM API 0.6 /map", "elements": out}, open(sys.argv[2], 'w'), ensure_ascii=False, separators=(',', ':'))
