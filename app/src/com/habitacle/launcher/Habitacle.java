package com.habitacle.launcher;

import android.app.ActivityManager; import android.app.Application; import android.content.BroadcastReceiver; import android.content.Context; import android.content.Intent; import android.content.IntentFilter; import android.content.SharedPreferences; import android.content.pm.PackageManager; import android.content.pm.ResolveInfo; import android.hardware.display.DisplayManager; import android.os.Build; import android.os.Handler; import android.os.PowerManager; import android.os.SystemClock; import android.provider.Settings; import android.view.Display;
import java.io.BufferedReader; import java.io.FileReader; import java.io.IOException; import java.text.SimpleDateFormat; import java.util.Date; import java.util.Locale;

/**
 * L'appli entière, vivante même quand l'accueil n'est pas affiché. Elle voit l'autoradio s'endormir et se réveiller, et ramène l'accueil le temps de l'animation.
 * Sur certaines puces, la mise en veille ferme de force les applis puis relance l'accueil, écran éteint : la veille est donc notée sur le disque, et rien ne se joue dans le noir.
 */
public final class Habitacle extends Application {
    /** ce que l'accueil doit faire en s'affichant : rien, s'ouvrir normalement, ou jouer l'animation */
    static final int SAME = 0, OPEN = 1, FILM = 2;
    /** les annonces du contact connues sur ces autoradios ; l'écran suffit si aucune ne vient */
    private static final String[] ON = {"xy.android.acc.on", "com.xyauto.broadcast.ACC_ON", "autochips.intent.action.QB_POWERON"}, OFF = {"xy.android.acc.off", "com.xyauto.broadcast.ACC_OFF", "autochips.intent.action.QB_PREPOWEROFF", "autochips.intent.action.QB_POWEROFF"};
    private static final long FRESH = 12000, OLD = 300000, CAMERA = 120000; private static final int LINES = 12;
    private final Wake wake = new Wake(); private final Handler h = new Handler(); private SharedPreferences sp, prefs; private String boot; private boolean first, opened, old; private float dark; private long called = -FRESH, reverse = -CAMERA; private String journal = "";

    @Override public void onCreate() {
        super.onCreate(); sp = getSharedPreferences("veille", MODE_PRIVATE); prefs = getSharedPreferences("habitacle", MODE_PRIVATE); journal = sp.getString("journal", ""); long t = now(), up = SystemClock.uptimeMillis(), since = sp.getLong("off", -1), then = sp.getLong("offUp", 0); boolean lit = lit();
        boot = boot(); first = !boot.equals(sp.getString("greeted", "")); boolean same = boot.equals(sp.getString("boot", "")); if (!same) sp.edit().putString("boot", boot).apply();
        if (same && since >= 0 && since <= t) { // fermée pendant la veille
            wake.restore(since, then, sp.getInt("how", 0), t, up); int how = wake.how(); note("Habitacle relancé, écran " + (lit ? "allumé" : "éteint") + ((how & Wake.DEEP) != 0 ? ", après la veille" : "")).apply();
            if (lit && (how & Wake.DARK) != 0) { if (up - then < FRESH) h.postDelayed(late, 1200); else { old = up - then > OLD; wake.forget(); awake(); sp.edit().putBoolean("missed", true).apply(); } } // réveillé sans elle : à l'instant, ou il y a déjà un moment
        } else { note("Habitacle démarre, écran " + (lit ? "allumé" : "éteint")).apply(); awake(); }
        if (!lit) wake.off(t, up, Wake.DARK);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_TIME_TICK); for (String[] l : new String[][]{ON, OFF, CanLink.BACK, CanLink.AHEAD}) for (String a : l) f.addAction(a); registerReceiver(power, f);
    }
    /** Change à chaque vrai démarrage, jamais en veille. Le compteur d'Android, lui, peut augmenter après l'ouverture de l'accueil. */
    private static String bootId = "/proc/sys/kernel/random/boot_id";
    private String boot() { try { BufferedReader r = new BufferedReader(new FileReader(bootId)); try { String s = r.readLine(); if (s != null && s.length() > 0) return s; } finally { r.close(); } } catch (IOException e) { /* illisible : on prend le compteur */ } return "n" + Settings.Global.getInt(getContentResolver(), "boot_count", 0); }
    private static long now() { return SystemClock.elapsedRealtime(); }
    /** l'autoradio est-il réveillé, écran allumé ? */
    boolean lit() { return ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive(); }
    /** l'animation a été manquée parce que l'autoradio avait fermé l'appli */
    boolean missed() { return sp.getBoolean("missed", false); }
    private int mode() { return MainActivity.film(prefs); }
    private void awake() { if (sp.contains("off")) sp.edit().remove("off").remove("offUp").remove("how").apply(); }

    private final BroadcastReceiver power = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction()); long t = now(), up = SystemClock.uptimeMillis(); MainActivity m = MainActivity.shown;
        if (a.equals(Intent.ACTION_TIME_TICK)) { late.run(); return; } if (CanLink.in(CanLink.BACK, a)) { reverse = t; return; } if (CanLink.in(CanLink.AHEAD, a)) { reverse = -CAMERA; return; }
        boolean screen = a.equals(Intent.ACTION_SCREEN_OFF); SharedPreferences.Editor e = note(screen ? "écran éteint" : a.equals(Intent.ACTION_SCREEN_ON) ? "écran allumé" : a);
        if (screen || CanLink.in(OFF, a)) { // écrit tout de suite : l'appli peut être fermée dans la seconde
            boolean begins = !wake.asleep(); wake.off(t, up, screen ? Wake.DARK : Wake.KEY); e.putInt("how", wake.how()); if (begins) e.putLong("off", t).putLong("offUp", up); e.commit(); if (m != null) m.sleeping(begins, screen); return;
        }
        e.apply(); if (!lit()) return; if (wake.on(t, up)) signal(); if (!wake.asleep()) awake();
    } };
    /** aucune annonce n'est venue, mais l'autoradio a pu dormir quand même */
    private final Runnable late = new Runnable() { @Override public void run() { if (lit() && wake.lit(now(), SystemClock.uptimeMillis())) { awake(); signal(); } } };

    /** L'autoradio se réveille. Si l'accueil est devant, il joue l'animation dès qu'il s'affiche ; sinon on le ramène, et il rendra la place. */
    private void signal() {
        MainActivity m = MainActivity.shown; boolean front = m != null && m.woken(); if (!wake.waiting(now())) return;
        h.removeCallbacks(bring); if (front) h.postDelayed(bring, 2000); else bring.run();
    }
    private final Runnable bring = new Runnable() { @Override public void run() {
        long t = now(); if (!wake.waiting(t) || !lit()) return; if (top()) { h.postDelayed(this, 1000); return; } if (mode() != Prefs.ALWAYS || !wake.stopped() || t - reverse < CAMERA || !home(Habitacle.this)) { wake.take(t); return; }
        called = t; note("accueil ramené devant").apply(); show(Habitacle.this);
    } };
    /** Android tient-il l'accueil pour l'appli affichée ? Il est alors en train de le remettre à l'écran. (Avant Android 9, l'accès aux notifications donne la même réponse.) */
    private static boolean top() { if (Build.VERSION.SDK_INT < 28 || MainActivity.shown == null) return false; ActivityManager.RunningAppProcessInfo i = new ActivityManager.RunningAppProcessInfo(); ActivityManager.getMyMemoryState(i); return i.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND; }
    /** l'accueil vient-il d'être ramené devant une autre appli ? */
    boolean called() { boolean c = now() - called < FRESH; called = -FRESH; return c; }

    /** L'accueil s'affiche, ou l'autoradio se réveille sur lui. Écran éteint ou contact coupé, tout attend le réveil. */
    int resumed() {
        if (!lit()) return SAME; long t = now(); wake.lit(t, SystemClock.uptimeMillis()); boolean woke = wake.take(t); if (wake.asleep()) return SAME; awake();
        boolean opening = !opened, start = opening && first; int m = mode(); opened = true; if (!opening && !woke) return SAME; if (start) { first = false; sp.edit().putString("greeted", boot).apply(); }
        if (m != Prefs.ALWAYS && !(m == Prefs.BOOT && start) || old && !woke) { old = false; return OPEN; }
        old = false; dark = start && t < 180000 ? 1 : !woke ? 0 : on() ? .5f : 1.2f; wake.shown(t); SharedPreferences.Editor e = note("animation"); if (woke) e.remove("missed"); e.apply(); return FILM;
    }
    /** secondes de noir avant les phares : le temps que l'écran s'allume, ou que le logo de démarrage s'efface */
    float dark() { return dark; }
    /** le logo de l'autoradio couvre-t-il encore l'écran ? */
    static boolean logo() { try { return "running".equals(Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, "init.svc.bootanim")); } catch (Exception e) { return false; } }
    private boolean on() { Display d = ((DisplayManager) getSystemService(DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY); return d == null || d.getState() == Display.STATE_ON; }

    /** Habitacle est-il l'écran d'accueil choisi ? */
    static boolean home(Context c) { ResolveInfo r = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY); return r != null && r.activityInfo != null && c.getPackageName().equals(r.activityInfo.packageName); }
    /** Affiche l'accueil. S'il est l'écran d'accueil choisi, comme un appui sur le bouton maison : Android n'en garde ainsi qu'un seul. */
    static void show(Context c) { Intent i = home(c) ? new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME) : new Intent(c, MainActivity.class); try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION)); } catch (RuntimeException e) { /* Android refuse : l'accueil revient au prochain appui */ } }

    // ---------- journal, pour le relevé ----------
    private SharedPreferences.Editor note(String s) { String j = new SimpleDateFormat("dd/MM HH:mm:ss", Locale.FRENCH).format(new Date()) + "  " + s + "\n" + journal; int k = -1; for (int i = 0; i < LINES && (k = j.indexOf('\n', k + 1)) >= 0; i++) { } journal = k < 0 ? j : j.substring(0, k + 1); return sp.edit().putString("journal", journal); }
    /** les derniers réveils, du plus récent au plus ancien */
    String[] journal() { return journal.trim().split("\n"); }
}
