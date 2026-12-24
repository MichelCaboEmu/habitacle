package com.habitacle.launcher;

/** La lumière du moment : la voiture et l'interface prennent la couleur de l'heure. */
public final class Light {
    public static final int AUTO = 0, AUBE = 1, JOUR = 2, SOIR = 3, NUIT = 4;
    public static final String[] NAMES = {"Suit l’heure", "Aube", "Jour", "Soir", "Nuit"};

    // couleurs linéaires pour la scène
    public final float[] top = new float[3], hor = new float[3], ground = new float[3], far = new float[3], key = new float[3], dir = new float[3], shadow = new float[3];
    public float amb, box, head, shade, refl;
    // couleurs de l'interface
    public int ink, slab, slabText, panel, panelInk, panelSoft, panelLine;
    public boolean dark, night; // night : le soleil est couché depuis un moment

    private static final class T {
        int top, hor, g, f, sh, ink, slab, slabText, panel, panelInk; float[] key, dir; float amb, box, head, shade, refl; boolean dark;
        T(int top, int hor, int g, int f, int sh, float[] key, float[] dir, float amb, float box, float head, float shade, float refl, int ink, int slab, int slabText, int panel, int panelInk, boolean dark) {
            this.top = top; this.hor = hor; this.g = g; this.f = f; this.sh = sh; this.key = key; this.dir = dir; this.amb = amb; this.box = box; this.head = head; this.shade = shade; this.refl = refl;
            this.ink = ink; this.slab = slab; this.slabText = slabText; this.panel = panel; this.panelInk = panelInk; this.dark = dark;
        }
    }
    private static final T[] K = {
        null,
        new T(0x7E96B4, 0xF3C4A8, 0xAC9A9B, 0xD9B2A1, 0x2A2734, new float[]{.62f, .45f, .35f}, new float[]{.75f, .50f, .40f}, .80f, .9f, .35f, .85f, .20f, 0x33304A, 0x33304A, 0xFFF4EC, 0xF1E3DC, 0x2B2840, false),
        new T(0x6E9DBB, 0xBFD7E2, 0x9FB2BB, 0xB4C9D2, 0x1E2C35, new float[]{.60f, .58f, .54f}, new float[]{.55f, .45f, .70f}, .84f, 1.5f, 0f, .85f, .18f, 0x12313F, 0x12313F, 0xFFFFFF, 0xE6EEF1, 0x12313F, false),
        new T(0x455A82, 0xE8935C, 0x7D6665, 0xBE7C5B, 0x1B1826, new float[]{.84f, .47f, .27f}, new float[]{.60f, .62f, .32f}, .78f, .8f, .8f, .88f, .24f, 0x231C36, 0x231C36, 0xFFEBDB, 0x2A2238, 0xF6E3D6, true),
        new T(0x0A1524, 0x203A57, 0x131D2A, 0x1B2E43, 0x03060A, new float[]{.10f, .13f, .18f}, new float[]{.45f, .45f, .75f}, 2.3f, 1.1f, 1f, .9f, .30f, 0x8FA8C2, 0xA9C0D6, 0x0A1726, 0x101C2B, 0xC9D7E5, true),
        new T(0x04070B, 0x0C141D, 0x05080C, 0x0A1017, 0x000000, new float[]{.075f, .088f, .108f}, new float[]{.30f, .50f, .80f}, 1.7f, 4.2f, 1f, .9f, .42f, 0x8FA8C2, 0xA9C0D6, 0x0A1726, 0x101C2B, 0xC9D7E5, true)}; // 5 : studio éteint, le temps de l'animation de démarrage
    private static final Light OFF = new Light(); static { OFF.blend(5, 5, 0); }
    /** La lumière du studio éteint, qui se lève (t de 0 à 1) vers celle du moment. Écrit dans `o` : aucun objet créé pendant l'animation. */
    static void studio(Light o, Light to, float t) {
        Light a = OFF; for (int i = 0; i < 3; i++) { o.top[i] = mix(a.top[i], to.top[i], t); o.hor[i] = mix(a.hor[i], to.hor[i], t); o.ground[i] = mix(a.ground[i], to.ground[i], t); o.far[i] = mix(a.far[i], to.far[i], t); o.key[i] = mix(a.key[i], to.key[i], t); o.dir[i] = mix(a.dir[i], to.dir[i], t); o.shadow[i] = mix(a.shadow[i], to.shadow[i], t); }
        float n = (float) Math.sqrt(o.dir[0] * o.dir[0] + o.dir[1] * o.dir[1] + o.dir[2] * o.dir[2]); for (int i = 0; i < 3; i++) o.dir[i] /= n;
        o.amb = mix(a.amb, to.amb, t); o.box = mix(a.box, to.box, t); o.head = mix(1, to.head, t); o.shade = mix(a.shade, to.shade, t); o.refl = mix(a.refl, to.refl, t); o.dark = t < .5f || to.dark;
    }

    static float lin(int c, int s) { return (float) Math.pow(((c >> s) & 255) / 255.0, 2.2); }
    private static void mix(float[] o, int a, int b, float t) { for (int i = 0; i < 3; i++) o[i] = lin(a, 16 - 8 * i) * (1 - t) + lin(b, 16 - 8 * i) * t; }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    public static int mixc(int a, int b, float t) {
        int r = 0; for (int s = 0; s <= 24; s += 8) r |= (Math.round(((a >> s) & 255) * (1 - t) + ((b >> s) & 255) * t) & 255) << s; return r;
    }
    private void blend(int ia, int ib, float t) {
        T a = K[ia], b = K[ib];
        mix(top, a.top, b.top, t); mix(hor, a.hor, b.hor, t); mix(ground, a.g, b.g, t); mix(far, a.f, b.f, t);
        for (int i = 0; i < 3; i++) { key[i] = mix(a.key[i], b.key[i], t); dir[i] = mix(a.dir[i], b.dir[i], t); shadow[i] = mix(((a.sh >> (16 - 8 * i)) & 255) / 255f, ((b.sh >> (16 - 8 * i)) & 255) / 255f, t); }
        float n = (float) Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]); for (int i = 0; i < 3; i++) dir[i] /= n;
        amb = mix(a.amb, b.amb, t); box = mix(a.box, b.box, t); head = mix(a.head, b.head, t); shade = mix(a.shade, b.shade, t); refl = mix(a.refl, b.refl, t);
        T c = t < .5f ? a : b; // les textes basculent d'un coup : jamais de contraste intermédiaire
        ink = 0xFF000000 | c.ink; slab = 0xFF000000 | c.slab; slabText = 0xFF000000 | c.slabText; panel = 0xFF000000 | c.panel; panelInk = 0xFF000000 | c.panelInk; dark = c.dark;
        panelSoft = mixc(panel, panelInk, .62f) | 0xFF000000; panelLine = mixc(panel, panelInk, .10f) | 0xFF000000;
    }

    /** Hauteur du soleil en degrés, sans GPS : latitude 40° et midi solaire moyen du fuseau suffisent pour une ambiance. */
    static double sun(int dayOfYear, double hour, double dst) {
        double lat = Math.toRadians(40), decl = Math.toRadians(-23.44) * Math.cos(2 * Math.PI * (dayOfYear + 10) / 365.0);
        double H = Math.toRadians((hour - 12.7 - dst) * 15);
        return Math.toDegrees(Math.asin(Math.sin(lat) * Math.sin(decl) + Math.cos(lat) * Math.cos(decl) * Math.cos(H)));
    }
    public void set(int mode, int dayOfYear, double hour, double dst) {
        double e = sun(dayOfYear, hour, dst); night = e < -4; if (mode != AUTO) { blend(mode, mode, 0); return; }
        int low = hour < 12.7 + dst ? AUBE : SOIR;
        if (e <= -7) blend(NUIT, NUIT, 0);
        else if (e < 0) blend(NUIT, low, smooth((float) ((e + 7) / 7)));
        else if (e < 5) blend(low, low, 0);
        else if (e < 16) blend(low, JOUR, smooth((float) ((e - 5) / 11)));
        else blend(JOUR, JOUR, 0);
    }
    static float smooth(float t) { return t * t * (3 - 2 * t); }
    public static int[] swatch(int mode) { T t = K[mode == AUTO ? JOUR : mode]; return new int[]{0xFF000000 | t.top, 0xFF000000 | t.hor, 0xFF000000 | t.f}; }
}
