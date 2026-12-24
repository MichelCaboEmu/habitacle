package com.habitacle.launcher;

import android.graphics.Bitmap; import android.opengl.GLES20; import android.opengl.GLSurfaceView; import android.opengl.GLUtils;
import java.nio.Buffer; import java.nio.ByteBuffer; import java.nio.ByteOrder; import java.util.ArrayList; import java.util.HashMap; import java.util.List;
import javax.microedition.khronos.egl.EGLConfig; import javax.microedition.khronos.opengles.GL10;

/**
 * La scène : voiture, ciel, heure, sol. Rien n'est redessiné tant que rien ne bouge.
 * Pensée pour une petite puce d'autoradio (PowerVR GE8300) : la lumière se calcule aux sommets, les reflets du studio sont une image prête d'avance,
 * et ce qui est opaque se dessine d'abord, pour que la puce ne colore chaque point de l'écran qu'une fois.
 */
public final class Scene implements GLSurfaceView.Renderer {
    public interface Source { /** un fichier de l'application */ byte[] bytes(String name); /** horloge des mouvements */ long nanos(); }
    public Runnable more;                 // demande une image de plus
    public volatile Light light = new Light();
    /** le GPU refuse la 3D : le launcher reste utilisable, sans la voiture */
    public volatile boolean broken; /** pourquoi la 3D a renoncé, pour le relevé */ public volatile String trouble = ""; public Runnable onBroken;
    public volatile boolean lite;         // sans reflet au sol
    // heure : texture alpha + place à l'écran en pixels ; devant la voiture ou derrière
    private volatile Bitmap clock; private volatile float cx, cy, cw, ch, sw = 1, sh = 1; private volatile int clockInk; private volatile boolean clockDirty; public volatile boolean clockFront;
    private volatile Mesh pending;
    // caméra
    public static final float YAW = 33f, DIST = 10.7f;
    private volatile float yaw = YAW, spin, wantSide, wantDive; private float side, dive, headBoost, intro = 1f; public volatile boolean instant;
    // pièces mobiles : mêmes numéros que car/pieces.py
    public static final int AVG = 1, AVD = 2, ARG = 3, ARD = 4, HAYON = 5, CAPOT = 6;
    private static final float[][] CHARNIERE = {null, {.665f, .775f, -62}, {.665f, -.775f, 62}, {-.405f, .775f, -60}, {-.405f, -.775f, 60}, {-1.585f, 1.395f, 72}, {1.035f, .958f, -50}}; // axe, puis ouverture maximale en degrés
    private volatile int doors, blink; private volatile boolean reversing; private final float[] leaf = new float[7]; private float backLight, cabin;
    private volatile Bitmap plate; private volatile boolean plateDirty;
    // points de vue : angle, hauteur (degrés), recul, cible x y z
    public static final int LIBRE = 0, V_PLAQUE = 1;
    private static final float[][] VIEWS = {{0, 3.4f, DIST, 0, 0, .66f}, {180, 3.2f, 4.6f, -1.92f, 0, .80f}};
    private volatile int view, look; private float turn, wantTurn; private final float[] cam = VIEWS[0].clone(); private float[] goal = VIEWS[0]; private int aimed;
    // animation de démarrage
    private static final float FILM = 5.2f; private volatile float film = -1; private volatile boolean filmAsked, hurry, cut; private volatile float shownUi = 1; private float sweep, filmTurn, flash, hold, lead; private volatile float wait; private final Light dusk = new Light();
    private long last; private int w = 1, h = 1; private final Source src;
    /** la voiture dans la carte graphique : sommets, indices, coupures par sorte et par pièce */
    private static final class Buf { int v, i; int[] cut; }
    private final List<Buf> bufs = new ArrayList<Buf>(); private Prog solid, glass, mirror, plates, sky, ground, sill, text, glow; private int quad, dome, domeAt, domeN, texClock, texShadow, texPlate, texStudio, texFloor, texGrain; private float scale; private float[] rect; private boolean custom;
    private final float[] vp = new float[16], eye = new float[3], P = new float[16], V = new float[16], f = new float[3], s = new float[3], u = new float[3], box = new float[3], floor = new float[3], turnM = new float[9]; private float az;

    public Scene(Source s) { src = s; }
    public void mesh(Mesh m) { pending = m; }
    /** le contexte graphique a été perdu : il faut relire la voiture */
    public Runnable onNeedMesh, onSlow; private float lastYaw = -1;
    /** taille de l'écran, que la 3D peut remplir avec moins de points */
    public void screen(float w, float h) { sw = w; sh = h; }
    public void clock(Bitmap b, float x, float y, int ink) { clock = b; cx = x; cy = y; cw = b.getWidth(); ch = b.getHeight(); clockInk = ink; clockDirty = true; }
    public void clockInk(int ink) { clockInk = ink; }
    public void drag(float deg) { yaw = wrap(yaw + deg); spin = 0; }
    public void fling(float degPerSec) { spin = Math.max(-420, Math.min(420, degPerSec)); }
    public float yaw() { return yaw; }
    public void yaw(float y) { yaw = y; }
    /** 0 = accueil, 1 = voiture décalée à gauche des réglages */
    public void side(float s) { wantSide = s; }
    /** 0 = dehors, 1 = on monte à bord */
    public void dive(float d) { wantDive = d; }
    public void snapDive(float d) { wantDive = d; dive = d; }
    public void arrive() { intro = 0; }
    /** Le contact est mis : phares, tour de l'Aveo, puis la lumière du moment se lève. `dark` : secondes d'attente dans le noir avant les phares */
    public void film(float dark) { wait = dark; hurry = cut = false; shownUi = 0; filmAsked = true; }
    public boolean filming() { return !broken && !cut && (filmAsked || film >= 0); }
    /** le reste de l'animation défile en accéléré */
    public void hurry() { hurry = true; }
    /** arrête l'animation net, même si le GPU ne dessine plus */
    public void cut() { cut = true; }
    /** visibilité de l'interface pendant l'animation, 1 le reste du temps */
    public float ui() { return broken || cut ? 1 : shownUi; }
    /** portes ouvertes : un bit par pièce (1 << AVG…) ; la caméra va d'elle-même se placer pour les montrer */
    public void doors(int mask) { doors = mask; }
    public int doors() { return doors; }
    public void reverse(boolean on) { reversing = on; }
    /** clignotants allumés : 1 à gauche, 2 à droite */
    public void blink(int sides) { blink = sides; }
    public void view(int v) { view = v; }
    /** se place comme si ces pièces étaient ouvertes, sans les ouvrir */
    public void look(int mask) { look = mask; }
    /** l'image des plaques, ou null pour une voiture sans plaque */
    public void plate(Bitmap b) { plate = b; plateDirty = true; }
    static float wrap(float a) { a %= 360; return a < 0 ? a + 360 : a; }

    // ---------- carte graphique ----------
    private static final String[] ATTR = {"aPos", "aNrm", "aCol", "aMat"};
    /** Un programme de la carte graphique. La place de chaque réglage n'est demandée qu'une fois. */
    private static final class Prog {
        final int id; private final HashMap<String, Integer> where = new HashMap<String, Integer>(); Prog(int id) { this.id = id; }
        private int at(String n) { Integer k = where.get(n); if (k == null) where.put(n, k = GLES20.glGetUniformLocation(id, n)); return k; }
        Prog use() { GLES20.glUseProgram(id); return this; }
        void set(String n, float a) { int k = at(n); if (k >= 0) GLES20.glUniform1f(k, a); }
        void set(String n, float a, float b) { int k = at(n); if (k >= 0) GLES20.glUniform2f(k, a, b); }
        void set(String n, float a, float b, float c) { int k = at(n); if (k >= 0) GLES20.glUniform3f(k, a, b, c); }
        void set(String n, float a, float b, float c, float d) { int k = at(n); if (k >= 0) GLES20.glUniform4f(k, a, b, c, d); }
        void set(String n, float[] v) { int k = at(n); if (k < 0) return; if (v.length == 16) GLES20.glUniformMatrix4fv(k, 1, false, v, 0); else if (v.length == 9) GLES20.glUniformMatrix3fv(k, 1, false, v, 0); else GLES20.glUniform3f(k, v[0], v[1], v[2]); }
    }
    private String read(String n) { try { return new String(src.bytes("gl/" + n), "UTF-8"); } catch (java.io.UnsupportedEncodingException e) { throw new RuntimeException(e); } }
    private Prog program(String v, String f, String define) {
        int p = GLES20.glCreateProgram(); boolean lit = v.equals("car.vert") || v.equals("mirror.vert") || v.equals("sky.vert") || v.equals("plate.vert");
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, define + "precision highp float;\n" + (lit ? read("lumiere.glsl") : "") + read(v))); GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, define + "precision mediump float;\n" + read(f)));
        for (int i = 0; i < ATTR.length; i++) GLES20.glBindAttribLocation(p, i, ATTR[i]);
        GLES20.glLinkProgram(p); int[] ok = new int[1]; GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("link " + f + " : " + GLES20.glGetProgramInfoLog(p)); return new Prog(p);
    }
    private int shader(int type, String s) {
        int id = GLES20.glCreateShader(type); GLES20.glShaderSource(id, s); GLES20.glCompileShader(id); int[] ok = new int[1]; GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("shader : " + GLES20.glGetShaderInfoLog(id)); return id;
    }
    private int texture(int min, int mag, int wrap) {
        int[] t = new int[1]; GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, min); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, mag);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap); return t[0];
    }
    private int smooth() { return texture(GLES20.GL_LINEAR, GLES20.GL_LINEAR, GLES20.GL_CLAMP_TO_EDGE); }
    private static void image(int format, int w, int h, byte[] b, int from) { ByteBuffer d = ByteBuffer.allocateDirect(w * h * (format == GLES20.GL_RGB ? 3 : format == GLES20.GL_LUMINANCE_ALPHA ? 2 : 1)); d.put(b, from, d.capacity()); d.position(0); GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, format, w, h, 0, format, GLES20.GL_UNSIGNED_BYTE, d); }
    private static int buffer(int target, Buffer b, int size) { int[] n = new int[1]; GLES20.glGenBuffers(1, n, 0); GLES20.glBindBuffer(target, n[0]); GLES20.glBufferData(target, size, b, GLES20.GL_STATIC_DRAW); return n[0]; }
    private void fail(Throwable e) { trouble = String.valueOf(e.getMessage()); broken = true; if (onBroken != null) onBroken.run(); }
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) { broken = false; try { create(); } catch (RuntimeException e) { fail(e); } }
    private void create() {
        chip = String.valueOf(GLES20.glGetString(GLES20.GL_RENDERER));
        solid = program("car.vert", "car.frag", ""); glass = program("car.vert", "car.frag", "#define GLASS\n"); mirror = program("mirror.vert", "flat.frag", ""); plates = program("plate.vert", "plate.frag", ""); sky = program("sky.vert", "sky.frag", "");
        ground = program("floor.vert", "floor.frag", ""); sill = program("floor.vert", "door.frag", ""); text = program("quad.vert", "text.frag", ""); glow = program("quad.vert", "glow.frag", "");
        ByteBuffer q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()); q.asFloatBuffer().put(new float[]{0, 0, 1, 0, 0, 1, 1, 1}); quad = buffer(GLES20.GL_ARRAY_BUFFER, q, 32); dome();
        byte[] t = src.bytes("textures.bin"); texStudio = smooth(); image(GLES20.GL_RGB, 256, 1024, t, 0); texFloor = smooth(); image(GLES20.GL_LUMINANCE_ALPHA, 128, 128, t, 786432); texGrain = texture(GLES20.GL_NEAREST, GLES20.GL_NEAREST, GLES20.GL_REPEAT); image(GLES20.GL_ALPHA, 64, 64, t, 819200);
        texClock = smooth(); texShadow = smooth(); texPlate = texture(GLES20.GL_LINEAR_MIPMAP_LINEAR, GLES20.GL_LINEAR, GLES20.GL_CLAMP_TO_EDGE); bufs.clear(); plateDirty = plate != null; if (rect != null && pending == null && onNeedMesh != null) onNeedMesh.run(); rect = null; clockDirty = clock != null; last = 0; primed = false;
    }
    private static final float[] ROWS = {-1, -.8f, -.6f, -.45f, -.32f, -.25f, -.2f, -.18f, -.162f, -.128f, -.098f, -.072f, -.05f, -.032f, -.0245f, -.018f, -.012f, -.009f, -.006f, -.003f, 0, .003f, .006f, .009f, .012f, .03f, .05f, .075f, .1f, .13f, .16f, .2f, .25f, .3125f, .4f, .6f, .8f, 1};
    private void dome() {
        int nx = 14, ny = ROWS.length; ByteBuffer v = ByteBuffer.allocateDirect((nx + 1) * ny * 8).order(ByteOrder.nativeOrder()), i = ByteBuffer.allocateDirect(nx * (ny - 1) * 12).order(ByteOrder.nativeOrder());
        for (int y = 0; y < ny; y++) for (int x = 0; x <= nx; x++) { v.putFloat((x * 2f / nx - 1) * 1.05f).putFloat(ROWS[y]); if (x < nx && y < ny - 1) { int a = y * (nx + 1) + x, b = a + nx + 1; i.putShort((short) a).putShort((short) (a + 1)).putShort((short) b).putShort((short) b).putShort((short) (a + 1)).putShort((short) (b + 1)); } }
        v.position(0); i.position(0); dome = buffer(GLES20.GL_ARRAY_BUFFER, v, v.capacity()); domeAt = buffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, i, i.capacity()); domeN = i.capacity() / 2;
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { this.w = w; this.h = h; GLES20.glViewport(0, 0, w, h); if (sw <= 1) screen(w, h); }

    private void upload(Mesh m) {
        int[] old = new int[2]; for (Buf b : bufs) { old[0] = b.v; old[1] = b.i; GLES20.glDeleteBuffers(2, old, 0); } bufs.clear();
        for (Mesh.Chunk c : m.chunks) { Buf b = new Buf(); b.v = buffer(GLES20.GL_ARRAY_BUFFER, c.v, c.v.capacity()); b.i = buffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, c.i, c.i.capacity()); b.cut = c.cut; bufs.add(b); }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadow); image(GLES20.GL_ALPHA, m.sw, m.sh, m.shadow, 0); scale = m.scale; rect = m.rect.clone(); custom = m.custom; // le maillage est dans le GPU : la mémoire Java est rendue
    }

    // ---------- mouvements ----------
    private static float ease(float a, float b, float dt, float rate) { return b + (a - b) * (float) Math.exp(-dt * rate); }
    /** l'écart le plus court entre deux angles */
    private static float turnTo(float from, float to) { float d = wrap(to - from); return d > 180 ? d - 360 : d; }
    /** Où se placer : le réglage en cours d'abord, puis ce qui est ouvert, sinon l'angle choisi par l'utilisateur. */
    private void aim() {
        int d = custom ? 0 : look != 0 ? look & ~1 : doors, key = view != LIBRE ? 1000 + view : wantSide > 0 && look == 0 ? 0 : d | (!custom && (look != 0 ? (look & 1) != 0 : reversing) ? 1 : 0); if (key == aimed) return; aimed = key; if (key == 0) { goal = VIEWS[0]; wantTurn = 0; return; }
        if (view != LIBRE) goal = VIEWS[view]; else {
            boolean l = (d & (1 << AVG | 1 << ARG)) != 0, r = (d & (1 << AVD | 1 << ARD)) != 0, t = (d & 1 << HAYON) != 0, c = (d & 1 << CAPOT) != 0; int n = (l ? 1 : 0) + (r ? 1 : 0) + (t ? 1 : 0) + (c ? 1 : 0);
            if (n == 0) goal = new float[]{196, 6, 10.8f, 0, 0, .55f}; // marche arrière
            else if (n == 1) goal = t ? new float[]{208, 7, 11.2f, 0, 0, .60f} : c ? new float[]{32, 7, 11.2f, 0, 0, .60f} : new float[]{l ? 122 : 238, 9, 11.2f, 0, 0, .50f};
            else goal = new float[]{c && !t ? 28 : l && !r ? 150 : r && !l ? 210 : 196, 26, 13.2f, 0, 0, .10f}; // plusieurs côtés : on prend de la hauteur
        }
        wantTurn = turnTo(yaw, goal[0]);
    }
    private boolean toward(float[] v, int i, float to, float dt, float rate, float eps) { if (Math.abs(v[i] - to) <= eps) { v[i] = to; return false; } v[i] = ease(v[i], to, dt, rate); return true; }
    /** Temps écoulé depuis l'image d'avant, calé sur les 60 images par seconde de l'écran : la mesure tremble de quelques millisecondes, le mouvement ne doit pas. */
    private float beat(long now) {
        if (last == 0) { last = now; late = 0; return BEAT; } float dt = Math.min(.1f, (now - last) / 1e9f); last = now; if (instant || dt < .008f || dt >= .1f) { late = 0; return dt; }
        late += dt; float n = Math.max(1, Math.round(late / BEAT)) * BEAT; late -= n; n += late * .08f; late *= .92f; return n;
    }
    private static final float BEAT = 1 / 60f; private float late;
    private boolean step() {
        long now = src.nanos(); float dt = beat(now); aim(); boolean run = false;
        if (instant) { side = wantSide; dive = wantDive; intro = 1; headBoost = wantDive; spin = 0; film = -1; filmAsked = false; shownUi = 1; turn = wantTurn; System.arraycopy(goal, 1, cam, 1, 5); backLight = reversing ? 1 : 0; for (int i = 1; i < 7; i++) leaf[i] = doors >> i & 1; }
        else {
            if (cut) { film = -1; filmAsked = false; }
            if (filmAsked) { filmAsked = false; film = 0; hold = 3.5f; lead = wait; intro = 1; spin = 0; float s = wrap(300 - yaw); sweep = s < 180 ? s - 360 : s; dt = 0; }
            if (film >= 0) { if (!hurry && (lead > 0 || hold > 0 && rect == null)) { hold -= dt; lead -= dt; } else { hold = lead = 0; film += dt * (hurry ? 7 : 1); } if (film >= FILM) film = -1; run = true; } // rien ne démarre avant que la voiture soit chargée
            if (Math.abs(spin) > 1.5f) { yaw = wrap(yaw + spin * dt); spin *= Math.exp(-dt * 2.6f); run = true; } else spin = 0;
            if (Math.abs(side - wantSide) > .001f) { side = ease(side, wantSide, dt, 9); run = true; } else side = wantSide;
            if (Math.abs(dive - wantDive) > .002f) { dive = wantDive > dive ? Math.min(wantDive, dive + dt / .42f) : ease(dive, wantDive, dt, 7); run = true; } else dive = wantDive;
            float hb = wantDive > 0 ? 1 : 0; if (Math.abs(headBoost - hb) > .01f) { headBoost = ease(headBoost, hb, dt, hb > 0 ? 22 : 4); run = true; } else headBoost = hb;
            if (intro < 1) { intro = Math.min(1, intro + dt / 1.1f); run = true; }
            float bl = reversing ? 1 : 0; if (Math.abs(backLight - bl) > .01f) { backLight = ease(backLight, bl, dt, 12); run = true; } else backLight = bl;
            if (Math.abs(turn - wantTurn) > .05f) { turn = ease(turn, wantTurn, dt, 3.6f); run = true; } else turn = wantTurn;
            for (int i = 1; i < 6; i++) run |= toward(cam, i, goal[i], dt, 3.6f, i == 1 ? .02f : .002f);
            for (int i = 1; i < 7; i++) run |= toward(leaf, i, doors >> i & 1, dt, 5.5f, .003f);
        }
        cabin = 0; ajar = false; for (int i = 1; i < 7; i++) { float o = custom ? 0 : leaf[i]; ajar |= o > 0; if (i < 6) cabin = Math.max(cabin, o); } cabin *= light.dark ? 1 : .45f; return run;
    }
    private boolean ajar;
    private static float ramp(float a, float b, float x) { return Light.smooth(Math.max(0, Math.min(1, (x - a) / (b - a)))); }

    // ---------- une image ----------
    @Override public void onDrawFrame(GL10 gl) {
        if (!broken) try { frame(); } catch (RuntimeException e) { fail(e); } catch (OutOfMemoryError e) { fail(e); }
        if (broken) { Light l = light; GLES20.glClearColor((float) Math.sqrt(l.hor[0]), (float) Math.sqrt(l.hor[1]), (float) Math.sqrt(l.hor[2]), 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); }
    }
    private void frame() {
        Mesh m = pending; if (m != null) { pending = null; upload(m); } GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        if (clockDirty) { clockDirty = false; GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texClock); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, clock, 0); }
        if (plateDirty) { plateDirty = false; Bitmap b = plate; if (b != null) { GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texPlate); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0); GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D); } }
        long before = last; boolean was = film >= 0; boolean run = step(); pace(was && film >= 0 && before > 0 && lead <= 0 && rect != null, (last - before) / 1e6f, was && film < 0);
        Light l = light; float head = Math.max(l.head * Light.smooth(Math.max(0, intro * 2 - 1)), headBoost), low = l.dark ? 1 : 0; filmTurn = flash = 0; shownUi = filmAsked ? 0 : 1;
        if (film >= 0) { // phares : un clignement, puis plein feu ; ensuite le tour de la voiture, et le jour se lève sur le studio
            float t = film, up = ramp(2.9f, 4.7f, t), on = t < .45f ? 0 : t < .53f ? .75f : t < .62f ? .06f : ramp(.62f, .84f, t); flash = t < .62f ? 0 : (1 - ramp(.62f, 1.5f, t)) * on; filmTurn = sweep * (1 - ramp(.80f, 4.75f, t)); shownUi = ramp(4.45f, 5.1f, t); head = on * (1 - ramp(4.3f, FILM, t) * (1 - l.head)); low = 1 - up * (1 - low); Light.studio(dusk, l, up); l = dusk;
        }
        camera(); if (yaw != lastYaw) { lastYaw = yaw; run = true; } float back = custom ? 0 : backLight; for (int i = 0; i < 3; i++) { box[i] = l.key[i] * l.box; floor[i] = l.ground[i] * .62f; }
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glClearColor(0, 0, 0, 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        // 1. ce qui est opaque : la voiture, ses plaques, son reflet, puis le ciel derrière
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glDepthFunc(GLES20.GL_LEQUAL); boolean tag = plate != null && !custom;
        if (rect != null) { car(solid, l, head, back); draw(solid, Mesh.SOLID, false); draw(solid, Mesh.BOTH, true); if (tag) tag(l, head); if (!lite) reflect(l, head); }
        GLES20.glDepthMask(false); sky(l);
        // 2. ce qui se mélange : l'heure, le sol, les vitres, la lumière des phares
        GLES20.glEnable(GLES20.GL_BLEND); if (!clockFront) clock(true); if (rect != null) { floor(l, head * (.25f + .75f * low) * (1 + flash), back * (.35f + .65f * low)); alpha(); car(glass, l, head, back); draw(glass, Mesh.GLASS, false); }
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); if (rect != null && !custom) lamps(head, back, low); if (clockFront) clock(false);
        if (run && more != null) more.run();
    }
    /** mélange ordinaire ; l'opacité de l'écran reste entière */
    private void alpha() { GLES20.glBlendFuncSeparate(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ZERO, GLES20.GL_ONE); }
    private void lit(Prog g, Light l) { g.use(); g.set("uVP", vp); g.set("uEye", eye); g.set("uSkyTop", l.top); g.set("uSkyHor", l.hor); g.set("uGround", l.ground); g.set("uGroundFar", l.far); g.set("uKeyCol", l.key); g.set("uKeyDir", l.dir); g.set("uAmb", l.amb); g.set("uScale", scale); g.set("uFlip", 1); }
    private void car(Prog g, Light l, float head, float back) { lit(g, l); g.set("uFloor", floor); g.set("uBox", box); g.set("uHead", head); g.set("uCabin", cabin); g.set("uBack", back); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texStudio); }
    /** Dessine une sorte de surfaces. Tout fermé, un seul appel suffit pour la voiture entière. */
    private void draw(Prog g, int kind, boolean both) {
        GLES20.glEnable(GLES20.GL_CULL_FACE); for (Buf b : bufs) {
            int from = kind * Mesh.PARTS; if (b.cut[from] == b.cut[from + Mesh.PARTS]) continue; bind(b); if (!ajar) { place(g, 0); if (both) back(g, b.cut[from], b.cut[from + Mesh.PARTS]); elements(b.cut[from], b.cut[from + Mesh.PARTS]); continue; }
            for (int p = 0; p < Mesh.PARTS; p++) { int a = b.cut[from + p], z = b.cut[from + p + 1]; if (a == z) continue; place(g, p); if (both || leaf[p] > 0) back(g, a, z); elements(a, z); }
        } GLES20.glDisable(GLES20.GL_CULL_FACE);
    }
    /** l'envers des surfaces, éclairé pour lui-même */
    private void back(Prog g, int from, int to) { GLES20.glCullFace(GLES20.GL_FRONT); g.set("uFlip", -1); elements(from, to); g.set("uFlip", 1); GLES20.glCullFace(GLES20.GL_BACK); }
    private void bind(Buf b) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b.v); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b.i); for (int i = 0; i < ATTR.length; i++) GLES20.glEnableVertexAttribArray(i);
        GLES20.glVertexAttribPointer(0, 4, GLES20.GL_SHORT, true, Mesh.STRIDE, 0); GLES20.glVertexAttribPointer(1, 4, GLES20.GL_BYTE, true, Mesh.STRIDE, 8); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_UNSIGNED_BYTE, true, Mesh.STRIDE, 12); GLES20.glVertexAttribPointer(3, 4, GLES20.GL_UNSIGNED_BYTE, true, Mesh.STRIDE, 16);
    }
    private void elements(int from, int to) { GLES20.glDrawElements(GLES20.GL_TRIANGLES, to - from, GLES20.GL_UNSIGNED_SHORT, from * 2); }
    /** met une pièce mobile à sa place : rotation autour de sa charnière */
    private void place(Prog g, int p) {
        float[] c = CHARNIERE[p]; float o = c == null || custom ? 0 : leaf[p]; double a = c == null ? 0 : Math.toRadians(c[2] * o); float n = (float) Math.sin(a), k = (float) Math.cos(a); float[] t = turnM; for (int i = 0; i < 9; i++) t[i] = i % 4 == 0 ? 1 : 0;
        if (o == 0) { g.set("uShift", 0, 0, 0); } else if (p < 5) { t[0] = k; t[1] = n; t[3] = -n; t[4] = k; g.set("uShift", c[0] - k * c[0] + n * c[1], c[1] - n * c[0] - k * c[1], 0); } else { t[0] = k; t[2] = -n; t[6] = n; t[8] = k; g.set("uShift", c[0] - k * c[0] - n * c[1], 0, c[1] + n * c[0] - k * c[1]); }
        g.set("uTurn", t); g.set("uOpen", Math.min(1, (1 - k) * 1.4f));
    }
    private void reflect(Light l, float head) {
        lit(mirror, l); mirror.set("uHead", head); mirror.set("uRefl", l.refl); for (Buf b : bufs) for (int kind = custom ? Mesh.BOTH : Mesh.MIRROR, p = 0; p < Mesh.PARTS; p++) {
            int from = kind * Mesh.PARTS + p, a = b.cut[from], z = b.cut[ajar ? from + 1 : kind * Mesh.PARTS + Mesh.PARTS]; if (a < z) { bind(b); place(mirror, p); elements(a, z); } if (!ajar) break; }
    }
    /** Les plaques, avant et arrière, droites puis dans le reflet du sol. */
    private void tag(Light l, float head) {
        lit(plates, l); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texPlate); for (Buf b : bufs) for (int i = 0; i < 2; i++) {
            int p = i == 0 ? 0 : HAYON, a = b.cut[Mesh.PLATE * Mesh.PARTS + p], z = b.cut[Mesh.PLATE * Mesh.PARTS + p + 1]; if (a == z) continue; bind(b); place(plates, p); plates.set("uPlate", i == 0 ? 1 : -1, i == 0 ? .4205f : .7553f); plates.set("uLamp", i == 0 ? 0 : head); elements(a, z); }
    }
    private void sky(Light l) {
        lit(sky, l); sky.set("uAz", az); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texGrain); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, dome); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, domeAt); flat(); GLES20.glDrawElements(GLES20.GL_TRIANGLES, domeN, GLES20.GL_UNSIGNED_SHORT, 0);
    }
    private void clock(boolean behind) {
        float a = Math.max(0, 1 - side * 1.6f) * Math.max(0, 1 - dive * 2.2f) * shownUi; if (clock == null || a <= 0 && primed) return; float k = 1 + dive * .5f, x = cx - sw / 2, y = cy - sh / 2, off = -side * sw * .225f; int c = clockInk;
        alpha(); text.use(); text.set("uDepth", behind ? .9999f : 0); text.set("uRect", (x + off) * k * 2 / sw, -(y + ch) * k * 2 / sh, (x + cw + off) * k * 2 / sw, -y * k * 2 / sh); text.set("uInk", ((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, a); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texClock); drawQuad();
    }
    /** ombre de la voiture, ombres des portes ouvertes, lumière des phares et des feux de recul */
    private void floor(Light l, float head, float back) {
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA); if (ajar) { sill.use(); sill.set("uVP", vp); for (int i = 1; i < 5; i++) if (leaf[i] > 0) {
            float[] c = CHARNIERE[i]; double t = Math.toRadians(c[2] * leaf[i]); float n = (float) Math.sin(t), k = (float) Math.cos(t), half = i < 3 ? .51f : .39f, r = .46f, q = .5f * l.shade * Math.min(1, leaf[i] * 2);
            sill.set("uRect", c[0] - half * k, c[1] - half * n, (half + r) * k, (half + r) * n); sill.set("uSide", -r * n, r * k); sill.set("uTall", half / r); sill.set("uInk", l.shadow[0] * q, l.shadow[1] * q, l.shadow[2] * q, q); drawQuad(); } }
        ground.use(); ground.set("uVP", vp); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadow); pool((rect[0] + rect[2]) / 2, (rect[1] + rect[3]) / 2, (rect[2] - rect[0]) / 2, (rect[3] - rect[1]) / 2, 0, 1, l.shadow[0] * l.shade, l.shadow[1] * l.shade, l.shadow[2] * l.shade, l.shade);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFloor); if (head > .004f || !primed) pool(5.125f, 0, 3.175f, 2.9f, 1, 0, head * .18f, head * .1674f, head * .144f, 0); if (back > .004f) pool(-4.175f, 0, -2.225f, 2.9f, 0, 1, back * .1254f, back * .128f, back * .132f, 0);
    }
    private void pool(float x, float y, float hx, float hy, float red, float a, float r, float g, float b, float k) { ground.set("uRect", x, y, hx, 0); ground.set("uSide", 0, hy); ground.set("uPick", red, a); ground.set("uInk", r, g, b, k); drawQuad(); }
    // position, sens (1 avant, -1 arrière), rayon, force : deux phares, le feu rouge, le feu de recul
    private static final float[][] LAMPS = {{1.78f, .491f, .6455f, 1, .20f, .75f}, {1.69f, .637f, .675f, 1, .26f, .95f}, {-1.86f, .60f, .80f, -1, .20f, .45f}, {-1.87f, .622f, .842f, -1, .19f, .80f}};
    // clignotants : avant, arrière
    private static final float[][] BLINKERS = {{1.63f, .725f, .70f, 1, .18f, 1.7f}, {-1.83f, .62f, .74f, -1, .18f, 1.5f}}; private static final float[] WHITE = {1, .95f, .86f}, RED = {1, .12f, .08f}, ORANGE = {1, .45f, .03f};
    /** la première image dessine aussi ce qui ne se voit pas encore : la puce prépare chaque réglage maintenant plutôt qu'au milieu de l'animation */
    private boolean primed;
    /** halo des phares et des feux, seulement vus de face */
    private void lamps(float head, float back, float low) {
        int turning = blink; if (primed && head <= .02f && back <= .02f && turning == 0) return; GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE); glow.use(); glow.set("uDepth", 0); float n = .45f + .55f * low;
        for (int i = 0; i < LAMPS.length; i++) for (int s = -1; s <= 1; s += 2) glow(LAMPS[i], s, (i < 3 ? head * (1 + (i < 2 ? flash * .15f : 0)) : back) * n, i < 2 ? 1 + flash * 1.35f : 1, i == 2 ? RED : WHITE);
        for (int i = 0; i < BLINKERS.length; i++) for (int s = -1; s <= 1; s += 2) if ((turning & (s > 0 ? 1 : 2)) != 0) glow(BLINKERS[i], s, 1, 1, ORANGE);
        if (!primed) { primed = true; glow.set("uRect", 0, 0, .01f, .01f); glow.set("uInk", 0, 0, 0, 0); drawQuad(); }
    }
    private void glow(float[] g, int side, float force, float wide, float[] col) {
        if (force < .02f) return;
        float x = g[0], y = g[1] * side, z = g[2], vx = eye[0] - x, vy = eye[1] - y, vz = eye[2] - z, n = (float) Math.sqrt(vx * vx + vy * vy + vz * vz); float face = (vx * g[3] * .94f + vy * side * .34f) / n; if (face < .12f) return; // le phare regarde devant et un peu sur le côté
        float cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12], cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13], cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]; if (cw < .2f) return; cx /= cw; cy /= cw; float ry = g[4] * wide * 5.67f / cw, rx = ry * sh / sw, a = force * g[5] * Math.min(1, (face - .12f) * 1.9f);
        glow.set("uRect", cx - rx, cy - ry, cx + rx, cy + ry); glow.set("uInk", col[0], col[1], col[2], a); drawQuad();
    }
    private void flat() { GLES20.glEnableVertexAttribArray(0); for (int i = 1; i < ATTR.length; i++) GLES20.glDisableVertexAttribArray(i); GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0); }
    private void drawQuad() { GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad); flat(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4); }

    // ---------- régularité ----------
    /** la dernière animation, pour le relevé à photographier : images par seconde et image la plus longue */
    public volatile String pace = ""; private int count, slow; private float total, worst;
    private volatile String chip = "?";
    String[] card() { return new String[]{"Puce graphique : " + chip, "3D : " + (broken ? "impossible, " + trouble : lite ? "rendu allégé" : "rendu complet"), "Animation : " + (pace.length() > 0 ? pace : "pas encore mesurée")}; }
    /** Mesure l'animation. Si l'autoradio ne suit pas, demande une fois un rendu allégé. */
    private void pace(boolean on, float ms, boolean end) {
        if (on && !hurry && ms < 1000) { count++; total += ms; worst = Math.max(worst, ms); if (ms > 25) slow++; } if (!end) return;
        if (count > 30) { int fps = Math.round(count * 1000 / total); pace = fps + " images/s, " + slow + " en retard sur " + count + ", la plus longue " + Math.round(worst) + " ms"; if (fps < 40 && !lite && onSlow != null) onSlow.run(); } count = slow = 0; total = worst = 0;
    }

    // ---------- caméra ----------
    private void camera() {
        float in = 1 - (float) Math.pow(1 - intro, 3), d3 = dive * dive * (3 - 2 * dive), z = film >= 0 ? 1 - ramp(.95f, 4.6f, film) : 0; // z : au plus près des phares au début de l'animation
        double a = Math.toRadians(yaw + turn + filmTurn + (1 - in) * 14), e = Math.toRadians(cam[1] + (10.4f - cam[1]) * d3 - 1.6f * z + (film >= 0 ? 3.2f * (float) Math.sin(Math.PI * ramp(.95f, 4.6f, film)) : 0));
        float asp = w / (float) h, wide = Math.min(1f, asp / 1.55f);     // écrans plus étroits : on recule
        float dist = (cam[2] + (1 - in) * 1.6f - 4.6f * z) / wide; dist = dist * (1 - d3) + 2.9f * d3;
        float tx = cam[3] + (.55f - cam[3]) * d3 + 1.05f * z, ty = cam[4] * (1 - d3), tz = cam[5] + (1.08f - cam[5]) * d3 - .06f * z;
        eye[0] = tx + dist * (float) (Math.cos(e) * Math.cos(a)); eye[1] = ty + dist * (float) (Math.cos(e) * Math.sin(a)); eye[2] = tz + dist * (float) Math.sin(e); az = (float) (a + Math.PI);
        put(f, tx - eye[0], ty - eye[1], tz - eye[2]); norm(f); put(s, f[1], -f[0], 0); norm(s); put(u, s[1] * f[2] - s[2] * f[1], s[2] * f[0] - s[0] * f[2], s[0] * f[1] - s[1] * f[0]);
        float near = Math.max(.15f, dist - 8.7f), far = dist + 14, k = 1 / (float) Math.tan(Math.toRadians(20) / 2) * (1 - side * .12f), shx = -side * .45f, shy = -.135f * (1 - d3) * (1 - side * .55f);
        for (int i = 0; i < 3; i++) { V[i * 4] = s[i]; V[i * 4 + 1] = u[i]; V[i * 4 + 2] = -f[i]; } V[12] = -dot(s, eye); V[13] = -dot(u, eye); V[14] = dot(f, eye); V[15] = 1;
        P[0] = k / asp; P[5] = k; P[8] = -shx; P[9] = -shy; P[10] = (far + near) / (near - far); P[11] = -1; P[14] = 2 * far * near / (near - far); mul(vp, P, V);
    }
    private static void put(float[] v, float x, float y, float z) { v[0] = x; v[1] = y; v[2] = z; }
    static void norm(float[] v) { float n = (float) Math.sqrt(dot(v, v)); for (int i = 0; i < 3; i++) v[i] /= n; }
    static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static void mul(float[] o, float[] a, float[] b) { for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) { float s = 0; for (int k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = s; } }
}
