package com.habitacle.launcher;

import java.util.ArrayList; import java.util.List;

/** Tous les réglages. L'activité se charge de les enregistrer. */
public final class Prefs {
    public int light = Light.AUTO, paint = 0, slab = 0;
    public boolean date = true, h24 = true, music = false, speed = false, shortcuts = false, full = true, lite = false, autoOpen = false, carTap = true;
    public String center = ""; public float yaw = Scene.YAW; public final List<String> favs = new ArrayList<String>(); public boolean customModel = false;
    /** ce que l'accueil montre de la voiture : portes, coffre et capot, marche arrière, régime moteur, température dehors, clignotants ; `speed` pour la vitesse */
    public boolean sense = true, trunk = true, reverse = true, rpm = false, outside = true, turn = true;
    /** faut-il écouter la voiture ? Quand l'accueil est caché, seul compte ce qui peut rester ouvert. */
    boolean listens(boolean visible) { return sense || trunk || visible && (reverse || speed || rpm || outside || turn); }
    /** lecteur de musique : pochette et emplacement */
    public static final int LEFT = 0, MIDDLE = 1, RIGHT = 2; public static final String[] SPOTS = {"À gauche", "Au centre", "À droite"}; public boolean cover = true; public int spot = LEFT;
    /** mode nuit complet : 0 jamais, 1 la nuit, 2 toujours */
    public int night = 0;
    // l'Aveo telle qu'on l'a personnalisée
    public int rim = 0, rimPaint = 0, tint = 1, band = 0, bandPaint = 0; public String plate = "AVEO";
    /** ce que l'autoradio a appris de la voiture, voir Can.save */
    public String signals = "";

    public static final int[] PAINTS = {0xFFF1F3F3, 0xFFA9AFB4, 0xFF4B5157, 0xFF17191C, 0xFF9C1F24, 0xFF1D4E89, 0xFF2F5D50, 0xFFC9822B};
    public static final String[] PAINT_NAMES = {"Blanc", "Argent", "Gris", "Noir", "Rouge", "Bleu", "Vert", "Ocre"};
    /** 0 = suit la lumière du moment */
    public static final int[] SLABS = {0, 0xFFFFFFFF, 0xFF1F7A5C, 0xFF2563A8, 0xFFB3392F, 0xFFE2A72E};
    public static final String[] SLAB_NAMES = {"Suit l’heure", "Blanc", "Vert", "Bleu", "Rouge", "Jaune"};
    /** quand jouer l'animation de démarrage */
    public static final int NEVER = 0, BOOT = 1, ALWAYS = 2; public int film = ALWAYS;
    public static final String[] FILMS = {"Jamais", "Démarrage", "Toujours"}, FILM_NOTES = {"L’accueil s’affiche directement", "Seulement quand l’autoradio redémarre", "Au démarrage et à chaque réveil de l’autoradio"};
    public static final String[] NIGHTS = {"Jamais", "La nuit", "Toujours"};
    public static final String[] RIMS = {"D’origine", "Dix branches", "Doubles", "Turbine"}, TINTS = {"Claires", "D’origine", "Arrière foncé", "Toutes noires"}, BANDS = {"Aucune", "Centrales", "Décalée", "Côtés", "Toit"};
    /** 0 = aluminium d'origine, BODY = couleur de la carrosserie */
    public static final int BODY = 1;
    public static final int[] RIM_PAINTS = {0, BODY, 0xFF33383D, 0xFF0E0F11, 0xFFEDEFEF, 0xFF7C5C38}; public static final String[] RIM_NAMES = {"Aluminium", "Carrosserie", "Anthracite", "Noir", "Blanc", "Bronze"};
    private static final float[][] RIM_FINISH = {{.30f, .6f}, {.05f, 1}, {.18f, .6f}, {.06f, 1}, {.05f, 1}, {.28f, .6f}}; // reflet, netteté
    public static final int[] BAND_PAINTS = {0xFF17191C, 0xFFF1F3F3, 0xFFA9AFB4, 0xFF9C1F24, 0xFF1D4E89, 0xFFE2A72E}; public static final String[] BAND_NAMES = {"Noir", "Blanc", "Argent", "Rouge", "Bleu", "Jaune"};

    /** Habille la voiture. Les rayons des jantes et la plaque arrivent à part : ce sont des fichiers et une image. */
    public void dress(Scene s) {
        int c = RIM_PAINTS[rimPaint]; s.paint = PAINTS[paint]; s.rimPaint = c == BODY ? PAINTS[paint] : c; s.rimShine = RIM_FINISH[rimPaint][0]; s.rimSharp = RIM_FINISH[rimPaint][1]; s.tint = tint; s.band = band; s.bandPaint = BAND_PAINTS[bandPaint];
    }
}
