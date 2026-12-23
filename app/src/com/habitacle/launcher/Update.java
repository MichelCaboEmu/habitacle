package com.habitacle.launcher;

import java.io.ByteArrayOutputStream; import java.io.File; import java.io.FileOutputStream; import java.io.IOException; import java.io.InputStream; import java.net.HttpURLConnection; import java.net.URL; import java.security.MessageDigest; import java.security.NoSuchAlgorithmException;
import org.json.JSONException; import org.json.JSONObject;

/** Mise à jour depuis GitHub : lit version.json, télécharge l'APK et vérifie son empreinte. Android vérifie ensuite lui-même la signature. */
public final class Update {
    private static final String REPO = "https://raw.githubusercontent.com/MichelCaboEmu/habitacle/";
    /** Chaque appli suit sa propre branche : la version expérimentale n'est jamais proposée à la version stable, ni l'inverse. */
    public static String base(String pkg) { return REPO + (pkg.endsWith(".experimental") ? "experimental/publication-experimentale/" : "main/publication/"); }
    private static final long MAX = 100L << 20;
    /** Échec dont le message peut être affiché tel quel. */
    public static final class Problem extends IOException { Problem(String m) { super(m); } }
    public interface Progress { void at(int percent); }

    public final int code; public final String name, file, sha256; public final long size;
    private Update(int code, String name, String file, String sha256, long size) { this.code = code; this.name = name; this.file = file; this.sha256 = sha256; this.size = size; }

    public static Update parse(String json) throws IOException {
        try { JSONObject o = new JSONObject(json); Update u = new Update(o.getInt("versionCode"), o.getString("versionName"), o.getString("fichier"), o.getString("sha256").toLowerCase(), o.getLong("taille"));
            if (!u.file.matches("[A-Za-z0-9_-][A-Za-z0-9._-]*\\.apk") || !u.sha256.matches("[0-9a-f]{64}") || u.size <= 0 || u.size > MAX) throw new Problem("Fiche de version invalide"); return u;
        } catch (JSONException e) { throw new Problem("Fiche de version invalide"); }
    }
    /** La version publiée si elle est plus récente que celle installée, sinon null. */
    public static Update check(String base, int installed) throws IOException {
        HttpURLConnection c = open(base + "version.json"); try { InputStream in = c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 65536) throw new Problem("Fiche de version invalide"); } Update u = parse(o.toString("UTF-8")); return u.code > installed ? u : null; } finally { c.disconnect(); }
    }
    /** Écrit l'APK dans le fichier donné ; en cas d'échec, rien ne reste sur le disque. */
    public void download(String base, File to, Progress p) throws IOException {
        boolean ok = false; HttpURLConnection c = open(base + file); try {
            InputStream in = c.getInputStream(); MessageDigest d = MessageDigest.getInstance("SHA-256"); FileOutputStream o = new FileOutputStream(to); long got = 0; int shown = -1;
            try { byte[] b = new byte[1 << 15]; int n; while ((n = in.read(b)) > 0) { got += n; if (got > size) break; o.write(b, 0, n); d.update(b, 0, n); int pc = (int) (got * 100 / size); if (pc != shown) { shown = pc; p.at(pc); } } } finally { o.close(); }
            StringBuilder h = new StringBuilder(); for (byte x : d.digest()) h.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            if (got != size || !h.toString().equals(sha256)) throw new Problem("Téléchargement incomplet, réessaie"); ok = true;
        } catch (NoSuchAlgorithmException e) { throw new Problem("Vérification impossible"); } finally { c.disconnect(); if (!ok) to.delete(); }
    }
    public String weight() { long t = Math.max(1, Math.round(size / 1e5)); return t / 10 + "," + t % 10 + " Mo"; }
    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(12000); c.setReadTimeout(20000); c.setUseCaches(false); c.setRequestProperty("Accept-Encoding", "identity"); int s = c.getResponseCode(); if (s == 200) return c; c.disconnect(); throw new Problem(s == 404 ? "Aucune version publiée pour l’instant" : "GitHub ne répond pas (" + s + ")");
    }
}
