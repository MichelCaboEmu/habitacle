#!/bin/bash
# Construit l'APK sans Gradle : aapt, javac, dx, zipalign, apksigner (paquets Ubuntu)
# La clé de signature reste hors du dépôt : CLE=chemin du .keystore, CLE_PASSE=son mot de passe.
# VARIANTE=stable ou experimental ; sans précision, la branche git décide. La version expérimentale est une autre appli : elle s'installe à côté de la stable et ne la remplace jamais.
set -e -o pipefail; cd "$(dirname "$0")"; A=/usr/lib/android-sdk/platforms/android-23/android.jar; O=build/apk; rm -rf $O build/cls; mkdir -p $O build/cls out
CLE=${CLE:-habitacle.keystore}; [ -f "$CLE" ] || { echo "Clé introuvable : $CLE. Sans la clé d'origine, Android refusera la mise à jour."; exit 1; }; : "${CLE_PASSE:?mot de passe de la clé manquant}"; export CLE_PASSE
VARIANTE=${VARIANTE:-$(git rev-parse --abbrev-ref HEAD 2>/dev/null || true)}; if [ "$VARIANTE" = experimental ]; then . app/experimental/version; D=out/Habitacle-experimental.apk; V=(--rename-manifest-package com.habitacle.launcher.experimental --version-code "$CODE" --version-name "$NOM" --replace-version -S app/experimental/res); else D=out/Habitacle.apk; V=(); fi
unset JAVA_TOOL_OPTIONS
aapt package -f -m -J $O -M app/AndroidManifest.xml "${V[@]}" -S app/res -A app/assets -I $A -F $O/base.apk
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $A -d build/cls app/src/com/habitacle/launcher/*.java
dalvik-exchange --dex --min-sdk-version=21 --output=$O/classes.dex build/cls
(cd $O && aapt add base.apk classes.dex >/dev/null)
zipalign -f 4 $O/base.apk $O/aligned.apk
apksigner sign --ks "$CLE" --ks-pass env:CLE_PASSE --min-sdk-version 21 --out $D $O/aligned.apk
apksigner verify --verbose --min-sdk-version 21 $D | head -5; ls -la $D
