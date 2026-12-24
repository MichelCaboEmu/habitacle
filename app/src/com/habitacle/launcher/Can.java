package com.habitacle.launcher;

import java.util.ArrayList; import java.util.LinkedHashMap; import java.util.List; import java.util.Map;

/**
 * Ce que la voiture raconte à l'autoradio : portes, coffre, marche arrière, vitesse, régime, température, clignotants.
 * Chaque boîtier CAN a son propre code. Celui des Chevrolet (Raise, réglage « GM ») est connu ; pour un autre, on l'apprend en ouvrant chaque porte une fois.
 * Un message = un nom et des octets. L'apprentissage cherche le bit qui bouge à l'ouverture et revient à la fermeture.
 */
public final class Can {
    // numéros des pièces : 0, puis ceux de Scene (AVG … CAPOT) ; UNE = « une porte », quand le boîtier ne dit pas laquelle
    public static final int RECUL = 0, UNE = 7, N = 8;
    public static final String[] NAMES = {"Marche arrière", "Porte conducteur", "Porte passager", "Porte arrière gauche", "Porte arrière droite", "Coffre", "Capot", "Une porte"};
    /** les quatre portes, dont celle qu'on ne sait pas nommer ; ce qui s'ouvre en hauteur */
    static final int DOORS = 1 << Scene.AVG | 1 << Scene.AVD | 1 << Scene.ARG | 1 << Scene.ARD | 1 << UNE, LIDS = 1 << Scene.HAYON | 1 << Scene.CAPOT;
    static final int[] ORDER = {Scene.AVG, Scene.AVD, Scene.ARG, Scene.ARD, Scene.HAYON, Scene.CAPOT, RECUL};
    private static final String DIRECT = "annonce"; private static final int KEYS = 160, BYTES = 64; // au-delà, un appareil bavard remplirait la mémoire

    /** Tous les exemplaires d'un même message. */
    static final class Msg {
        final String key; byte[] now; int count; long at; Msg(String k) { key = k; }
        // apprentissage : valeur au repos (ou première valeur reçue), bits qui bougent tout seuls, bits partis, bits partis puis revenus, et quand
        byte[] rest, first; final byte[] noise = new byte[BYTES], away = new byte[BYTES], back = new byte[BYTES]; long[] left; byte[] trips; long firstAt;
        void arm() { rest = now; first = null; java.util.Arrays.fill(away, (byte) 0); java.util.Arrays.fill(back, (byte) 0); if (trips != null) java.util.Arrays.fill(trips, (byte) 0); }
    }
    /** Un bit d'un message, et sa valeur quand la pièce est ouverte. */
    static final class Bit {
        final String key; final int at; final boolean on; Bit(String k, int a, boolean o) { key = k; at = a; on = o; }
        boolean same(Bit o) { return at == o.at && key.equals(o.key); }
    }
    /** boîtier Raise des Chevrolet : portes et coffre, tels que l'appli d'origine les lit. Le capot n'est pas transmis. */
    private static final Bit[] GM = new Bit[N]; static { int[] p = {Scene.AVD, Scene.AVG, Scene.ARD, Scene.ARG, Scene.HAYON}; for (int i = 0; i < p.length; i++) GM[p[i]] = new Bit("#2E 24", i, true); }
    static boolean bit(byte[] d, int b) { return b >> 3 < d.length && (d[b >> 3] >> (7 - (b & 7)) & 1) == 1; }

    final Map<String, Msg> msgs = new LinkedHashMap<String, Msg>(); private final Bit[] map = new Bit[N]; private int bits, told; private long reverseAt;
    /** nombre de messages reçus depuis le début de l'écoute ; dont trames brutes du boîtier */
    public int total, frames;
    /** le boîtier est celui des Chevrolet : inutile d'apprendre. Un signal appris garde la priorité. */
    public boolean gm;
    /** pour le relevé : l'autoradio, et ses derniers réveils */
    public String[] info = {}, log = {};

    // ---------- état ----------
    /** un bit par pièce ouverte ; le bit 0 est la marche arrière */
    public int state() { return bits | told; }
    private Bit of(int p) { return map[p] != null || !gm ? map[p] : GM[p]; }
    public boolean knows(int piece) { return of(piece) != null; }
    /** le message qui porte cette pièce est-il déjà arrivé ? */
    public boolean heard(int piece) { Bit b = of(piece); return b != null && msgs.containsKey(b.key) || piece == RECUL && reverseAt > 0; }
    /** nombre de signaux appris */
    public int known() { int n = 0; for (Bit b : map) if (b != null) n++; return n; }
    /** vrai si des signaux viennent des trames brutes : il faut alors les demander à l'autoradio */
    public boolean needsFrames() { for (int p = 0; p < N; p++) { Bit b = of(p); if (b != null && b.key.startsWith("#")) return true; } return false; }
    public void forget() { for (int i = 0; i < N; i++) map[i] = null; read(); }
    /** relit l'état dans les derniers messages reçus */
    private void read() { bits = 0; for (int p = 0; p < N; p++) { Bit b = of(p); Msg m = b == null ? null : msgs.get(b.key); if (m != null && bit(m.now, b.at) == b.on) bits |= 1 << p; } }
    /** plus d'écoute : on ne sait plus rien */
    public void silence() { bits = told = lamps = 0; java.util.Arrays.fill(value, Float.NaN); bufs.clear(); }
    /** marche arrière annoncée directement par l'autoradio */
    public void reverse(boolean on, long t) { told = on ? 1 : 0; reverseAt = t; total++; if (on && step == OPEN && piece == RECUL) spoken = true; }
    /** L'annonce de fin manque sur certains autoradios : une manœuvre ne dure pas deux minutes. */
    public boolean expire(long t) { if (told == 0 || t - reverseAt < 120000) return false; told = 0; return true; }

    // ---------- mesures ----------
    /** vitesse en km/h, régime en tr/min, température extérieure en °C */
    public static final int SPEED = 0, RPM = 1, OUT = 2; private final float[] value = {Float.NaN, Float.NaN, Float.NaN}; private final long[] stamp = new long[3], exact = new long[3]; private boolean probe; private int lamps; private long lampsAt; static final int STALE = 5000, BEAT = 400;
    private boolean set(int k, float v, long t) { boolean ch = value[k] != v; value[k] = v; stamp[k] = t; return ch; }
    private boolean measure(int k, float v, long t) { exact[k] = t; return set(k, v, t); }
    /** La même mesure, arrondie, dans une annonce de l'autoradio : elle ne sert que si les trames ne l'apportent pas. Vrai si elle change. */
    boolean announce(int k, int v, long t) { return (exact[k] == 0 || t - exact[k] > STALE) && set(k, v, t); }
    /** Dernière mesure, ou NaN si elle n'est jamais venue. Une vitesse qui ne vient plus n'est plus vraie, sauf à l'arrêt : certains boîtiers ne parlent qu'aux changements. */
    public float value(int k, long t) { return k != OUT && value[k] != 0 && t - stamp[k] > STALE ? Float.NaN : value[k]; }
    /** clignotants allumés à cet instant : 1 à gauche, 2 à droite. Si le boîtier dit seulement « en marche », on bat la mesure à sa place. */
    public int lamps(long t) { return turning(t) && (t - lampsAt) / BEAT % 2 == 0 ? lamps : 0; }
    boolean turning(long t) { return lamps != 0 && t - lampsAt < 60000; }
    /** ms avant que les clignotants s'allument ou s'éteignent */
    int beat(long t) { return BEAT - (int) ((t - lampsAt) % BEAT) + 5; }
    /** le boîtier a-t-il déjà parlé des clignotants ? De quel côté sont-ils mis ? */
    boolean blinks() { return lampsAt > 0; } int side() { return lamps; }
    /** Les mesures du boîtier Raise. */
    private boolean gauges(String key, byte[] d, long t) {
        if (key.equals("#2E 7D") && d.length > 2) { int n = (d[2] & 255) << 8 | d[1] & 255; if (d[0] == 3) return measure(SPEED, n / 100f, t); if (d[0] == 10) return measure(RPM, n / 4f, t); if (d[0] == 1) { int w = d[1] >> 4 & 1 | d[1] >> 2 & 2; if (w == lamps) return false; lamps = w; lampsAt = t; return true; } }
        else if (key.equals("#2E 03") && d.length > 5) { int c = d[5] & 255; if (c > 88) c -= 256; if (c < -45 || c > 65) return false; probe |= c != 0 && c != -1; if (probe) return measure(OUT, c, t); } // rien que des 00 ou des FF : une voiture sans sonde
        return false;
    }

    // ---------- réception ----------
    /** Reçoit un message ; vrai si l'état d'une pièce ou une mesure a changé. */
    public boolean feed(String key, byte[] d, long t) {
        if (d == null || d.length == 0) return false; if (d.length > BYTES) d = java.util.Arrays.copyOf(d, BYTES); total++; Msg m = msgs.get(key); if (m == null) { if (msgs.size() >= KEYS) return false; msgs.put(key, m = new Msg(key)); }
        m.count++; m.at = t; m.now = d.clone(); if (step == REST) { if (m.rest == null) m.rest = m.now; for (int i = 0; i < BYTES; i++) m.noise[i] |= at(d, i) ^ at(m.rest, i); }
        else if (step == OPEN || step == CLOSE) watch(m, t); int was = bits; for (int p = 0; p < N; p++) { Bit b = of(p); if (b != null && b.key.equals(key)) { if (bit(d, b.at) == b.on) bits |= 1 << p; else bits &= ~(1 << p); } } return bits != was | (gm && gauges(key, d, t));
    }
    private static byte at(byte[] d, int i) { return i < d.length ? d[i] : 0; }

    // ---------- trames brutes ----------
    private static final class Buf { byte[] d = new byte[512]; int n; long t; }
    private final Map<String, Buf> bufs = new LinkedHashMap<String, Buf>();
    /** Octets venus tout droit du boîtier : découpe les trois habillages courants (2E…, 5AA5… ou AA55…, FD…) ; sinon le paquet entier sert de message. */
    public boolean raw(String from, byte[] d, int n, long t) {
        n = Math.min(n, d.length); if (n <= 0) return false; frames++; boolean ch = false; Buf b = bufs.get(from); if (b == null) bufs.put(from, b = new Buf()); if (b.n > 0 && t - b.t > 250) { ch = whole(b.d, 0, b.n, b.t); b.n = 0; } if (b.n + n > b.d.length) b.n = 0; if (n > b.d.length) return whole(d, 0, n, t);
        boolean fresh = b.n == 0; System.arraycopy(d, 0, b.d, b.n, n); b.n += n; b.t = t; int i = 0;
        while (i < b.n) { int k = frame(b.d, i, b.n); if (k == 0) break; if (k > 0) { int h = b.d[i] & 255, s = h == 0x2E || h == 0xFD ? 1 : 2, c = i + (h == 0x2E ? 1 : h == 0xFD ? 2 : 3), from2 = h == 0x2E ? i + 3 : i + s + 2; ch |= feed("#" + hex(b.d, i, s) + " " + hex(b.d, c, 1), java.util.Arrays.copyOfRange(b.d, from2, Math.max(from2, i + k - 1)), t); i += k; } else if (i == 0 && fresh) { ch |= whole(b.d, 0, b.n, t); b.n = 0; return ch; } else i++; }
        if (i > 0) { System.arraycopy(b.d, i, b.d, 0, b.n - i); b.n -= i; } return ch;
    }
    private boolean whole(byte[] d, int o, int n, long t) { return feed("#" + hex(d, o, Math.min(2, n)) + " x" + n, java.util.Arrays.copyOfRange(d, o, o + n), t); }
    /** longueur de la trame qui commence en i ; 0 : il en manque la fin ; -1 : ce n'est pas une trame */
    private static int frame(byte[] b, int i, int n) {
        int h = b[i] & 255, left = n - i; if (left < 2) return h == 0x2E || h == 0x5A || h == 0xAA || h == 0xFD ? 0 : -1; int h2 = b[i + 1] & 255, len, lo, hi, s = h == 0xFD ? 1 : 2;
        if (h == 0x2E) { if (left < 3) return 0; len = b[i + 2] & 255; if (len > 60) return -1; if (left < len + 4) return 0; return sums(b, i + 1, i + len + 3) ? len + 4 : -1; }
        if (h == 0xFD) { len = h2; lo = len + 1; hi = len + 4; } else if (h == 0x5A && h2 == 0xA5 || h == 0xAA && h2 == 0x55) { if (left < 3) return 0; len = b[i + 2] & 255; lo = len + 3; hi = len + 5; } else return -1;
        if (len > 60 || len < 1) return -1; for (int k = Math.max(lo, s + 3); k <= hi; k++) { if (left < k) return 0; if (sums(b, i + s, i + k - 1)) return k; } return -1;
    }
    /** l'octet en z est-il une somme de contrôle des octets a…z-1 ? (somme, somme-1, complément ou ou-exclusif) */
    private static boolean sums(byte[] b, int a, int z) { int s = 0, x = 0; for (int i = a; i < z; i++) { s += b[i] & 255; x ^= b[i] & 255; } int c = b[z] & 255; s &= 255; return c == s || c == (s - 1 & 255) || c == (~s & 255) || c == x; }
    static String hex(byte[] d, int o, int n) { StringBuilder s = new StringBuilder(); for (int i = o; i < o + n && i < d.length; i++) s.append(Character.forDigit(d[i] >> 4 & 15, 16)).append(Character.forDigit(d[i] & 15, 16)); return s.toString().toUpperCase(java.util.Locale.ROOT); }

    // ---------- apprentissage ----------
    /** REST : tout est fermé, on repère ce qui bouge tout seul. OPEN : on attend l'ouverture. CLOSE : on attend la fermeture. */
    public static final int IDLE = 0, READY = 1, REST = 2, OPEN = 3, CLOSE = 4, NOTED = 5, DONE = 6; static final long CALM = 5000, SETTLE = 700, HOLD = 450;
    public int step = IDLE, piece; private int turn; private long since, hit, moved; private boolean spoken; private final List<List<Bit>> found = new ArrayList<List<Bit>>();
    /** pièces dont le signal vient d'être vu pendant cet apprentissage */
    public int seen;
    public int position() { return turn + 1; } public static int count() { return ORDER.length; }
    public void prepare() { step = READY; turn = 0; piece = ORDER[0]; seen = 0; found.clear(); for (int i = 0; i < N; i++) found.add(new ArrayList<Bit>()); }
    /** tout est fermé */
    public void begin(long t) { step = REST; since = t; for (Msg m : msgs.values()) { m.arm(); java.util.Arrays.fill(m.noise, (byte) 0); } }
    public void stop() { step = IDLE; }
    public void skip(long t) { if (step >= OPEN && step < DONE) next(t); }
    private void next(long t) { if (++turn >= ORDER.length) { resolve(); step = DONE; } else { piece = ORDER[turn]; arm(t); } }
    private void arm(long t) { step = OPEN; since = t; hit = 0; spoken = false; for (Msg m : msgs.values()) m.arm(); }
    /** Compare le message à sa valeur au repos. Un message encore jamais vu vient d'un boîtier qui ne parle qu'aux changements : sa première valeur est celle de la porte ouverte. */
    private void watch(Msg m, long t) {
        if (m.rest == null && m.first == null) { m.first = m.now; m.firstAt = moved = t; if (hit == 0) hit = t; return; } byte[] r = m.rest != null ? m.rest : m.first; if (m.left == null) { m.left = new long[BYTES * 8]; m.trips = new byte[BYTES * 8]; }
        for (int i = 0; i < BYTES; i++) {
            int d = (at(m.now, i) ^ at(r, i)) & 255, ch = (d ^ m.away[i]) & ~m.noise[i] & 255; if (ch == 0) continue; moved = t; m.away[i] = (byte) d;
            for (int k = 0; k < 8; k++) { int f = 128 >> k; if ((ch & f) == 0) continue; /* quatre départs pour une seule porte : c'est autre chose */ if ((d & f) != 0) { m.left[i * 8 + k] = t; if (++m.trips[i * 8 + k] > 3) m.noise[i] |= f; else if (hit == 0) hit = t; } else if (t - m.left[i * 8 + k] >= HOLD) m.back[i] |= f; }
        }
    }
    /** Fait avancer l'apprentissage ; à appeler plusieurs fois par seconde. Vrai si l'étape a changé. */
    public boolean tick(long t) {
        if (step == REST && t - since > CALM) { for (Msg m : msgs.values()) for (int i = 0; i < BYTES; i++) if (Integer.bitCount(m.noise[i] & 255) > 1) m.noise[i] = -1; arm(t); return true; } // deux bits qui bougent seuls : l'octet est un nombre (régime, tension…)
        if (step == OPEN && (spoken || hit > 0 && t - hit > SETTLE)) { if (!spoken && !held()) { hit = 0; return false; } step = CLOSE; since = t; return true; } // un simple clignotement ne compte pas
        if (step == CLOSE && t - since > HOLD) { List<Bit> c = cycled(); if (spoken ? told == 0 : c.size() > 0 && t - moved > HOLD) { if (spoken && c.isEmpty()) c.add(new Bit(DIRECT, 0, true)); found.get(piece).addAll(c); seen |= 1 << piece; step = NOTED; since = t; return true; } }
        if (step == NOTED && t - since > 900) { next(t); return true; } return false;
    }
    private boolean held() { for (Msg m : msgs.values()) { if (m.rest == null && m.first != null) return true; for (int i = 0; i < BYTES; i++) if ((m.away[i] & ~m.noise[i]) != 0) return true; } return false; }
    /** les bits partis assez longtemps puis revenus : ceux de la pièce qu'on vient d'ouvrir et de refermer */
    private List<Bit> cycled() {
        List<Bit> l = new ArrayList<Bit>(); for (Msg m : msgs.values()) if (m.left != null) for (int b = 0; b < BYTES * 8; b++) if (bit(m.back, b) | bit(m.away, b) && !bit(m.noise, b)) { if (m.rest != null) { if (bit(m.back, b) && !bit(m.away, b)) l.add(new Bit(m.key, b, !bit(m.rest, b))); } else if (m.first != null && bit(m.away, b) && m.left[b] - m.firstAt >= HOLD) l.add(new Bit(m.key, b, bit(m.first, b))); } return l;
    }
    /** Une porte allume souvent plusieurs bits (plafonnier, « une porte est ouverte », somme de contrôle) : on garde celui qui n'appartient qu'à elle. */
    private void resolve() {
        Map<String, Integer> votes = new LinkedHashMap<String, Integer>(); for (int p : ORDER) { List<String> once = new ArrayList<String>(); for (Bit b : found.get(p)) if (owners(b) == 1 && !once.contains(b.key)) { once.add(b.key); Integer n = votes.get(b.key); votes.put(b.key, n == null ? 1 : n + 1); } }
        Bit common = null; for (int p : ORDER) { if ((seen >> p & 1) == 0) continue; Bit best = null; int score = -1; for (Bit b : found.get(p)) { if (owners(b) != 1) continue; int v = votes.get(b.key) * 100 + 64 - (b.at >> 3); if (v > score) { score = v; best = b; } } map[p] = best; if (best == null) for (Bit b : found.get(p)) if (owners(b) < N && (common == null || owners(b) > owners(common))) common = b; }
        if (seen != 0) map[UNE] = common; read();
    }
    private int owners(Bit b) { Msg m = msgs.get(b.key); if (m != null && bit(m.noise, b.at)) return N; int n = 0; for (int p : ORDER) for (Bit o : found.get(p)) if (o.same(b)) { n++; break; } return n; }

    // ---------- mémoire ----------
    /** une ligne par signal : pièce, bit, valeur quand c'est ouvert, nom du message */
    public String save() { StringBuilder s = new StringBuilder(); for (int p = 0; p < N; p++) if (map[p] != null) s.append(p).append(' ').append(map[p].at).append(' ').append(map[p].on ? 1 : 0).append(' ').append(map[p].key).append('\n'); return s.toString(); }
    public void load(String s) { forget(); for (String l : s.split("\n")) { String[] f = l.split(" ", 4); if (f.length == 4) try { int p = Integer.parseInt(f[0]), a = Integer.parseInt(f[1]); if (p >= 0 && p < N && a >= 0 && a < BYTES * 8) map[p] = new Bit(f[3], a, f[2].equals("1")); } catch (NumberFormatException e) { /* ligne abîmée : cette pièce sera à réapprendre */ } } }

    // ---------- textes ----------
    /** « Porte conducteur » / « ouverte », ou null si tout est fermé */
    public static String[] tell(int state) {
        if ((state & 1) != 0) return new String[]{"Marche arrière", ""}; int doors = 0, one = 0; for (int p : new int[]{Scene.AVG, Scene.AVD, Scene.ARG, Scene.ARD}) if ((state >> p & 1) == 1) { doors++; one = p; } boolean t = (state >> Scene.HAYON & 1) == 1, c = (state >> Scene.CAPOT & 1) == 1; int kinds = (doors > 0 ? 1 : 0) + (t ? 1 : 0) + (c ? 1 : 0); if (kinds == 0) return (state >> UNE & 1) == 1 ? new String[]{NAMES[UNE], "ouverte"} : null;
        if (kinds == 1) return doors > 1 ? new String[]{doors + " portes", "ouvertes"} : doors == 1 ? new String[]{NAMES[one], "ouverte"} : new String[]{NAMES[t ? Scene.HAYON : Scene.CAPOT], "ouvert"};
        String s = doors == 0 ? "" : doors == 1 ? "1 porte" : doors + " portes"; if (t) s += (s.length() > 0 ? c ? ", " : " et " : "") + (s.length() > 0 ? "coffre" : "Coffre"); if (c) s += " et capot"; return new String[]{s, "ouverts"};
    }
}
