package com.habitacle.launcher;

import java.io.IOException; import java.nio.ByteBuffer; import java.nio.ByteOrder; import java.util.Arrays; import java.util.HashMap;
import org.json.JSONArray; import org.json.JSONException; import org.json.JSONObject;

/** Lit un .glb, l'allège à la finesse de l'écran, le met à l'échelle et calcule ses ombres. */
public final class Glb {
    /** Décode une image et renvoie {largeur, hauteur, pixels ARGB…}. */
    public interface Images { int[] decode(byte[] data, int off, int len); }
    public static final int MAX_TRIS = 320000;
    private final ByteBuffer bin; private final JSONObject js; private final Images img;
    private final HashMap<Integer, int[]> texCache = new HashMap<Integer, int[]>();
    // soupe de triangles accumulée
    private float[] pos = new float[3 * 300000], nor = new float[3 * 300000]; private int[] col = new int[300000], mat = new int[300000]; private int nv; private int[] tri = new int[900000]; private int nt;
    private JSONArray nodes, meshes, accessors, views, materials;
    private double[] area; private float[][] mats; // couleur lin rgb, a, metal, rugosité, émission, verre

    private Glb(ByteBuffer bin, JSONObject js, Images img) { this.bin = bin; this.js = js; this.img = img; }

    public static Mesh load(byte[] f, int quarterTurns, Images img) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(f).order(ByteOrder.LITTLE_ENDIAN);
        if (f.length < 20 || b.getInt(0) != 0x46546C67) throw new IOException("Ce fichier n’est pas un .glb");
        int jl = b.getInt(12); String s = new String(f, 20, jl, "UTF-8"); int o = 20 + jl; ByteBuffer bin = ByteBuffer.allocate(0);
        if (o + 8 <= f.length) { int bl = b.getInt(o); bin = ByteBuffer.wrap(f, o + 8, Math.min(bl, f.length - o - 8)).slice().order(ByteOrder.LITTLE_ENDIAN); }
        try { JSONObject js = new JSONObject(s); JSONArray req = js.optJSONArray("extensionsRequired"); if (req != null) for (int i = 0; i < req.length(); i++) { String e = req.getString(i); if (e.contains("draco") || e.contains("meshopt") || e.contains("quantization")) throw new IOException("Modèle compressé (" + e + ") : choisis la version GLB simple"); }
            return new Glb(bin, js, img).run(quarterTurns); } catch (JSONException e) { throw new IOException("Fichier .glb illisible"); }
    }
    private Mesh run(int turns) throws JSONException, IOException {
        nodes = arr("nodes"); meshes = arr("meshes"); accessors = arr("accessors"); views = arr("bufferViews"); materials = arr("materials"); int nm = materials.length() + 1; area = new double[nm]; mats = new float[nm][]; for (int i = 0; i < nm; i++) mats[i] = material(i);
        JSONArray sc = arr("scenes"); float[] id = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
        if (sc.length() > 0) { JSONArray r = sc.getJSONObject(Math.min(sc.length() - 1, js.optInt("scene", 0))).optJSONArray("nodes"); if (r != null) for (int i = 0; i < r.length(); i++) node(r.getInt(i), id, 0); }
        if (nt == 0) throw new IOException("Aucune surface trouvée dans ce modèle");
        frame(turns); return pack();
    }
    private JSONArray arr(String k) { JSONArray a = js.optJSONArray(k); return a == null ? new JSONArray() : a; }

    private float[] material(int i) throws JSONException {
        float[] m = {.6f, .6f, .6f, 1, 0, .6f, 0, 0}; if (i >= materials.length()) return m; JSONObject o = materials.getJSONObject(i), p = o.optJSONObject("pbrMetallicRoughness"); JSONObject sg = o.optJSONObject("extensions"); sg = sg == null ? null : sg.optJSONObject("KHR_materials_pbrSpecularGlossiness");
        m[4] = 1; m[5] = 1; m[0] = m[1] = m[2] = 1; if (p != null) { JSONArray c = p.optJSONArray("baseColorFactor"); if (c != null) for (int k = 0; k < 4; k++) m[k] = (float) c.getDouble(k); m[4] = (float) p.optDouble("metallicFactor", 1); m[5] = (float) p.optDouble("roughnessFactor", 1); }
        if (sg != null) { JSONArray c = sg.optJSONArray("diffuseFactor"); if (c != null) for (int k = 0; k < 4; k++) m[k] = (float) c.getDouble(k); m[4] = 0; m[5] = 1 - (float) sg.optDouble("glossinessFactor", 1); }
        JSONArray e = o.optJSONArray("emissiveFactor"); if (e != null) m[6] = (float) (e.getDouble(0) + e.getDouble(1) + e.getDouble(2)) / 3; String n = o.optString("name").toLowerCase();
        boolean blend = "BLEND".equals(o.optString("alphaMode")); if (blend && m[3] < .97f || n.contains("glass") || n.contains("window") || n.contains("vitre") || n.contains("windshield")) m[7] = 1; return m;
    }
    private int[] texture(int matIndex) throws JSONException {
        if (matIndex < 0 || matIndex >= materials.length()) return null; JSONObject o = materials.getJSONObject(matIndex), p = o.optJSONObject("pbrMetallicRoughness"), t = p == null ? null : p.optJSONObject("baseColorTexture");
        if (t == null) { JSONObject x = o.optJSONObject("extensions"); x = x == null ? null : x.optJSONObject("KHR_materials_pbrSpecularGlossiness"); t = x == null ? null : x.optJSONObject("diffuseTexture"); } if (t == null) return null;
        int im = arr("textures").getJSONObject(t.getInt("index")).optInt("source", -1); if (im < 0) return null; if (texCache.containsKey(im)) return texCache.get(im); int[] px = null;
        try { int v = arr("images").getJSONObject(im).optInt("bufferView", -1); if (v >= 0 && img != null) { JSONObject bv = views.getJSONObject(v); int off = bv.optInt("byteOffset", 0), len = bv.getInt("byteLength"); px = img.decode(bin.array(), bin.arrayOffset() + off, len); } } catch (RuntimeException ex) { px = null; }
        texCache.put(im, px); return px;
    }
    private void node(int i, float[] parent, int depth) throws JSONException, IOException {
        if (depth > 64) return; JSONObject n = nodes.getJSONObject(i); float[] l = new float[16]; JSONArray m = n.optJSONArray("matrix");
        if (m != null) for (int k = 0; k < 16; k++) l[k] = (float) m.getDouble(k); else { float[] t = vec(n, "translation", 0, 0, 0, 0), q = vec(n, "rotation", 0, 0, 0, 1), s = vec(n, "scale", 1, 1, 1, 0); float x = q[0], y = q[1], z = q[2], w = q[3];
            l[0] = (1 - 2 * (y * y + z * z)) * s[0]; l[1] = 2 * (x * y + z * w) * s[0]; l[2] = 2 * (x * z - y * w) * s[0]; l[4] = 2 * (x * y - z * w) * s[1]; l[5] = (1 - 2 * (x * x + z * z)) * s[1]; l[6] = 2 * (y * z + x * w) * s[1]; l[8] = 2 * (x * z + y * w) * s[2]; l[9] = 2 * (y * z - x * w) * s[2]; l[10] = (1 - 2 * (x * x + y * y)) * s[2]; l[12] = t[0]; l[13] = t[1]; l[14] = t[2]; l[15] = 1; }
        float[] w = new float[16]; Scene.mul(w, parent, l); int me = n.optInt("mesh", -1); if (me >= 0) { JSONArray pr = meshes.getJSONObject(me).getJSONArray("primitives"); for (int k = 0; k < pr.length(); k++) prim(pr.getJSONObject(k), w); }
        JSONArray c = n.optJSONArray("children"); if (c != null) for (int k = 0; k < c.length(); k++) node(c.getInt(k), w, depth + 1);
    }
    private static float[] vec(JSONObject o, String k, float a, float b, float c, float d) throws JSONException { float[] r = {a, b, c, d}; JSONArray v = o.optJSONArray(k); if (v != null) for (int i = 0; i < v.length() && i < 4; i++) r[i] = (float) v.getDouble(i); return r; }
    private static final int[] SIZE = {1, 1, 2, 2, 4, 4, 4};
    private float[] floats(int acc, int comps) throws JSONException { // composantes normalisées si entières
        JSONObject a = accessors.getJSONObject(acc); int n = a.getInt("count"), ty = a.getInt("componentType"), sz = SIZE[ty - 5120], bv = a.optInt("bufferView", -1); float[] o = new float[n * comps]; if (bv < 0) return o; JSONObject v = views.getJSONObject(bv); int base = v.optInt("byteOffset", 0) + a.optInt("byteOffset", 0), st = v.optInt("byteStride", 0); if (st == 0) st = sz * comps;
        for (int i = 0; i < n; i++) for (int k = 0; k < comps; k++) { int p = base + i * st + k * sz; o[i * comps + k] = ty == 5126 ? bin.getFloat(p) : ty == 5121 ? (bin.get(p) & 255) / 255f : ty == 5123 ? (bin.getShort(p) & 65535) / 65535f : ty == 5120 ? bin.get(p) / 127f : bin.getShort(p) / 32767f; } return o;
    }
    private void prim(JSONObject p, float[] m) throws JSONException, IOException {
        if (p.optInt("mode", 4) != 4) return; JSONObject at = p.getJSONObject("attributes"); if (!at.has("POSITION")) return; float[] P = floats(at.getInt("POSITION"), 3), N = at.has("NORMAL") ? floats(at.getInt("NORMAL"), 3) : null; int n = P.length / 3, mi = p.optInt("material", -1); int[] tex = texture(mi); if (mi < 0) mi = materials.length();
        float[] uv = tex != null && at.has("TEXCOORD_0") ? floats(at.getInt("TEXCOORD_0"), 2) : null; int[] I;
        if (p.has("indices")) { JSONObject a = accessors.getJSONObject(p.getInt("indices")); int cnt = a.getInt("count"), ty = a.getInt("componentType"); JSONObject v = views.getJSONObject(a.getInt("bufferView")); int b = v.optInt("byteOffset", 0) + a.optInt("byteOffset", 0); I = new int[cnt - cnt % 3]; for (int i = 0; i < I.length; i++) I[i] = ty == 5125 ? bin.getInt(b + i * 4) : ty == 5123 ? bin.getShort(b + i * 2) & 65535 : bin.get(b + i) & 255; }
        else { I = new int[n - n % 3]; for (int i = 0; i < I.length; i++) I[i] = i; }
        boolean flip = m[0] * (m[5] * m[10] - m[6] * m[9]) - m[4] * (m[1] * m[10] - m[2] * m[9]) + m[8] * (m[1] * m[6] - m[2] * m[5]) < 0;
        while ((nv + n) * 3 > pos.length) { pos = Arrays.copyOf(pos, pos.length * 2); nor = Arrays.copyOf(nor, nor.length * 2); col = Arrays.copyOf(col, col.length * 2); mat = Arrays.copyOf(mat, mat.length * 2); } while (nt * 3 + I.length > tri.length) tri = Arrays.copyOf(tri, tri.length * 2);
        float[] mm = mats[mi];
        for (int i = 0; i < n; i++) { // glTF : Y vers le haut → ici Z vers le haut
            float x = P[i * 3], y = P[i * 3 + 1], z = P[i * 3 + 2]; int q = (nv + i) * 3; pos[q] = m[2] * x + m[6] * y + m[10] * z + m[14]; pos[q + 1] = m[0] * x + m[4] * y + m[8] * z + m[12]; pos[q + 2] = m[1] * x + m[5] * y + m[9] * z + m[13];
            if (N != null) { x = N[i * 3]; y = N[i * 3 + 1]; z = N[i * 3 + 2]; nor[q] = m[2] * x + m[6] * y + m[10] * z; nor[q + 1] = m[0] * x + m[4] * y + m[8] * z; nor[q + 2] = m[1] * x + m[5] * y + m[9] * z; }
            float r = mm[0], g = mm[1], b = mm[2]; if (uv != null) { float tu = uv[i * 2] - (float) Math.floor(uv[i * 2]), tv = uv[i * 2 + 1] - (float) Math.floor(uv[i * 2 + 1]); int c = tex[2 + Math.min(tex[1] - 1, (int) (tv * tex[1])) * tex[0] + Math.min(tex[0] - 1, (int) (tu * tex[0]))]; r *= Light.lin(c, 16); g *= Light.lin(c, 8); b *= Light.lin(c, 0); }
            col[nv + i] = enc(r) << 16 | enc(g) << 8 | enc(b); mat[nv + i] = mi;
        }
        for (int i = 0; i + 2 < I.length; i += 3) { int a = nv + I[i], b = nv + I[flip ? i + 2 : i + 1], c = nv + I[flip ? i + 1 : i + 2]; tri[nt * 3] = a; tri[nt * 3 + 1] = b; tri[nt * 3 + 2] = c; nt++; float[] f = cross(pos, a, b, c); area[mi] += Math.sqrt(f[0] * f[0] + f[1] * f[1] + f[2] * f[2]); if (N == null) for (int k : new int[]{a, b, c}) for (int d = 0; d < 3; d++) nor[k * 3 + d] += f[d]; }
        nv += n;
    }
    private static int enc(float v) { return Math.max(0, Math.min(255, Math.round((float) Math.sqrt(Math.max(0, v)) * 255))); } // le shader remet au carré
    private static float[] cross(float[] p, int a, int b, int c) { a *= 3; b *= 3; c *= 3; float x = p[b] - p[a], y = p[b + 1] - p[a + 1], z = p[b + 2] - p[a + 2], u = p[c] - p[a], v = p[c + 1] - p[a + 1], w = p[c + 2] - p[a + 2]; return new float[]{y * w - z * v, z * u - x * w, x * v - y * u}; }

    /** Oriente la longueur sur X, met à 4,04 m, pose au sol. */
    private void frame(int turns) {
        boolean[] used = new boolean[nv]; for (int i = 0; i < nt * 3; i++) used[tri[i]] = true; float[] lo = {1e30f, 1e30f, 1e30f}, hi = {-1e30f, -1e30f, -1e30f}; for (int i = 0; i < nv; i++) if (used[i]) for (int k = 0; k < 3; k++) { lo[k] = Math.min(lo[k], pos[i * 3 + k]); hi[k] = Math.max(hi[k], pos[i * 3 + k]); }
        int q = (turns + (hi[1] - lo[1] > hi[0] - lo[0] ? 1 : 0)) & 3; float len = Math.max(hi[0] - lo[0], hi[1] - lo[1]), s = 4.04f / Math.max(len, 1e-9f), mx = (lo[0] + hi[0]) / 2, my = (lo[1] + hi[1]) / 2;
        for (int i = 0; i < nv; i++) { int p = i * 3; float x = (pos[p] - mx) * s, y = (pos[p + 1] - my) * s, a = nor[p], b = nor[p + 1], c = nor[p + 2], n = (float) Math.sqrt(a * a + b * b + c * c); if (n < 1e-12f) { n = 1; c = 1; } pos[p + 2] = (pos[p + 2] - lo[2]) * s; for (int k = 0; k < q; k++) { float t = x; x = -y; y = t; t = a; a = -b; b = t; } pos[p] = x; pos[p + 1] = y; nor[p] = a / n; nor[p + 1] = b / n; nor[p + 2] = c / n; }
    }
    /**
     * Fusionne les sommets plus proches qu'un pixel. Les positions sont mises en commun par petite case, sans regarder la matière :
     * les surfaces restent jointives. Normales et matières gardent, elles, des sommets distincts.
     */
    private int[] cluster(float cell, int[] rep, int[] at) {
        Table h = new Table(nv), g = new Table(nv); for (int i = 0; i < nv; i++) { int p = i * 3; long x = Math.round(pos[p] / cell) + 4096, y = Math.round(pos[p + 1] / cell) + 4096, z = Math.round(pos[p + 2] / cell) + 4096; int nx = Math.round(nor[p] * 1.5f) + 2, ny = Math.round(nor[p + 1] * 1.5f) + 2, nz = Math.round(nor[p + 2] * 1.5f) + 2; long c = (x << 13 | y) << 13 | z, key = ((c << 7 | (nx * 25 + ny * 5 + nz)) << 10) | (mat[i] & 1023);
            at[i] = g.first(c, i); rep[i] = h.first(key, i); }
        int n = 0; int[] out = new int[nt * 3]; for (int t = 0; t < nt; t++) { int a = tri[t * 3], b = tri[t * 3 + 1], c = tri[t * 3 + 2]; if (at[a] != at[b] && at[b] != at[c] && at[a] != at[c]) { out[n++] = rep[a]; out[n++] = rep[b]; out[n++] = rep[c]; } } return Arrays.copyOf(out, n);
    }
    /** Table longue → entier sans objets : un gros modèle tient dans la mémoire d'un petit autoradio. */
    private static final class Table {
        final long[] k; final int[] v; final int mask;
        Table(int n) { int s = Integer.highestOneBit(Math.max(16, n)) * 4; k = new long[s]; v = new int[s]; mask = s - 1; Arrays.fill(v, -1); }
        int first(long key, int i) { long m = key * 0x9E3779B97F4A7C15L; int p = (int) (m >>> 32) & mask; while (v[p] >= 0) { if (k[p] == key) return v[p]; p = (p + 1) & mask; } k[p] = key; v[p] = i; return i; }
    }
    private void average(int[] at) { // position moyenne de chaque case, puis partagée
        float[] s = new float[nv * 3]; int[] c = new int[nv]; for (int i = 0; i < nv; i++) { int a = at[i]; c[a]++; for (int k = 0; k < 3; k++) s[a * 3 + k] += pos[i * 3 + k]; } for (int i = 0; i < nv; i++) { int a = at[i]; for (int k = 0; k < 3; k++) pos[i * 3 + k] = s[a * 3 + k] / c[a]; }
    }
    private int paintMaterial() throws JSONException {
        String[] key = {"carpaint", "car_paint", "paint", "body", "carros", "peinture", "exterior", "coque"}; for (String k : key) { int best = -1; for (int i = 0; i < materials.length(); i++) if (mats[i][7] == 0 && materials.getJSONObject(i).optString("name").toLowerCase().contains(k) && area[i] > 0 && (best < 0 || area[i] > area[best])) best = i; if (best >= 0) return best; }
        int best = -1; for (int i = 0; i < materials.length(); i++) { float[] m = mats[i]; float lum = (m[0] + m[1] + m[2]) / 3; if (m[7] == 0 && lum > .06f && (best < 0 || area[i] > area[best])) best = i; } return best;
    }
    private static final int GX = 84, GY = 40, GZ = 36; private static final float VX = .055f; private float[] occ;
    private float occ(float x, float y, float z) { int i = (int) (x / VX + GX / 2f), j = (int) (y / VX + GY / 2f), k = (int) (z / VX + 1); return i < 0 || j < 0 || k < 0 || i >= GX || j >= GY || k >= GZ ? 0 : occ[(k * GY + j) * GX + i]; }
    private Mesh pack() throws JSONException {
        int[] rep = new int[nv], at = new int[nv], T; for (float cell = .0025f; ; cell *= 1.25f) { T = cluster(cell, rep, at); if (T.length / 3 <= MAX_TRIS || cell > .05f) break; } average(at);
        // ombres : volume grossier rempli par les triangles, puis flou
        occ = new float[GX * GY * GZ]; for (int t = 0; t < T.length; t += 3) { if (mats[mat[T[t]]][7] > 0) continue; int a = T[t] * 3, b = T[t + 1] * 3, c = T[t + 2] * 3; int st = 1 + (int) (Math.max(Math.abs(pos[a] - pos[b]) + Math.abs(pos[a + 1] - pos[b + 1]) + Math.abs(pos[a + 2] - pos[b + 2]), Math.abs(pos[a] - pos[c]) + Math.abs(pos[a + 1] - pos[c + 1]) + Math.abs(pos[a + 2] - pos[c + 2])) / (VX * .7f)); st = Math.min(st, 60); for (int i = 0; i <= st; i++) for (int j = 0; i + j <= st; j++) { float u = i / (float) st, v = j / (float) st, w = 1 - u - v; int x = (int) ((pos[a] * w + pos[b] * u + pos[c] * v) / VX + GX / 2f), y = (int) ((pos[a + 1] * w + pos[b + 1] * u + pos[c + 1] * v) / VX + GY / 2f), z = (int) ((pos[a + 2] * w + pos[b + 2] * u + pos[c + 2] * v) / VX + 1); if (x >= 0 && y >= 0 && z >= 0 && x < GX && y < GY && z < GZ) occ[(z * GY + y) * GX + x] = 1; } }
        Mesh m = new Mesh(); m.scale = 2.2f; m.rect[0] = -3.2f; m.rect[1] = -2.1f; m.rect[2] = 3.2f; m.rect[3] = 2.1f; m.sw = 192; m.sh = 128; m.shadow = floor(m);
        for (int pass = 0; pass < 2; pass++) occ = blur(occ); int paint = paintMaterial(); int[] map = new int[nv]; Arrays.fill(map, -1); int n = 0; for (int i : T) if (map[i] < 0) map[i] = n++; byte[] V = new byte[n * Mesh.STRIDE]; ByteBuffer vb = ByteBuffer.wrap(V).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < nv; i++) { int d = map[i]; if (d < 0) continue; int p = i * 3, q = d * Mesh.STRIDE; float x = pos[p], y = pos[p + 1], z = pos[p + 2], a = nor[p], b = nor[p + 1], c = nor[p + 2]; for (int k = 0; k < 3; k++) vb.putShort(q + k * 2, (short) Math.max(-32767, Math.min(32767, Math.round(pos[p + k] / m.scale * 32767)))); vb.put(q + 8, (byte) Math.round(a * 127)); vb.put(q + 9, (byte) Math.round(b * 127)); vb.put(q + 10, (byte) Math.round(c * 127));
            float o = occ(x + a * .10f, y + b * .10f, z + c * .10f) * .8f + occ(x + a * .24f, y + b * .24f, z + c * .24f) * .8f + occ(x + a * .5f, y + b * .5f, z + c * .5f) * .5f; float low = Math.max(0, 1 - z / .5f) * (c < .3f ? .35f : 0); float ao = Math.max(.06f, Math.min(1, 1.08f - o - low)); vb.put(q + 11, (byte) Math.round((ao * 2 - 1) * 127));
            float[] mm = mats[mat[i]]; int co = col[i]; vb.put(q + 12, (byte) (co >> 16)); vb.put(q + 13, (byte) (co >> 8)); vb.put(q + 14, (byte) co); vb.put(q + 15, (byte) (mat[i] == paint ? 255 : 0)); float gl = 1 - mm[5]; boolean g = mm[7] > 0; float f0 = g ? .07f : mat[i] == paint ? .05f : mm[4] > .5f ? .12f + .30f * gl : .015f + .045f * gl; vb.put(q + 16, (byte) Math.round(f0 * 255)); vb.put(q + 17, (byte) Math.round((g || mat[i] == paint ? 1 : Math.max(.1f, gl)) * 255)); vb.put(q + 18, (byte) (mm[6] > .15f && x > 0 ? 200 : 0)); vb.put(q + 19, (byte) (mm[6] > .15f && x < 0 ? 200 : 0)); }
        m.vert = V; m.nv = n; int[] I = new int[T.length]; int w = 0; for (int s = 0; s < 2; s++) { for (int t = 0; t < T.length; t += 3) if ((mats[mat[T[t]]][7] > 0) == (s == 1)) for (int k = 0; k < 3; k++) I[w++] = map[T[t + k]]; if (s == 0) m.opaque = w; } m.idx = I; return m;
    }
    private float[] blur(float[] a) { float[] b = a; int[] st = {1, GX, GX * GY}, nn = {GX, GY, GZ}; for (int d = 0; d < 3; d++) { float[] o = new float[b.length]; for (int i = 0; i < b.length; i++) { int c = (i / st[d]) % nn[d]; o[i] = (b[i] * 2 + (c > 0 ? b[i - st[d]] : 0) + (c < nn[d] - 1 ? b[i + st[d]] : 0)) / 4; } b = o; } return b; }
    private byte[] floor(Mesh m) {
        int W = m.sw, H = m.sh; float[] a = new float[W * H], n = new float[W * H]; for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) { float x = m.rect[0] + (i + .5f) / W * (m.rect[2] - m.rect[0]), y = m.rect[1] + (j + .5f) / H * (m.rect[3] - m.rect[1]); float s = 0, c = 0; for (int k = 0; k < GZ; k++) { float z = (k - .5f) * VX; if (occ(x, y, Math.max(0, z)) > 0) { s = Math.max(s, (float) Math.exp(-z / .9f)); if (z < .1f) c = 1; } } a[j * W + i] = s; n[j * W + i] = c; }
        a = soft(a, W, H, 9); n = soft(n, W, H, 2); byte[] o = new byte[W * H]; for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) { float e = Math.min(1, Math.min(Math.min(i, W - 1 - i) / 14f, Math.min(j, H - 1 - j) / 14f)); o[j * W + i] = (byte) Math.round(255 * Math.min(1, Math.min(1, a[j * W + i] * 1.15f) * .92f + n[j * W + i] * .3f) * e); } return o;
    }
    private static float[] soft(float[] a, int W, int H, int r) { for (int p = 0; p < 3; p++) { float[] b = new float[a.length]; for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) { float s = 0; int c = 0; for (int k = -r; k <= r; k++) if (i + k >= 0 && i + k < W) { s += a[j * W + i + k]; c++; } b[j * W + i] = s / c; } float[] d = new float[a.length]; for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) { float s = 0; int c = 0; for (int k = -r; k <= r; k++) if (j + k >= 0 && j + k < H) { s += b[(j + k) * W + i]; c++; } d[j * W + i] = s / c; } a = d; } return a; }
}
