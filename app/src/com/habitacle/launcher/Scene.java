package com.habitacle.launcher;

import android.graphics.Bitmap; import android.opengl.GLES20; import android.opengl.GLSurfaceView; import android.opengl.GLUtils;
import java.nio.ByteBuffer; import java.nio.ByteOrder; import java.util.ArrayList; import java.util.List;
import javax.microedition.khronos.egl.EGLConfig; import javax.microedition.khronos.opengles.GL10;

/** La scène : ciel, heure, voiture, sol. Rien n'est redessiné tant que rien ne bouge. */
public final class Scene implements GLSurfaceView.Renderer {
    public interface Source { String text(String name); /** horloge des mouvements */ long nanos(); }
    public Runnable more;                 // demande une image de plus
    public volatile Light light = new Light();
    public volatile int paint = 0xFFF1F3F3;
    /** le GPU refuse la 3D : le launcher reste utilisable, sans la voiture */
    public volatile boolean broken; public Runnable onBroken;
    public volatile boolean lite;         // sans reflet au sol
    // clock : texture alpha + place à l'écran en pixels
    private volatile Bitmap clock; private volatile float cx, cy, cw, ch; private volatile int clockInk; private volatile boolean clockDirty;
    private volatile Mesh pending;
    // caméra
    public static final float YAW = 33f, DIST = 10.7f;
    private volatile float yaw = YAW, spin, wantSide, wantDive; private float side, dive, headBoost, intro = 1f; public volatile boolean instant;
    // pièces mobiles : mêmes numéros que car/pieces.py
    public static final int AVG = 1, AVD = 2, ARG = 3, ARD = 4, HAYON = 5, CAPOT = 6;
    private static final float[][] CHARNIERE = {null, {.665f, .775f, -62}, {.665f, -.775f, 62}, {-.405f, .775f, -60}, {-.405f, -.775f, 60}, {-1.585f, 1.395f, 72}, {1.035f, .958f, -50}}; // axe, puis ouverture maximale en degrés
    private volatile int doors, blink; private volatile boolean reversing; private final float[] leaf = new float[7], move = new float[28]; private float backLight, cabin;
    // apparence de l'Aveo
    public volatile int rimPaint, tint = 1, band, bandPaint = 0xFF17191C; /** peinture, reflet et netteté des jantes ; rimPaint = 0 garde l'aluminium d'origine */ public volatile float rimShine = .3f, rimSharp = .6f;
    private volatile Mesh rimNew; private volatile boolean rimDirty; private final List<int[]> rims = new ArrayList<int[]>(); private volatile Bitmap plate; private volatile boolean plateDirty; private int texPlate;
    private static final float[][] TINTS = {{.42f, .42f, .42f}, {.87f, .87f, .87f}, {.70f, .70f, .975f}, {.90f, .975f, .985f}}, HUBS = {{1.128f, 0, .308f}, {-1.404f, 0, .308f}};
    // points de vue : angle, hauteur (degrés), recul, cible x y z
    public static final int LIBRE = 0, V_JANTES = 1, V_PLAQUE = 2, V_BANDES = 3, V_VITRES = 4, V_BAS = 5;
    private static final float[][] VIEWS = {{0, 3.4f, DIST, 0, 0, .66f}, {58, 2.4f, 5.6f, 1.05f, .45f, .40f}, {180, 3.2f, 4.6f, -1.92f, 0, .80f}, {26, 14f, 10.0f, .15f, 0, .62f}, {114, 5f, 9.4f, -.30f, 0, .78f}, {62, 2.6f, 7.0f, -.05f, .3f, .46f}};
    private volatile int view, look; private float turn, wantTurn; private final float[] cam = VIEWS[0].clone(); private float[] goal = VIEWS[0]; private int aimed;
    // animation de démarrage
    private static final float FILM = 5.2f; private volatile float film = -1; private volatile boolean filmAsked, hurry, cut; private volatile float shownUi = 1; private float sweep, filmTurn, flash, hold, lead; private volatile float wait;
    private long last; private int w = 1, h = 1; private final Source src;
    private int pc, pb, pt, pf, pg, quad, texClock, texShadow; private float scale; private float[] rect; private final List<int[]> bufs = new ArrayList<int[]>(), light1 = new ArrayList<int[]>();
    private final float[] vp = new float[16], inv = new float[16], eye = new float[3];

    public Scene(Source s) { src = s; }
    /** Deux finesses : `detail` pour l'image fixe, `motion` pendant les mouvements. L'une peut arriver avant l'autre. */
    public void mesh(Mesh detail, Mesh motion) { if (motion != null) pendingMotion = motion; if (detail != null) pending = detail; }
    public void mesh(Mesh m) { single = true; pending = m; }
    /** le contexte graphique a été perdu : il faut relire la voiture */
    public Runnable onNeedMesh, onSlow;
    private volatile boolean single; private volatile Mesh pendingMotion; private long moved; private int slowN; private float slowSum; private boolean measured, wasMoving; private float lastYaw = -1;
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
    /** Le contact est mis : phares, tour de l'Aveo, puis la lumière du moment se lève. */
    /** `dark` : secondes d'attente dans le noir avant les phares */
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
    /** rayons de remplacement, ou null pour ceux d'origine */
    public void rims(Mesh m) { rimNew = m; rimDirty = true; }
    public void plate(Bitmap b) { plate = b; plateDirty = true; }
    static float wrap(float a) { a %= 360; return a < 0 ? a + 360 : a; }

    static final String[] ATTR = {"aPos", "aNrm", "aCol", "aMat", "aPart"};
    private int program(String v, String f) {
        String hp = "#ifdef GL_OES_standard_derivatives\n#extension GL_OES_standard_derivatives : enable\n#endif\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n";
        int p = GLES20.glCreateProgram(); GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, "precision highp float;\n" + src.text("gl/" + v)));
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, hp + src.text("gl/common.glsl") + src.text("gl/" + f)));
        for (int i = 0; i < ATTR.length; i++) GLES20.glBindAttribLocation(p, i, ATTR[i]);
        GLES20.glLinkProgram(p); int[] ok = new int[1]; GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("link " + f + " : " + GLES20.glGetProgramInfoLog(p)); return p;
    }
    private int shader(int type, String s) {
        int id = GLES20.glCreateShader(type); GLES20.glShaderSource(id, s); GLES20.glCompileShader(id); int[] ok = new int[1]; GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("shader : " + GLES20.glGetShaderInfoLog(id)); return id;
    }
    private int texture() {
        int[] t = new int[1]; GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE); return t[0];
    }
    private void fail(Throwable e) { broken = true; if (onBroken != null) onBroken.run(); }
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) { broken = false; try { create(); } catch (RuntimeException e) { fail(e); } }
    private void create() {
        pc = program("car.vert", "car.frag"); pb = program("quad.vert", "bg.frag"); pt = program("quad.vert", "text.frag"); pf = program("floor.vert", "floor.frag"); pg = program("quad.vert", "glow.frag");
        int[] b = new int[1]; GLES20.glGenBuffers(1, b, 0); quad = b[0]; ByteBuffer q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()); q.asFloatBuffer().put(new float[]{0, 0, 1, 0, 0, 1, 1, 1});
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 32, q, GLES20.GL_STATIC_DRAW);
        texClock = texture(); texShadow = texture(); texPlate = texture(); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR); bufs.clear(); light1.clear(); rims.clear(); rimDirty = rimNew != null; plateDirty = plate != null; if (rect != null && pending == null && onNeedMesh != null) onNeedMesh.run(); rect = null; clockDirty = clock != null; last = 0;
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { this.w = w; this.h = h; GLES20.glViewport(0, 0, w, h); }

    private void upload(Mesh m, List<int[]> bufs) { buffers(m, bufs);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadow); GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1); ByteBuffer s = ByteBuffer.allocateDirect(m.shadow.length); s.put(m.shadow); s.position(0);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_ALPHA, m.sw, m.sh, 0, GLES20.GL_ALPHA, GLES20.GL_UNSIGNED_BYTE, s); scale = m.scale; rect = m.rect.clone(); // le maillage est dans le GPU : la mémoire Java est rendue
    }
    private void buffers(Mesh m, List<int[]> bufs) {
        for (int[] c : bufs) GLES20.glDeleteBuffers(2, c, 0); bufs.clear();
        for (Mesh.Chunk c : m.chunks()) {
            int[] b = new int[4]; GLES20.glGenBuffers(2, b, 0); b[2] = c.count; b[3] = c.glass ? 1 : 0;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, c.v.capacity(), c.v, GLES20.GL_STATIC_DRAW);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b[1]); GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, c.i.capacity(), c.i, GLES20.GL_STATIC_DRAW); bufs.add(b);
        }
    }
    private static float ease(float a, float b, float dt, float rate) { return b + (a - b) * (float) Math.exp(-dt * rate); }
    /** l'écart le plus court entre deux angles */
    private static float turnTo(float from, float to) { float d = wrap(to - from); return d > 180 ? d - 360 : d; }
    /** Où se placer : le réglage en cours d'abord, puis ce qui est ouvert, sinon l'angle choisi par l'utilisateur. */
    private void aim() {
        int d = single ? 0 : look != 0 ? look & ~1 : doors, key = view != LIBRE ? 1000 + view : wantSide > 0 && look == 0 ? 0 : d | (!single && (look != 0 ? (look & 1) != 0 : reversing) ? 1 : 0); if (key == aimed) return; aimed = key; if (key == 0) { goal = VIEWS[0]; wantTurn = 0; return; }
        if (view != LIBRE) goal = VIEWS[view]; else {
            boolean l = (d & (1 << AVG | 1 << ARG)) != 0, r = (d & (1 << AVD | 1 << ARD)) != 0, t = (d & 1 << HAYON) != 0, c = (d & 1 << CAPOT) != 0; int n = (l ? 1 : 0) + (r ? 1 : 0) + (t ? 1 : 0) + (c ? 1 : 0);
            if (n == 0) goal = new float[]{196, 6, 10.8f, 0, 0, .55f}; // marche arrière
            else if (n == 1) goal = t ? new float[]{208, 7, 11.2f, 0, 0, .60f} : c ? new float[]{32, 7, 11.2f, 0, 0, .60f} : new float[]{l ? 122 : 238, 9, 11.2f, 0, 0, .50f};
            else goal = new float[]{c && !t ? 28 : l && !r ? 150 : r && !l ? 210 : 196, 26, 13.2f, 0, 0, .10f}; // plusieurs côtés : on prend de la hauteur
        }
        wantTurn = turnTo(yaw, goal[0]);
    }
    private boolean toward(float[] v, int i, float to, float dt, float rate, float eps) { if (Math.abs(v[i] - to) <= eps) { v[i] = to; return false; } v[i] = ease(v[i], to, dt, rate); return true; }
    private boolean step() {
        long now = src.nanos(); float dt = last == 0 ? .016f : Math.min(.05f, (now - last) / 1e9f); last = now; aim(); boolean run = false;
        if (instant) { side = wantSide; dive = wantDive; intro = 1; headBoost = wantDive; spin = 0; film = -1; filmAsked = false; shownUi = 1; turn = wantTurn; System.arraycopy(goal, 1, cam, 1, 5); backLight = reversing ? 1 : 0; for (int i = 1; i < 7; i++) leaf[i] = doors >> i & 1; }
        else {
            if (cut) { film = -1; filmAsked = false; }
            if (filmAsked) { filmAsked = false; film = 0; hold = 3.5f; lead = wait; intro = 1; spin = 0; float s = wrap(300 - yaw); sweep = s < 180 ? s - 360 : s; dt = 0; }
            if (film >= 0) { if (!hurry && (lead > 0 || hold > 0 && (rect == null || bufs.isEmpty() || !single && light1.isEmpty()))) { hold -= dt; lead -= dt; } else { hold = lead = 0; film += dt * (hurry ? 7 : 1); } if (film >= FILM) film = -1; run = true; } // rien ne démarre avant que la voiture soit chargée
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
        cabin = 0; for (int i = 1; i < 7; i++) { double a = CHARNIERE[i] == null ? 0 : Math.toRadians(CHARNIERE[i][2] * leaf[i]); move[i * 4] = CHARNIERE[i][0]; move[i * 4 + 1] = CHARNIERE[i][1]; move[i * 4 + 2] = (float) Math.sin(a); move[i * 4 + 3] = (float) Math.cos(a); if (i < 6) cabin = Math.max(cabin, leaf[i]); } move[3] = 1; cabin *= light.dark ? 1 : .45f;
        return run;
    }
    private static float ramp(float a, float b, float x) { return Light.smooth(Math.max(0, Math.min(1, (x - a) / (b - a)))); }
    @Override public void onDrawFrame(GL10 gl) {
        if (!broken) try { frame(); } catch (RuntimeException e) { fail(e); } catch (OutOfMemoryError e) { fail(e); }
        if (broken) { Light l = light; GLES20.glColorMask(true, true, true, true); GLES20.glClearColor((float) Math.sqrt(l.hor[0]), (float) Math.sqrt(l.hor[1]), (float) Math.sqrt(l.hor[2]), 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); }
    }
    private void frame() {
        Mesh m = pendingMotion; if (m != null) { pendingMotion = null; single = false; upload(m, light1); }
        m = pending; if (m != null) { pending = null; upload(m, bufs); if (single) { for (int[] c : light1) GLES20.glDeleteBuffers(2, c, 0); light1.clear(); } }
        if (clockDirty) { clockDirty = false; GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texClock); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, clock, 0); }
        if (plateDirty) { plateDirty = false; GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texPlate); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, plate, 0); GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D); }
        if (rimDirty) { rimDirty = false; m = rimNew; if (m == null) { for (int[] c : rims) GLES20.glDeleteBuffers(2, c, 0); rims.clear(); } else buffers(m, rims); }
        long before = last; boolean run = step(); Light l = light; float head = Math.max(l.head * Light.smooth(Math.max(0, intro * 2 - 1)), headBoost), low = l.dark ? 1 : 0; filmTurn = flash = 0; shownUi = filmAsked ? 0 : 1;
        if (film >= 0) { // phares : un clignement, puis plein feu ; ensuite le tour de la voiture, et le jour se lève sur le studio
            float t = film, up = ramp(2.9f, 4.7f, t), on = t < .45f ? 0 : t < .53f ? .75f : t < .62f ? .06f : ramp(.62f, .84f, t); flash = t < .62f ? 0 : (1 - ramp(.62f, 1.5f, t)) * on; filmTurn = sweep * (1 - ramp(.80f, 4.75f, t)); shownUi = ramp(4.45f, 5.1f, t); head = on * (1 - ramp(4.3f, FILM, t) * (1 - l.head)); low = 1 - up * (1 - low); l = Light.studio(l, up);
        }
        camera(); if (yaw != lastYaw) { lastYaw = yaw; run = true; } if (run) moved = last; boolean moving = !instant && last - moved < 160000000L; // encore léger un instant après le geste
        measure(moving && wasMoving && before > 0, (last - before) / 1e6f); wasMoving = moving; draw = moving && !light1.isEmpty() || bufs.isEmpty() ? light1 : bufs;
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_CULL_FACE); GLES20.glColorMask(true, true, true, true); GLES20.glClearColor(0, 0, 0, 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT); GLES20.glColorMask(true, true, true, false); // surface toujours opaque
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        use(pb, l); GLES20.glUniform4f(loc(pb, "uRect"), -1, -1, 1, 1); GLES20.glUniformMatrix4fv(loc(pb, "uInv"), 1, false, inv, 0); drawQuad();
        if (clock != null) {
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA); use(pt, l);
            float k = 1 + dive * .5f, x0 = cx - w / 2f, y0 = cy - h / 2f, off = -side * w * .225f; float a = Math.max(0, 1 - side * 1.6f) * Math.max(0, 1 - dive * 2.2f) * shownUi;
            GLES20.glUniform4f(loc(pt, "uRect"), (x0 + off) * k * 2 / w, -(y0 + ch) * k * 2 / h, (x0 + cw + off) * k * 2 / w, -y0 * k * 2 / h);
            GLES20.glUniform4f(loc(pt, "uInk"), ((clockInk >> 16) & 255) / 255f, ((clockInk >> 8) & 255) / 255f, (clockInk & 255) / 255f, a); GLES20.glUniformMatrix4fv(loc(pt, "uInv"), 1, false, inv, 0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texClock); if (a > 0) drawQuad(); GLES20.glDisable(GLES20.GL_BLEND);
        }
        if (rect != null) {
            float back = single ? 0 : backLight; GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            if (!lite) { car(l, -1, head, back); }
            GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA); use(pf, l);
            GLES20.glUniformMatrix4fv(loc(pf, "uVP"), 1, false, vp, 0); GLES20.glUniform4f(loc(pf, "uRect"), rect[0], rect[1], rect[2], rect[3]); GLES20.glUniform1f(loc(pf, "uHead"), head * (.25f + .75f * low) * (1 + flash)); GLES20.glUniform1f(loc(pf, "uShade"), l.shade); GLES20.glUniform1f(loc(pf, "uBack"), back * (.35f + .65f * low));
            boolean aj = false; for (int i = 0; i < 4; i++) { float o = single ? 0 : leaf[i + 1], len = i < 2 ? 1.02f : .78f; int q = i * 4 + 4; aj |= o > 0; ajar[i] = Math.min(1, o * 2); seg[i * 4] = move[q]; seg[i * 4 + 1] = move[q + 1]; seg[i * 4 + 2] = move[q] - len * move[q + 3]; seg[i * 4 + 3] = move[q + 1] - len * move[q + 2]; }
            GLES20.glUniform4f(loc(pf, "uAjar"), ajar[0], ajar[1], ajar[2], ajar[3]); if (aj) GLES20.glUniform4fv(loc(pf, "uDoor"), 4, seg, 0);
            GLES20.glUniform3f(loc(pf, "uShadow"), l.shadow[0], l.shadow[1], l.shadow[2]); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadow); drawQuad();
            GLES20.glDisable(GLES20.GL_BLEND); GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
            car(l, 1, head, back);
            int turning = blink; if (!single && (head > .02f || back > .02f || turning != 0)) { // halo des phares et des feux, seulement vus de face
                GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE); use(pg, l); GLES20.glUniformMatrix4fv(loc(pg, "uInv"), 1, false, inv, 0); int ink = loc(pg, "uInk"), re = loc(pg, "uRect"); float f = .45f + .55f * low;
                for (int i = 0; i < LAMPS.length; i++) for (int s = -1; s <= 1; s += 2) glow(LAMPS[i], s, (i < 3 ? head * (1 + (i < 2 ? flash * .15f : 0)) : back) * f, i < 2 ? 1 + flash * 1.35f : 1, i == 2 ? RED : WHITE, ink, re);
                for (int i = 0; i < BLINKERS.length; i++) for (int s = -1; s <= 1; s += 2) if ((turning & (s > 0 ? 1 : 2)) != 0) glow(BLINKERS[i], s, 1, 1, ORANGE, ink, re); GLES20.glDisable(GLES20.GL_BLEND);
            }
        }
        if (moving && more != null) more.run(); // la dernière image, à l'arrêt, est toujours la version détaillée
    }
    private final float[] ajar = new float[4], seg = new float[16];
    private List<int[]> draw = bufs;
    /** Au premier mouvement, vérifie que l'autoradio suit. Sinon : rendu allégé, une seule fois, sans rien demander. */
    private void measure(boolean on, float ms) {
        if (measured || lite || !on || rect == null || ms > 400) return; if (++slowN <= 6) return; slowSum += ms; if (slowN < 40) return; measured = true; if (slowSum / (slowN - 6) > 36 && onSlow != null) onSlow.run();
    }
    // position, sens (1 avant, -1 arrière), rayon, force : deux phares, le feu rouge, le feu de recul
    private static final float[][] LAMPS = {{1.78f, .491f, .6455f, 1, .20f, .75f}, {1.69f, .637f, .675f, 1, .26f, .95f}, {-1.86f, .60f, .80f, -1, .20f, .45f}, {-1.87f, .622f, .842f, -1, .19f, .80f}};
    // clignotants : avant, arrière
    private static final float[][] BLINKERS = {{1.63f, .725f, .70f, 1, .18f, 1.7f}, {-1.83f, .62f, .74f, -1, .18f, 1.5f}}; private static final float[] WHITE = {1, .95f, .86f}, RED = {1, .12f, .08f}, ORANGE = {1, .45f, .03f};
    private void glow(float[] g, int side, float force, float wide, float[] col, int ink, int re) {
        if (force < .02f) return;
        float x = g[0], y = g[1] * side, z = g[2], vx = eye[0] - x, vy = eye[1] - y, vz = eye[2] - z, n = (float) Math.sqrt(vx * vx + vy * vy + vz * vz); float face = (vx * g[3] * .94f + vy * side * .34f) / n; if (face < .12f) return; // le phare regarde devant et un peu sur le côté
        float cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12], cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13], cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]; if (cw < .2f) return; cx /= cw; cy /= cw; float ry = g[4] * wide * 5.67f / cw, rx = ry * h / w, a = force * g[5] * Math.min(1, (face - .12f) * 1.9f);
        GLES20.glUniform4f(re, cx - rx, cy - ry, cx + rx, cy + ry); GLES20.glUniform4f(ink, col[0], col[1], col[2], a); drawQuad();
    }
    private void drawQuad() { GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad); GLES20.glEnableVertexAttribArray(0); for (int i = 1; i < ATTR.length; i++) GLES20.glDisableVertexAttribArray(i); GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4); }
    private int loc(int p, String n) { return GLES20.glGetUniformLocation(p, n); }
    private void u3(int p, String n, float[] v) { int l = loc(p, n); if (l >= 0) GLES20.glUniform3f(l, v[0], v[1], v[2]); }
    private void use(int p, Light l) {
        GLES20.glUseProgram(p); u3(p, "uSkyTop", l.top); u3(p, "uSkyHor", l.hor); u3(p, "uGround", l.ground); u3(p, "uGroundFar", l.far); u3(p, "uKeyCol", l.key); u3(p, "uKeyDir", l.dir); u3(p, "uEye", eye); GLES20.glUniform1f(loc(p, "uBox"), l.box);
    }
    private void rgb(int p, String n, int c) { GLES20.glUniform3f(loc(p, n), Light.lin(c, 16), Light.lin(c, 8), Light.lin(c, 0)); }
    private void car(Light l, int mirror, float head, float back) {
        use(pc, l); GLES20.glUniformMatrix4fv(loc(pc, "uVP"), 1, false, vp, 0); GLES20.glUniform1f(loc(pc, "uScale"), scale); GLES20.glUniform1f(loc(pc, "uMirror"), mirror); GLES20.glUniform1f(loc(pc, "uAmb"), l.amb);
        rgb(pc, "uPaint", paint); GLES20.glUniform1f(loc(pc, "uHead"), head); GLES20.glUniform1f(loc(pc, "uTail"), Math.max(head, 0)); GLES20.glUniform1f(loc(pc, "uRefl"), l.refl);
        int c = rimPaint; GLES20.glUniform4f(loc(pc, "uRim"), Light.lin(c, 16), Light.lin(c, 8), Light.lin(c, 0), c == 0 ? -1 : rimSharp); GLES20.glUniform1f(loc(pc, "uRimF"), rimShine); GLES20.glUniform1f(loc(pc, "uBand"), single ? 0 : band); rgb(pc, "uBandCol", bandPaint);
        float[] g = TINTS[tint]; GLES20.glUniform3f(loc(pc, "uTint"), g[0], g[1], g[2]); GLES20.glUniform1f(loc(pc, "uBack"), back); GLES20.glUniform1f(loc(pc, "uCabin"), cabin); GLES20.glUniform4fv(loc(pc, "uMove"), 7, move, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texPlate);
        int glass = loc(pc, "uGlass"), wheel = loc(pc, "uWheel"); boolean other = !single && !rims.isEmpty(); GLES20.glUniform1f(glass, 0); GLES20.glUniform4f(wheel, 0, 0, 0, 0); GLES20.glUniform1f(loc(pc, "uBare"), other ? 1 : 0);
        for (int[] b : draw) if (b[3] == 0) part(b);
        if (other) { for (float[] q : HUBS) for (int s = -1; s <= 1; s += 2) { GLES20.glUniform4f(wheel, q[0], q[1], q[2], s); for (int[] b : rims) part(b); } GLES20.glUniform4f(wheel, 0, 0, 0, 0); }
        GLES20.glUniform1f(glass, cabin > 0 ? 2 : 1); // 2 : les vitres des pièces ouvertes se voient des deux côtés
        if (mirror > 0) { GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA); GLES20.glDepthMask(false); if (cabin == 0) GLES20.glEnable(GLES20.GL_CULL_FACE); }
        for (int[] b : draw) if (b[3] == 1) part(b);
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_CULL_FACE);
    }
    private void part(int[] b) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b[0]); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b[1]); for (int i = 0; i < ATTR.length; i++) GLES20.glEnableVertexAttribArray(i);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, Mesh.STRIDE, 0); GLES20.glVertexAttribPointer(1, 4, GLES20.GL_BYTE, true, Mesh.STRIDE, 8);
        GLES20.glVertexAttribPointer(2, 4, GLES20.GL_UNSIGNED_BYTE, true, Mesh.STRIDE, 12); GLES20.glVertexAttribPointer(3, 4, GLES20.GL_UNSIGNED_BYTE, true, Mesh.STRIDE, 16); GLES20.glVertexAttribPointer(4, 2, GLES20.GL_UNSIGNED_BYTE, false, Mesh.STRIDE, 6);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, b[2], GLES20.GL_UNSIGNED_SHORT, 0);
    }
    private void camera() {
        float in = 1 - (float) Math.pow(1 - intro, 3), d3 = dive * dive * (3 - 2 * dive), z = film >= 0 ? 1 - ramp(.95f, 4.6f, film) : 0; // z : au plus près des phares au début de l'animation
        double a = Math.toRadians(yaw + turn + filmTurn + (1 - in) * 14), e = Math.toRadians(cam[1] + (10.4f - cam[1]) * d3 - 1.6f * z + (film >= 0 ? 3.2f * (float) Math.sin(Math.PI * ramp(.95f, 4.6f, film)) : 0));
        float asp = w / (float) h, wide = Math.min(1f, asp / 1.55f);     // écrans plus étroits : on recule
        float dist = (cam[2] + (1 - in) * 1.6f - 4.6f * z) / wide; dist = dist * (1 - d3) + 2.9f * d3;
        float tx = cam[3] + (.55f - cam[3]) * d3 + 1.05f * z, ty = cam[4] * (1 - d3), tz = cam[5] + (1.08f - cam[5]) * d3 - .06f * z;
        eye[0] = tx + dist * (float) (Math.cos(e) * Math.cos(a)); eye[1] = ty + dist * (float) (Math.cos(e) * Math.sin(a)); eye[2] = tz + dist * (float) Math.sin(e);
        float[] f = {tx - eye[0], ty - eye[1], tz - eye[2]}; norm(f); float[] s = {f[1], -f[0], 0}; norm(s); float[] u = {s[1] * f[2] - s[2] * f[1], s[2] * f[0] - s[0] * f[2], s[0] * f[1] - s[1] * f[0]};
        float near = Math.max(.15f, dist - 8.7f), far = dist + 14, k = 1 / (float) Math.tan(Math.toRadians(20) / 2), shx = -side * .45f, shy = -.135f * (1 - d3) * (1 - side * .55f);
        k *= 1 - side * .12f;
        float[] V = {s[0], u[0], -f[0], 0, s[1], u[1], -f[1], 0, s[2], u[2], -f[2], 0, -dot(s, eye), -dot(u, eye), dot(f, eye), 1};
        float[] P = {k / asp, 0, 0, 0, 0, k, 0, 0, -shx, -shy, (far + near) / (near - far), -1, 0, 0, 2 * far * near / (near - far), 0};
        mul(vp, P, V); invert(inv, vp);
    }
    static void norm(float[] v) { float n = (float) Math.sqrt(dot(v, v)); for (int i = 0; i < 3; i++) v[i] /= n; }
    static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static void mul(float[] o, float[] a, float[] b) { for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) { float s = 0; for (int k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = s; } }
    static void invert(float[] o, float[] m) {
        double[][] a = new double[4][8]; for (int r = 0; r < 4; r++) { for (int c = 0; c < 4; c++) a[r][c] = m[c * 4 + r]; a[r][4 + r] = 1; }
        for (int i = 0; i < 4; i++) { int p = i; for (int r = i; r < 4; r++) if (Math.abs(a[r][i]) > Math.abs(a[p][i])) p = r; double[] t = a[i]; a[i] = a[p]; a[p] = t; double d = a[i][i]; for (int c = 0; c < 8; c++) a[i][c] /= d; for (int r = 0; r < 4; r++) if (r != i) { double q = a[r][i]; for (int c = 0; c < 8; c++) a[r][c] -= q * a[i][c]; } }
        for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) o[c * 4 + r] = (float) a[r][4 + c];
    }
}
