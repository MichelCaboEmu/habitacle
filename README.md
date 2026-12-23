# Habitacle

Écran d'accueil Android pour autoradio, centré sur CarPlay (ZLink), avec une Chevrolet Aveo en 3D. Android 5.0 ou plus récent.

![Écran d'accueil](apercu.jpg)

## Installer

La première fois, télécharge l'APK du dossier [`publication/`](publication) et installe-le sur l'autoradio, par clé USB ou par ADB :

    adb connect ADRESSE_DE_L_AUTORADIO:5555
    adb install -r Habitacle-VERSION.apk

Ensuite, Habitacle cherche lui-même une nouvelle version à l'ouverture puis toutes les 6 heures. Quand il en trouve une, un point apparaît sur le bouton des réglages. Dans **Réglages > Autoradio**, touche **Installer la version…** puis confirme. L'autoradio doit être connecté à Internet.

## Publier une nouvelle version

1. Augmente `versionCode` et `versionName` dans `app/AndroidManifest.xml`.
2. Lance `CLE=chemin/habitacle.keystore CLE_PASSE=… ./publier.sh`.
3. Envoie le résultat sur la branche `main`.

La clé de signature n'est pas dans ce dépôt et ne doit jamais y être. Android refuse toute mise à jour signée avec une autre clé.

## Le code

- `app/` : l'application (Java natif, sans bibliothèque) et ses ressources.
- `publication/` : l'APK et `version.json`, que l'autoradio lit pour se mettre à jour.
- `car/` : les scripts qui préparent la voiture. `obj.py` lit le modèle, `aveo.py` règle l'échelle et les matières, `lod.py` retire les parties cachées et allège, `bake_aveo.py` calcule les ombres. `build.py` et `bake.py` produisent l'ancienne citadine générique.
- `test/` : le banc d'essai, qui exécute l'interface, la 3D et le téléchargement sur un ordinateur (`test/run.sh Gestes`, `test/run.sh MiseAJour`).
- `build.sh` : construit l'APK sous Ubuntu (paquets aapt, dalvik-exchange, zipalign, apksigner, android-sdk-platform-23).

## Crédits

- Modèle 3D : [Chevrolet Aveo Sonic 2012](https://sketchfab.com/3d-models/chevrolet-aveo-sonic-2012-ea9b76d859204ed0a954a2afe55319a7) par _the.render.box_ sur Sketchfab, licence [CC Attribution 4.0](https://creativecommons.org/licenses/by/4.0/), allégé et recoloré.
- Police : dérivée de [Mona Sans](https://github.com/github/mona-sans), licence SIL OFL 1.1 (`app/assets/fonts/OFL.txt`).
