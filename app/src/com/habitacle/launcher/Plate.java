package com.habitacle.launcher;

import android.graphics.Bitmap; import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Path;

/** La plaque d'immatriculation : numéro à la française ou texte libre, département, fond, ou pas de plaque du tout. La voiture change en direct, à gauche du panneau. */
final class Plate {
    static final int KIND = 30, TAB = 31, KEY = 32, DEPT = 33, BACK = 34; // zones tactiles
    private static final String[] KEYS = {"1234567890", "AZERTYUIOP", "QSDFGHJKLM", "WXCVBN-_<"}, KINDS = {"Française", "Texte libre", "Aucune"}, TABS = {"Numéro", "Texte", "Département", "Fond"};
    static final int MAX = 10, DIGITS = 7; int tab; private final Ui ui; private final Path path = new Path();
    Plate(Ui ui) { this.ui = ui; }

    /** numéro, nom, région (voir `emblem`) */
    private static final String[][] LAND = lands("01Ain0|02Aisne6|03Allier0|04Alpes-de-Haute-Provence12|05Hautes-Alpes12|06Alpes-Maritimes12|07Ardèche0|08Ardennes5|09Ariège10|10Aube5|11Aude10|12Aveyron10|13Bouches-du-Rhône12|14Calvados8|15Cantal0|16Charente9|17Charente-Maritime9|18Cher3|19Corrèze9|2ACorse-du-Sud4|2BHaute-Corse4|21Côte-d’Or1|22Côtes-d’Armor2|23Creuse9|24Dordogne9|25Doubs1|26Drôme0|27Eure8|28Eure-et-Loir3|29Finistère2|30Gard10|31Haute-Garonne10|32Gers10|33Gironde9|34Hérault10|35Ille-et-Vilaine2|36Indre3|37Indre-et-Loire3|38Isère0|39Jura1|40Landes9|41Loir-et-Cher3|42Loire0|43Haute-Loire0|44Loire-Atlantique11|45Loiret3|46Lot10|47Lot-et-Garonne9|48Lozère10|49Maine-et-Loire11|50Manche8|51Marne5|52Haute-Marne5|53Mayenne11|54Meurthe-et-Moselle5|55Meuse5|56Morbihan2|57Moselle5|58Nièvre1|59Nord6|60Oise6|61Orne8|62Pas-de-Calais6|63Puy-de-Dôme0|64Pyrénées-Atlantiques9|65Hautes-Pyrénées10|66Pyrénées-Orientales10|67Bas-Rhin5|68Haut-Rhin5|69Rhône0|70Haute-Saône1|71Saône-et-Loire1|72Sarthe11|73Savoie0|74Haute-Savoie0|75Paris7|76Seine-Maritime8|77Seine-et-Marne7|78Yvelines7|79Deux-Sèvres9|80Somme6|81Tarn10|82Tarn-et-Garonne10|83Var12|84Vaucluse12|85Vendée11|86Vienne9|87Haute-Vienne9|88Vosges5|89Yonne1|90Territoire de Belfort1|91Essonne7|92Hauts-de-Seine7|93Seine-Saint-Denis7|94Val-de-Marne7|95Val-d’Oise7|971Guadeloupe13|972Martinique14|973Guyane15|974La Réunion16|976Mayotte17");
    private static String[][] lands(String s) { String[] l = s.split("\\|"); String[][] o = new String[l.length][]; for (int i = 0; i < l.length; i++) { String t = l[i]; int a = Character.isDigit(t.charAt(2)) ? 3 : 2, z = t.length(); while (Character.isDigit(t.charAt(z - 1))) z--; o[i] = new String[]{t.substring(0, a), t.substring(a, z), t.substring(z)}; } return o; }
    private static int land(String code) { for (int i = 0; i < LAND.length; i++) if (LAND[i][0].equals(code)) return i; return 0; }
    static boolean known(String code) { return LAND[land(code)][0].equals(code); }

    /** fonds : couleur, encre, nom, à quoi il sert en vrai */
    static final int[] BACKS = {0xFFF4F5F3, 0xFF141618, 0xFFF3BC18, 0xFFF5A6C4, 0xFFBF1E24, 0xFF23744C, 0xFF24468F}; private static final int[] INKS = {0xFF101214, 0xFFE6E9EB, 0xFF14150F, 0xFF101214, 0xFFF4F1EE, 0xFFF4F5F0, 0xFFDDE3EA}; private static final int PINK = 3;
    private static final String[] NAMES = {"Blanc", "Noir", "Jaune", "Rose", "Rouge", "Vert", "Bleu"}, USES = {"Toutes les plaques d’aujourd’hui", "Véhicules de collection", "Anciennes plaques arrière", "Immatriculation provisoire WW, depuis 2026", "Transit temporaire", "Corps diplomatique", "Forces françaises en Allemagne"};

    /** ce qui est écrit dessus : AB123CD devient AB-123-CD */
    static String written(Prefs p) { if (p.plateKind == Prefs.FREE) return p.plate.trim(); String n = p.number; return n.length() > 5 ? n.substring(0, 2) + "-" + n.substring(2, 5) + "-" + n.substring(5) : n.length() > 2 ? n.substring(0, 2) + "-" + n.substring(2) : n; }
    /** la même chose, pour la ligne des réglages */
    static String summary(Prefs p) { return p.plateKind == Prefs.NONE ? "Aucune" : written(p).length() == 0 ? "Vierge" : written(p); }
    /** La touche a-t-elle un sens ici ? Un numéro français suit la forme AA-123-AA, sans I, O ni U. */
    private boolean fits(char k) {
        Prefs p = ui.p; if (k == '<') return (p.plateKind == Prefs.FREE ? p.plate : p.number).length() > 0; if (p.plateKind == Prefs.FREE) return p.plate.length() < MAX; int n = p.number.length(); if (n >= DIGITS) return false;
        return n > 1 && n < 5 ? k >= '0' && k <= '9' : k >= 'A' && k <= 'Z' && "IOU".indexOf(k) < 0;
    }

    // ---------- page ----------
    void draw(Canvas c) {
        float u = ui.u, l = ui.sx + 48 * u, wide = ui.sr2 - ui.sx - 96 * u, y = ui.padT + 108 * u, ph = wide * H / W; Prefs p = ui.p; int ink = ui.light.panelInk, soft = ui.light.panelSoft; ui.scrollMax = 0;
        if (p.plateKind != Prefs.NONE) { c.save(); c.scale(wide / W, wide / W, l, y); paint(c, ui, l, y); c.restore(); } else { ui.line.setColor(Ui.alpha(ink, .28f)); ui.line.setStrokeWidth(2 * u); ui.r.set(l + u, y + u, l + wide - u, y + ph - u); c.drawRoundRect(ui.r, 12 * u, 12 * u, ui.line); ui.label(c, "Sans plaque", l + wide / 2, y + ph / 2 + 10 * u, 28 * u, ui.fText, soft, Paint.Align.CENTER, 0); }
        y += ph + 24 * u; ui.segments(c, l, y, wide, KINDS, p.plateKind, KIND); y += 84 * u; if (p.plateKind == Prefs.NONE) { ui.wrap(c, "L’Aveo n’a plus de plaque, ni devant ni derrière.", l, y + 36 * u, 24 * u, 34 * u, ui.fText, soft, wide); return; }
        for (int i = 0; i < 3; i++) { String s = TABS[i == 0 ? p.plateKind : i + 1]; float x = l + wide / 3 * (i + .5f); boolean on = i == tab; float tw = ui.label(c, s, x, y + 40 * u, 24 * u, ui.fText, on || ui.down(TAB, i) ? ink : soft, Paint.Align.CENTER, wide / 3); if (on) ui.box(c, x - tw / 2, y + 54 * u, x + tw / 2, y + 58 * u, 2 * u, ink); ui.hit(TAB, i, x - wide / 6, y - 6 * u, x + wide / 6, y + 68 * u); }
        y += 80 * u; if (tab == 0) keyboard(c, l, y, wide); else if (tab == 1) departments(c, l, y, wide); else backs(c, l, y, wide);
    }
    private void keyboard(Canvas c, float l, float y, float wide) {
        float u = ui.u, kw = wide / 10, kh = Math.min(82 * u, (ui.h - ui.padB - y - 10 * u) / 4); int ink = ui.light.panelInk;
        for (int r = 0; r < KEYS.length; r++) for (int i = 0, n = KEYS[r].length(); i < n; i++) {
            char k = KEYS[r].charAt(i); boolean ok = fits(k); float w = k == '<' || k == '_' ? kw * 1.5f : kw, kx = l + i * kw + (k == '<' ? kw * .5f : 0), ky = y + r * kh; int col = ok ? ink : Ui.alpha(ink, .26f); ui.box(c, kx + 3 * u, ky + 3 * u, kx + w - 3 * u, ky + kh - 5 * u, 12 * u, Ui.alpha(ink, ok ? ui.down(KEY, k) ? .26f : .08f : .03f));
            float cx = kx + w / 2, cy = ky + kh / 2 - u; if (k == '<') { ui.line.setColor(col); ui.line.setStrokeWidth(3.2f * u); c.drawLine(cx - 15 * u, cy, cx + 15 * u, cy, ui.line); c.drawLine(cx - 15 * u, cy, cx - 6 * u, cy - 9 * u, ui.line); c.drawLine(cx - 15 * u, cy, cx - 6 * u, cy + 9 * u, ui.line); } else if (k == '_') ui.label(c, "Espace", cx, cy + 7 * u, 19 * u, ui.fText, col, Paint.Align.CENTER, w); else ui.label(c, "" + k, cx, cy + 10 * u, 28 * u, ui.fText, col, Paint.Align.CENTER, 0);
            if (ok) ui.hit(KEY, k, kx, ky, kx + w, ky + kh);
        }
    }
    private void departments(Canvas c, float l, float y, float wide) {
        float u = ui.u, cw = wide / 7, rh = 66 * u, top = y + 48 * u; Prefs p = ui.p; int ink = ui.light.panelInk, now = land(p.dept); ui.label(c, LAND[now][1], l, y + 28 * u, 28 * u, ui.fWide, ink, Paint.Align.LEFT, wide);
        int rows = (LAND.length + 6) / 7; ui.scrollMax = Math.max(0, rows * rh + 24 * u - (ui.h - ui.padB - top)); if (seek) { seek = false; ui.scroll = Math.max(0, Math.min(ui.scrollMax, now / 7 * rh - 2 * rh)); }
        ui.clip(c, ui.sx, top, ui.sr2, ui.h); for (int i = 0; i < LAND.length; i++) { float x = l + i % 7 * cw, yy = top + i / 7 * rh - ui.scroll; if (yy > ui.h || yy + rh < top) continue; boolean on = i == now; ui.box(c, x + 3 * u, yy + 3 * u, x + cw - 3 * u, yy + rh - 5 * u, 12 * u, on ? ink : Ui.alpha(ink, ui.down(DEPT, i) ? .26f : .08f)); ui.label(c, LAND[i][0], x + cw / 2, yy + rh / 2 + 9 * u, 26 * u, ui.fText, on ? ui.light.panel : ink, Paint.Align.CENTER, 0); ui.hit(DEPT, i, x, yy, x + cw, yy + rh); } ui.unclip(c);
    }
    private boolean seek;
    private void backs(Canvas c, float l, float y, float wide) {
        float u = ui.u, cw = wide / BACKS.length; Prefs p = ui.p; for (int i = 0; i < BACKS.length; i++) { float x = l + cw * (i + .5f); ui.dot(c, x, y + 44 * u, 28 * u, BACKS[i], p.plateBack == i); ui.hit(BACK, i, x - cw / 2, y - 6 * u, x + cw / 2, y + 96 * u); }
        ui.label(c, NAMES[p.plateBack], l, y + 128 * u, 28 * u, ui.fWide, ui.light.panelInk, Paint.Align.LEFT, 0); ui.label(c, USES[p.plateBack], l, y + 160 * u, 22 * u, ui.fText, ui.light.panelSoft, Paint.Align.LEFT, wide); ui.sy = y + 184 * u; ui.toggle(c, "Bandes bleues", "L’Europe à gauche, le département à droite", 18, p.bands);
    }

    // ---------- dessin de la plaque ----------
    private static final int W = 1040, H = 220, BAND = 92; // une plaque de voiture fait 520 × 110 mm : deux points par millimètre
    /** l'image posée sur les deux plaques de la voiture 3D, ou null s'il n'y en a pas */
    static Bitmap image(Ui ui) { if (ui.p.plateKind == Prefs.NONE) return null; Bitmap b = Bitmap.createBitmap(512, 128, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.scale(512f / W, 128f / H, 0, 0); ui.plate.paint(c, ui, 0, 0); return b; }
    private void paint(Canvas c, Ui ui, float x, float y) {
        Prefs p = ui.p; int back = BACKS[p.plateBack], ink = INKS[p.plateBack]; ui.box(c, x, y, x + W, y + H, 20, 0xFF15181B); ui.box(c, x + 7, y + 7, x + W - 7, y + H - 7, 15, back); float in = 0;
        if (p.bands) { in = BAND; band(c, x, y, back, true); stars(c, x + 7 + BAND / 2f, y + 72); word(c, "F", x + 7 + BAND / 2f, y + 184, 76, 0xFFFFFFFF, 60);
            band(c, x, y, back, false); float bx = x + W - 7 - BAND / 2f; String[] d = LAND[land(p.dept)]; if (p.plateBack == PINK) { java.util.Calendar k = java.util.Calendar.getInstance(); k.add(java.util.Calendar.MONTH, 4); word(c, two(k.get(java.util.Calendar.MONTH) + 1), bx, y + 96, 64, 0xFFFFFFFF, 76); ui.box(c, bx - 26, y + 110, bx + 26, y + 114, 2, 0xFFFFFFFF); word(c, two(k.get(java.util.Calendar.YEAR) % 100), bx, y + 172, 64, 0xFFFFFFFF, 76); } /* provisoire : la date de fin remplace le département */
            else { emblem(c, Integer.parseInt(d[2]), bx - 32, y + 30, 64); word(c, d[0], bx, y + 184, 72, 0xFFFFFFFF, 80); } }
        String t = written(p); if (t.length() > 0) word(c, t, x + W / 2f, y + H / 2f + 74, 203, ink, W - 2 * in - 74);
    }
    private static String two(int n) { return n < 10 ? "0" + n : "" + n; }
    private void band(Canvas c, float x, float y, int back, boolean left) { float a = left ? x + 7 : x + W - 7 - BAND, z = a + BAND; ui.box(c, a, y + 7, z, y + H - 7, 15, 0xFF123F9C); if (left) ui.box(c, z - 15, y + 7, z, y + H - 7, 0, 0xFF123F9C); else ui.box(c, a, y + 7, a + 15, y + H - 7, 0, 0xFF123F9C); }
    /** un mot centré, resserré s'il dépasse */
    private void word(Canvas c, String s, float x, float y, float size, int col, float max) { Paint q = ui.text; q.setTypeface(ui.fText); q.setTextSize(size); q.setTextAlign(Paint.Align.LEFT); q.setColor(col); q.setLetterSpacing(size > 100 ? .035f : 0); float tw = q.measureText(s), k = Math.min(1, max / tw); c.save(); c.scale(k, 1, x, y); c.drawText(s, x - tw / 2, y, q); c.restore(); q.setLetterSpacing(0); }
    private void stars(Canvas c, float x, float y) { for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; star(c, x + 29 * (float) Math.sin(a), y - 29 * (float) Math.cos(a), 7.4f, 5, .40f, 0xFFFFCC00); } }
    private void star(Canvas c, float x, float y, float r, int n, float in, int col) { path.reset(); for (int i = 0; i < n * 2; i++) { double a = i * Math.PI / n; float q = i % 2 == 0 ? r : r * in, px = x + q * (float) Math.sin(a), py = y - q * (float) Math.cos(a); if (i == 0) path.moveTo(px, py); else path.lineTo(px, py); } path.close(); fill(c, col); }
    private void fill(Canvas c, int col) { ui.fill.setStyle(Paint.Style.FILL); ui.fill.setColor(col); c.drawPath(path, ui.fill); }
    /** surface fermée : coordonnées de 0 à 1 dans l'emblème */
    private void shape(Canvas c, int col, float... q) { path.reset(); path.moveTo(ex + q[0] * es, ey + q[1] * es); for (int i = 2; i < q.length; i += 2) path.lineTo(ex + q[i] * es, ey + q[i + 1] * es); path.close(); fill(c, col); }
    private void rect(Canvas c, int col, float l, float t, float r, float b) { ui.box(c, ex + l * es, ey + t * es, ex + r * es, ey + b * es, 0, col); }
    private void disk(Canvas c, int col, float x, float y, float r) { ui.fill.setStyle(Paint.Style.FILL); ui.fill.setColor(col); c.drawCircle(ex + x * es, ey + y * es, r * es, ui.fill); }
    private void lily(Canvas c, int col, float x, float y, float s) { shape(c, col, x, y - .5f * s, x + .16f * s, y - .12f * s, x + .09f * s, y + .12f * s, x - .09f * s, y + .12f * s, x - .16f * s, y - .12f * s); shape(c, col, x + .12f * s, y + .12f * s, x + .20f * s, y - .20f * s, x + .40f * s, y - .22f * s, x + .44f * s, y, x + .32f * s, y - .05f * s); shape(c, col, x - .12f * s, y + .12f * s, x - .20f * s, y - .20f * s, x - .40f * s, y - .22f * s, x - .44f * s, y, x - .32f * s, y - .05f * s); shape(c, col, x - .26f * s, y + .12f * s, x + .26f * s, y + .12f * s, x + .26f * s, y + .21f * s, x - .26f * s, y + .21f * s); shape(c, col, x - .08f * s, y + .21f * s, x + .08f * s, y + .21f * s, x + .14f * s, y + .48f * s, x - .14f * s, y + .48f * s); }
    private void leopard(Canvas c, int col, float y) { shape(c, col, .16f, y, .24f, y - .11f, .34f, y - .05f, .72f, y - .07f, .84f, y - .16f, .88f, y - .12f, .78f, y + .01f, .76f, y + .13f, .69f, y + .13f, .67f, y + .05f, .40f, y + .05f, .37f, y + .13f, .30f, y + .13f, .28f, y + .04f); }
    private float ex, ey, es; private static final int OR = 0xFFF6C445, GUEULES = 0xFFC8202B, AZUR = 0xFF1B4FA8, BLANC = 0xFFF7F7F5, NOIR = 0xFF15171A, SINOPLE = 0xFF2C8A4B;
    /** Un petit écusson par région, d'après les drapeaux et blasons historiques : les logos des régions sont des marques. */
    private void emblem(Canvas c, int region, float x, float y, float s) {
        ui.box(c, x - 2, y - 2, x + s + 2, y + s + 2, 8, BLANC); ex = x; ey = y; es = s; c.save(); c.clipRect(x, y, x + s, y + s); rect(c, region == 2 || region == 4 || region == 6 || region == 17 ? BLANC : region == 5 || region == 12 ? OR : region == 8 || region == 10 || region == 13 ? GUEULES : region == 14 ? SINOPLE : region == 15 ? OR : AZUR, 0, 0, 1, 1); switch (region) {
            case 0: shape(c, BLANC, 0, 1, .34f, .34f, .52f, .66f, .70f, .22f, 1, .80f, 1, 1); shape(c, AZUR, .24f, .54f, .34f, .34f, .44f, .52f, .34f, .60f); disk(c, OR, .20f, .22f, .10f); break;
            case 1: for (int i = 0; i < 3; i++) { float a = i * .5f - .25f; shape(c, OR, a, 0, a + .25f, 0, a + .25f + .25f, .5f, a + .75f, 1, a + .5f, 1); } rect(c, GUEULES, 0, 0, 1, .10f); rect(c, GUEULES, 0, .90f, 1, 1); rect(c, GUEULES, 0, 0, .10f, 1); rect(c, GUEULES, .90f, 0, 1, 1); break;
            case 2: for (int i = 0; i < 5; i++) rect(c, NOIR, 0, i / 4.5f, 1, i / 4.5f + 1 / 9f); rect(c, BLANC, 0, 0, .46f, .555f); for (int i = 0; i < 6; i++) shape(c, NOIR, .09f + i % 3 * .14f, .12f + i / 3 * .24f, .14f + i % 3 * .14f, .27f + i / 3 * .24f, .04f + i % 3 * .14f, .27f + i / 3 * .24f); break;
            case 3: lily(c, OR, .5f, .5f, .86f); break;
            case 4: shape(c, NOIR, .30f, .30f, .40f, .14f, .60f, .10f, .76f, .20f, .82f, .38f, .78f, .58f, .70f, .68f, .74f, .92f, .34f, .92f, .40f, .74f, .26f, .72f, .24f, .62f, .16f, .54f, .26f, .44f); shape(c, BLANC, .25f, .36f, .80f, .22f, .84f, .34f, .27f, .48f); shape(c, BLANC, .80f, .26f, .98f, .34f, .94f, .50f, .80f, .34f); break;
            case 5: shape(c, GUEULES, 0, 0, .30f, 0, 1, .70f, 1, 1, .70f, 1, 0, .30f); for (int i = 0; i < 3; i++) disk(c, BLANC, .25f + i * .25f, .25f + i * .25f, .07f); break;
            case 6: disk(c, AZUR, .32f, .36f, .20f); disk(c, AZUR, .68f, .36f, .20f); shape(c, AZUR, .13f, .43f, .5f, .40f, .87f, .43f, .5f, .90f); break;
            case 7: lily(c, OR, .28f, .28f, .44f); lily(c, OR, .72f, .28f, .44f); lily(c, OR, .5f, .72f, .44f); break;
            case 8: leopard(c, OR, .30f); leopard(c, OR, .70f); break;
            case 9: rect(c, GUEULES, 0, 0, 1, .60f); leopard(c, OR, .31f); for (int i = 0; i < 2; i++) for (int k = 0; k < 3; k++) shape(c, BLANC, k / 3f, .72f + i * .15f, k / 3f + .167f, .66f + i * .15f, k / 3f + .333f, .72f + i * .15f, k / 3f + .167f, .71f + i * .15f); break;
            case 10: for (int i = 0; i < 4; i++) { float sx = i == 0 ? 1 : i == 1 ? -1 : 0, sy = i == 2 ? 1 : i == 3 ? -1 : 0, nx = sy, ny = sx; shape(c, OR, .5f, .5f, .5f + sx * .30f + nx * .16f, .5f + sy * .30f + ny * .16f, .5f + sx * .42f, .5f + sy * .42f, .5f + sx * .30f - nx * .16f, .5f + sy * .30f - ny * .16f); disk(c, OR, .5f + sx * .42f, .5f + sy * .42f, .05f); disk(c, OR, .5f + sx * .30f + nx * .18f, .5f + sy * .30f + ny * .18f, .05f); disk(c, OR, .5f + sx * .30f - nx * .18f, .5f + sy * .30f - ny * .18f, .05f); } disk(c, GUEULES, .5f, .5f, .07f); break;
            case 11: rect(c, BLANC, 0, 0, .5f, 1); shape(c, NOIR, .25f, .20f, .36f, .62f, .14f, .62f); disk(c, NOIR, .25f, .24f, .06f); disk(c, NOIR, .15f, .32f, .05f); disk(c, NOIR, .35f, .32f, .05f); lily(c, OR, .75f, .5f, .50f); break;
            case 12: for (int i = 0; i < 4; i++) rect(c, GUEULES, .11f + i * .222f, 0, .222f + i * .222f, 1); break;
            case 13: star(c, x + .5f * s, y + .5f * s, .44f * s, 14, .62f, OR); break;
            case 14: rect(c, NOIR, 0, .5f, 1, 1); shape(c, GUEULES, 0, 0, .56f, .5f, 0, 1); break;
            case 15: shape(c, SINOPLE, 0, 0, 1, 0, 1, 1); star(c, x + .5f * s, y + .52f * s, .30f * s, 5, .40f, GUEULES); break;
            case 16: for (int i = -2; i <= 2; i++) { double a = i * .56; float px = (float) Math.sin(a), py = -(float) Math.cos(a); shape(c, OR, .5f, .72f, .5f + px * .9f - py * .09f, .72f + py * .9f + px * .09f, .5f + px * .9f + py * .09f, .72f + py * .9f - px * .09f); } shape(c, GUEULES, .08f, 1, .5f, .44f, .92f, 1); break;
            default: shape(c, AZUR, .18f, .12f, .82f, .12f, .82f, .5f, .18f, .5f); shape(c, GUEULES, .18f, .5f, .82f, .5f, .74f, .78f, .5f, .92f, .26f, .78f); disk(c, BLANC, .5f, .32f, .13f); disk(c, AZUR, .5f, .27f, .11f); disk(c, OR, .38f, .64f, .07f); disk(c, OR, .62f, .64f, .07f); break;
        } c.restore();
    }

    boolean tap(int id, int arg) {
        Prefs p = ui.p; boolean free = p.plateKind == Prefs.FREE; switch (id) {
            case KIND: p.plateKind = arg; tab = 0; ui.scroll = 0; break;
            case TAB: tab = arg; ui.scroll = 0; seek = arg == 1; return true;
            case DEPT: p.dept = LAND[arg][0]; p.bands = true; break;
            case BACK: p.plateBack = arg; break;
            case KEY: { String s = free ? p.plate : p.number; if (!fits((char) arg)) return true; s = arg == '<' ? s.substring(0, s.length() - 1) : s + (arg == '_' ? ' ' : (char) arg); if (free) p.plate = s; else p.number = s; break; }
            default: return false;
        }
        ui.host.changed("plate"); return true;
    }
}
