package com.habitacle.launcher;

import java.io.DataInputStream; import java.io.DataOutputStream; import java.io.IOException;
import java.nio.ByteBuffer; import java.nio.ByteOrder;
import java.util.ArrayList; import java.util.Arrays; import java.util.List;

/**
 * Maillage compact : 20 octets par sommet (position 16 bits, normale + ombre, couleur + opacité, matière).
 * L'Aveo arrive déjà rangée par car/ranger.py ; un modèle importé l'est ici, avant de rejoindre la carte graphique.
 */
public final class Mesh {
    public static final int STRIDE = 20;
    /** sortes de surfaces : vues d'un seul côté, des deux, vitres, plaques, version grossière pour le reflet ; chacune est triée par pièce mobile */
    public static final int SOLID = 0, BOTH = 1, GLASS = 2, PLATE = 3, MIRROR = 4, KINDS = 5, PARTS = 7;
    public float scale; public final float[] rect = new float[4]; public int sw, sh; public byte[] shadow; /** modèle importé : ni portes, ni phares connus */ public boolean custom;
    public final List<Chunk> chunks = new ArrayList<Chunk>();
    // forme de l'import, avant rangement
    public byte[] vert; public int nv; public int[] idx; public int opaque; // idx[0..opaque) opaque, le reste vitré

    /** Portion adressable en indices 16 bits, lisible par tous les GPU. Les surfaces de la sorte k et de la pièce p vont de cut[k * PARTS + p] à la coupure suivante. */
    public static final class Chunk { public ByteBuffer v, i; public final int[] cut = new int[KINDS * PARTS + 1]; }

    static Mesh read(DataInputStream in) throws IOException {
        ByteBuffer b = take(in, 12); int magic = b.getInt(), version = b.getInt(), n = b.getInt(); if (magic != 0x4D524143 || version < 1 || version > 2) throw new IOException("format"); Mesh m = new Mesh();
        if (version == 2) { m.place(take(in, 28)); for (int k = 0; k < n; k++) m.chunks.add(chunk(in)); m.shadow = take(in, m.sw * m.sh).array(); return m; }
        b = take(in, 8); m.nv = n; m.opaque = b.getInt(); int g = b.getInt(); m.place(take(in, 28)); m.vert = take(in, n * STRIDE).array(); m.idx = new int[m.opaque + g]; take(in, m.idx.length * 4).asIntBuffer().get(m.idx); m.shadow = take(in, m.sw * m.sh).array(); m.sort(); return m;
    }
    private static ByteBuffer take(DataInputStream in, int n) throws IOException { byte[] b = new byte[n]; in.readFully(b); return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); }
    private static ByteBuffer direct(byte[] b) { ByteBuffer d = ByteBuffer.allocateDirect(b.length).order(ByteOrder.nativeOrder()); d.put(b); d.position(0); return d; }
    private static Chunk chunk(DataInputStream in) throws IOException { Chunk c = new Chunk(); ByteBuffer h = take(in, 8 + c.cut.length * 4); int v = h.getInt(), i = h.getInt(); h.asIntBuffer().get(c.cut); c.v = direct(take(in, v * STRIDE).array()); c.i = direct(take(in, i * 2).array()); return c; }
    private void place(ByteBuffer b) { scale = b.getFloat(); for (int i = 0; i < 4; i++) rect[i] = b.getFloat(); sw = b.getInt(); sh = b.getInt(); }
    void write(DataOutputStream o) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN); b.putInt(0x4D524143).putInt(1).putInt(nv).putInt(opaque).putInt(idx.length - opaque).putFloat(scale); for (float r : rect) b.putFloat(r); b.putInt(sw).putInt(sh);
        o.write(b.array()); o.write(vert); ByteBuffer i = ByteBuffer.allocate(idx.length * 4).order(ByteOrder.LITTLE_ENDIAN); i.asIntBuffer().put(idx); o.write(i.array()); o.write(shadow);
    }
    /** Range un modèle importé. Ses surfaces peuvent se voir des deux côtés : rien ne dit comment elles ont été dessinées. */
    void sort() { custom = true; int[] map = new int[nv]; cut(0, opaque, BOTH, map); cut(opaque, idx.length, GLASS, map); vert = null; idx = null; }
    private void cut(int from, int to, int kind, int[] map) {
        int p = from;
        while (p < to) {
            Arrays.fill(map, -1); int n = 0, s = p; int[] order = new int[65535];
            while (p < to && n <= 65535 - 3) { for (int k = 0; k < 3; k++) { int v = idx[p + k]; if (map[v] < 0) { map[v] = n; order[n++] = v; } } p += 3; }
            Chunk c = new Chunk(); Arrays.fill(c.cut, kind * PARTS + 1, c.cut.length, p - s); byte[] v = new byte[n * STRIDE], i = new byte[(p - s) * 2];
            for (int k = 0; k < n; k++) { int q = k * STRIDE; System.arraycopy(vert, order[k] * STRIDE, v, q, STRIDE); v[q + 6] = v[q + 7] = 0; v[q + 15] = (byte) (kind != GLASS ? 255 : (v[q + 12] & 255) > 127 ? 20 : 222); } // opacité : verre de phare ou vitre
            c.v = direct(v); c.i = direct(i); for (int k = s; k < p; k++) c.i.putShort((short) map[idx[k]]); c.i.position(0); chunks.add(c);
        }
    }
}
