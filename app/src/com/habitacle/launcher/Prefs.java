package com.habitacle.launcher;

import java.util.ArrayList; import java.util.List;

/** Tous les réglages. L'activité se charge de les enregistrer. */
public final class Prefs {
    public int light = Light.AUTO, paint = 0, slab = 0;
    public boolean date = true, h24 = true, music = false, speed = false, shortcuts = false, full = true, lite = false, autoOpen = false, carTap = true;
    public String center = ""; public float yaw = Scene.YAW; public final List<String> favs = new ArrayList<String>(); public boolean customModel = false;

    public static final int[] PAINTS = {0xFFF1F3F3, 0xFFA9AFB4, 0xFF4B5157, 0xFF17191C, 0xFF9C1F24, 0xFF1D4E89, 0xFF2F5D50, 0xFFC9822B};
    public static final String[] PAINT_NAMES = {"Blanc", "Argent", "Gris", "Noir", "Rouge", "Bleu", "Vert", "Ocre"};
    /** 0 = suit la lumière du moment */
    public static final int[] SLABS = {0, 0xFFFFFFFF, 0xFF1F7A5C, 0xFF2563A8, 0xFFB3392F, 0xFFE2A72E};
    public static final String[] SLAB_NAMES = {"Suit l’heure", "Blanc", "Vert", "Bleu", "Rouge", "Jaune"};
}
