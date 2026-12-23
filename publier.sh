#!/bin/bash
# Construit l'APK et prépare le dossier publication/ que l'autoradio consulte. Il reste à l'envoyer sur main.
set -e -o pipefail; cd "$(dirname "$0")"; ./build.sh
B=$(aapt dump badging out/Habitacle.apk); C=$(sed -n "s/^package:.*versionCode='\([0-9]*\)'.*/\1/p" <<<"$B"); V=$(sed -n "s/^package:.*versionName='\([^']*\)'.*/\1/p" <<<"$B"); mkdir -p publication; J=publication/version.json
if [ -f $J ]; then A=$(python3 -c "import json;print(json.load(open('$J'))['versionCode'])"); [ "$C" -gt "$A" ] || { echo "versionCode $C : il doit dépasser celui déjà publié ($A)."; exit 1; }; fi
F=Habitacle-$V.apk; P=$([ -f $J ] && python3 -c "import json;print('publication/'+json.load(open('$J'))['fichier'])" || true); cp out/Habitacle.apk "publication/$F"
for f in publication/*.apk; do [ "$f" = "publication/$F" ] || [ "$f" = "$P" ] || rm "$f"; done   # la version précédente reste : GitHub peut servir l'ancienne fiche pendant quelques minutes
printf '{\n  "versionCode": %s,\n  "versionName": "%s",\n  "fichier": "%s",\n  "sha256": "%s",\n  "taille": %s\n}\n' "$C" "$V" "$F" "$(sha256sum "publication/$F" | cut -d' ' -f1)" "$(stat -c %s "publication/$F")" > $J; cat $J
