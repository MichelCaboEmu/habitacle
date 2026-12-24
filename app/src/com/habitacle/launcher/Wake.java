package com.habitacle.launcher;

/**
 * Veille et réveil de l'autoradio : dit quand une animation est due. Sans Android, pour être essayé sur un ordinateur.
 * Contact coupé, l'autoradio s'endort au lieu de s'éteindre. Selon les modèles, il annonce l'écran, le contact, les deux ou rien.
 * `t` : millisecondes depuis l'allumage d'Android, veille comprise. `up` : les mêmes, sans la veille profonde.
 */
public final class Wake {
    /** comment on sait que l'autoradio dort : écran éteint, contact coupé, veille profonde */
    public static final int DARK = 1, KEY = 2, DEEP = 4;
    private static final long NONE = -1, SHORT = 2000, LONG = 10000, CALM = 60000, LATE = 15000, FILM = 8000, STOP = 120000;
    private long off = NONE, due = NONE, lag = NONE, shown = -CALM, last; private int how, lastHow; private boolean stop;

    public void off(long t, long up, int why) { measure(t, up); if (off < 0) sleep(t); how |= why; due = NONE; }
    /** un réveil resté sans animation ne compte pas : la veille continue depuis son début */
    private void sleep(long t) { boolean again = waiting(t); off = again ? last : t; how = again ? lastHow : 0; }
    /** reprend une veille commencée à `since`, avant que l'appli soit fermée */
    public void restore(long since, long sinceUp, int why, long t, long up) { off = since; how = why; due = NONE; lag = since - sinceUp; measure(t, up); }
    public void forget() { off = due = NONE; }
    public boolean asleep() { return off >= 0; }
    public int how() { return off < 0 ? 0 : how; }

    /** L'écran se rallume ou le contact revient. Vrai si l'autoradio dormait vraiment. */
    public boolean on(long t, long up) {
        measure(t, up); if (off < 0) return false; long slept = t - off; boolean cut = (how & DARK) != 0 && off - shown < FILM; stop = how != DARK || slept >= STOP; last = off; lastHow = how; off = NONE;
        if (!cut && (slept < SHORT || slept < LONG && t - shown < CALM)) return false; // l'écran a cligné, ou le contact a lâché pendant le coup de démarreur
        due = t; return true;
    }
    /** L'autoradio est utilisé, écran allumé : si l'écran s'était éteint, c'est un réveil, même sans annonce. */
    public boolean lit(long t, long up) { measure(t, up); return off >= 0 && (how & DARK) != 0 && on(t, up); }
    /** le dernier réveil suivait-il un arrêt de la voiture, et pas un écran éteint un instant en roulant ? */
    public boolean stopped() { return stop; }
    public boolean waiting(long t) { return due >= 0 && t - due < LATE; }
    /** Un réveil attend-il son animation ? Ne répond oui qu'une fois. */
    public boolean take(long t) { boolean yes = waiting(t); due = NONE; return yes; }
    public void shown(long t) { shown = t; }

    /** L'écart entre les deux horloges ne grandit qu'en veille profonde : elle se voit donc toujours après coup. */
    private void measure(long t, long up) { long l = t - up; if (lag >= 0 && l - lag > SHORT) { if (off < 0) sleep(t - (l - lag)); how |= DARK | DEEP; } lag = l; }
}
