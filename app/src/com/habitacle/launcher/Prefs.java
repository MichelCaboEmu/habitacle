package com.habitacle.launcher;

import java.util.ArrayList; import java.util.List;

/** Tous les réglages. L'activité se charge de les enregistrer. */
public final class Prefs {
    public int light = Light.AUTO, slab = 0;
    public boolean date = true, h24 = true, music = false, speed = false, shortcuts = false, full = true, lite = false, autoOpen = false, carTap = true;
    /** l'heure passe devant la voiture au lieu de derrière */
    public boolean clockFront = true;
    public String center = ""; public float yaw = Scene.YAW; public final List<String> favs = new ArrayList<String>(); public boolean customModel = false;
    /** ce que l'accueil montre de la voiture : portes, coffre et capot, marche arrière, régime moteur, température dehors, clignotants ; `speed` pour la vitesse */
    public boolean sense = true, trunk = true, reverse = true, rpm = false, outside = true, turn = true;
    /** faut-il écouter la voiture ? Quand l'accueil est caché, seul compte ce qui peut rester ouvert. */
    boolean listens(boolean visible) { return sense || trunk || visible && (reverse || speed || rpm || outside || turn); }
    /** lecteur de musique : pochette et emplacement */
    public static final int LEFT = 0, MIDDLE = 1, RIGHT = 2; public static final String[] SPOTS = {"À gauche", "Au centre", "À droite"}; public boolean cover = true; public int spot = LEFT;
    /** mode nuit complet : 0 jamais, 1 la nuit, 2 toujours */
    public int night = 0;
    /** plaque d'immatriculation : à la française, texte libre ou aucune ; numéro sans ses tirets, texte, département, fond (voir Plate) et bandes bleues */
    public static final int SIV = 0, FREE = 1, NONE = 2; public int plateKind = FREE, plateBack = 0; public String number = "AB123CD", plate = "AVEO", dept = "75"; public boolean bands = true;
    /** ce que l'autoradio a appris de la voiture, voir Can.save */
    public String signals = "";

    /** 0 = suit la lumière du moment */
    public static final int[] SLABS = {0, 0xFFFFFFFF, 0xFF1F7A5C, 0xFF2563A8, 0xFFB3392F, 0xFFE2A72E};
    public static final String[] SLAB_NAMES = {"Suit l’heure", "Blanc", "Vert", "Bleu", "Rouge", "Jaune"};
    /** quand jouer l'animation de démarrage */
    public static final int NEVER = 0, BOOT = 1, ALWAYS = 2; public int film = ALWAYS;
    public static final String[] FILMS = {"Jamais", "Démarrage", "Toujours"}, FILM_NOTES = {"L’accueil s’affiche directement", "Seulement quand l’autoradio redémarre", "Au démarrage et à chaque réveil de l’autoradio"};
    public static final String[] NIGHTS = {"Jamais", "La nuit", "Toujours"};
}
