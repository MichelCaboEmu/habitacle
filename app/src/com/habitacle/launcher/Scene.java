package com.habitacle.launcher;

import android.graphics.Bitmap; import android.opengl.GLES20; import android.opengl.GLSurfaceView; import android.opengl.GLUtils;
import java.nio.ByteBuffer; import java.nio.ByteOrder; import java.util.ArrayList; import java.util.List;
import javax.microedition.khronos.egl.EGLConfig; import javax.microedition.khronos.opengles.GL10;

/** La scène : ciel, heure, voiture, sol. Rien n'est redessiné tant que rien ne bouge. */
public final class Scene implements GLSurfaceView.Renderer {
    public interface Source { String text(String name); }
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
    static float wrap(float a) { a %= 360; return a < 0 ? a + 360 : a; }

    static final String[] ATTR = {"aPos", "aNrm", "aCol", "aMat"};
    private int program(String v, String f) {
        String hp = "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n";
        int p = GLES20.glCreateProgram(); GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, "precision highp float;\n" + src.text("gl/" + v)));
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, hp + src.text("gl/common.glsl") + src.text("gl/" + f)));
        for (int i = 0; i < 4; i++) GLES20.glBindAttribLocation(p, i, ATTR[i]);
        GLES20.glLinkProgram(p); int[] ok = new int[1]; GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("link " + f + " : " + GLES20.glGetProgramInfoLog(p)); return p;
    }
    private int shader(int type, String s) {
        int id = GLES20.glCreateShader(type); GLES20.glShaderSource(id, s); GLES20.glCompileShader(id); int[] ok = new int[1]; GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("shader : " + GLES20.glGetShaderInfoLog(id)); return id;
    }
    private int texture(int unit) {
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
        texClock = texture(0); texShadow = texture(0); bufs.clear(); light1.clear(); if (rect != null && pending == null && onNeedMesh != null) onNeedMesh.run(); rect = null; clockDirty = clock != null; last = 0;
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { this.w = w; this.h = h; GLES20.glViewport(0, 0, w, h); }

    private void upload(Mesh m, List<int[]> bufs) {
        for (int[] c : bufs) GLES20.glDeleteBuffers(2, c, 0); bufs.clear();
        for (Mesh.Chunk c : m.chunks()) {
            int[] b = new int[4]; GLES20.glGenBuffers(2, b, 0); b[2] = c.count; b[3] = c.glass ? 1 : 0;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, c.v.capacity(), c.v, GLES20.GL_STATIC_DRAW);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b[1]); GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, c.i.capacity(), c.i, GLES20.GL_STATIC_DRAW); bufs.add(b);
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadow); GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1); ByteBuffer s = ByteBuffer.allocateDirect(m.shadow.length); s.put(m.shadow); s.position(0);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_ALPHA, m.sw, m.sh, 0, GLES20.GL_ALPHA, GLES20.GL_UNSIGNED_BYTE, s); scale = m.scale; rect = m.rect.clone(); // le maillage est dans le GPU : la mémoire Java est rendue
    }
    private static float ease(float a, float b, float dt, float rate) { return b + (a - b) * (float) Math.exp(-dt * rate); }
    private boolean step() {
        long now = System.nanoTime(); float dt = last == 0 ? .016f : Math.min(.05f, (now - last) / 1e9f); last = now;
        if (instant) { side = wantSide; dive = wantDive; intro = 1; headBoost = wantDive; spin = 0; return false; }
        boolean run = false;
        if (Math.abs(spin) > 1.5f) { yaw = wrap(yaw + spin * dt); spin *= Math.exp(-dt * 2.6f); run = true; } else spin = 0;
        if (Math.abs(side - wantSide) > .001f) { side = ease(side, wantSide, dt, 9); run = true; } else side = wantSide;
        if (Math.abs(dive - wantDive) > .002f) { dive = wantDive > dive ? Math.min(wantDive, dive + dt / .42f) : ease(dive, wantDive, dt, 7); run = true; } else dive = wantDive;
        float hb = wantDive > 0 ? 1 : 0; if (Math.abs(headBoost - hb) > .01f) { headBoost = ease(headBoost, hb, dt, hb > 0 ? 22 : 4); run = true; } else headBoost = hb;
        if (intro < 1) { intro = Math.min(1, intro + dt / 1.1f); run = true; }
        return run;
    }
    @Override public void onDrawFrame(GL10 gl) {
        if (!broken) try { frame(); } catch (RuntimeException e) { fail(e); } catch (OutOfMemoryError e) { fail(e); }
        if (broken) { Light l = light; GLES20.glColorMask(true, true, true, true); GLES20.glClearColor((float) Math.sqrt(l.hor[0]), (float) Math.sqrt(l.hor[1]), (float) Math.sqrt(l.hor[2]), 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); }
    }
    private void frame() {
        Mesh m = pendingMotion; if (m != null) { pendingMotion = null; single = false; upload(m, light1); }
        m = pending; if (m != null) { pending = null; upload(m, bufs); if (single) { for (int[] c : light1) GLES20.glDeleteBuffers(2, c, 0); light1.clear(); } }
        if (clockDirty) { clockDirty = false; GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texClock); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, clock, 0); }
        long before = last; boolean run = step(); Light l = light; camera();
        if (yaw != lastYaw) { lastYaw = yaw; run = true; } if (run) moved = last; boolean moving = !instant && last - moved < 160000000L; // encore léger un instant après le geste
        measure(moving && wasMoving && before > 0, (last - before) / 1e6f); wasMoving = moving; draw = moving && !light1.isEmpty() || bufs.isEmpty() ? light1 : bufs;
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_CULL_FACE); GLES20.glColorMask(true, true, true, true); GLES20.glClearColor(0, 0, 0, 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT); GLES20.glColorMask(true, true, true, false); // surface toujours opaque
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        use(pb, l); GLES20.glUniform4f(loc(pb, "uRect"), -1, -1, 1, 1); GLES20.glUniformMatrix4fv(loc(pb, "uInv"), 1, false, inv, 0); drawQuad();
        if (clock != null) {
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA); use(pt, l);
            float k = 1 + dive * .5f, x0 = cx - w / 2f, y0 = cy - h / 2f, off = -side * w * .225f; float a = Math.max(0, 1 - side * 1.6f) * Math.max(0, 1 - dive * 2.2f);
            GLES20.glUniform4f(loc(pt, "uRect"), (x0 + off) * k * 2 / w, -(y0 + ch) * k * 2 / h, (x0 + cw + off) * k * 2 / w, -y0 * k * 2 / h);
            GLES20.glUniform4f(loc(pt, "uInk"), ((clockInk >> 16) & 255) / 255f, ((clockInk >> 8) & 255) / 255f, (clockInk & 255) / 255f, a); GLES20.glUniformMatrix4fv(loc(pt, "uInv"), 1, false, inv, 0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texClock); if (a > 0) drawQuad(); GLES20.glDisable(GLES20.GL_BLEND);
        }
        if (rect != null) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST); float head = Math.max(l.head * Light.smooth(Math.max(0, intro * 2 - 1)), headBoost);
            if (!lite) { car(l, -1, head); }
            GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA); use(pf, l);
            GLES20.glUniformMatrix4fv(loc(pf, "uVP"), 1, false, vp, 0); GLES20.glUniform4f(loc(pf, "uRect"), rect[0], rect[1], rect[2], rect[3]); GLES20.glUniform1f(loc(pf, "uHead"), head * (l.dark ? 1 : .25f)); GLES20.glUniform1f(loc(pf, "uShade"), l.shade);
            GLES20.glUniform3f(loc(pf, "uShadow"), l.shadow[0], l.shadow[1], l.shadow[2]); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadow); drawQuad();
            GLES20.glDisable(GLES20.GL_BLEND); GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
            car(l, 1, head);
            if (!single && head > .02f) { // halo des phares et des feux, seulement vus de face
                GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE); use(pg, l); GLES20.glUniformMatrix4fv(loc(pg, "uInv"), 1, false, inv, 0); int ink = loc(pg, "uInk"), re = loc(pg, "uRect");
                for (float[] g : LAMPS) for (int s = -1; s <= 1; s += 2) glow(g, s, head * (l.dark ? 1 : .45f), ink, re); GLES20.glDisable(GLES20.GL_BLEND);
            }
        }
        if (moving && more != null) more.run(); // la dernière image, à l'arrêt, est toujours la version détaillée
    }
    private List<int[]> draw = bufs;
    /** Au premier mouvement, vérifie que l'autoradio suit. Sinon : rendu allégé, une seule fois, sans rien demander. */
    private void measure(boolean on, float ms) {
        if (measured || lite || !on || ms > 400) return; if (++slowN <= 6) return; slowSum += ms; if (slowN < 40) return; measured = true; if (slowSum / (slowN - 6) > 36 && onSlow != null) onSlow.run();
    }
    // position, sens (1 avant, -1 arrière), rayon, force
    private static final float[][] LAMPS = {{1.78f, .491f, .6455f, 1, .20f, .75f}, {1.69f, .637f, .675f, 1, .26f, .95f}, {-1.86f, .60f, .80f, -1, .20f, .45f}};
    private void glow(float[] g, int side, float force, int ink, int re) {
        float x = g[0], y = g[1] * side, z = g[2], vx = eye[0] - x, vy = eye[1] - y, vz = eye[2] - z, n = (float) Math.sqrt(vx * vx + vy * vy + vz * vz); float face = (vx * g[3] * .94f + vy * side * .34f) / n; if (face < .12f) return; // le phare regarde devant et un peu sur le côté
        float cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12], cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13], cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]; if (cw < .2f) return; cx /= cw; cy /= cw; float ry = g[4] * 5.67f / cw, rx = ry * h / w, a = force * g[5] * Math.min(1, (face - .12f) * 1.9f);
        GLES20.glUniform4f(re, cx - rx, cy - ry, cx + rx, cy + ry); if (g[3] > 0) GLES20.glUniform4f(ink, 1, .95f, .86f, a); else GLES20.glUniform4f(ink, 1, .12f, .08f, a); drawQuad();
    }
    private void drawQuad() { GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad); GLES20.glEnableVertexAttribArray(0); for (int i = 1; i < 4; i++) GLES20.glDisableVertexAttribArray(i); GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4); }
    private int loc(int p, String n) { return GLES20.glGetUniformLocation(p, n); }
    private void u3(int p, String n, float[] v) { int l = loc(p, n); if (l >= 0) GLES20.glUniform3f(l, v[0], v[1], v[2]); }
    private void use(int p, Light l) {
        GLES20.glUseProgram(p); u3(p, "uSkyTop", l.top); u3(p, "uSkyHor", l.hor); u3(p, "uGround", l.ground); u3(p, "uGroundFar", l.far); u3(p, "uKeyCol", l.key); u3(p, "uKeyDir", l.dir); u3(p, "uEye", eye); GLES20.glUniform1f(loc(p, "uBox"), l.box);
    }
    private void car(Light l, int mirror, float head) {
        use(pc, l); GLES20.glUniformMatrix4fv(loc(pc, "uVP"), 1, false, vp, 0); GLES20.glUniform1f(loc(pc, "uScale"), scale); GLES20.glUniform1f(loc(pc, "uMirror"), mirror); GLES20.glUniform1f(loc(pc, "uAmb"), l.amb);
        int p = paint; GLES20.glUniform3f(loc(pc, "uPaint"), Light.lin(p, 16), Light.lin(p, 8), Light.lin(p, 0)); GLES20.glUniform1f(loc(pc, "uHead"), head); GLES20.glUniform1f(loc(pc, "uTail"), Math.max(head, 0)); GLES20.glUniform1f(loc(pc, "uRefl"), l.refl);
        int glass = loc(pc, "uGlass"); GLES20.glUniform1f(glass, 0);
        for (int[] b : draw) if (b[3] == 0) part(b);
        GLES20.glUniform1f(glass, 1);
        if (mirror > 0) { GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA); GLES20.glDepthMask(false); GLES20.glEnable(GLES20.GL_CULL_FACE); }
        for (int[] b : draw) if (b[3] == 1) part(b);
        GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_CULL_FACE);
    }
    private void part(int[] b) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b[0]); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b[1]); for (int i = 0; i < 4; i++) GLES20.glEnableVertexAttribArray(i);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, Mesh.STRIDE, 0); GLES20.glVertexAttribPointer(1, 4, GLES20.GL_BYTE, true, Mesh.STRIDE, 8);
        GLES20.glVertexAttribPointer(2, 4, GLES20.GL_UNSIGNED_BYTE, true, Mesh.STRIDE, 12); GLES20.glVertexAttribPointer(3, 4, GLES20.GL_UNSIGNED_BYTE, true, Mesh.STRIDE, 16);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, b[2], GLES20.GL_UNSIGNED_SHORT, 0);
    }
    private void camera() {
        float in = 1 - (float) Math.pow(1 - intro, 3), d3 = dive * dive * (3 - 2 * dive);
        double a = Math.toRadians(yaw + (1 - in) * 14), e = Math.toRadians(3.4 + d3 * 7);
        float asp = w / (float) h, wide = Math.min(1f, asp / 1.55f);     // écrans plus étroits : on recule
        float dist = (DIST + (1 - in) * 1.6f) / wide; dist = dist * (1 - d3) + 2.9f * d3;
        float tx = .55f * d3 * (float) Math.cos(0), tz = .66f + .42f * d3;
        eye[0] = tx + dist * (float) (Math.cos(e) * Math.cos(a)); eye[1] = dist * (float) (Math.cos(e) * Math.sin(a)); eye[2] = tz + dist * (float) Math.sin(e);
        float[] f = {tx - eye[0], -eye[1], tz - eye[2]}; norm(f); float[] s = {f[1], -f[0], 0}; norm(s); float[] u = {s[1] * f[2] - s[2] * f[1], s[2] * f[0] - s[0] * f[2], s[0] * f[1] - s[1] * f[0]};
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
