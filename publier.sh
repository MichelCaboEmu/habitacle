#!/bin/bash
# Construit l'APK et prépare le dossier que l'autoradio consulte : publication/ pour la version stable, publication-experimentale/ pour l'expérimentale (voir build.sh). Il reste à l'envoyer sur sa branche.
# Les anciennes versions restent en place : un autoradio peut encore être en train d'en télécharger une.
set -e -o pipefail; cd "$(dirname "$0")"; export VARIANTE=${VARIANTE:-$(git rev-parse --abbrev-ref HEAD 2>/dev/null || true)}; if [ "$VARIANTE" = experimental ]; then O=out/Habitacle-experimental.apk; P=publication-experimentale; else O=out/Habitacle.apk; P=publication; fi; ./build.sh
B=$(aapt dump badging $O); C=$(sed -n "s/^package:.*versionCode='\([0-9]*\)'.*/\1/p" <<<"$B"); V=$(sed -n "s/^package:.*versionName='\([^']*\)'.*/\1/p" <<<"$B"); mkdir -p $P; J=$P/version.json
if [ -f $J ]; then A=$(python3 -c "import json;print(json.load(open('$J'))['versionCode'])"); [ "$C" -gt "$A" ] || { echo "versionCode $C : il doit dépasser celui déjà publié ($A)."; exit 1; }; fi
F=Habitacle-$V.apk; cp $O "$P/$F"
printf '{\n  "versionCode": %s,\n  "versionName": "%s",\n  "fichier": "%s",\n  "sha256": "%s",\n  "taille": %s\n}\n' "$C" "$V" "$F" "$(sha256sum "$P/$F" | cut -d' ' -f1)" "$(stat -c %s "$P/$F")" > $J; cat $J
