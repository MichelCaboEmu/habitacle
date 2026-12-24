package com.habitacle.launcher;

import android.app.Activity; import android.content.ActivityNotFoundException; import android.content.BroadcastReceiver; import android.content.ComponentName; import android.content.Context; import android.content.Intent; import android.content.IntentFilter; import android.content.SharedPreferences;
import android.app.PendingIntent; import android.content.pm.PackageInstaller; import android.content.pm.PackageManager; import android.content.pm.ResolveInfo; import android.graphics.Bitmap; import android.graphics.BitmapFactory; import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Path; import android.graphics.RectF; import android.graphics.Typeface; import android.graphics.drawable.Drawable;
import android.location.Location; import android.location.LocationListener; import android.location.LocationManager; import android.media.MediaMetadata; import android.media.session.MediaController; import android.media.session.MediaSessionManager; import android.media.session.PlaybackState;
import android.net.Uri; import android.opengl.GLSurfaceView; import android.os.Build; import android.os.Bundle; import android.os.Handler; import android.os.Looper; import android.os.SystemClock; import android.provider.Settings; import android.view.KeyEvent; import android.view.MotionEvent; import android.view.View; import android.view.ViewGroup; import android.view.WindowManager; import android.widget.FrameLayout;
import java.io.BufferedInputStream; import java.io.BufferedOutputStream; import java.io.ByteArrayOutputStream; import java.io.DataInputStream; import java.io.DataOutputStream; import java.io.File; import java.io.FileInputStream; import java.io.FileOutputStream; import java.io.IOException; import java.io.InputStream; import java.io.OutputStream;
import java.text.Collator; import java.util.ArrayList; import java.util.Calendar; import java.util.Collections; import java.util.Comparator; import java.util.List;
import javax.microedition.khronos.egl.EGL10; import javax.microedition.khronos.egl.EGLConfig; import javax.microedition.khronos.egl.EGLDisplay;

public final class MainActivity extends Activity implements Ui.Host, Scene.Source {
    private static final String ZLINK = "com.zjinnova.zlink"; /** l'appli « Settings » du constructeur, que certains autoradios ne déclarent pas parmi les apps à afficher */ private static final ComponentName CAR = new ComponentName("com.xyauto.Settings", "com.xyauto.Settings.MainActivity"); /** en français, le constructeur l'appelle « Dispositif de chargement » : introuvable */ private static final String CAR_NAME = "Réglages voiture"; private static final int PICK_GLB = 7, ASK_GPS = 8;
    private final Handler ui = new Handler(Looper.getMainLooper()); private Prefs p; private SharedPreferences sp; private Scene scene; private Ui panel; private GLSurfaceView gl; private Panel view;
    private volatile List<App> apps = new ArrayList<App>(); private App center, carSettings; private boolean visible, resumedOnce, launching; private MediaController media; private LocationManager gps; private boolean gpsOn;

    /** Calque transparent où tout est dessiné. */
    private final class Panel extends View {
        Panel(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { panel.size(w, h, insT, insB); }
        @Override protected void onDraw(Canvas c) { panel.draw(c); }
        @Override public boolean onTouchEvent(MotionEvent e) { int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) panel.touch(0, e.getX(), e.getY()); else if (a == MotionEvent.ACTION_UP) panel.touch(1, e.getX(), e.getY()); else if (a == MotionEvent.ACTION_MOVE) panel.touch(2, e.getX(), e.getY()); else if (a == MotionEvent.ACTION_CANCEL) panel.touch(3, e.getX(), e.getY()); return true; }
    }
    private int insT, insB;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); app = (Habitacle) getApplication(); sp = getSharedPreferences("habitacle", MODE_PRIVATE); p = load(); getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0);
        scene = new Scene(this); scene.lite = p.lite; scene.clockFront = p.clockFront; scene.yaw(p.yaw);
        panel = new Ui(this, p, scene, face("horloge"), face("large"), face("texte")); scene.plate(panel.plate()); panel.can.load(p.signals); car = new CanLink(this, panel.can, ui, new Runnable() { @Override public void run() { panel.news(); } });
        gl = new GLSurfaceView(this); gl.setEGLContextClientVersion(2); gl.getHolder().setFormat(android.graphics.PixelFormat.RGBX_8888); gl.setEGLConfigChooser(new Chooser()); gl.setPreserveEGLContextOnPause(true); gl.setRenderer(scene); gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY); finesse();
        gl.queueEvent(new Runnable() { @Override public void run() { try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY); } catch (RuntimeException e) { /* priorité ordinaire */ } } }); // l'animation passe avant ce que l'autoradio fait en arrière-plan à son réveil
        scene.more = new Runnable() { @Override public void run() { gl.requestRender(); } };
        scene.onBroken = new Runnable() { @Override public void run() { ui.post(new Runnable() { @Override public void run() { panel.say("La 3D n’est pas prise en charge par cet autoradio"); } }); } };
        scene.onNeedMesh = new Runnable() { @Override public void run() { ui.post(new Runnable() { @Override public void run() { loadCar(); } }); } };
        scene.onSlow = new Runnable() { @Override public void run() { ui.post(new Runnable() { @Override public void run() { if (sp.getBoolean("allegeAuto", false)) return; sp.edit().putBoolean("allegeAuto", true).apply(); p.lite = scene.lite = true; finesse(); save(); scene(); } }); } };
        view = new Panel(this); FrameLayout f = new FrameLayout(this); f.addView(gl, new FrameLayout.LayoutParams(-1, -1)); f.addView(view, new FrameLayout.LayoutParams(-1, -1)); setContentView(f);
        view.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets i) { int t = p.full ? 0 : i.getSystemWindowInsetTop(), bo = p.full ? 0 : i.getSystemWindowInsetBottom(); if (t != insT || bo != insB) { insT = t; insB = bo; if (v.getWidth() > 0) panel.size(v.getWidth(), v.getHeight(), t, bo); redraw(); } return i; } });
        bars(); panel.time(Calendar.getInstance()); loadCar(); loadApps();
        IntentFilter z = new IntentFilter(ZLINK); registerReceiver(link, z);
        IntentFilter pk = new IntentFilter(Intent.ACTION_PACKAGE_ADDED); pk.addAction(Intent.ACTION_PACKAGE_REMOVED); pk.addAction(Intent.ACTION_PACKAGE_CHANGED); pk.addDataScheme("package"); registerReceiver(packages, pk); shown = this; showUpdate(""); if (b == null && page(getIntent()) != Ui.HOME) panel.go(page(getIntent()));
    }
    /** En rendu allégé, la 3D se dessine aux trois quarts de la taille de l'écran, puis l'autoradio l'agrandit sans effort. */
    private void finesse() { android.util.DisplayMetrics m = getResources().getDisplayMetrics(); if (p.lite) gl.getHolder().setFixedSize(m.widthPixels * 3 / 4, m.heightPixels * 3 / 4); else gl.getHolder().setSizeFromLayout(); }
    private Typeface face(String n) { try { return Typeface.createFromAsset(getAssets(), "fonts/" + n + ".ttf"); } catch (RuntimeException e) { return Typeface.DEFAULT; } }
    @Override protected void onDestroy() { car.stop(); forgetMedia(); if (media != null) media.unregisterCallback(song); unregisterReceiver(link); unregisterReceiver(packages); if (shown == this) shown = null; if (checking) lastTry = -RETRY; ui.removeCallbacksAndMessages(null); super.onDestroy(); }
    @Override protected void onStart() { super.onStart(); IntentFilter t = new IntentFilter(Intent.ACTION_TIME_TICK); t.addAction(Intent.ACTION_TIME_CHANGED); t.addAction(Intent.ACTION_TIMEZONE_CHANGED); t.addAction(Intent.ACTION_DATE_CHANGED); registerReceiver(clock, t); panel.time(Calendar.getInstance()); }
    @Override protected void onStop() { unregisterReceiver(clock); super.onStop(); }
    @Override protected void onResume() {
        super.onResume(); shown = this; visible = top = true; launching = false; enter(); gl.onResume(); bars(); panel.time(Calendar.getInstance()); if (resumedOnce) scene.dive(0); panel.leave(false); resumedOnce = true; panel.settle(); watchMedia(); watchSpeed(); listen(); panel.drowsy = app.missed() && !mediaAllowed(); scene(); lookForUpdate(false);
    }
    @Override protected void onPause() { visible = false; top = !app.lit(); left = SystemClock.elapsedRealtime(); giveBack &= top; ui.removeCallbacks(auto); p.yaw = scene.yaw(); save(); gl.onPause(); stopSpeed(); listen(); super.onPause(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) bars(); }
    @Override public void onBackPressed() { panel.back(); }   // un écran d'accueil ne se ferme pas
    /** molette ou touche OK : ouvre CarPlay depuis l'accueil */
    @Override public boolean onKeyUp(int k, KeyEvent e) { if ((k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) && panel.mode() == Ui.HOME) { ui.removeCallbacks(auto); openCenter(); return true; } return super.onKeyUp(k, e); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); int m = page(i); if (panel.mode() != m) panel.go(m); }
    /** « Fond d'écran », dans les paramètres d'Android, mène aux réglages de l'accueil */
    private static int page(Intent i) { return i != null && Intent.ACTION_SET_WALLPAPER.equals(i.getAction()) ? Ui.SETTINGS : Ui.HOME; }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { if (!scene.filming()) { ui.removeCallbacks(auto); giveBack = false; } return super.dispatchTouchEvent(e); }
    /** Une fois l'animation finie : ouvre CarPlay si c'est réglé ainsi, sinon rend la place à l'appli que le réveil a interrompue. */
    private final Runnable auto = new Runnable() { @Override public void run() {
        if (scene.filming()) { ui.postDelayed(this, 200); return; } boolean back = giveBack; giveBack = false; if (!visible || panel.mode() != Ui.HOME) return;
        if (p.autoOpen && center != null) openCenter(); else if (back && !launching) leave(new Runnable() { @Override public void run() { if (visible) moveTaskToBack(true); } });
    } };
    private void bars() { int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION; if (p.full) f |= View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY; getWindow().getDecorView().setSystemUiVisibility(f); view.requestApplyInsets(); }

    // ---------- récepteurs ----------
    private final BroadcastReceiver clock = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { panel.time(Calendar.getInstance()); lookForUpdate(false); } };
    private final BroadcastReceiver packages = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { loadApps(); } };
    private final BroadcastReceiver link = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        String s = i.getStringExtra("status"), m = i.getStringExtra("phoneMode"); if (s == null) return; boolean was = panel.phone;
        if (s.contains("DISCONNECT") || s.contains("EXIT")) panel.phone = false; else if (s.equals("CONNECTED") || s.startsWith("MAIN_PAGE_SHOW")) panel.phone = true; else return;
        panel.phoneText = m != null && m.toLowerCase().contains("carplay") ? "iPhone connecté" : "Téléphone connecté"; redraw(); if (!was && panel.phone && s.equals("CONNECTED") && p.autoOpen && visible && panel.mode() == Ui.HOME) ui.postDelayed(auto, 600);
    } };

    // ---------- veille et réveil, portes ----------
    /** `top` : rien n'est passé devant l'accueil ; `front` : c'était le cas quand l'autoradio s'est endormi ; `giveBack` : une autre appli attend sa place */
    private Habitacle app; private CanLink car; private boolean top, front, giveBack; private long left = -3000, filmed;
    /** L'accueil s'affiche, ou l'autoradio se réveille sur lui : joue l'animation si elle est due. */
    private void enter() {
        int k = app.resumed(); giveBack |= app.called(); if (k == Habitacle.FILM) { panel.film(app.dark()); filmed = SystemClock.elapsedRealtime(); ui.removeCallbacks(logo); logo.run(); } else if (k == Habitacle.OPEN && !resumedOnce) scene.arrive(); else if (scene.filming() && SystemClock.elapsedRealtime() - left > 2000) scene.cut(); // interrompue par une autre appli : elle ne reprend pas au milieu
        if (giveBack || k != Habitacle.SAME && p.autoOpen) { ui.removeCallbacks(auto); ui.postDelayed(auto, k == Habitacle.OPEN ? 2600 : 600); }
    }
    /** L'animation attend que le logo de l'autoradio s'efface, dix secondes au plus. */
    private final Runnable logo = new Runnable() { @Override public void run() { if (!visible || !scene.filming() || !Habitacle.logo() || SystemClock.elapsedRealtime() - filmed > 10000) return; panel.film(Math.max(.6f, app.dark())); ui.postDelayed(this, 100); } };
    /** l'autoradio s'endort, ou seul le contact est coupé */
    void sleeping(boolean begins, boolean screen) { front = front && !begins || top || SystemClock.elapsedRealtime() - left < 3000; if (!screen) return; if (scene.filming()) scene.cut(); panel.can.silence(); /* au réveil, une porte a pu bouger */ }
    /** L'autoradio se réveille. Vrai si l'accueil est devant : il joue l'animation tout de suite, ou dès qu'il reprend. */
    boolean woken() { if (visible) enter(); return top || front; }
    private void listen() { car.update(visible, p.listens(visible), panel.mode() == Ui.DOORS); }
    private android.media.ToneGenerator tone; private void beep(int kind) { try { if (tone == null) tone = new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 80); tone.startTone(kind); } catch (RuntimeException e) { tone = null; /* sans le son, l'écran suffit */ } }

    // ---------- Ui.Host ----------
    private final Runnable again = new Runnable() { @Override public void run() { redraw(); } }; private long nextDraw;
    @Override public void later(long ms) { long t = SystemClock.uptimeMillis() + ms; if (nextDraw > SystemClock.uptimeMillis() && nextDraw <= t) return; nextDraw = t; ui.removeCallbacks(again); ui.postDelayed(again, ms); }
    @Override public void redraw() { if (Looper.myLooper() == Looper.getMainLooper()) view.postInvalidateOnAnimation(); else view.postInvalidate(); }
    @Override public void scene() { if (!panel.black()) gl.requestRender(); }
    @Override public long now() { return SystemClock.uptimeMillis(); }
    @Override public List<App> apps() { return apps; }
    @Override public App center() { return center; }
    @Override public void openCenter() {
        if (launching || center == null) return; final Intent i = intentFor(center); if (i == null) { panel.say("Impossible d’ouvrir " + center.label); return; }
        leave(new Runnable() { @Override public void run() { if (!start(i)) stay(); } });
    }
    /** L'accueil s'efface, puis `next` ouvre la suite. Si rien ne passe devant, il revient. */
    private void leave(Runnable next) { launching = true; scene.dive(1); panel.leave(true); scene(); ui.postDelayed(next, 330); ui.postDelayed(new Runnable() { @Override public void run() { if (visible) stay(); } }, 2500); }
    private void stay() { launching = false; scene.dive(0); panel.leave(false); scene(); }
    private Intent intentFor(App a) {
        Intent i; if (a.cls.length() > 0) { i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(new ComponentName(a.pkg, a.cls)); } else { i = getPackageManager().getLaunchIntentForPackage(a.pkg); if (i == null && a.pkg.equals(ZLINK)) i = new Intent("zjinnova.android.intent.action.ZLINK_MAIN").setPackage(ZLINK); }
        if (i != null && a.pkg.equals(CAR.getPackageName())) i.putExtra("key_select", 0); // sinon elle se rouvre sur sa dernière page, souvent celle qui mène à Android
        if (i != null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); return i;
    }
    private boolean start(Intent i) { try { startActivity(i); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); return true; } catch (RuntimeException e) { launching = false; panel.say("Cette app ne s’ouvre pas sur cet autoradio"); return false; } }
    @Override public void openApp(App a) { Intent i = intentFor(a); if (i != null) start(i); }
    @Override public void appInfo(App a) { start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    @Override public void changed(String what) {
        if (what.equals("light") || what.equals("toggle4")) panel.time(Calendar.getInstance()); if (what.equals("plate")) scene.plate(panel.plate()); if (what.equals("signals")) p.signals = panel.can.save(); if (what.equals("toggle2")) { scene.lite = p.lite; finesse(); } if (what.equals("center")) pickCenter(); if (what.equals("yaw")) p.yaw = scene.yaw(); if (what.equals("toggle8")) bars();
        if (what.equals("toggle5") || what.equals("toggle12")) watchMedia(); if (what.equals("toggle5") && p.music) { if (!mediaAllowed()) { panel.say("Autorise Habitacle à lire la musique en cours"); ui.postDelayed(new Runnable() { @Override public void run() { act(Ui.NOTIF_ACCESS); } }, 1200); } }
        if (what.equals("toggle6")) { if (p.speed && Float.isNaN(panel.can.value(Can.SPEED, now())) && Build.VERSION.SDK_INT >= 23 && checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"}, ASK_GPS); else watchSpeed(); }
        if (what.equals("mode") || what.equals("signals") || what.startsWith("toggle")) listen();
        save(); scene(); redraw();
    }
    @Override public void onRequestPermissionsResult(int c, String[] n, int[] r) { if (c == ASK_GPS) { if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) watchSpeed(); else panel.say("Sans le GPS, la vitesse viendra seulement de la voiture"); } }
    @Override public void act(int what) {
        if (what == Ui.IMPORT) { try { startActivityForResult(Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), "Modèle 3D (.glb)"), PICK_GLB); } catch (ActivityNotFoundException e) { File f = drop(); if (f != null && f.exists()) importGlb(Uri.fromFile(f), 0); else panel.say("Copie ton fichier ici : Android/data/" + getPackageName() + "/files/voiture.glb"); } }
        else if (what == Ui.TURN_MODEL) importGlb(null, (sp.getInt("turns", 0) + 1) & 3);
        else if (what == Ui.RESET_MODEL) { p.customModel = false; save(); panel.modelNote = ""; loadCar(); }
        else if (what == Ui.SET_HOME) { if (!start(new Intent(Settings.ACTION_HOME_SETTINGS))) start(new Intent(Settings.ACTION_SETTINGS)); }
        else if (what == Ui.ANDROID_SETTINGS) start(new Intent(Settings.ACTION_SETTINGS));
        else if (what == Ui.NOTIF_ACCESS) start(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        else if (what == Ui.CAR_SETTINGS) { if (carSettings != null) openApp(carSettings); }
        else if (what == Ui.DOOR_ALERT) { if (start(doorPage())) for (int i = 0; i < 2; i++) android.widget.Toast.makeText(this, "Ligne « Door Switch », puis « Close »", android.widget.Toast.LENGTH_LONG).show(); }
        else if (what == Ui.BEEP) beep(android.media.ToneGenerator.TONE_PROP_BEEP); else if (what == Ui.BEEP2) beep(android.media.ToneGenerator.TONE_PROP_BEEP2);
        else if (what == Ui.UPDATE) { if (update == null) lookForUpdate(true); else installUpdate(); }
        redraw();
    }

    /** La page de l'appli du boîtier où se coupe l'alerte de porte de l'autoradio. Habitacle l'ouvre, sans rien y changer lui-même. */
    private static Intent doorPage() { return new Intent("com.kyhero.car.myhost2.CanSeting.action").setClassName("com.kyhero.car.myhost2", "com.kyhero.car.myhost2.activity.ParamActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }
    private static boolean opens(PackageManager pm, Intent i) { try { return pm.getActivityInfo(i.getComponent(), 0).exported; } catch (PackageManager.NameNotFoundException e) { return false; /* autre marque d'autoradio */ } catch (RuntimeException e) { return false; } }

    // ---------- applications ----------
    private void loadApps() { new Thread("apps") { @Override public void run() {
        final PackageManager pm = getPackageManager(); List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0); final List<App> out = new ArrayList<App>(); boolean zl = false; App car = null;
        for (ResolveInfo r : l) { String pkg = r.activityInfo.packageName; if (pkg.equals(getPackageName())) continue; boolean ours = pkg.equals(CAR.getPackageName()); App a = new App(ours ? CAR_NAME : String.valueOf(r.loadLabel(pm)), pkg, r.activityInfo.name); try { a.icon = tile(r.loadIcon(pm)); } catch (Throwable e) { a.icon = null; } zl |= a.pkg.equals(ZLINK); if (ours) car = a; out.add(a); }
        if (!zl) try { App a = new App("ZLink", ZLINK, ""); a.icon = tile(pm.getApplicationIcon(ZLINK)); out.add(a); } catch (Exception e) { /* ZLink absent : on propose de choisir une autre app */ }
        if (car == null) try { android.content.pm.ActivityInfo ai = pm.getActivityInfo(CAR, 0); if (ai.exported) { car = new App(CAR_NAME, CAR.getPackageName(), CAR.getClassName()); try { car.icon = tile(ai.loadIcon(pm)); } catch (Throwable e) { car.icon = null; } out.add(car); } } catch (Exception e) { /* autre marque d'autoradio */ }
        final App settings = car; final boolean alert = opens(pm, doorPage()); Bitmap gear = null; if (car != null) try { gear = tile(pm.getApplicationIcon(pm.resolveActivity(new Intent(Settings.ACTION_SETTINGS), 0).activityInfo.packageName)); } catch (Throwable e) { /* le texte suffit */ } final Bitmap droid = gear;
        final Collator co = Collator.getInstance(); Collections.sort(out, new Comparator<App>() { @Override public int compare(App a, App b) { return co.compare(a.label, b.label); } });
        ui.post(new Runnable() { @Override public void run() { apps = out; carSettings = settings; panel.carSettings = settings != null; panel.carIcon = settings == null ? null : settings.icon; panel.androidIcon = droid; panel.doorAlert = alert; pickCenter(); redraw(); } });
    } }.start(); }
    /** Toutes les icônes reçoivent la même forme, quel que soit leur dessin d'origine. */
    private static Bitmap tile(Drawable d) {
        int s = 144; Bitmap src = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(src); boolean layers = false;
        if (Build.VERSION.SDK_INT >= 26 && d.getClass().getName().equals("android.graphics.drawable.AdaptiveIconDrawable")) try { // icône adaptative : ses deux couches débordent du cadre, on les découpe nous-mêmes
            for (String m : new String[]{"getBackground", "getForeground"}) { Drawable l = (Drawable) d.getClass().getMethod(m).invoke(d); if (l != null) { l.setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4); l.draw(c); layers = true; } }
        } catch (Exception e) { layers = false; }
        if (!layers) { d.setBounds(0, 0, s, s); d.draw(c); }
        int[] px = {src.getPixel(s / 2, 3), src.getPixel(3, s / 2), src.getPixel(s - 4, s / 2), src.getPixel(s / 2, s - 4), src.getPixel(14, 14), src.getPixel(s - 15, 14), src.getPixel(14, s - 15), src.getPixel(s - 15, s - 15)}; boolean full = true; for (int v : px) full &= (v >>> 24) > 230;
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); c = new Canvas(out); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); RectF r = new RectF(0, 0, s, s); Path path = new Path(); path.addRoundRect(r, 34, 34, Path.Direction.CW);
        if (full) { q.setShader(new android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)); c.drawPath(path, q); } else { q.setColor(0xFFFFFFFF); c.drawPath(path, q); c.drawBitmap(src, null, new RectF(18, 18, s - 18, s - 18), q); } src.recycle(); return out;
    }
    private void pickCenter() {
        App found = null; for (App a : apps) if (a.key().equals(p.center)) found = a; if (found == null) for (App a : apps) if (a.pkg.equals(ZLINK)) found = a; if (found == null) for (App a : apps) if (Ui.isLink((a.pkg + " " + a.label).toLowerCase().replace("-", "").replace(" ", ""))) { found = a; break; } center = found;
    }

    // ---------- voiture ----------
    private File cache() { return new File(getFilesDir(), "voiture.bin"); } private File original() { return new File(getFilesDir(), "voiture.glb"); } private File drop() { File d = getExternalFilesDir(null); return d == null ? null : new File(d, "voiture.glb"); }
    private void loadCar() { final boolean custom = p.customModel && cache().exists(); new Thread("voiture") { @Override public void run() {
        if (custom) try { scene.mesh(read(new FileInputStream(cache()))); gl.requestRender(); return; } catch (IOException e) { /* fichier abîmé : on revient à l'Aveo */ }
        try { scene.mesh(read(getAssets().open("aveo.bin"))); gl.requestRender(); } catch (IOException e) { /* ressource absente : l'accueil marche sans voiture */ }
    } }.start(); }
    private static Mesh read(InputStream i) throws IOException { DataInputStream d = new DataInputStream(new BufferedInputStream(i, 1 << 16)); try { return Mesh.read(d); } finally { d.close(); } }
    @Override protected void onActivityResult(int q, int r, Intent d) { super.onActivityResult(q, r, d); if (q == PICK_GLB && r == RESULT_OK && d != null && d.getData() != null) importGlb(d.getData(), 0); }
    private void importGlb(final Uri from, final int turns) {
        panel.modelNote = "Préparation…"; panel.say("Préparation du modèle, quelques secondes"); new Thread("import") { @Override public void run() {
            String msg; boolean ok = false; try {
                if (from != null) { InputStream in = getContentResolver().openInputStream(from); FileOutputStream o = new FileOutputStream(original()); byte[] b = new byte[1 << 16]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); o.close(); in.close(); }
                File f = original(); if (f.length() > 180L << 20) throw new IOException("Fichier trop lourd (180 Mo maximum)"); byte[] data = new byte[(int) f.length()]; DataInputStream di = new DataInputStream(new FileInputStream(f)); di.readFully(data); di.close();
                Mesh m = Glb.load(data, turns, new Glb.Images() { @Override public int[] decode(byte[] d, int off, int len) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, off, len, o); int s = 1; while (Math.max(o.outWidth, o.outHeight) / s > 512) s *= 2; o = new BitmapFactory.Options(); o.inSampleSize = s; Bitmap b = BitmapFactory.decodeByteArray(d, off, len, o); if (b == null) return null; int w = b.getWidth(), h = b.getHeight(); int[] px = new int[2 + w * h]; px[0] = w; px[1] = h; b.getPixels(px, 2, w, 0, 0, w, h); b.recycle(); return px; } });
                DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(cache()), 1 << 16)); m.write(o); o.close(); m.sort(); scene.mesh(m); ok = true; msg = "Ta voiture est en place";
            } catch (IOException e) { msg = e.getMessage() == null ? "Lecture impossible" : e.getMessage(); } catch (OutOfMemoryError e) { msg = "Modèle trop lourd pour cet autoradio"; } catch (RuntimeException e) { msg = "Ce modèle n’a pas pu être lu"; }
            final String t = msg; final boolean good = ok; ui.post(new Runnable() { @Override public void run() { panel.modelNote = ""; if (good) { p.customModel = true; sp.edit().putInt("turns", turns).apply(); save(); } panel.say(t); scene(); } });
        } }.start();
    }

    // ---------- mise à jour ----------
    private static final long EVERY = 3600000L, RETRY = 5 * 60000L; static MainActivity shown;
    private static Update update; private static long lastTry = -RETRY, lastOk = -EVERY; private static int announced; private boolean checking, asked, updating;
    private android.content.pm.PackageInfo self() { try { return getPackageManager().getPackageInfo(getPackageName(), 0); } catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); } }
    private void showUpdate(String state) { Update u = update; panel.updateReady = u != null; panel.updateLabel = u == null ? "Mettre à jour Habitacle" : "Installer la version " + u.name; panel.updateNote = state.length() > 0 ? state : u == null ? "Version " + self().versionName : u.weight(); redraw(); }
    /** À l'ouverture puis toutes les heures ; sans réseau, nouvel essai toutes les 5 min, en silence. */
    private void lookForUpdate(boolean byHand) {
        if (updating) return; if (update != null && !panel.updateReady) showUpdate(""); if (byHand) { asked = true; showUpdate("Recherche…"); } if (checking) return;
        long t = SystemClock.elapsedRealtime(); if (!byHand && (t - lastOk < EVERY || t - lastTry < RETRY)) return; checking = true; lastTry = t; final int mine = self().versionCode;
        new Thread("version") { @Override public void run() {
            Update u = null; String err = null; try { u = Update.check(Update.base(getPackageName()), mine); } catch (IOException e) { err = reason(e); } catch (RuntimeException e) { err = "Recherche impossible"; } final Update found = u; final String bad = err;
            ui.post(new Runnable() { @Override public void run() {
                boolean say = asked; checking = asked = false; if (bad == null) { lastOk = SystemClock.elapsedRealtime(); update = found; } showUpdate("");
                if (say) panel.say(bad != null ? bad : found == null ? "Habitacle est à jour" : "La version " + found.name + " est prête à installer"); else if (found != null && announced != found.code) panel.say("Habitacle " + found.name + " est disponible dans les réglages"); if (found != null) announced = found.code;
            } });
        } }.start();
    }
    private static String reason(IOException e) { if (e instanceof Update.Problem) return e.getMessage(); for (Throwable c = e; c != null; c = c.getCause()) if (c instanceof java.security.cert.CertificateException) return "Connexion refusée : vérifie la date de l’autoradio"; return "Pas de connexion Internet, ou connexion coupée"; }
    private void installUpdate() {
        if (updating) return; updating = true; showUpdate("0 %"); final int mine = self().versionCode;
        new Thread("mise à jour") { @Override public void run() {
            File f = null; String err = null; try { final Update u = Update.check(Update.base(getPackageName()), mine); // une version plus récente a pu sortir depuis la dernière recherche
                ui.post(new Runnable() { @Override public void run() { update = u; if (u == null) updateEnd("Habitacle est à jour"); else showUpdate("0 %"); } }); if (u == null) return; f = File.createTempFile("maj", ".apk", getCacheDir());
                u.download(Update.base(getPackageName()), f, new Update.Progress() { @Override public void at(final int pc) { ui.post(new Runnable() { @Override public void run() { if (updating) showUpdate(pc < 100 ? pc + " %" : "Installation…"); } }); } });
                try { commit(f); } catch (IOException e) { throw new Update.Problem("Pas assez de place sur l’autoradio"); }
            } catch (IOException e) { err = reason(e); } catch (RuntimeException e) { err = "Installation refusée par l’autoradio"; } if (f != null) f.delete(); final String bad = err; if (bad != null) ui.post(new Runnable() { @Override public void run() { updateEnd(bad); } });
        } }.start();
    }
    private void updateEnd(String say) { updating = false; showUpdate(""); if (say.length() > 0) panel.say(say); }
    /** Confie l'APK à Android, qui vérifie la signature et demande confirmation à l'écran. */
    private void commit(File f) throws IOException {
        PackageInstaller pi = getPackageManager().getPackageInstaller(); for (PackageInstaller.SessionInfo old : pi.getMySessions()) try { pi.abandonSession(old.getSessionId()); } catch (RuntimeException e) { /* déjà terminée */ }
        PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); q.setAppPackageName(getPackageName()); q.setSize(f.length()); int id = pi.createSession(q); PackageInstaller.Session s = pi.openSession(id); boolean ok = false;
        try { InputStream in = new FileInputStream(f); try { OutputStream o = s.openWrite("habitacle", 0, f.length()); try { byte[] b = new byte[1 << 16]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); s.fsync(o); } finally { o.close(); } } finally { in.close(); }
            s.commit(PendingIntent.getBroadcast(this, id, new Intent(this, UpdateReceiver.class).setAction(UpdateReceiver.INSTALL), PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender()); ok = true; } finally { if (!ok) s.abandon(); s.close(); }
    }
    private boolean mayInstall() { if (Build.VERSION.SDK_INT >= 26) try { return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(getPackageManager()); } catch (Exception e) { /* autoradio exotique : on laisse Android décider */ } return true; }
    void installStatus(Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE); Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION && ask != null) { updateEnd(""); start(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        else if (s == PackageInstaller.STATUS_SUCCESS) { update = null; updateEnd(""); }
        else updateEnd(s == PackageInstaller.STATUS_FAILURE_ABORTED ? mayInstall() ? "Mise à jour annulée" : "Autorise d’abord Habitacle à installer des applications" : s == PackageInstaller.STATUS_FAILURE_STORAGE ? "Pas assez de place sur l’autoradio" : s == PackageInstaller.STATUS_FAILURE_CONFLICT || s == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ? "Cette version ne peut pas remplacer l’actuelle" : "Installation refusée par l’autoradio");
    }

    // ---------- musique et vitesse ----------
    private boolean mediaAllowed() { String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners"); return s != null && s.contains(getPackageName() + "/"); }
    private final MediaController.Callback song = new MediaController.Callback() { @Override public void onMetadataChanged(MediaMetadata m) { showSong(m); } @Override public void onPlaybackStateChanged(PlaybackState s) { showState(s); } @Override public void onSessionDestroyed() { watchMedia(); } };
    /** une appli de musique arrive, s'en va ou prend la main (DiPlay qui se connecte, par exemple) */
    private final MediaSessionManager.OnActiveSessionsChangedListener players = new MediaSessionManager.OnActiveSessionsChangedListener() { @Override public void onActiveSessionsChanged(List<MediaController> l) { follow(l); } }; private boolean followed;
    private void watchMedia() {
        MediaSessionManager s = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE); ComponentName me = new ComponentName(this, MediaWatch.class); List<MediaController> l = null;
        if (p.music && mediaAllowed()) try { if (!followed) { s.addOnActiveSessionsChangedListener(players, me); followed = true; } l = s.getActiveSessions(me); } catch (SecurityException e) { /* accès retiré entre-temps */ }
        if (l == null) forgetMedia(); follow(l);
    }
    private void forgetMedia() { if (followed) ((MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE)).removeOnActiveSessionsChangedListener(players); followed = false; }
    /** Garde l'appli qui joue ; à défaut, celle qui donne un titre. Certaines, comme ZLink, ouvrent une session vide. */
    private void follow(List<MediaController> l) {
        MediaController best = null; int top = -1; if (l != null) for (MediaController m : l) { PlaybackState s = m.getPlaybackState(); int n = (s != null && s.getState() == PlaybackState.STATE_PLAYING ? 2 : 0) + (title(m.getMetadata()).length() > 0 ? 1 : 0); if (n > top) { top = n; best = m; } }
        if (media != null) media.unregisterCallback(song); media = best; if (media != null) media.registerCallback(song); showSong(media == null ? null : media.getMetadata()); showState(media == null ? null : media.getPlaybackState());
    }
    private static String title(MediaMetadata m) { String t = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE); return t == null ? "" : t; }
    private void showSong(MediaMetadata m) {
        String a = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST); panel.title = title(m); panel.artist = a == null ? "" : a; panel.player.length = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        Bitmap b = null; if (m != null && p.cover) for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) if (b == null) b = m.getBitmap(k);
        try { panel.player.cover = b == null ? null : cover(b); } catch (RuntimeException e) { panel.player.cover = null; /* image illisible */ } redraw();
    }
    private void showState(PlaybackState s) {
        panel.playing = s != null && s.getState() == PlaybackState.STATE_PLAYING; long t = s == null ? 0 : Math.max(0, s.getPosition()); if (panel.playing && s.getLastPositionUpdateTime() > 0) t += SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime(); panel.player.position = t; panel.player.at = now(); redraw();
    }
    /** la pochette, recadrée en carré, réduite et aux coins arrondis */
    private static Bitmap cover(Bitmap b) {
        int s = 300; float k = s / (float) Math.min(b.getWidth(), b.getHeight()); Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); android.graphics.Matrix x = new android.graphics.Matrix(); x.setScale(k, k); x.postTranslate((s - b.getWidth() * k) / 2, (s - b.getHeight() * k) / 2);
        android.graphics.BitmapShader g = new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP); g.setLocalMatrix(x); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); q.setShader(g); new Canvas(out).drawRoundRect(new RectF(0, 0, s, s), 34, 34, q); return out;
    }
    @Override public void media(int c) { if (!mediaAllowed()) { act(Ui.NOTIF_ACCESS); return; } if (media == null) { watchMedia(); if (media == null) return; } MediaController.TransportControls t = media.getTransportControls(); if (c == 0) t.skipToPrevious(); else if (c == 2) t.skipToNext(); else if (panel.playing) t.pause(); else t.play(); }
    private final LocationListener fix = new LocationListener() { @Override public void onLocationChanged(Location l) { float v = l.hasSpeed() ? l.getSpeed() * 3.6f : 0; if (Math.round(v) != Math.round(panel.kmh)) { panel.kmh = v < 2 ? 0 : v; redraw(); } } @Override public void onStatusChanged(String s, int i, Bundle b) { } @Override public void onProviderEnabled(String s) { } @Override public void onProviderDisabled(String s) { panel.kmh = -1; redraw(); } };
    private void watchSpeed() { stopSpeed(); if (!p.speed || !visible) return; try { if (gps == null) gps = (LocationManager) getSystemService(LOCATION_SERVICE); gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, fix); gpsOn = true; } catch (RuntimeException e) { panel.kmh = -1; } }
    private void stopSpeed() { if (gpsOn) { gps.removeUpdates(fix); gpsOn = false; } }

    // ---------- divers ----------
    @Override public long nanos() { return System.nanoTime(); }
    @Override public byte[] bytes(String n) { try { InputStream i = getAssets().open(n); ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 15); byte[] b = new byte[1 << 15]; int k; while ((k = i.read(b)) > 0) o.write(b, 0, k); i.close(); return o.toByteArray(); } catch (IOException e) { throw new RuntimeException(e); } }
    private int pick(String k, int or, int n) { int v = sp.getInt(k, or); return v < 0 || v >= n ? or : v; }
    /** quand jouer l'animation ; les premières versions ne savaient dire que oui ou non */
    static int film(SharedPreferences s) { int v = s.getInt("anim", s.getBoolean("film", true) ? Prefs.ALWAYS : Prefs.NEVER); return v < 0 || v >= Prefs.FILMS.length ? Prefs.ALWAYS : v; }
    private Prefs load() { Prefs q = new Prefs(); q.light = sp.getInt("light", q.light); q.slab = Math.min(Prefs.SLABS.length - 1, sp.getInt("slab", 0)); q.date = sp.getBoolean("date", q.date); q.h24 = sp.getBoolean("h24", q.h24); q.music = sp.getBoolean("music", q.music); q.cover = sp.getBoolean("cover", q.cover); q.spot = pick("spot", q.spot, Prefs.SPOTS.length); q.speed = sp.getBoolean("speed", q.speed); q.shortcuts = sp.getBoolean("shortcuts", q.shortcuts); q.full = sp.getBoolean("full", q.full); q.lite = sp.getBoolean("allege", q.lite); q.clockFront = sp.getBoolean("clockFront", q.clockFront); q.autoOpen = sp.getBoolean("autoOpen", q.autoOpen); q.carTap = sp.getBoolean("carTap", q.carTap); q.center = sp.getString("center", ""); q.yaw = sp.getFloat("yaw", q.yaw); q.customModel = sp.getBoolean("customModel", false); q.film = film(sp); q.sense = sp.getBoolean("sense", q.sense); q.trunk = sp.getBoolean("trunk", q.sense); q.reverse = sp.getBoolean("reverse", q.sense); q.rpm = sp.getBoolean("rpm", q.rpm); q.outside = sp.getBoolean("outside", q.outside); q.turn = sp.getBoolean("turn", q.turn); q.signals = sp.getString("signals", ""); q.plate = sp.getString("plate", q.plate); q.night = pick("night", 0, Prefs.NIGHTS.length); q.plateKind = pick("plateKind", q.plateKind, 3); q.plateBack = pick("plateBack", 0, Plate.BACKS.length); q.number = sp.getString("number", q.number); String d = sp.getString("dept", q.dept); if (Plate.known(d)) q.dept = d; q.bands = sp.getBoolean("bands", q.bands); for (String s : sp.getString("favs", "").split("\n")) if (s.length() > 0) q.favs.add(s); return q; }
    private void save() { StringBuilder f = new StringBuilder(); for (String s : p.favs) f.append(s).append('\n'); sp.edit().putInt("light", p.light).putInt("slab", p.slab).putBoolean("date", p.date).putBoolean("h24", p.h24).putBoolean("music", p.music).putBoolean("cover", p.cover).putInt("spot", p.spot).putBoolean("speed", p.speed).putBoolean("shortcuts", p.shortcuts).putBoolean("full", p.full).putBoolean("allege", p.lite).putBoolean("clockFront", p.clockFront).putBoolean("autoOpen", p.autoOpen).putBoolean("carTap", p.carTap).putString("center", p.center).putFloat("yaw", p.yaw).putBoolean("customModel", p.customModel).putInt("anim", p.film).putBoolean("sense", p.sense).putBoolean("trunk", p.trunk).putBoolean("reverse", p.reverse).putBoolean("rpm", p.rpm).putBoolean("outside", p.outside).putBoolean("turn", p.turn).putString("signals", p.signals).putString("plate", p.plate).putInt("night", p.night).putInt("plateKind", p.plateKind).putInt("plateBack", p.plateBack).putString("number", p.number).putString("dept", p.dept).putBoolean("bands", p.bands).putString("favs", f.toString()).apply(); }

    /** Lissage 4× si le GPU le propose, sinon configuration simple. */
    private static final class Chooser implements GLSurfaceView.EGLConfigChooser {
        @Override public EGLConfig chooseConfig(EGL10 e, EGLDisplay d) {
            int[][] want = {{8, 24, 4}, {8, 16, 4}, {8, 24, 2}, {8, 16, 2}, {8, 24, 0}, {8, 16, 0}, {5, 16, 0}}; int[] n = new int[1]; EGLConfig[] c = new EGLConfig[1];
            for (int[] w : want) { int[] a = {EGL10.EGL_RED_SIZE, w[0], EGL10.EGL_GREEN_SIZE, w[0], EGL10.EGL_BLUE_SIZE, w[0], EGL10.EGL_DEPTH_SIZE, w[1], EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_SAMPLE_BUFFERS, w[2] > 0 ? 1 : 0, EGL10.EGL_SAMPLES, w[2], EGL10.EGL_NONE}; if (e.eglChooseConfig(d, a, c, 1, n) && n[0] > 0) return c[0]; } throw new IllegalArgumentException("EGL");
        }
    }
}
