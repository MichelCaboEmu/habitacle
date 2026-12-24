# Habitacle, version expérimentale

Tu es sur la branche `experimental` : les nouveautés y sont essayées avant de rejoindre la version stable, qui reste sur la branche [`main`](https://github.com/MichelCaboEmu/habitacle).

Habitacle est un écran d'accueil Android pour autoradio, centré sur CarPlay (ZLink), avec une Chevrolet Aveo en 3D. Android 5.0 ou plus récent.

![Animation de démarrage, plaque, porte ouverte et mode nuit complet](apercu-experimental.jpg)

## Installer

**[Télécharger Habitacle 1.5-exp1](https://github.com/MichelCaboEmu/habitacle/raw/experimental/publication-experimentale/Habitacle-1.5-exp1.apk)**, avec le navigateur de l'autoradio, par clé USB ou par ADB :

    adb connect ADRESSE_DE_L_AUTORADIO:5555
    adb install -r Habitacle-1.5-exp1.apk

C'est une autre appli, « Habitacle exp. ». Elle s'installe à côté de la version stable, avec ses propres réglages et ses propres mises à jour, et ne la remplace jamais. Au prochain appui sur le bouton d'accueil, Android demande laquelle utiliser. Pour revenir en arrière, désinstalle « Habitacle exp. ».

Ensuite, Habitacle cherche lui-même une nouvelle version à l'ouverture puis toutes les heures. Quand il en trouve une, un point apparaît sur le bouton des réglages. **Installer la version…** est alors la première ligne des réglages : touche-la, puis confirme. L'autoradio doit être connecté à Internet.

## Ce qu'il fait

Pour l'instant, cette version est identique à la 1.5 stable : les prochaines nouveautés arriveront d'abord ici.

- **Animation de démarrage.** Les phares s'allument et la caméra fait le tour de l'Aveo, au démarrage et à chaque réveil de l'autoradio. Si CarPlay était ouvert, il revient ensuite. Toucher l'écran écourte l'animation. Dans les réglages : jamais, au démarrage ou toujours.
- **L'heure devant la voiture**, ou derrière : c'est un réglage.
- **Plaque.** À la française, avec le numéro de ton département et l'emblème de sa région, avec un texte libre, ou aucune plaque. Sept fonds : blanc, noir, jaune, rose, rouge, vert et bleu. Les bandes bleues se retirent.
- **Lecteur de musique.** Titre, artiste, avancement et pochette de l'appli qui joue, y compris la musique de l'iPhone avec [DiPlay](https://github.com/shihabal3amri/DiPlay). Les titres longs défilent. Dans **Réglages > Musique** : la pochette, et l'emplacement (à gauche, au centre ou à droite).
- **Mode nuit complet.** Écran noir avec l'heure et le bouton CarPlay : jamais, la nuit ou toujours. Toucher l'écran rallume tout pendant quelques secondes.
- **Infos de la voiture.** La porte ou le coffre ouvert s'ouvre aussi sur la voiture en 3D, les feux de recul et les clignotants s'allument. L'accueil peut aussi montrer la vitesse, le régime moteur et la température dehors.
- **Réglages voiture.** Un bouton en bas des réglages ouvre l'appli de réglages du constructeur (`com.xyauto.Settings`), à côté de celui d'Android.

### Infos de la voiture

**Réglages > Infos de la voiture** montre ce que la voiture transmet, avec un interrupteur par information pour choisir ce qui s'affiche.

Avec un boîtier CAN Raise réglé sur Chevrolet (Aveo 2011 à 2014), il n'y a rien à préparer : Habitacle connaît ses messages. La vitesse, le régime, la température et les clignotants dépendent de ce que la voiture envoie. Sans vitesse, le GPS prend le relais.

Pour un autre boîtier, ou si une porte manque, Habitacle peut apprendre en regardant ce qui change quand tu l'ouvres.

1. Contact mis, moteur arrêté, au point mort, tout fermé.
2. En bas de la page, touche **Apprendre, porte par porte**, puis suis l'écran. Un bip : c'est vu, referme. Deux bips : c'est enregistré.
3. Si rien n'arrive, ouvre **Relevé à photographier** : cette page montre tout ce que l'autoradio reçoit.

Habitacle ne fait qu'écouter : il demande à l'appli du boîtier une copie de ses messages, et n'envoie aucune commande à la voiture.

### Si l'ouverture d'une porte s'affiche deux fois

L'autoradio a sa propre alerte de porte, qui passe par-dessus Habitacle. Avec un boîtier CAN Raise, **Réglages > Infos de la voiture > Couper l'alerte de porte** ouvre la page du boîtier : à la ligne « Door Switch », choisis « Close ».

### Si l'animation saccade

La voiture en 3D est faite pour les petites puces graphiques des autoradios. Sous 40 images par seconde, Habitacle passe de lui-même au **rendu allégé**, sans reflet au sol et un peu moins fin. Le réglage est dans **Réglages > Voiture**. **Relevé à photographier** indique la puce graphique et les images par seconde de la dernière animation.

### Si l'animation ne se joue pas au réveil

Beaucoup d'autoradios ferment les applis quand ils se mettent en veille. Habitacle s'y prépare, mais chaque modèle a ses habitudes.

1. Vérifie qu'Habitacle est l'écran d'accueil choisi, et que **Animation de démarrage** est sur **Toujours**.
2. Si les réglages proposent **Donner cet accès**, accepte : Android relance alors Habitacle après la veille. Il ne lit aucune notification.
3. Sinon, photographie **Réglages > Infos de la voiture > Relevé à photographier** : la colonne de droite liste les derniers réveils.

## Publier une nouvelle version

La branche git décide de la variante. `VARIANTE=stable` ou `VARIANTE=experimental` permet de la forcer.

1. Augmente le numéro : `CODE` et `NOM` dans `app/experimental/version` pour l'expérimentale, `versionCode` et `versionName` dans `app/AndroidManifest.xml` pour la stable.
2. Lance `CLE=chemin/habitacle.keystore CLE_PASSE=… ./publier.sh`.
3. Envoie le résultat sur la branche `experimental` pour l'expérimentale, `main` pour la stable.

La clé de signature n'est pas dans ce dépôt et ne doit jamais y être. Android refuse toute mise à jour signée avec une autre clé.

## Le code

- `app/` : l'application (Java natif, sans bibliothèque) et ses ressources.
- `app/experimental/` : le nom, l'icône et le numéro de la version expérimentale.
- `publication/` et `publication-experimentale/` : l'APK et `version.json`, que l'autoradio lit pour se mettre à jour.
- `car/` : les scripts qui préparent la voiture. `obj.py` lit le modèle, `aveo.py` règle l'échelle et les matières, `lod.py` retire les parties cachées et allège, `bake_aveo.py` calcule les ombres. `pieces.py` sépare les portes, le coffre, le capot, les vitres et les jantes. `ranger.py` retire ce qui ne se voit pas, allège et range le tout pour la carte graphique, `textures.py` calcule d'avance les reflets. `build.py` et `bake.py` produisent l'ancienne citadine générique.
- `test/` : le banc d'essai, qui exécute l'interface, la 3D et le téléchargement sur un ordinateur (`test/run.sh Gestes`, `Musique`, `MiseAJour`, `Scenarios`, `Reveil` pour la veille, et `Portes` qui simule 7 boîtiers CAN).
- `build.sh` : construit l'APK sous Ubuntu (paquets aapt, dalvik-exchange, zipalign, apksigner, android-sdk-platform-23).

## Crédits

- Modèle 3D : [Chevrolet Aveo Sonic 2012](https://sketchfab.com/3d-models/chevrolet-aveo-sonic-2012-ea9b76d859204ed0a954a2afe55319a7) par _the.render.box_ sur Sketchfab, licence [CC Attribution 4.0](https://creativecommons.org/licenses/by/4.0/), allégé et recoloré.
- Police : dérivée de [Mona Sans](https://github.com/github/mona-sans), licence SIL OFL 1.1 (`app/assets/fonts/OFL.txt`).
