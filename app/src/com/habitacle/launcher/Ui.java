package com.habitacle.launcher;

import android.graphics.Bitmap; import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Path; import android.graphics.RectF; import android.graphics.Typeface;
import java.util.ArrayList; import java.util.Calendar; import java.util.List;

/** Toute l'interface, dessinée directement : pas de mise en page XML, pas de bibliothèque. */
public final class Ui {
    public interface Host {
        void redraw(); void scene(); void openCenter(); void openApp(App a); void changed(String what); void act(int what); void appInfo(App a); void media(int cmd); /** redessine dans `ms` millisecondes */ void later(long ms); long now(); List<App> apps(); App center();
    }
    public static final int HOME = 0, APPS = 1, SETTINGS = 2, PICK = 3, PLATE = 4, DOORS = 5;
    public static final int IMPORT = 1, RESET_MODEL = 2, TURN_MODEL = 3, SET_HOME = 4, ANDROID_SETTINGS = 5, NOTIF_ACCESS = 6, UPDATE = 7, CAR_SETTINGS = 8, BEEP = 9, BEEP2 = 10, DOOR_ALERT = 11;
    // zones tactiles
    static final int H_SLAB = 1, H_APPS = 2, H_SET = 3, H_CLOSE = 4, H_APP = 5, H_FAV = 6, H_CAR = 7, H_LIGHT = 10, H_SLABC = 12, H_TOGGLE = 13, H_ACT = 14, H_PICK = 15, H_MEDIA = 16, H_SHEET = 17, H_SCRIM = 18, H_NIGHT = 19, H_FILM = 20, H_GO = 21, H_WAKE = 22, H_FILMS = 23, H_SPOT = 24; // 30 et plus : Plate, 40 et plus : CanPanel

    final Host host; public final Can can = new Can(); final Plate plate = new Plate(this); public final Player player = new Player(this); private final CanPanel doors = new CanPanel(this); public final Prefs p; public final Scene scene; public Light light = new Light();
    final Typeface fClock, fWide, fText; final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF(); private final Path path = new Path();
    public float w, h, u; float padT, padB; private int mode = HOME; private float open; private int shown = HOME; private long lastT;
    // états venus de l'extérieur
    public boolean phone; public String phoneText = ""; public String title = "", artist = ""; public boolean playing; public float kmh = -1; public String notice = ""; private long noticeUntil; public String modelNote = ""; public String updateLabel = "Mettre à jour Habitacle", updateNote = ""; public boolean updateReady, carSettings; /** l'autoradio affiche sa propre alerte de porte, et une page permet de la couper */ public boolean doorAlert; /** icônes des réglages de la voiture et d'Android */ public Bitmap carIcon, androidIcon;
    private App sheet; private float sheetOpen;

    private static final class Hit { int id, arg; float l, t, r, b; }
    private final ArrayList<Hit> hits = new ArrayList<Hit>(); private int hitN; private float clipT = -1e9f, clipB = 1e9f;
    private int pressId = -1, pressArg; private float downX, downY, lastX, lastY, vx, vy; private long downT, moveT; private boolean moved, longDone;
    float scroll, scrollMax; private float fling, kept; // kept : là où en était la liste des réglages

    public Ui(Host host, Prefs p, Scene scene, Typeface clock, Typeface wide, Typeface txt) {
        this.host = host; this.p = p; this.scene = scene; fClock = clock; fWide = wide; fText = txt; line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
    }
    public void size(float w, float h, float padTop, float padBottom) { this.w = w; this.h = h; padT = padTop; padB = padBottom; u = Math.min(w / 1280f, (h - padTop - padBottom) / 720f); scene.screen(w, h); clockTexture(); host.scene(); }
    public int mode() { return mode; } public float scroll() { return scroll; }

    // ---------- heure ----------
    private Calendar cal = Calendar.getInstance(); private String clockShown = ""; private float leave; private boolean leaving;
    /** l'interface s'efface pendant qu'on monte à bord */
    public void leave(boolean on) { leaving = on; host.redraw(); }
    public void time(Calendar c) {
        cal = c; int d = c.get(Calendar.DAY_OF_YEAR); double hr = c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60.0; Light l = new Light(); l.set(p.light, d, hr, c.get(Calendar.DST_OFFSET) / 3600000.0);
        light = l; scene.light = l; scene.clockInk(l.ink); clockTexture(); host.scene(); host.redraw();
    }
    static final String[] JOURS = {"dimanche", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi"}, MOIS = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"};
    String hour() { int H = cal.get(Calendar.HOUR_OF_DAY), m = cal.get(Calendar.MINUTE); if (!p.h24) { H = H % 12; if (H == 0) H = 12; } return (H < 10 && p.h24 ? "0" : "") + H + ":" + (m < 10 ? "0" : "") + m; }
    private void clockTexture() {
        if (w <= 0) return; String s = hour(); String id = s + w + "x" + h; if (id.equals(clockShown)) return; clockShown = id;
        text.setTypeface(fClock); text.setTextAlign(Paint.Align.LEFT); text.setTextSize(312 * u); text.setLetterSpacing(-.025f);
        float max = w * .80f, tw = text.measureText(s); if (tw > max) { text.setTextSize(312 * u * max / tw); tw = max; }
        float cap = text.getTextSize() * .729f; int bw = (int) Math.ceil(tw + 24 * u), bh = (int) Math.ceil(cap + 24 * u);
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); text.setColor(0xFFFFFFFF); int k = s.indexOf(':'); float x = 12 * u, base = cap + 12 * u; String a = s.substring(0, k), z = s.substring(k + 1); // les deux-points montent à mi-hauteur : la voiture ne les coupe pas
        c.drawText(a, x, base, text); x += text.measureText(a); c.drawText(":", x, base - .098f * text.getTextSize(), text); x += text.measureText(":"); c.drawText(z, x, base, text); text.setLetterSpacing(0);
        scene.clock(b, (w - bw) / 2f, padT + 34 * u, light.ink);
    }

    // ---------- dessin ----------
    void hit(int id, int arg, float l, float t, float rr, float b) {
        t = Math.max(t, clipT); b = Math.min(b, clipB); if (b <= t) return; Hit k; if (hitN < hits.size()) k = hits.get(hitN); else { k = new Hit(); hits.add(k); } hitN++; k.id = id; k.arg = arg; k.l = l; k.t = t; k.r = rr; k.b = b;
    }
    boolean down(int id, int arg) { return pressId == id && pressArg == arg && !moved; }
    static int alpha(int c, float a) { return (c & 0xFFFFFF) | (Math.round(((c >>> 24) & 255) * Math.max(0, Math.min(1, a))) << 24); }
    void box(Canvas c, float l, float t, float rr, float b, float rad, int col) { r.set(l, t, rr, b); fill.setStyle(Paint.Style.FILL); fill.setColor(col); c.drawRoundRect(r, rad, rad, fill); }
    float label(Canvas c, String s, float x, float y, float size, Typeface f, int col, Paint.Align al, float max) {
        text.setTypeface(f); text.setTextSize(size); text.setTextAlign(al); text.setColor(col); if (max > 0 && text.measureText(s) > max) { int n = text.breakText(s, true, max - text.measureText("…"), null); s = s.substring(0, Math.max(0, n)).trim() + "…"; }
        c.drawText(s, x, y, text); return text.measureText(s);
    }
    public void draw(Canvas c) {
        long now = host.now(); float dt = lastT == 0 ? .016f : Math.min(.05f, (now - lastT) / 1000f); lastT = now; boolean run = false; hitN = 0; clipT = -1e9f; clipB = 1e9f;
        float want = mode == HOME ? 0 : 1; if (scene.instant) open = want; if (Math.abs(open - want) > .002f) { open = want + (open - want) * (float) Math.exp(-dt * 13); run = true; } else { open = want; if (mode == HOME) shown = HOME; }
        float lw = leaving ? 1 : 0; if (Math.abs(leave - lw) > .004f) { leave = lw + (leave - lw) * (float) Math.exp(-dt * (leaving ? 14 : 8)); run = true; } else leave = lw;
        float sw = sheet != null ? 1 : 0; if (Math.abs(sheetOpen - sw) > .002f) { sheetOpen = sw + (sheetOpen - sw) * (float) Math.exp(-dt * 16); run = true; } else sheetOpen = sw;
        if (Math.abs(fling) > 8) { scroll -= fling * dt; fling *= Math.exp(-dt * 3.2f); run = true; } else fling = 0;
        if (pressId < 0 || !moved) { if (scroll < 0) { scroll = scroll < -1 ? scroll * (float) Math.exp(-dt * 14) : 0; run = true; } else if (scroll > scrollMax) { float o = scroll - scrollMax; scroll = o > 1 ? scrollMax + o * (float) Math.exp(-dt * 14) : scrollMax; run = true; } }
        if (scene.filming()) { if (filmed == 0) filmed = now; if (now - filmed > 12000) scene.cut(); if (scene.ui() > 0) run = true; else host.later(60); } else filmed = 0; // si la 3D ne suit pas, l'interface revient quand même
        boolean black = rests(now); if (black && Math.abs(veil - 1) > .003f || !black && veil > .003f) { boolean was = black(); veil = (black ? 1 : 0) + (veil - (black ? 1 : 0)) * (float) Math.exp(-dt * (black ? 4 : 9)); run = true; if (was) host.scene(); } else veil = black ? 1 : 0; if (!black && night() && mode == HOME && now < awake) host.later(awake - now + 20); follow();
        if (veil < 1 && (shown != APPS && shown != PICK || open < 1)) home(c, (1 - open * 1.8f) * (1 - leave) * scene.ui());
        if (veil > 0) dark(c, veil);
        if (shown == APPS || shown == PICK) apps(c, open); else if (shown != HOME) panel(c, open);
        if (sheetOpen > 0) sheet(c, sheetOpen);
        if (now < noticeUntil) { float a = Math.min(1, (noticeUntil - now) / 250f); text.setTypeface(fText); text.setTextSize(24 * u); float tw = Math.min(w * .8f, text.measureText(notice)); float y = padT + 44 * u; box(c, w / 2 - tw / 2 - 32 * u, y, w / 2 + tw / 2 + 32 * u, y + 64 * u, 16 * u, alpha(light.panel, a)); label(c, notice, w / 2, y + 40 * u, 24 * u, fText, alpha(light.panelInk, a), Paint.Align.CENTER, w * .8f); run = true; }
        if (!longDone && pressId == H_APP && !moved && now - downT > 480 && shown == APPS && sheet == null) { longDone = true; List<App> l = host.apps(); if (pressArg < l.size()) { sheet = l.get(pressArg); run = true; } } else if (pressId == H_APP && !moved && !longDone) run = true;
        if (run) host.redraw();
    }
    // ---------- mode nuit complet, voiture ----------
    /** l'autoradio ferme l'appli en veille, et rien ne permet à Android de la relancer */
    public boolean drowsy;
    /** joue l'animation de démarrage par-dessus l'accueil */
    public void film(float dark) { if (mode != HOME) go(HOME); filmed = 0; scene.film(dark); host.scene(); host.redraw(); }
    private float veil; private long awake, filmed; private int showing = -1, aimed, blinking;
    /** l'écran presque noir est-il demandé en ce moment ? */
    public boolean night() { return p.night == 2 || p.night == 1 && light.night; }
    private boolean rests(long now) { return night() && mode == HOME && sheet == null && now >= awake && !scene.filming() && Can.tell(state()) == null; }
    /** rien d'autre que l'heure et le bouton à l'écran : inutile de dessiner la 3D */
    public boolean black() { return veil >= 1; }
    /** de retour sur l'accueil : la nuit est là tout de suite, sans éclair */
    public void settle() { if (rests(host.now())) veil = 1; }
    /** ce qui est ouvert, parmi les informations choisies */
    int state() { int s = can.state(); if (!p.sense) s &= ~Can.DOORS; if (!p.trunk) s &= ~Can.LIDS; return p.reverse ? s : s & ~1; }
    private void follow() {
        long t = host.now(); int st = state(), look = 0, lamps = p.turn ? can.lamps(t) : 0; if (p.turn && can.turning(t)) host.later(can.beat(t)); if (mode == DOORS) { look = doors.look(st); st = doors.show(st); }
        if (lamps != blinking) { blinking = lamps; scene.blink(lamps); host.scene(); } if (st == showing && look == aimed) return; showing = st; aimed = look; scene.doors(st & 126); scene.reverse((st & 1) != 0); scene.look(look & 127); host.scene();
    }
    /** Une mesure de la voiture, prête à lire ; vide si elle n'arrive pas. Le régime est arrondi à 50 tours. */
    String gauge(int k) { float v = can.value(k, host.now()); if (Float.isNaN(v)) return ""; if (k == Can.OUT) return (v < 0 ? "−" : "") + Math.abs(Math.round(v)) + "°"; int n = k == Can.RPM ? Math.round(v / 50) * 50 : Math.round(v); return n < 1000 ? "" + n : n / 1000 + "\u00a0" + String.valueOf(1000 + n % 1000).substring(1); }
    /** celle de la voiture, sinon celle du GPS */
    String speed() { String v = gauge(Can.SPEED); return v.length() > 0 ? v : kmh < 0 ? "" : "" + Math.round(kmh); }
    private String told = "";
    /** La voiture a parlé : ne redessine que si l'écran doit changer. */
    public void news() { if (mode == DOORS) { host.later(60); return; } long t = host.now(); String s = state() + (p.turn && can.turning(t) ? "/" + can.lamps(t) : "/") + (p.speed ? "/" + speed() : "/") + (p.rpm ? "/" + gauge(Can.RPM) : "/") + (p.outside ? "/" + gauge(Can.OUT) : "/"); if (!s.equals(told)) { told = s; host.redraw(); } }
    private void dark(Canvas c, float a) {
        c.drawColor(alpha(0xFF020304, a)); float by = h - padB - 36 * u, sh = 104 * u, st = by - sh, cw = 250 * u; label(c, hour(), w / 2, padT + (st - padT) / 2 + 92 * u, 250 * u, fClock, alpha(0xFF566675, a), Paint.Align.CENTER, w * .8f);
        App ce = host.center(); String s = centerName(ce); float ic = ce != null && ce.icon != null ? 64 * u : 0, k = down(H_SLAB, 0) ? .975f : 1; c.save(); c.scale(k, k, w / 2, st + sh / 2); box(c, w / 2 - cw, st, w / 2 + cw, by, 26 * u, alpha(0xFF0F151B, a)); text.setTypeface(fWide); text.setTextSize(42 * u); float nw = Math.min(330 * u, text.measureText(s)), x = w / 2 - (nw + (ic > 0 ? ic + 22 * u : 0)) / 2;
        if (ic > 0) { icon(c, ce, x, st + sh / 2 - ic / 2, ic, a * .45f); x += ic + 22 * u; } label(c, s, x, st + sh / 2 + 15 * u, 42 * u, fWide, alpha(0xFF7F92A5, a), Paint.Align.LEFT, 330 * u); c.restore(); if (a > .5f) { hitN = 0; hit(H_WAKE, 0, 0, 0, w, h); hit(H_SLAB, 0, w / 2 - cw - 20 * u, st - 10 * u, w / 2 + cw + 20 * u, h); }
    }
    /** l'image des deux plaques, ou null si la voiture n'en porte pas */
    public Bitmap plate() { return Plate.image(this); }
    public void say(String s) { notice = s; noticeUntil = host.now() + 3500; host.redraw(); }

    private void home(Canvas c, float a) {
        if (a <= 0) return; Light l = light; float m = 48 * u, by = h - padB - 36 * u, sh = 104 * u, sl = w / 2 - 250 * u, sr = w / 2 + 250 * u, st = by - sh; int ink = alpha(l.ink, a);
        if (scene.broken) { label(c, hour(), w / 2, padT + 300 * u, 300 * u, fClock, ink, Paint.Align.CENTER, 0); }
        if (mode == HOME) hit(H_CAR, 0, w * .20f, padT + 90 * u, w * .80f, st - 6 * u);
        // CarPlay : la seule surface pleine de l'écran
        int bg = p.slab == 0 ? l.slab : Prefs.SLABS[p.slab], fg = p.slab == 0 ? l.slabText : on(bg); float k = down(H_SLAB, 0) || down(H_CAR, 0) ? .975f : 1;
        c.save(); c.scale(k, k, w / 2, st + sh / 2); box(c, sl, st, sr, st + sh, 26 * u, alpha(bg, a));
        App ce = host.center(); String name = centerName(ce); boolean two = phone && phoneText.length() > 0; float ic = 64 * u;
        text.setTypeface(fWide); text.setTextSize(42 * u); float nw = Math.min(330 * u, text.measureText(name)); if (two) { text.setTypeface(fText); text.setTextSize(22 * u); nw = Math.max(nw, Math.min(330 * u, text.measureText(phoneText))); }
        float gap = 22 * u, tot = nw + (ce != null && ce.icon != null ? ic + gap : 0), x = w / 2 - tot / 2;
        if (ce != null && ce.icon != null) { icon(c, ce, x, st + sh / 2 - ic / 2, ic, a); x += ic + gap; }
        if (two) { label(c, name, x, st + 51 * u, 38 * u, fWide, alpha(fg, a), Paint.Align.LEFT, 330 * u); label(c, phoneText, x, st + 81 * u, 22 * u, fText, alpha(fg, a * .78f), Paint.Align.LEFT, 330 * u); }
        else label(c, name, x, st + sh / 2 + 15 * u, 42 * u, fWide, alpha(fg, a), Paint.Align.LEFT, 330 * u);
        c.restore(); if (mode == HOME) hit(H_SLAB, 0, sl - 20 * u, st - 10 * u, sr + 20 * u, h);
        // date et température, à gauche
        float left = by - 12 * u; String[] car = Can.tell(state()); String out = p.outside ? gauge(Can.OUT) : "", rpm = p.rpm ? gauge(Can.RPM) : "";
        if (!p.date && out.length() > 0) { label(c, out, m, by - 16 * u, 30 * u, fWide, ink, Paint.Align.LEFT, 0); left = by - 76 * u; }
        if (p.date) { float tw = label(c, JOURS[cal.get(Calendar.DAY_OF_WEEK) - 1], m, by - 56 * u, 30 * u, fText, ink, Paint.Align.LEFT, 0); if (out.length() > 0) label(c, out, m + tw + 20 * u, by - 56 * u, 30 * u, fWide, ink, Paint.Align.LEFT, 0); int d = cal.get(Calendar.DAY_OF_MONTH); label(c, (d == 1 ? "1er" : "" + d) + " " + MOIS[cal.get(Calendar.MONTH)], m, by - 16 * u, 30 * u, fText, ink, Paint.Align.LEFT, 0); left = by - 116 * u; }
        if (car != null) { boolean two2 = car[1].length() > 0; if (two2) label(c, car[1], m, left - 4 * u, 30 * u, fText, ink, Paint.Align.LEFT, 0); label(c, car[0], m, left - (two2 ? 44 : 4) * u, 30 * u, fWide, ink, Paint.Align.LEFT, w * .27f); left -= (two2 ? 104 : 64) * u; }
        if (p.music && p.spot == Prefs.LEFT) left = player.column(c, a, m, left - 6 * u, false, (p.speed ? 74 * u : 0) + (rpm.length() > 0 ? 38 * u : 0)); else if (p.music && p.spot == Prefs.MIDDLE) player.band(c, a, st - 14 * u);
        if (rpm.length() > 0) { label(c, rpm + " tr/min", m, left, 24 * u, fText, ink, Paint.Align.LEFT, 0); left -= 38 * u; }
        if (p.speed) { String v = speed(); float tw = label(c, v.length() > 0 ? v : "--", m, left, 72 * u, fClock, ink, Paint.Align.LEFT, 0); label(c, "km/h", m + tw + 12 * u, left, 24 * u, fText, ink, Paint.Align.LEFT, 0); }
        if (p.speed && can.value(Can.SPEED, host.now()) > 0 || rpm.length() > 0) host.later(Can.STALE + 100); // si la voiture se tait, ses mesures s'effacent
        // apps et réglages, à droite
        float bs = 84 * u, ex = w - m + 12 * u; for (int i = 0; i < 2; i++) { float cx = ex - bs / 2 - (1 - i) * (bs + 14 * u), cy = st + sh / 2; int id = i == 0 ? H_APPS : H_SET; box(c, cx - bs / 2, cy - bs / 2, cx + bs / 2, cy + bs / 2, 24 * u, alpha(l.ink, a * (down(id, 0) ? .28f : .13f))); if (i == 0) glyphApps(c, cx, cy, ink); else { glyphSliders(c, cx, cy, ink); if (updateReady) { fill.setStyle(Paint.Style.FILL); fill.setColor(alpha(bg, a)); c.drawCircle(cx + bs / 2 - 8 * u, cy - bs / 2 + 8 * u, 11 * u, fill); } } if (mode == HOME) hit(id, 0, cx - bs / 2 - 7 * u, cy - bs / 2 - 14 * u, i == 0 ? cx + bs / 2 + 7 * u : w, h); }
        int n = 0; if (p.shortcuts) {
            for (String key : p.favs) { App f = find(key); if (f == null || n >= 4) continue; float cx = ex - bs / 2 - (1 - n % 2) * (bs + 14 * u), cy = st + sh / 2 - (1 + n / 2) * (bs + 14 * u); if (down(H_FAV, n)) box(c, cx - bs / 2, cy - bs / 2, cx + bs / 2, cy + bs / 2, 24 * u, alpha(l.ink, .2f * a)); icon(c, f, cx - 32 * u, cy - 32 * u, 64 * u, a); if (mode == HOME) hit(H_FAV, p.favs.indexOf(key), cx - bs / 2 - 7 * u, cy - bs / 2 - 7 * u, cx + bs / 2 + 7 * u, cy + bs / 2 + 7 * u); n++; }
            if (n == 0) { label(c, "Appui long sur une app", w - m, st - 58 * u, 22 * u, fText, alpha(l.ink, a * .8f), Paint.Align.RIGHT, w * .2f); label(c, "pour l’ajouter ici", w - m, st - 28 * u, 22 * u, fText, alpha(l.ink, a * .8f), Paint.Align.RIGHT, w * .2f); }
        }
        if (p.music && p.spot == Prefs.RIGHT) player.column(c, a, w - m, st + sh / 2 - bs / 2 - 14 * u - (!p.shortcuts ? 0 : n == 0 ? 72 * u : (n + 1) / 2 * (bs + 14 * u)), true, 0);
    }
    static String centerName(App a) { if (a == null) return "Choisir l’app"; String s = (a.pkg + a.label).toLowerCase(); return isLink(s) ? "CarPlay" : a.label; }
    static boolean isLink(String s) { return s.contains("zlink") || s.contains("tlink") || s.contains("carplay") || s.contains("autokit") || s.contains("phonemirror") || s.contains("carlink") || s.contains("speedplay") || s.contains("diplay"); }
    private App find(String key) { for (App a : host.apps()) if (a.key().equals(key)) return a; return null; }
    private void icon(Canvas c, App a, float x, float y, float s, float al) { if (a.icon != null) picture(c, a.icon, x, y, s, al); }
    void picture(Canvas c, Bitmap b, float x, float y, float s, float al) { r.set(x, y, x + s, y + s); fill.setColor(0xFF000000); fill.setAlpha(Math.round(255 * Math.max(0, Math.min(1, al)))); c.drawBitmap(b, null, r, fill); fill.setAlpha(255); }
    private static float luma(int c) { return .2126f * Light.lin(c, 16) + .7152f * Light.lin(c, 8) + .0722f * Light.lin(c, 0); }
    private void glyphApps(Canvas c, float x, float y, int col) { fill.setStyle(Paint.Style.FILL); for (int i = 0; i < 9; i++) { float cx = x + (i % 3 - 1) * 14.5f * u, cy = y + (i / 3 - 1) * 14.5f * u; box(c, cx - 4.6f * u, cy - 4.6f * u, cx + 4.6f * u, cy + 4.6f * u, 2.6f * u, col); } }
    private void glyphSliders(Canvas c, float x, float y, int col) { line.setColor(col); line.setStrokeWidth(3.6f * u); float[] k = {-7, 8}; for (int i = 0; i < 2; i++) { float yy = y + (i * 2 - 1) * 9.5f * u, kx = x + k[i] * u; c.drawLine(x - 19 * u, yy, kx - 6.5f * u, yy, line); c.drawLine(kx + 6.5f * u, yy, x + 19 * u, yy, line); c.drawCircle(kx, yy, 6.5f * u, line); } }
    private void glyphClose(Canvas c, float x, float y, int col) { line.setColor(col); line.setStrokeWidth(4 * u); float d = 12 * u; c.drawLine(x - d, y - d, x + d, y + d, line); c.drawLine(x - d, y + d, x + d, y - d, line); }
    private void tri(Canvas c, float x, float y, float s, float dir, int col) { path.reset(); path.moveTo(x + s * dir, y); path.lineTo(x - s * .7f * dir, y - s); path.lineTo(x - s * .7f * dir, y + s); path.close(); fill.setStyle(Paint.Style.FILL); fill.setColor(col); c.drawPath(path, fill); }
    void media(Canvas c, int i, float x, float y, int col) {
        if (i == 1) { if (playing) { box(c, x - 12 * u, y - 15 * u, x - 4 * u, y + 15 * u, 2 * u, col); box(c, x + 4 * u, y - 15 * u, x + 12 * u, y + 15 * u, 2 * u, col); } else tri(c, x + 2 * u, y, 16 * u, 1, col); }
        else { float d = i == 0 ? -1 : 1; tri(c, x, y, 12 * u, d, col); box(c, x + d * 13 * u - 2 * u, y - 12 * u, x + d * 13 * u + 2 * u, y + 12 * u, 1.5f * u, col); }
    }

    // ---------- applications ----------
    private void apps(Canvas c, float o) {
        Light l = light; float dy = (1 - o) * 46 * u; c.drawColor(alpha(l.panel, o)); int ink = alpha(l.panelInk, o); List<App> list = host.apps(); boolean pick = shown == PICK;
        float m = 64 * u, top = padT + 112 * u; int cols = Math.max(4, Math.min(8, (int) ((w - 2 * m) / (180 * u)))); float cw = (w - 2 * m) / cols, rh = 172 * u; int rows = (list.size() + cols - 1) / cols; scrollMax = Math.max(0, rows * rh + 40 * u - (h - padB - top));
        c.save(); c.clipRect(0, top - 6 * u, w, h); clipT = top - 6 * u; clipB = h;
        for (int i = 0; i < list.size(); i++) {
            App a = list.get(i); float x = m + (i % cols) * cw, y = top + 14 * u + (i / cols) * rh - scroll + dy; if (y > h || y + rh < top) continue; float cx = x + cw / 2, s = 92 * u; boolean on = pick && host.center() != null && host.center().key().equals(a.key());
            float k = down(H_APP, i) ? .94f : 1; if (on) box(c, cx - cw / 2 + 10 * u, y - 10 * u, cx + cw / 2 - 10 * u, y + rh - 22 * u, 24 * u, alpha(l.panelLine, o * 1f));
            icon(c, a, cx - s * k / 2, y + 4 * u + s * (1 - k) / 2, s * k, o); label(c, a.label, cx, y + 128 * u, 22 * u, fText, ink, Paint.Align.CENTER, cw - 24 * u); if (mode == shown) hit(H_APP, i, x, y - 8 * u, x + cw, y + rh - 10 * u);
        }
        if (list.isEmpty()) label(c, "Lecture des applications…", w / 2, h / 2, 26 * u, fText, ink, Paint.Align.CENTER, 0);
        c.restore(); clipT = -1e9f; clipB = 1e9f;
        label(c, pick ? "Quelle app ouvre CarPlay ?" : "Applications", m + 16 * u, padT + 74 * u, 36 * u, fWide, ink, Paint.Align.LEFT, w * .7f); close(c, o, ink);
    }
    void close(Canvas c, float o, int ink) { float x = w - 76 * u, y = padT + 60 * u, s = 38 * u; box(c, x - s, y - s, x + s, y + s, 22 * u, alpha(light.panelInk, o * (down(H_CLOSE, 0) ? .22f : .10f))); glyphClose(c, x, y, ink); if (mode == shown) hit(H_CLOSE, 0, x - 60 * u, 0, w, y + 56 * u); }
    private void sheet(Canvas c, float o) {
        Light l = light; if (sheet == null) return; c.drawColor(alpha(0xFF000000, o * .45f)); if (o > .5f) hit(H_SCRIM, 0, 0, 0, w, h); float sw = 620 * u, sh = 300 * u, x = w / 2 - sw / 2, y = h / 2 - sh / 2 + (1 - o) * 30 * u; box(c, x, y, x + sw, y + sh, 28 * u, alpha(l.panel, o)); int ink = alpha(l.panelInk, o);
        icon(c, sheet, x + 34 * u, y + 30 * u, 64 * u, o); label(c, sheet.label, x + 120 * u, y + 74 * u, 32 * u, fWide, ink, Paint.Align.LEFT, sw - 160 * u); boolean fav = p.favs.contains(sheet.key()); String[] t = {fav ? "Retirer de l’accueil" : "Ajouter à l’accueil", "Infos sur l’application"};
        for (int i = 0; i < 2; i++) { float yy = y + (122 + i * 82) * u; box(c, x + 24 * u, yy, x + sw - 24 * u, yy + 70 * u, 18 * u, alpha(l.panelInk, o * (down(H_SHEET, i) ? .2f : .08f))); label(c, t[i], x + 52 * u, yy + 44 * u, 26 * u, fText, ink, Paint.Align.LEFT, 0); if (o > .5f) hit(H_SHEET, i, x + 24 * u, yy, x + sw - 24 * u, yy + 76 * u); }
    }

    // ---------- réglages ----------
    float sy, sx, sr2;
    /** le panneau de droite : réglages, plaque ou infos de la voiture */
    private void panel(Canvas c, float o) {
        float pw = Math.min(w * .5f, 640 * u), top = padT + 112 * u; sx = w - pw + (1 - o) * pw; sr2 = sx + pw; box(c, sx, -40, sr2 + 60, h + 40, 0, light.panel); int ink = light.panelInk; if (mode == shown) hit(H_SCRIM, 1, 0, 0, sx, h);
        if (shown == PLATE) plate.draw(c); else {
            clip(c, sx, top - 8 * u, sr2, h); float start = sy = top - scroll; if (shown == SETTINGS) settings(c, pw); else doors.draw(c); scrollMax = Math.max(0, sy - start - (h - padB - top)); unclip(c);
        }
        label(c, shown == PLATE ? "Plaque" : shown == DOORS ? "Infos de la voiture" : "Réglages", sx + 48 * u, padT + 74 * u, 36 * u, fWide, ink, Paint.Align.LEFT, 0); if (mode == shown || o > .5f) { float save = w; w = sr2; close(c, 1, ink); w = save; } if (shown == DOORS) doors.over(c);
    }
    /** limite le dessin et le toucher à une partie de l'écran */
    void clip(Canvas c, float l, float t, float rr, float b) { c.save(); c.clipRect(l, t, rr, b); clipT = t; clipB = b; } void unclip(Canvas c) { c.restore(); clipT = -1e9f; clipB = 1e9f; }
    private void settings(Canvas c, float pw) {
        Light l = light; int ink = l.panelInk; App ce = host.center(); if (updateReady) row(c, updateLabel, updateNote, H_ACT, UPDATE);
        row(c, "App au centre", ce == null ? "Aucune" : ce.label, H_PICK, 0); toggle(c, "Ouvrir CarPlay au démarrage", null, 0, p.autoOpen); toggle(c, "Toucher la voiture ouvre CarPlay", null, 1, p.carTap); swatches(c, "Couleur du bouton", Prefs.SLABS, Prefs.SLAB_NAMES, p.slab, H_SLABC);
        head(c, "Écran d’accueil"); toggle(c, "Heure devant la voiture", "Sinon, la voiture passe devant l’heure", 19, p.clockFront); toggle(c, "Date", null, 3, p.date); toggle(c, "Format 24 heures", null, 4, p.h24); toggle(c, "Raccourcis d’apps", null, 7, p.shortcuts); toggle(c, "Masquer les barres Android", null, 8, p.full);
        head(c, "Lumière"); float cw = (pw - 2 * 48 * u) / 5; for (int i = 0; i < 5; i++) { float cx = sx + 48 * u + cw * (i + .5f), cy = sy + 40 * u; sky(c, i, cx, cy, 34 * u, p.light == i); label(c, Light.NAMES[i], cx, sy + 108 * u, 20 * u, fText, p.light == i ? ink : l.panelSoft, Paint.Align.CENTER, cw); if (mode == SETTINGS) hit(H_LIGHT, i, cx - cw / 2, sy - 8 * u, cx + cw / 2, sy + 122 * u); } sy += 136 * u; choice(c, "Mode nuit complet", "Juste l’heure et le bouton CarPlay", Prefs.NIGHTS, p.night, H_NIGHT);
        head(c, "Voiture"); row(c, "Infos de la voiture", "Portes, vitesse…", H_GO, DOORS); if (!p.customModel) row(c, "Plaque", Plate.summary(p), H_GO, PLATE);
        if (!scene.broken) { choice(c, "Animation de démarrage", Prefs.FILM_NOTES[p.film], Prefs.FILMS, p.film, H_FILMS); if (drowsy && p.film == Prefs.ALWAYS) { sy = wrap(c, "Cet autoradio ferme Habitacle pendant la veille. Avec l’accès aux notifications, Android le relance, et l’animation se joue aussi quand CarPlay est ouvert.", sx + 48 * u, sy + 22 * u, 20 * u, 27 * u, fText, l.panelSoft, sr2 - sx - 96 * u) - 14 * u; row(c, "Donner cet accès", "", H_ACT, NOTIF_ACCESS); } row(c, "Voir l’animation", "", H_FILM, 0); }
        row(c, p.customModel ? "Changer de modèle 3D" : "Importer un modèle 3D", modelNote.length() > 0 ? modelNote : "Fichier .glb", H_ACT, IMPORT); if (p.customModel) { row(c, "Tourner le modèle", "Quart de tour", H_ACT, TURN_MODEL); row(c, "Revenir à l’Aveo", "", H_ACT, RESET_MODEL); } toggle(c, "Rendu allégé", "Sans reflet et moins fin, si ça saccade", 2, p.lite);
        head(c, "Musique"); toggle(c, "Musique en cours", "Titre, artiste et commandes sur l’accueil", 5, p.music); if (p.music) { toggle(c, "Pochette", "L’image de l’album, quand l’appli la donne", 12, p.cover); player.spots(c); }
        head(c, "Autoradio"); if (!updateReady) row(c, updateLabel, updateNote, H_ACT, UPDATE); row(c, "Utiliser comme écran d’accueil", "", H_ACT, SET_HOME); if (carSettings) both(c); else row(c, "Réglages Android", "", H_ACT, ANDROID_SETTINGS); sy += 38 * u; label(c, "Modèle 3D Chevrolet Aveo : _the.render.box_,", sx + 48 * u, sy, 20 * u, fText, l.panelSoft, Paint.Align.LEFT, pw - 96 * u); label(c, "Sketchfab, licence CC Attribution", sx + 48 * u, sy + 28 * u, 20 * u, fText, l.panelSoft, Paint.Align.LEFT, pw - 96 * u); sy += 56 * u;
    }
    /** les réglages du constructeur et ceux d'Android, côte à côte tout en bas */
    private void both(Canvas c) {
        float gap = 16 * u, cw = (sr2 - sx - 96 * u - gap) / 2, t = sy + 10 * u, b = t + 112 * u; for (int i = 0; i < 2; i++) {
            float x = sx + 48 * u + i * (cw + gap), tx = x + 24 * u; int id = i == 0 ? CAR_SETTINGS : ANDROID_SETTINGS; Bitmap ic = i == 0 ? carIcon : androidIcon; box(c, x, t, x + cw, b, 22 * u, down(H_ACT, id) ? Light.mixc(light.panel, light.panelInk, .22f) : light.panelLine);
            if (ic != null) { picture(c, ic, x + 20 * u, t + 26 * u, 60 * u, 1); tx = x + 98 * u; } label(c, "Réglages", tx, t + 48 * u, 24 * u, fText, light.panelInk, Paint.Align.LEFT, 0); label(c, i == 0 ? "voiture" : "Android", tx, t + 82 * u, 30 * u, fWide, light.panelInk, Paint.Align.LEFT, x + cw - tx - 12 * u); if (mode == SETTINGS) hit(H_ACT, id, x - gap / 2, t - 8 * u, x + cw + gap / 2, b + 8 * u); } sy = b + 16 * u;
    }
    private boolean vis(float t, float b) { return b > 0 && t < h; }
    private void press(Canvas c, int id, int arg, float t, float b) { if (down(id, arg)) box(c, sx + 20 * u, t, sr2 - 20 * u, b, 18 * u, light.panelLine); if (mode == shown) hit(id, arg, sx, t, sr2, b); }
    void head(Canvas c, String s) { sy += 42 * u; label(c, s, sx + 48 * u, sy + 18 * u, 28 * u, fWide, light.panelInk, Paint.Align.LEFT, 0); sy += 46 * u; }
    void row(Canvas c, String s, String v, int id, int arg) { float rh = 76 * u; if (vis(sy, sy + rh)) { press(c, id, arg, sy, sy + rh); float vw = v.length() > 0 ? Math.min(200 * u, measure(v, 24 * u)) : 0; label(c, s, sx + 48 * u, sy + 47 * u, 26 * u, fText, light.panelInk, Paint.Align.LEFT, sr2 - sx - 130 * u - vw); if (vw > 0) label(c, v, sr2 - 78 * u, sy + 47 * u, 24 * u, fText, light.panelSoft, Paint.Align.RIGHT, 200 * u); line.setColor(light.panelSoft); line.setStrokeWidth(3 * u); float x = sr2 - 52 * u, y = sy + 38 * u; c.drawLine(x - 4 * u, y - 8 * u, x + 4 * u, y, line); c.drawLine(x + 4 * u, y, x - 4 * u, y + 8 * u, line); } sy += rh; }
    float measure(String s, float size) { text.setTypeface(fText); text.setTextSize(size); return text.measureText(s) + 2; }
    /** un réglage à plusieurs positions */
    private void choice(Canvas c, String s, String sub, String[] o, int sel, int id) {
        if (vis(sy, sy + 184 * u)) { label(c, s, sx + 48 * u, sy + 43 * u, 26 * u, fText, light.panelInk, Paint.Align.LEFT, 0); label(c, sub, sx + 48 * u, sy + 73 * u, 20 * u, fText, light.panelSoft, Paint.Align.LEFT, sr2 - sx - 96 * u); segments(c, sx + 48 * u, sy + 96 * u, sr2 - sx - 96 * u, o, sel, id); } sy += 184 * u;
    }
    void segments(Canvas c, float l, float y, float wide, String[] o, int sel, int id) {
        float cw = wide / o.length; box(c, l, y, l + wide, y + 68 * u, 18 * u, light.panelLine); for (int i = 0; i < o.length; i++) { float x = l + cw * i; if (i == sel) box(c, x + 5 * u, y + 5 * u, x + cw - 5 * u, y + 63 * u, 14 * u, light.panelInk); label(c, o[i], x + cw / 2, y + 43 * u, 24 * u, fText, i == sel ? light.panel : light.panelInk, Paint.Align.CENTER, cw - 16 * u); if (mode == shown) hit(id, i, x, y - 8 * u, x + cw, y + 76 * u); }
    }
    /** texte sur plusieurs lignes ; renvoie le bas du dernier */
    float wrap(Canvas c, String s, float x, float y, float size, float gap, Typeface f, int col, float max) {
        String cur = ""; for (String m : s.split(" ")) { text.setTypeface(f); text.setTextSize(size); String t = cur.length() == 0 ? m : cur + " " + m; if (cur.length() > 0 && text.measureText(t) > max) { label(c, cur, x, y, size, f, col, Paint.Align.LEFT, 0); y += gap; cur = m; } else cur = t; } label(c, cur, x, y, size, f, col, Paint.Align.LEFT, 0); return y + gap;
    }
    void toggle(Canvas c, String s, String sub, int arg, boolean on) {
        float rh = (sub == null ? 76 : 96) * u; if (vis(sy, sy + rh)) { press(c, H_TOGGLE, arg, sy, sy + rh); label(c, s, sx + 48 * u, sy + (sub == null ? 47 : 43) * u, 26 * u, fText, light.panelInk, Paint.Align.LEFT, sr2 - sx - 180 * u); if (sub != null) label(c, sub, sx + 48 * u, sy + 73 * u, 20 * u, fText, light.panelSoft, Paint.Align.LEFT, sr2 - sx - 180 * u);
            float tw = 68 * u, th = 40 * u, x = sr2 - 48 * u - tw, y = sy + rh / 2 - th / 2; box(c, x, y, x + tw, y + th, th / 2, on ? light.panelInk : Light.mixc(light.panel, light.panelInk, .22f)); fill.setColor(light.panel); c.drawCircle(on ? x + tw - th / 2 : x + th / 2, y + th / 2, th / 2 - 5 * u, fill); } sy += rh;
    }
    /** couleur lisible par-dessus une autre */
    int on(int bg) { return luma(bg) > .42f ? 0xFF10222C : 0xFFFFFFFF; }
    void dot(Canvas c, float x, float y, float rad, int col, boolean on) { fill.setStyle(Paint.Style.FILL); fill.setColor(col); c.drawCircle(x, y, rad, fill); line.setColor(alpha(light.panelInk, .22f)); line.setStrokeWidth(1.6f * u); c.drawCircle(x, y, rad, line); if (on) ring(c, x, y, rad); }
    private void ring(Canvas c, float x, float y, float rad) { line.setColor(light.panelInk); line.setStrokeWidth(3.4f * u); c.drawCircle(x, y, rad + 7 * u, line); }
    private void sky(Canvas c, int i, float x, float y, float rad, boolean on) {
        c.save(); path.reset(); path.addCircle(x, y, rad, Path.Direction.CW); c.clipPath(path);
        if (i == Light.AUTO) { int[] a = Light.swatch(Light.JOUR), b = Light.swatch(Light.NUIT); fill.setStyle(Paint.Style.FILL); fill.setColor(a[1]); c.drawRect(x - rad, y - rad, x, y + rad, fill); fill.setColor(b[1]); c.drawRect(x, y - rad, x + rad, y + rad, fill); }
        else { int[] a = Light.swatch(i); fill.setStyle(Paint.Style.FILL); for (int k = 0; k < 12; k++) { fill.setColor(Light.mixc(a[0], a[1], k / 11f)); c.drawRect(x - rad, y - rad + k * rad * 1.3f / 12, x + rad, y - rad + (k + 1) * rad * 1.3f / 12 + 1, fill); } fill.setColor(a[2]); c.drawRect(x - rad, y + rad * .3f, x + rad, y + rad, fill); }
        c.restore(); line.setColor(alpha(light.panelInk, .22f)); line.setStrokeWidth(1.6f * u); c.drawCircle(x, y, rad, line); if (on) ring(c, x, y, rad);
    }
    private void swatches(Canvas c, String title, int[] cols, String[] names, int sel, int id) {
        label(c, title, sx + 48 * u, sy + 43 * u, 26 * u, fText, light.panelInk, Paint.Align.LEFT, 0); label(c, names[Math.max(0, Math.min(cols.length - 1, sel))], sr2 - 48 * u, sy + 43 * u, 24 * u, fText, light.panelSoft, Paint.Align.RIGHT, 0); sy += 64 * u; int n = cols.length; float pw = sr2 - sx - 96 * u, cw = Math.min(pw / n, 92 * u), rad = Math.min(26 * u, cw * .36f), y = sy + 36 * u; for (int i = 0; i < n; i++) { float x = sx + 48 * u + rad + 6 * u + i * cw; if (cols[i] == 0) { fill.setStyle(Paint.Style.FILL); fill.setColor(light.slab); c.drawCircle(x, y, rad, fill); line.setColor(light.panel); line.setStrokeWidth(3 * u); c.drawLine(x, y - rad * .5f, x, y, line); c.drawLine(x, y, x + rad * .36f, y + rad * .2f, line); } else { fill.setStyle(Paint.Style.FILL); fill.setColor(cols[i]); c.drawCircle(x, y, rad, fill); }
            line.setColor(alpha(light.panelInk, .22f)); line.setStrokeWidth(1.6f * u); c.drawCircle(x, y, rad, line); if (i == sel) ring(c, x, y, rad); if (mode == SETTINGS) hit(id, i, x - cw / 2, sy - 8 * u, x + cw / 2, sy + 82 * u); }
        sy += 92 * u;
    }

    // ---------- toucher ----------
    public void go(int m) {
        if (mode == SETTINGS) kept = scroll; boolean back = m == SETTINGS && (mode == PLATE || mode == DOORS || mode == PICK); if (mode == DOORS && m != DOORS) { can.stop(); doors.raw = false; } if (m == HOME) mode = HOME; else { shown = m; mode = m; scroll = back ? kept : 0; } fling = 0; sheet = null; if (m == HOME) awake = Math.max(awake, host.now() + STAY);
        scene.side(m == SETTINGS || m == PLATE || m == DOORS ? 1 : 0); scene.view(m == PLATE ? Scene.V_PLAQUE : Scene.LIBRE); if (m == PLATE) plate.tab = 0; follow(); host.changed("mode"); host.scene(); host.redraw();
    }
    private static final int STAY = 12000; // après un geste, l'accueil complet reste visible douze secondes avant de repasser au noir
    /** retour : vrai si quelque chose s'est fermé */
    public boolean back() { if (sheet != null) { sheet = null; host.redraw(); return true; } if (mode == DOORS && doors.back()) return true; if (mode == PICK || mode == PLATE || mode == DOORS) { go(SETTINGS); return true; } if (mode != HOME) { go(HOME); return true; } return false; }
    private Hit at(float x, float y) { for (int i = hitN - 1; i >= 0; i--) { Hit k = hits.get(i); if (x >= k.l && x < k.r && y >= k.t && y < k.b) return k; } return null; }
    public void touch(int action, float x, float y) { // 0 posé, 1 levé, 2 bougé, 3 annulé
        long t = host.now(); if (scene.filming()) { if (action == 0) { scene.hurry(); host.scene(); } pressId = -1; return; } if (mode == HOME && !black()) awake = t + STAY;
        if (action == 0) { Hit k = at(x, y); pressId = k == null ? 0 : k.id; pressArg = k == null ? 0 : k.arg; downX = lastX = x; downY = lastY = y; downT = moveT = t; moved = longDone = false; vx = vy = 0; if (Math.abs(fling) > 60) { moved = true; } fling = 0; }
        else if (action == 2 && pressId >= 0) {
            if (!moved && Math.hypot(x - downX, y - downY) > 16 * u) { moved = true; lastX = x; lastY = y; }
            if (moved) { float dx = x - lastX, dy = y - lastY, dt = Math.max(1, t - moveT) / 1000f; vx = vx * .6f + dx / dt * .4f; vy = vy * .6f + dy / dt * .4f; if (mode == HOME && pressId == H_CAR || beside() && pressId == H_SCRIM) { scene.drag(-dx / u * .30f); host.scene(); } else if (mode != HOME && pressId != H_SCRIM && sheet == null) { scroll -= (scroll < 0 || scroll > scrollMax) ? dy * .4f : dy; } lastX = x; lastY = y; moveT = t; }
        } else if (action == 1) { int id = pressId, arg = pressArg; pressId = -1; if (moved) { if (t - moveT < 90) { if (mode == HOME && id == H_CAR || beside() && id == H_SCRIM) { scene.fling(-vx / u * .30f); host.scene(); host.changed("yaw"); } else if (mode != HOME && sheet == null) fling = vy; } else if (id == H_CAR || id == H_SCRIM) host.changed("yaw"); } else if (id > 0 && !longDone) tap(id, arg); }
        else if (action == 3) pressId = -1;
        host.redraw();
    }
    /** la voiture est visible à côté du panneau : on peut la tourner */
    private boolean beside() { return mode == SETTINGS || mode == PLATE || mode == DOORS && !doors.raw; }
    private void tap(int id, int arg) {
        if (id >= 40 ? doors.tap(id, arg) : id >= 30 && plate.tap(id, arg)) { host.redraw(); return; }
        switch (id) {
            case H_CAR: if (p.carTap) center(); break;
            case H_SLAB: center(); break;
            case H_APPS: go(APPS); break;
            case H_SET: go(SETTINGS); break;
            case H_CLOSE: back(); break;
            case H_SCRIM: if (sheet != null) sheet = null; else back(); break;
            case H_APP: { List<App> l = host.apps(); if (arg >= l.size()) break; App a = l.get(arg); if (mode == PICK) { p.center = a.key(); host.changed("center"); go(SETTINGS); } else { host.openApp(a); } break; }
            case H_FAV: if (arg < p.favs.size()) { App a = find(p.favs.get(arg)); if (a != null) host.openApp(a); } break;
            case H_LIGHT: p.light = arg; host.changed("light"); break;
            case H_SLABC: p.slab = arg; host.changed("slab"); break;
            case H_PICK: go(PICK); break;
            case H_GO: go(arg); break;
            case H_NIGHT: p.night = arg; host.changed("night"); break;
            case H_FILM: film(0); break;
            case H_FILMS: p.film = arg; host.changed("film"); break;
            case H_WAKE: awake = host.now() + STAY; host.scene(); break;
            case H_ACT: host.act(arg); break;
            case H_MEDIA: host.media(arg); break;
            case H_SPOT: p.spot = arg; host.changed("spot"); break;
            case H_SHEET: { App a = sheet; sheet = null; if (a == null) break; if (arg == 1) host.appInfo(a); else { if (!p.favs.remove(a.key())) { while (p.favs.size() >= 4) p.favs.remove(0); p.favs.add(a.key()); p.shortcuts = true; say(a.label + " est sur l’accueil"); } host.changed("favs"); } break; }
            case H_TOGGLE:
                switch (arg) { case 0: p.autoOpen ^= true; break; case 1: p.carTap ^= true; break; case 2: p.lite ^= true; break; case 3: p.date ^= true; break; case 4: p.h24 ^= true; break; case 5: p.music ^= true; break; case 6: p.speed ^= true; break; case 7: p.shortcuts ^= true; break; case 8: p.full ^= true; break; case 10: p.sense ^= true; break; case 12: p.cover ^= true; break; case 13: p.trunk ^= true; break; case 14: p.reverse ^= true; break; case 15: p.rpm ^= true; break; case 16: p.outside ^= true; break; case 17: p.turn ^= true; break; case 18: p.bands ^= true; host.changed("plate"); break; case 19: scene.clockFront = p.clockFront ^= true; break; }
                host.changed("toggle" + arg); break;
        }
    }
    private void center() { if (host.center() == null) go(PICK); else host.openCenter(); }
}
