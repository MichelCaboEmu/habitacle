#!/bin/bash
# ./lods.sh <triangles détail> <triangles mouvement>
cd "$(dirname "$0")/.."; python3 car/lod.py $1 $2 $3 $4 $5 $6 && for l in 0 1; do python3 car/bake_aveo.py 1 car/lod$l.npz /tmp/lod$l.bin x; python3 car/view.py /tmp/lod$l.bin /tmp/lod$l.png; done; python3 test/cmp.py
