package com.habitacle.launcher;

import android.content.BroadcastReceiver; import android.content.Context; import android.content.Intent; import android.content.IntentFilter; import android.content.pm.PackageInfo; import android.database.ContentObserver; import android.net.Uri; import android.os.Binder; import android.os.Build; import android.os.Bundle; import android.os.Handler; import android.os.IBinder; import android.os.Parcel; import android.os.RemoteException; import android.os.SystemClock; import android.provider.Settings;
import java.lang.reflect.InvocationTargetException; import java.lang.reflect.Method; import java.util.ArrayList; import java.util.List;

/**
 * Écoute ce que l'autoradio sait de la voiture et le passe à Can. N'envoie jamais rien à la voiture.
 * Trois oreilles : les annonces d'Android (toujours), une copie des trames demandée à l'appli du boîtier, et l'écoute directe du service si cette copie ne vient pas.
 * Rien n'est documenté par le constructeur : chaque étape peut échouer sans gêner l'accueil.
 */
final class CanLink {
    private static final String FRAMES = "xy.auto.canbus.rxpduses", COPY = "com.xygala.canbus.printdata", SERVICE = "canbus_service", LISTENER = "android.os.ICanbusInterface", REMOTE = "android.os.ICanbusService";
    static final String[] BACK = {"xy.android.mcu.backcar.in", "xy.android.mcu.backcar.in2", "xy.android.force.back.in", "android.intent.action.START_ARM1_BACKCAR", "android.backcar.action.STARTED"};
    static final String[] AHEAD = {"xy.android.mcu.backcar.out", "xy.android.force.back.out", "com.autochips.backcar.action.STOP", "android.intent.action.BACKCAR_STOP", "android.backcar.action.FINISH"};
    private static final String SPEED = "send_canbus_data_current", RPM = "send_canbus_data_engine", VALUE = "canbus_send_data"; // km/h et tr/min, annoncés par l'appli du boîtier dès qu'elle les reçoit
    private static final String[] NEWS = {FRAMES, SPEED, RPM, "com.xygala.canbus.doordata", "xy.auto.canbus.connectionsta", "xy.xygala.lamplet", "com.xyauto.broadcast.backcar"};
    private static final String BOX = "canbus.can.id", BRAND = "canbus.car.brand.id", STATE = "canbus_str"; private static final String[] CARDS = {"Canset_User", BOX, BRAND, "canbus.car.id"}; // réglages où l'autoradio note le boîtier choisi
    private static final int EVERY = 10000, CHATTY = 200; // une vérification toutes les dix secondes ; vingt messages par seconde

    private final Context c; private final Can can; private final Handler h; private final Runnable news; private boolean on, copy, near, seen, study, chatty; private int copies, before, quiet; private Object service, me; private Method leave; private List<String> hosts;
    /** `news` est appelé quand il y a quelque chose à redessiner */
    CanLink(Context c, Can can, Handler h, Runnable news) { this.c = c; this.can = can; this.h = h; this.news = news; }

    /** Choisit quoi écouter. `wanted` : une information de la voiture est à suivre ; elle l'est aussi derrière une autre appli, pour qu'une porte ouverte pendant CarPlay soit connue au retour. `studying` : la page « Infos de la voiture » est ouverte. */
    void update(boolean visible, boolean wanted, boolean studying) {
        boolean want = wanted || studying, back = visible && !seen; seen = visible; study = studying; if (visible) chatty = false;
        if (want && !on) { on = true; IntentFilter f = new IntentFilter(); for (String[] l : new String[][]{BACK, AHEAD, NEWS}) for (String a : l) f.addAction(a); c.registerReceiver(ear, f); try { c.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, notes); } catch (RuntimeException e) { /* les annonces suffisent */ } }
        if (want && (visible || studying)) can.gm = is(BOX, "1") && is(BRAND, "7"); boolean had = copy; copy(want && !chatty && (studying || can.needsFrames())); if (had && copy && back) { quiet = 0; ask(true); } if (studying) card();
        if (!want && on) { on = false; c.unregisterReceiver(ear); c.getContentResolver().unregisterContentObserver(notes); h.removeCallbacks(tired); can.silence(); news.run(); }
    }
    /** réglage de l'autoradio ; sans réponse, on suppose le boîtier de l'Aveo */
    private boolean is(String k, String v) { String s = setting(k); return s == null || s.equals(v); }
    void stop() { update(false, false, false); }
    boolean near() { return near; }
    private static long now() { return SystemClock.uptimeMillis(); }

    // ---------- annonces ----------
    private final BroadcastReceiver ear = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) {
        String a = i.getAction(); if (a == null) return; boolean ch = false; long t = now(); try {
            if (in(BACK, a) || in(AHEAD, a)) { boolean back = in(BACK, a); can.reverse(back, t); h.removeCallbacks(tired); if (back) h.postDelayed(tired, 121000); ch = true; }
            else { Bundle b = i.getExtras(); if (b == null || b.isEmpty()) ch = can.feed("a:" + a, new byte[]{1}, t); else for (String k : b.keySet()) { Object v = b.get(k); if (a.equals(FRAMES) && v instanceof byte[]) { copies++; ch |= can.raw("copie", (byte[]) v, ((byte[]) v).length, t); } else ch |= can.feed("a:" + a + "/" + k, bytes(v), t); if (k.equals(VALUE) && v instanceof Integer) ch |= can.announce(a.equals(SPEED) ? Can.SPEED : Can.RPM, (Integer) v, t); } }
        } catch (RuntimeException e) { /* contenu illisible : on attend la suite */ } if (ch || can.step != Can.IDLE) news.run();
    } };
    private final Runnable tired = new Runnable() { @Override public void run() { if (can.expire(now())) news.run(); } };
    static boolean in(String[] l, String a) { for (String s : l) if (s.equals(a)) return true; return false; }
    /** Certains autoradios notent l'état de la voiture dans les réglages d'Android. */
    private final ContentObserver notes = new ContentObserver(null) {
        @Override public void onChange(boolean self, Uri u) { final String k = u == null ? null : u.getLastPathSegment(); if (k == null || k.equals("system")) return; final String v = setting(k); h.post(new Runnable() { @Override public void run() { if (on && v != null && can.feed("r:" + k, bytes(v), now())) news.run(); } }); }
    };
    private String setting(String k) { try { return Settings.System.getString(c.getContentResolver(), k); } catch (RuntimeException e) { return null; } }
    /** n'importe quelle valeur, en octets comparables bit à bit */
    static byte[] bytes(Object v) {
        if (v instanceof byte[]) return (byte[]) v; if (v instanceof Boolean) return new byte[]{(byte) ((Boolean) v ? 1 : 0)}; if (v instanceof int[]) { int[] a = (int[]) v; byte[] o = new byte[Math.min(64, a.length)]; for (int i = 0; i < o.length; i++) o[i] = (byte) a[i]; return o; }
        long n; if (v instanceof Number) n = ((Number) v).longValue(); else { String s = String.valueOf(v); try { n = Long.parseLong(s.trim()); } catch (NumberFormatException e) { byte[] o = new byte[Math.min(64, s.length())]; for (int i = 0; i < o.length; i++) o[i] = (byte) s.charAt(i); return o; } } return new byte[]{(byte) (n >> 24), (byte) (n >> 16), (byte) (n >> 8), (byte) n};
    }

    // ---------- copie des trames ----------
    /** Mode d'essai de l'appli du boîtier, demandé comme le fait sa propre fenêtre de contrôle : elle rediffuse ce qu'elle reçoit de la voiture. On le coupe dès qu'on n'en a plus besoin. */
    private void copy(boolean want) { if (want == copy) return; copy = want; h.removeCallbacks(check); quiet = copies = 0; before = can.frames; ask(want); if (want) h.postDelayed(check, EVERY); else near(false); }
    private void ask(boolean start) { c.sendBroadcast(new Intent(COPY).putExtra("isStart", start)); }
    /** L'appli du boîtier oublie la demande quand elle redémarre : on la refait tant que rien n'arrive. Au bout de trente secondes, si la voiture est réveillée, on se passe d'elle. */
    private final Runnable check = new Runnable() { @Override public void run() {
        h.postDelayed(this, EVERY); int n = can.frames - before; before = can.frames; if (!seen && !study && n > CHATTY) { chatty = true; can.silence(); copy(false); return; } // derrière une autre appli, un boîtier très bavard coûterait plus qu'il n'apporte
        if (copies > 0) { copies = quiet = 0; near(false); return; } if (++quiet < 4 || quiet % 6 == 0) ask(true); if ((quiet == 3 || quiet % 6 == 0) && (study || !String.valueOf(setting(STATE)).endsWith("disconnected"))) near(true); if (study) card();
    } };

    // ---------- écoute directe ----------
    /** Android remet ici les octets du boîtier. Il faut rendre la main tout de suite : le service attend. */
    private final Binder ears = new Binder() { { attachInterface(null, LISTENER); /* sans nom, Android 8 plante en l'interrogeant */ } @Override protected boolean onTransact(int code, Parcel d, Parcel r, int flags) throws RemoteException {
        if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, d, r, flags);
        try { d.enforceInterface(LISTENER); final byte[] b = d.createByteArray(); final int n = b == null ? 0 : d.dataAvail() >= 4 ? Math.max(0, Math.min(b.length, d.readInt())) : b.length; if (n > 0) h.post(new Runnable() { @Override public void run() { if (near && (can.raw("direct", b, n, now()) || can.step != Can.IDLE)) news.run(); } }); } catch (RuntimeException e) { /* autre message : ignoré */ } if (r != null) r.writeNoException(); return true;
    } };
    /** S'inscrit sur la seconde liste du service, celle des applis annexes : la première appartient à l'appli du boîtier, on n'y touche pas. Sans moyen connu de se retirer, on ne s'inscrit pas. */
    private void near(boolean want) {
        if (want == near) return; try {
            if (!want) { near = false; leave.invoke(service, args(leave)); return; }
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, SERVICE); if (b == null) return; service = Class.forName(REMOTE + "$Stub").getMethod("asInterface", IBinder.class).invoke(null, b); me = Class.forName(LISTENER + "$Stub").getMethod("asInterface", IBinder.class).invoke(null, ears); Method enter = null; leave = null;
            for (Method m : Class.forName(REMOTE).getMethods()) { Class<?>[] q = m.getParameterTypes(); if (!m.getName().contains("_other") || q.length == 0 || !q[0].getName().equals(LISTENER)) continue; if (m.getName().equals("setCanbusInterface_other")) enter = m; else leave = m; } if (enter == null || leave == null) return; enter.invoke(service, args(enter)); near = true;
        } catch (ClassNotFoundException e) { /* pas de service de ce nom */ } catch (NoSuchMethodException e) { /* autre version */ } catch (IllegalAccessException e) { /* fermé aux applis */ } catch (InvocationTargetException e) { /* refusé par Android */ } catch (RuntimeException e) { /* service arrêté */ }
    }
    private Object[] args(Method m) { Class<?>[] q = m.getParameterTypes(); Object[] a = new Object[q.length]; for (int i = 0; i < a.length; i++) a[i] = i == 0 ? me : q[i] == int.class ? (Object) 0 : q[i] == boolean.class ? (Object) false : q[i] == String.class ? c.getPackageName() : null; return a; }

    // ---------- relevé ----------
    /** l'appli du boîtier, quel que soit son nom sur cet autoradio */
    private List<String> hosts() { if (hosts != null) return hosts; hosts = new ArrayList<String>(); for (PackageInfo i : c.getPackageManager().getInstalledPackages(0)) { String n = i.packageName.toLowerCase(java.util.Locale.ROOT); if (n.contains("kyhero") || n.contains("canbus")) hosts.add(i.packageName); } return hosts; }
    private void card() {
        List<String> l = new ArrayList<String>(); String v = ""; try { v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException e) { /* impossible */ } l.add("Habitacle " + v + ", Android " + Build.VERSION.RELEASE); l.add(Build.DISPLAY);
        for (String k : CARDS) { String s = setting(k); if (s != null) l.add(k + " = " + s); } String a = ""; for (String p : hosts()) a += (a.length() > 0 ? ", " : "") + p; l.add("Appli du boîtier : " + (a.length() > 0 ? a : "aucune")); String z = setting(STATE); if (z != null) l.add("Boîtier : " + z.substring(z.lastIndexOf('-') + 1)); l.add("Écoute directe : " + (near ? "oui" : "non")); can.log = ((Habitacle) c.getApplicationContext()).journal(); can.info = l.toArray(new String[l.size()]);
    }
}
