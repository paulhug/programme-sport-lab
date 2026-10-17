#!/usr/bin/env bash
# Génère une archive PMTiles locale depuis un extrait OSM déjà téléchargé (aucun réseau ici).
# Prérequis : tilemaker 3.0.0 (Debian : apt install tilemaker). Ressources : tilemaker v3.0.0 resources/ (licence FTWPL),
# config sans couches à fichiers de forme (pas de trait de côte / Natural Earth : aucun téléchargement supplémentaire).
# Usage : build-tiles.sh <extrait.osm.pbf> <sortie.pmtiles>
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
python3 - "$1" "$2" "$here" <<'PY'
import resource, subprocess, sys, time, os
src, out, here = sys.argv[1:4]
t = time.monotonic()
p = subprocess.run(["tilemaker", "--input", src, "--output", out, "--config", f"{here}/config-openmaptiles-noshape.json",
                    "--process", f"{here}/process-openmaptiles.lua"], capture_output=True, text=True)
dt = time.monotonic() - t
print(f"TILEBUILD src={os.path.basename(src)} {os.path.getsize(src)} o -> {os.path.getsize(out) if p.returncode == 0 else '-'} o ; "
      f"{dt:.1f} s ; pic mémoire {resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss // 1024} Mo ; code {p.returncode}")
sys.exit(p.returncode)
PY
