package com.habitacle.launcher;

import android.graphics.Bitmap; import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Path;

/** « Ton Aveo » : peinture, jantes, vitres, bandes et plaque. La voiture change en direct, à gauche du panneau. */
final class Garage {
    static final int TAB = 30, PAINT = 31, RIM = 32, RIM_PAINT = 33, TINT = 34, BAND = 35, BAND_PAINT = 36, KEY = 37; // zones tactiles
    private static final String[] TABS = {"Peinture", "Jantes", "Vitres", "Bandes", "Plaque"}, KEYS = {"1234567890", "AZERTYUIOP", "QSDFGHJKLM", "WXCVBN-_<"};
    static final int MAX = 10; int tab; private final Ui ui; private final Path path = new Path();
    Garage(Ui ui) { this.ui = ui; }

    /** la caméra se place devant ce qu'on est en train de régler */
    int view() { Prefs p = ui.p; return tab == 1 ? Scene.V_JANTES : tab == 2 ? Scene.V_VITRES : tab == 3 ? p.band == 3 ? Scene.V_BAS : p.band == 0 ? Scene.LIBRE : Scene.V_BANDES : tab == 4 ? Scene.V_PLAQUE : Scene.LIBRE; }

    void draw(Canvas c) {
        float u = ui.u, l = ui.sx + 48 * u, wide = ui.sr2 - ui.sx - 96 * u, y = ui.padT + 106 * u, cw = wide / TABS.length; int ink = ui.light.panelInk, soft = ui.light.panelSoft; Prefs p = ui.p; ui.scrollMax = 0;
        for (int i = 0; i < TABS.length; i++) { float x = l + cw * (i + .5f); boolean on = i == tab; float tw = ui.label(c, TABS[i], x, y + 44 * u, 23 * u, ui.fText, on || ui.down(TAB, i) ? ink : soft, Paint.Align.CENTER, cw); if (on) ui.box(c, x - tw / 2, y + 60 * u, x + tw / 2, y + 64 * u, 2 * u, ink); ui.hit(TAB, i, x - cw / 2, y, x + cw / 2, y + 80 * u); }
        y += 112 * u;
        if (tab == 0) for (int i = 0; i < Prefs.PAINTS.length; i++) { float x = l + wide / 4 * (i % 4 + .5f), yy = y + 52 * u + i / 4 * 168 * u; ui.dot(c, x, yy, 44 * u, Prefs.PAINTS[i], p.paint == i); name(c, Prefs.PAINT_NAMES[i], x, yy + 88 * u, p.paint == i, wide / 4); ui.hit(PAINT, i, x - wide / 8, yy - 60 * u, x + wide / 8, yy + 104 * u); }
        else if (tab == 1) { for (int i = 0; i < 4; i++) { float x = l + wide / 4 * (i + .5f); cell(c, x, y - 12 * u, wide / 4, 172 * u, p.rim == i); rim(c, i, x, y + 60 * u, 48 * u, p.rim == i ? ink : soft); name(c, Prefs.RIMS[i], x, y + 142 * u, p.rim == i, wide / 4); ui.hit(RIM, i, x - wide / 8, y - 12 * u, x + wide / 8, y + 166 * u); } colours(c, y + 176 * u, Prefs.RIM_PAINTS, Prefs.RIM_NAMES, p.rimPaint, RIM_PAINT); }
        else if (tab == 2) for (int i = 0; i < 4; i++) { float x = l + wide / 2 * (i % 2 + .5f), yy = y + i / 2 * 196 * u; cell(c, x, yy - 12 * u, wide / 2, 184 * u, p.tint == i); glass(c, i, x, yy + 62 * u, 96 * u); name(c, Prefs.TINTS[i], x, yy + 146 * u, p.tint == i, wide / 2); ui.hit(TINT, i, x - wide / 4, yy - 12 * u, x + wide / 4, yy + 172 * u); }
        else if (tab == 3) { for (int i = 0; i < 5; i++) { float x = l + cw * (i + .5f); cell(c, x, y - 12 * u, cw, 206 * u, p.band == i); band(c, i, x, y + 74 * u); name(c, Prefs.BANDS[i], x, y + 176 * u, p.band == i, cw + 8 * u); ui.hit(BAND, i, x - cw / 2, y - 12 * u, x + cw / 2, y + 194 * u); } if (p.band > 0) colours(c, y + 210 * u, Prefs.BAND_PAINTS, Prefs.BAND_NAMES, p.bandPaint, BAND_PAINT); }
        else keyboard(c, l, y - 14 * u, wide);
    }
    private void name(Canvas c, String s, float x, float y, boolean on, float max) { ui.label(c, s, x, y, 20 * ui.u, ui.fText, on ? ui.light.panelInk : ui.light.panelSoft, Paint.Align.CENTER, max); }
    private void cell(Canvas c, float x, float y, float w, float h, boolean on) { if (on) ui.box(c, x - w / 2 + 3 * ui.u, y, x + w / 2 - 3 * ui.u, y + h, 20 * ui.u, ui.light.panelLine); }
    private void colours(Canvas c, float y, int[] cols, String[] names, int sel, int id) {
        float u = ui.u, l = ui.sx + 48 * u, wide = ui.sr2 - ui.sx - 96 * u, cw = wide / cols.length; ui.label(c, "Couleur", l, y + 44 * u, 28 * u, ui.fWide, ui.light.panelInk, Paint.Align.LEFT, 0); ui.label(c, names[sel], ui.sr2 - 48 * u, y + 44 * u, 24 * u, ui.fText, ui.light.panelSoft, Paint.Align.RIGHT, 0);
        for (int i = 0; i < cols.length; i++) { float x = l + cw * (i + .5f), yy = y + 108 * u; ui.dot(c, x, yy, 30 * u, cols[i] == 0 ? 0xFFBCC1C5 : cols[i] == Prefs.BODY ? Prefs.PAINTS[ui.p.paint] : cols[i], i == sel); if (cols[i] == Prefs.BODY) { ui.line.setColor(ui.on(Prefs.PAINTS[ui.p.paint])); ui.line.setStrokeWidth(3 * u); side(x, yy + 2 * u, 34 * u); c.drawPath(path, ui.line); } ui.hit(id, i, x - cw / 2, yy - 54 * u, x + cw / 2, yy + 54 * u); }
    }
    /** petite silhouette de voiture, pour « couleur de la carrosserie » */
    private void side(float x, float y, float w) { float[] q = {-.5f, .16f, -.48f, -.05f, -.28f, -.09f, -.12f, -.30f, .24f, -.30f, .42f, -.06f, .5f, -.02f, .5f, .16f}; path.reset(); path.moveTo(x + q[0] * w, y + q[1] * w); for (int i = 2; i < q.length; i += 2) path.lineTo(x + q[i] * w, y + q[i + 1] * w); path.close(); }

    // ---------- dessins ----------
    private void rim(Canvas c, int kind, float x, float y, float r, int col) {
        float u = ui.u; Paint k = ui.line; k.setColor(col); k.setStrokeWidth(4 * u); c.drawCircle(x, y, r, k); k.setStrokeWidth(2 * u); c.drawCircle(x, y, r * .84f, k); float a = r * .20f, b = r * .80f;
        if (kind == 0) { k.setStrokeWidth(9 * u); for (int i = 0; i < 5; i++) ray(c, x, y, i / 5f, i / 5f, a, b); }
        else if (kind == 1) { k.setStrokeWidth(4 * u); for (int i = 0; i < 10; i++) ray(c, x, y, i / 10f, i / 10f, a, b); }
        else if (kind == 2) { k.setStrokeWidth(4 * u); for (int i = 0; i < 5; i++) for (int s = -1; s < 2; s += 2) ray(c, x, y, i / 5f + s * .012f, i / 5f + s * .034f, a, b); }
        else { k.setStrokeWidth(2.6f * u); for (int i = 0; i < 15; i++) for (int j = 0; j < 4; j++) ray(c, x, y, i / 15f + twist(j), i / 15f + twist(j + 1), a + (b - a) * j / 4, a + (b - a) * (j + 1) / 4); }
    }
    private static float twist(int j) { return .10f * j * j / 16; }
    private void ray(Canvas c, float x, float y, float t0, float t1, float r0, float r1) { double a = t0 * 2 * Math.PI, b = t1 * 2 * Math.PI; c.drawLine(x + r0 * (float) Math.sin(a), y - r0 * (float) Math.cos(a), x + r1 * (float) Math.sin(b), y - r1 * (float) Math.cos(b), ui.line); }
    private static final float[][] VERRES = {{-1, .5f, -.40f, -.34f, -.06f, -.5f, .02f, .5f}, {.10f, .5f, .03f, -.5f, .56f, -.44f, .92f, -.06f, .86f, .5f}}; private static final float[][] FONCE = {{.10f, .10f}, {.42f, .42f}, {.30f, .92f}, {.92f, .92f}};
    private void glass(Canvas c, int kind, float x, float y, float h) {
        for (int i = 0; i < 2; i++) { float[] q = VERRES[i]; path.reset(); path.moveTo(x + q[0] * h, y + q[1] * h); for (int k = 2; k < q.length; k += 2) path.lineTo(x + q[k] * h, y + q[k + 1] * h); path.close(); Paint f = ui.fill; f.setStyle(Paint.Style.FILL); f.setColor(Ui.alpha(ui.light.dark ? 0xFF05080C : ui.light.panelInk, FONCE[kind][i])); c.drawPath(path, f); ui.line.setColor(ui.light.panelSoft); ui.line.setStrokeWidth(2.4f * ui.u); c.drawPath(path, ui.line); }
    }
    /** la voiture vue de dessus, l'avant en haut */
    private void band(Canvas c, int kind, float x, float y) {
        float u = ui.u, a = 32 * u, b = 72 * u; int col = Prefs.BAND_PAINTS[ui.p.bandPaint], body = Prefs.PAINTS[ui.p.paint], glass = 0xFF2A3138; int far = 0; for (int i = 0; i < 24; i += 8) far += Math.abs((col >> i & 255) - (body >> i & 255));
        if (far < 60) col = Light.mixc(col, ui.on(body), .28f); // blanc sur blanc : le dessin reste lisible
        ui.box(c, x - a, y - b, x + a, y + b, 17 * u, body);
        if (kind == 1) { ui.box(c, x - 13 * u, y - b, x - 3 * u, y + b, 0, col); ui.box(c, x + 3 * u, y - b, x + 13 * u, y + b, 0, col); }
        if (kind == 2) { ui.box(c, x - 19 * u, y - b + 2 * u, x - 6 * u, y + b - 2 * u, 0, col); ui.box(c, x - 23.5f * u, y - b + 3 * u, x - 21.5f * u, y + b - 3 * u, 0, col); }
        if (kind == 3) { ui.box(c, x - a, y - 34 * u, x - a + 6 * u, y + 34 * u, 0, col); ui.box(c, x + a - 6 * u, y - 34 * u, x + a, y + 34 * u, 0, col); }
        ui.box(c, x - 25 * u, y - 34 * u, x + 25 * u, y + 57 * u, 9 * u, glass); ui.box(c, x - 22 * u, y - 14 * u, x + 22 * u, y + 44 * u, 5 * u, kind == 4 ? col : body);
        if (kind == 1) { ui.box(c, x - 13 * u, y - 14 * u, x - 3 * u, y + 44 * u, 0, col); ui.box(c, x + 3 * u, y - 14 * u, x + 13 * u, y + 44 * u, 0, col); }
        if (kind == 2) ui.box(c, x - 19 * u, y - 14 * u, x - 6 * u, y + 44 * u, 0, col);
        ui.line.setColor(Ui.alpha(ui.light.panelInk, .30f)); ui.line.setStrokeWidth(1.8f * u); ui.r.set(x - a, y - b, x + a, y + b); c.drawRoundRect(ui.r, 17 * u, 17 * u, ui.line);
    }

    // ---------- plaque ----------
    private void keyboard(Canvas c, float l, float y, float wide) {
        float u = ui.u, pw = 420 * u, ph = pw * .107f / .5f, x = l + wide / 2 - pw / 2; c.save(); c.scale(pw / W, ph / H, x, y); draw(c, ui, ui.p.plate, x, y); c.restore(); y += ph + 26 * u; float kw = wide / 10, kh = 82 * u; int ink = ui.light.panelInk;
        for (int r = 0; r < KEYS.length; r++) for (int i = 0, n = KEYS[r].length(); i < n; i++) {
            char k = KEYS[r].charAt(i); float w = k == '<' || k == '_' ? kw * 1.5f : kw, kx = l + i * kw + (k == '<' ? kw * .5f : 0), ky = y + r * kh; ui.box(c, kx + 3 * u, ky + 3 * u, kx + w - 3 * u, ky + kh - 5 * u, 12 * u, Ui.alpha(ink, ui.down(KEY, k) ? .26f : .08f));
            float cx = kx + w / 2, cy = ky + kh / 2 - u; if (k == '<') { ui.line.setColor(ink); ui.line.setStrokeWidth(3.2f * u); c.drawLine(cx - 15 * u, cy, cx + 15 * u, cy, ui.line); c.drawLine(cx - 15 * u, cy, cx - 6 * u, cy - 9 * u, ui.line); c.drawLine(cx - 15 * u, cy, cx - 6 * u, cy + 9 * u, ui.line); } else if (k == '_') ui.label(c, "Espace", cx, cy + 7 * u, 19 * u, ui.fText, ink, Paint.Align.CENTER, w); else ui.label(c, "" + k, cx, cy + 10 * u, 28 * u, ui.fText, ink, Paint.Align.CENTER, 0);
            ui.hit(KEY, k, kx, ky, kx + w, ky + kh);
        }
    }
    private static final int W = 598, H = 128; // proportions d'une plaque de 500 × 107 mm
    /** l'image posée sur les deux plaques de la voiture 3D */
    static Bitmap plate(Ui ui, String s) { Bitmap b = Bitmap.createBitmap(512, 128, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.scale(512f / W, 1, 0, 0); draw(c, ui, s, 0, 0); return b; }
    private static void draw(Canvas c, Ui ui, String s, float x, float y) {
        ui.box(c, x, y, x + W, y + H, 12, 0xFF15181B); ui.box(c, x + 5, y + 5, x + W - 5, y + H - 5, 8, 0xFFF2F3F1); ui.box(c, x + 5, y + 5, x + 58, y + H - 5, 8, 0xFF1D3F94); ui.box(c, x + 48, y + 5, x + 58, y + H - 5, 0, 0xFFF2F3F1); ui.box(c, x + W - 58, y + 5, x + W - 5, y + H - 5, 8, 0xFF1D3F94); ui.box(c, x + W - 58, y + 5, x + W - 48, y + H - 5, 0, 0xFFF2F3F1);
        String t = s.trim(); if (t.length() == 0) return; Paint q = ui.text; q.setTypeface(ui.fWide); q.setTextSize(96); q.setLetterSpacing(.03f); q.setTextAlign(Paint.Align.LEFT); q.setColor(0xFF101214); float tw = q.measureText(t), k = Math.min(1, (W - 150) / tw); if (k < 1) { q.setTextSize(96 * Math.max(k, .62f)); tw = q.measureText(t); }
        float sq = Math.min(1, (W - 140) / tw), ty = y + H / 2f + q.getTextSize() * .364f; c.save(); c.scale(sq, 1, x + W / 2f, ty); c.drawText(t, x + W / 2f - tw / 2, ty, q); c.restore(); q.setLetterSpacing(0);
    }

    boolean tap(int id, int arg) {
        Prefs p = ui.p; String what = "look"; switch (id) {
            case TAB: tab = arg; what = ""; break;
            case PAINT: p.paint = arg; break;
            case RIM: p.rim = arg; what = "rim"; break;
            case RIM_PAINT: p.rimPaint = arg; break;
            case TINT: p.tint = arg; break;
            case BAND: p.band = arg; break;
            case BAND_PAINT: p.bandPaint = arg; break;
            case KEY: if (arg == '<') p.plate = p.plate.substring(0, Math.max(0, p.plate.length() - 1)); else if (p.plate.length() < MAX) p.plate += arg == '_' ? ' ' : (char) arg; what = "plate"; break;
            default: return false;
        }
        ui.scene.view(view()); if (what.length() > 0) ui.host.changed(what); return true;
    }
}
