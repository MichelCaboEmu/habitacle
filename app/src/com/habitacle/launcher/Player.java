package com.habitacle.launcher;

import android.graphics.Bitmap; import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Typeface;

/** Le lecteur de musique de l'accueil : pochette, titre, artiste, avancement et commandes, à l'endroit choisi dans les réglages. */
public final class Player {
    private static final int WAIT = 2500, REST = 5000; // ms avant qu'un titre trop long défile, puis entre deux passages
    private final Ui ui; private String heard = ""; private long since;
    /** pochette carrée, coins déjà arrondis ; durée et position du morceau en ms, relevées à l'instant `at` */
    public Bitmap cover; public long length, position, at;
    Player(Ui ui) { this.ui = ui; }

    /** pochette à afficher, ou rien */
    private Bitmap art() { return ui.p.cover && ui.title.length() > 0 ? cover : null; }
    private float done() { long t = position + (ui.playing ? ui.host.now() - at : 0); return Math.max(0, Math.min(1, t / (float) length)); }

    /** En colonne, posé sur `y`, contre le bord gauche ou droit `x`. Renvoie ce qui reste libre au-dessus ; `keep` est la hauteur à réserver pour la suite. */
    float column(Canvas c, float a, float x, float y, boolean right, float keep) {
        float u = ui.u, max = ui.w * .19f, bs = 60 * u; int ink = Ui.alpha(ui.light.ink, a), soft = Ui.alpha(ui.light.ink, a * .8f); boolean has = track(); Bitmap b = art();
        keys(c, a, right ? x + 14 * u - 3 * bs - 20 * u : x - 14 * u, y - bs, has, ui.light.ink); y -= bs;
        if (has && length > 0) { y -= 8 * u; bar(c, right ? x - max : x, y, max, ink, a); }
        if (y - 68 * u < ui.padT + 268 * u) { // presque plus de place sous l'heure : une seule ligne
            float s = b == null ? 0 : 42 * u, in = b == null ? 0 : s + 12 * u; if (b != null) picture(c, b, right ? x - max : x, y - 6 * u - s, s, a);
            roll(c, !has ? "Pas de musique" : ui.artist.length() > 0 ? ui.title + ", " + ui.artist : ui.title, right ? x : x + in, y - 18 * u, 26 * u, ui.fWide, ink, max - in, right); return y - 62 * u;
        }
        float top = ui.padT + 285 * u + keep, free = y - 82 * u - top; boolean big = b != null && free >= 84 * u; float s = 58 * u, in = b != null && !big ? s + 14 * u : 0, tx = right ? x : x + in;
        roll(c, has ? ui.artist : "Lance un morceau", tx, y - 14 * u, 22 * u, ui.fText, soft, max - in, right); roll(c, has ? ui.title : "Pas de musique", tx, y - 46 * u, 26 * u, ui.fWide, ink, max - in, right);
        if (b == null) return y - 96 * u;
        if (!big) { picture(c, b, right ? x - max : x, y - 10 * u - s, s, a); return y - 96 * u; }
        s = Math.min(150 * u, free); y -= 82 * u; picture(c, b, right ? x - s : x, y - s, s, a); return y - s - 24 * u;
    }
    /** En bandeau, centré au-dessus du bouton CarPlay. */
    void band(Canvas c, float a, float y) {
        float u = ui.u, bs = 60 * u, bh = 92 * u, bw = Math.min(ui.w * .54f, 640 * u), l = ui.w / 2 - bw / 2, r = l + bw, t = y - bh; Light k = ui.light; boolean has = track(); Bitmap b = art(); ui.box(c, l, t, r, y, 24 * u, Ui.alpha(k.panel, a * .92f));
        float x = l + 24 * u, kx = r - 3 * bs - 20 * u - 10 * u; if (b != null) { picture(c, b, l + 12 * u, t + 12 * u, 68 * u, a); x = l + 98 * u; } keys(c, a, kx, t + 16 * u, has, k.panelInk);
        float max = kx - x - 14 * u; boolean line = has && length > 0; float up = line ? 6 * u : 0; roll(c, has ? ui.title : "Pas de musique", x, t + 43 * u - up, 26 * u, ui.fWide, Ui.alpha(k.panelInk, a), max, false); roll(c, has ? ui.artist : "Lance un morceau", x, t + 72 * u - up, 22 * u, ui.fText, Ui.alpha(k.panelInk, a * .8f), max, false);
        if (line) bar(c, x, t + 78 * u, max, Ui.alpha(k.panelInk, a), a);
    }
    /** y a-t-il un morceau ? Un nouveau titre se lit depuis le début. */
    private boolean track() { String s = ui.title + "\n" + ui.artist; if (!s.equals(heard)) { heard = s; since = ui.host.now(); } return ui.title.length() > 0; }
    private void keys(Canvas c, float a, float x, float y, boolean has, int col) {
        float u = ui.u, bs = 60 * u; for (int i = 0; i < 3; i++) { float bx = x + i * (bs + 10 * u); ui.media(c, i, bx + bs / 2, y + bs / 2, Ui.alpha(col, a * (has ? 1 : .45f) * (ui.down(Ui.H_MEDIA, i) ? .5f : 1))); if (ui.mode() == Ui.HOME) ui.hit(Ui.H_MEDIA, i, bx, y - 6 * u, bx + bs + 6 * u, y + bs + 8 * u); }
    }
    private void bar(Canvas c, float x, float y, float w, int col, float a) { float h = 4 * ui.u, d = done(); ui.box(c, x, y, x + w, y + h, h / 2, Ui.alpha(col, a * .22f)); if (d > 0) ui.box(c, x, y, x + Math.max(h, w * d), y + h, h / 2, col); if (ui.playing && d < 1 && ui.mode() == Ui.HOME) ui.host.later(1000); }
    private void picture(Canvas c, Bitmap b, float x, float y, float s, float a) { ui.r.set(x, y, x + s, y + s); ui.fill.setColor(0xFF000000); ui.fill.setAlpha(Math.round(255 * Math.max(0, Math.min(1, a)))); c.drawBitmap(b, null, ui.r, ui.fill); ui.fill.setAlpha(255); }
    /** Une ligne de texte. Trop longue, elle défile en boucle, avec une pause à chaque retour au début. */
    private void roll(Canvas c, String s, float x, float y, float size, Typeface f, int col, float max, boolean right) {
        ui.text.setTypeface(f); ui.text.setTextSize(size); float tw = ui.text.measureText(s); if (tw <= max) { ui.label(c, s, x, y, size, f, col, right ? Paint.Align.RIGHT : Paint.Align.LEFT, 0); return; }
        if (right) x -= max; float loop = tw + 56 * ui.u, off = 0; long run = (long) (loop / (46 * ui.u) * 1000), t = ui.host.now() - since - WAIT, wait = -t; if (t >= 0) { t %= run + REST; if (t < run) { off = loop * t / run; wait = 33; } else wait = run + REST - t; }
        c.save(); c.clipRect(x, y - size * 1.1f, x + max, y + size * .4f); ui.label(c, s, x - off, y, size, f, col, Paint.Align.LEFT, 0); if (off > 0) ui.label(c, s, x - off + loop, y, size, f, col, Paint.Align.LEFT, 0); c.restore(); if (ui.mode() == Ui.HOME) ui.host.later(Math.max(16, wait));
    }

    /** Le choix de l'emplacement : trois petits écrans d'accueil. */
    void spots(Canvas c) {
        float u = ui.u, l = ui.sx + 48 * u, gap = 16 * u, cw = (ui.sr2 - ui.sx - 96 * u - 2 * gap) / 3, ch = cw * .56f, y = ui.sy + 62 * u; Light k = ui.light; ui.label(c, "Emplacement du lecteur", l, ui.sy + 38 * u, 26 * u, ui.fText, k.panelInk, Paint.Align.LEFT, 0);
        for (int i = 0; i < 3; i++) {
            float x = l + i * (cw + gap); boolean on = ui.p.spot == i; if (on) ui.box(c, x - 5 * u, y - 5 * u, x + cw + 5 * u, y + ch + 5 * u, 19 * u, k.panelInk); ui.box(c, x, y, x + cw, y + ch, 14 * u, on ? k.panel : k.panelLine); ui.box(c, x, y, x + cw, y + ch, 14 * u, k.panelLine);
            int dim = Ui.alpha(k.panelInk, .28f); ui.box(c, x + cw * .25f, y + ch * .12f, x + cw * .75f, y + ch * .34f, 4 * u, dim); ui.box(c, x + cw * .33f, y + ch * .80f, x + cw * .67f, y + ch * .92f, 4 * u, dim); // l'heure et le bouton CarPlay
            if (i == Prefs.MIDDLE) ui.box(c, x + cw * .28f, y + ch * .60f, x + cw * .72f, y + ch * .75f, 4 * u, k.panelInk); else { float px = i == Prefs.LEFT ? x + cw * .06f : x + cw * .77f; ui.box(c, px, y + ch * .44f, px + cw * .17f, y + ch * .75f, 4 * u, k.panelInk); }
            ui.label(c, Prefs.SPOTS[i], x + cw / 2, y + ch + 34 * u, 22 * u, ui.fText, on ? k.panelInk : k.panelSoft, Paint.Align.CENTER, cw); if (ui.mode() == Ui.SETTINGS) ui.hit(Ui.H_SPOT, i, x - gap / 2, y - 10 * u, x + cw + gap / 2, y + ch + 46 * u);
        }
        ui.sy = y + ch + 54 * u;
    }
}
