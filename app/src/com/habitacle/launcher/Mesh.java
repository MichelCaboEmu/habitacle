package com.habitacle.launcher;

import java.io.DataInputStream; import java.io.DataOutputStream; import java.io.IOException;
import java.nio.ByteBuffer; import java.nio.ByteOrder;
import java.util.ArrayList; import java.util.Arrays; import java.util.List;

/** Maillage compact : 20 octets par sommet (position 16 bits, normale + ombre, couleur, matière). */
public final class Mesh {
    public static final int STRIDE = 20;
    public byte[] vert; public int nv; public int[] idx; public int opaque; // idx[0..opaque) opaque, le reste vitré
    public float scale; public final float[] rect = new float[4]; public int sw, sh; public byte[] shadow;

    /** Portion adressable en indices 16 bits, lisible par tous les GPU. */
    public static final class Chunk { public ByteBuffer v, i; public int count; public boolean glass; }

    static Mesh read(DataInputStream in) throws IOException {
        byte[] h = new byte[48]; in.readFully(h); ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt() != 0x4D524143 || b.getInt() != 1) throw new IOException("format");
        Mesh m = new Mesh(); m.nv = b.getInt(); m.opaque = b.getInt(); int g = b.getInt(); m.scale = b.getFloat(); for (int i = 0; i < 4; i++) m.rect[i] = b.getFloat(); m.sw = b.getInt(); m.sh = b.getInt();
        m.vert = new byte[m.nv * STRIDE]; in.readFully(m.vert); byte[] ib = new byte[(m.opaque + g) * 4]; in.readFully(ib);
        m.idx = new int[m.opaque + g]; ByteBuffer.wrap(ib).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(m.idx);
        m.shadow = new byte[m.sw * m.sh]; in.readFully(m.shadow); return m;
    }
    void write(DataOutputStream o) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN); b.putInt(0x4D524143).putInt(1).putInt(nv).putInt(opaque).putInt(idx.length - opaque).putFloat(scale); for (float r : rect) b.putFloat(r); b.putInt(sw).putInt(sh);
        o.write(b.array()); o.write(vert); ByteBuffer i = ByteBuffer.allocate(idx.length * 4).order(ByteOrder.LITTLE_ENDIAN); i.asIntBuffer().put(idx); o.write(i.array()); o.write(shadow);
    }
    List<Chunk> chunks() {
        List<Chunk> out = new ArrayList<Chunk>(); int[] map = new int[nv]; cut(0, opaque, false, map, out); cut(opaque, idx.length, true, map, out); return out;
    }
    private void cut(int from, int to, boolean glass, int[] map, List<Chunk> out) {
        int p = from;
        while (p < to) {
            Arrays.fill(map, -1); int n = 0, s = p; int[] order = new int[65535];
            while (p < to && n <= 65535 - 3) { for (int k = 0; k < 3; k++) { int v = idx[p + k]; if (map[v] < 0) { map[v] = n; order[n++] = v; } } p += 3; }
            Chunk c = new Chunk(); c.glass = glass; c.count = p - s;
            c.v = ByteBuffer.allocateDirect(n * STRIDE).order(ByteOrder.nativeOrder()); for (int k = 0; k < n; k++) c.v.put(vert, order[k] * STRIDE, STRIDE); c.v.position(0);
            c.i = ByteBuffer.allocateDirect(c.count * 2).order(ByteOrder.nativeOrder()); for (int k = s; k < p; k++) c.i.putShort((short) map[idx[k]]); c.i.position(0);
            out.add(c);
        }
    }
}
