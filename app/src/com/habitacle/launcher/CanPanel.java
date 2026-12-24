package com.habitacle.launcher;

import android.graphics.Canvas; import android.graphics.Paint;

/** « Infos de la voiture » : ce que la voiture transmet et ce que l'accueil en montre, l'apprentissage porte par porte et le relevé de dépannage. */
final class CanPanel {
    private static final int START = 40, CLOSED = 41, SKIP = 42, RAW = 43, FORGET = 44, END = 45, SHUT = 46; // zones tactiles
    private static final String[] DO = {"Passe la marche arrière", "Ouvre la porte conducteur", "Ouvre la porte passager", "Ouvre la porte arrière gauche", "Ouvre la porte arrière droite", "Ouvre le coffre", "Ouvre le capot"};
    private final Ui ui; boolean raw; private long asked;
    CanPanel(Ui ui) { this.ui = ui; }

    private boolean learning() { return ui.can.step != Can.IDLE; } private boolean moving() { int s = ui.can.step; return s == Can.OPEN || s == Can.CLOSE || s == Can.NOTED; }
    /** où la caméra regarde, et quelles portes sont ouvertes dans la 3D : pendant l'apprentissage, la porte s'ouvre dès qu'elle est vue */
    int look(int state) { return learning() ? moving() ? 1 << ui.can.piece : 0 : state; }
    int show(int state) { return learning() ? ui.can.step == Can.CLOSE ? 1 << ui.can.piece : 0 : state; }
    boolean back() { if (raw) { raw = false; ui.scroll = 0; ui.host.redraw(); return true; } if (learning()) { ui.can.stop(); ui.scroll = 0; ui.host.redraw(); return true; } return false; }

    void draw(Canvas c) {
        if (raw) return; Can k = ui.can; if (learning()) { steps(c); return; } float u = ui.u; Prefs p = ui.p; int st = k.state(); String[] d = Can.tell(st & Can.DOORS), l = Can.tell(st & Can.LIDS); boolean strange = !k.gm && k.known() == 0;
        ui.sy = ui.wrap(c, k.frames == 0 ? "Rien reçu pour l’instant. Mets le contact et ouvre une porte : la voiture 3D doit faire pareil." : strange ? "La voiture parle, mais Habitacle ne connaît pas ce boîtier : lance l’apprentissage, plus bas." : "La voiture répond. Choisis ce qui s’affiche.", ui.sx + 48 * u, ui.sy + 32 * u, 24 * u, 34 * u, ui.fText, ui.light.panelSoft, ui.sr2 - ui.sx - 96 * u) - 8 * u;
        ui.toggle(c, "Portes", d != null ? d[0] + " " + d[1] : k.heard(Scene.AVG) ? "Fermées" : "Pas encore reçues", 10, p.sense);
        ui.toggle(c, k.knows(Scene.CAPOT) ? "Coffre et capot" : "Coffre", l != null ? l[0] + " " + l[1] : k.heard(Scene.HAYON) ? k.knows(Scene.CAPOT) ? "Fermés" : "Fermé" : "Pas encore reçu", 13, p.trunk);
        ui.toggle(c, "Marche arrière", (st & 1) == 1 ? "Enclenchée" : k.heard(Can.RECUL) ? "Au repos" : "Pas encore reçue", 14, p.reverse);
        String v = ui.gauge(Can.SPEED), g = ui.speed(); ui.toggle(c, "Vitesse", v.length() > 0 ? v + " km/h" : g.length() > 0 ? g + " km/h, par le GPS" : "Pas encore reçue ; le GPS peut la remplacer", 6, p.speed);
        v = ui.gauge(Can.RPM); ui.toggle(c, "Régime moteur", v.length() > 0 ? v + " tr/min" : "Pas encore reçu", 15, p.rpm);
        v = ui.gauge(Can.OUT); ui.toggle(c, "Température dehors", v.length() > 0 ? v.replace("°", "\u00a0°C") : "Pas encore reçue", 16, p.outside);
        ui.toggle(c, "Clignotants de la voiture 3D", k.turning(ui.host.now()) ? new String[]{"", "À gauche", "À droite", "Des deux côtés"}[k.side()] : k.blinks() ? "Éteints" : "Pas encore reçus", 17, p.turn);
        if (ui.doorAlert) { ui.head(c, "Alerte de l’autoradio"); ui.row(c, "Couper l’alerte de porte", "", Ui.H_ACT, Ui.DOOR_ALERT); ui.sy = ui.wrap(c, "Pour ne garder que celle d’Habitacle. La page du boîtier s’ouvre : à la ligne « Door Switch », choisis « Close ».", ui.sx + 48 * u, ui.sy + 18 * u, 20 * u, 28 * u, ui.fText, ui.light.panelSoft, ui.sr2 - ui.sx - 96 * u) - 8 * u; }
        ui.head(c, strange ? "Apprentissage" : "Si une porte manque"); ui.row(c, k.known() > 0 ? "Refaire l’apprentissage" : "Apprendre, porte par porte", "2 minutes", START, 0); ui.row(c, "Relevé à photographier", k.msgs.size() + (k.msgs.size() > 1 ? " signaux" : " signal"), RAW, 0); if (k.known() > 0) ui.row(c, "Oublier les signaux", "", FORGET, 0); ui.sy += 24 * u;
    }

    // ---------- apprentissage ----------
    private void steps(Canvas c) {
        Can k = ui.can; long now = ui.host.now(); int was = k.step; if (k.tick(now)) { if (was == Can.OPEN) ui.host.act(Ui.BEEP); if (k.step == Can.NOTED) ui.host.act(Ui.BEEP2); if (k.step == Can.OPEN || k.step == Can.REST) asked = now; if (k.step == Can.DONE) ui.host.changed("signals"); } if (k.step != Can.DONE && k.step != Can.READY) ui.host.later(k.step == Can.REST ? 40 : 120);
        float u = ui.u, x = ui.sx + 48 * u, max = ui.sr2 - ui.sx - 96 * u, y = ui.sy + 40 * u; int p = k.piece, ink = ui.light.panelInk, soft = ui.light.panelSoft; String t, s;
        switch (k.step) {
            case Can.READY: t = "Ferme les portes, le coffre et le capot"; s = "Contact mis, moteur arrêté, au point mort. Habitacle écoute seulement : il n’envoie rien à la voiture."; break;
            case Can.REST: t = "Ne touche à rien"; s = "Quelques secondes, pour repérer ce qui bouge tout seul."; break;
            case Can.OPEN: t = DO[p]; s = now - asked > 12000 ? "Rien n’arrive ? Cette information n’est peut-être pas transmise : passe à la suite." : p == Can.RECUL ? "Pied sur le frein, sans rouler, jusqu’au bip." : p < Scene.HAYON ? "Laisse-la ouverte jusqu’au bip." : "Laisse-le ouvert jusqu’au bip."; break;
            case Can.CLOSE: t = p == Can.RECUL ? "Vu ! Repasse au point mort" : p < Scene.HAYON ? "Vu ! Referme-la" : "Vu ! Referme-le"; s = "Deux bips quand c’est enregistré."; break;
            case Can.NOTED: t = "C’est noté"; s = ""; break;
            default: int n = Integer.bitCount(k.seen); StringBuilder l = new StringBuilder(); for (int q : Can.ORDER) if ((k.seen >> q & 1) == 0) l.append(l.length() > 0 ? ", " : "").append(Can.NAMES[q].toLowerCase(java.util.Locale.FRENCH)); t = n == 0 ? "Rien n’est arrivé" : n == 1 ? "1 signal reconnu" : n + " signaux reconnus"; s = n == 0 ? "Photographie le relevé : il dira ce que la voiture transmet." : l.length() == 0 ? "Tout est là : la voiture 3D suit maintenant la vraie." : "Pas reçu : " + l + "."; break;
        }
        if (moving()) { ui.label(c, k.position() + " sur " + Can.count(), x, y, 24 * u, ui.fText, soft, Paint.Align.LEFT, 0); y += 62 * u; } else y += 16 * u;
        y = ui.wrap(c, t, x, y, 40 * u, 50 * u, ui.fWide, ink, max); if (s.length() > 0) y = ui.wrap(c, s, x, y + 6 * u, 26 * u, 38 * u, ui.fText, soft, max);
        if (k.step == Can.REST) { float f = Math.min(1, (now - asked) / (float) Can.CALM); ui.box(c, x, y, x + max, y + 10 * u, 5 * u, ui.light.panelLine); ui.box(c, x, y, x + Math.max(10 * u, max * f), y + 10 * u, 5 * u, ink); }
    }
    private void button(Canvas c, String s, int id, boolean strong) {
        float u = ui.u, x = ui.sx + 48 * u, r = ui.sr2 - 48 * u, b = ui.h - ui.padB - 40 * u, t = b - 92 * u; int bg = strong ? ui.light.panelInk : ui.light.panelLine; ui.box(c, x, t, r, b, 24 * u, ui.down(id, 0) ? Light.mixc(bg, ui.light.panel, .2f) : bg); ui.label(c, s, (x + r) / 2, (t + b) / 2 + 11 * u, 30 * u, ui.fWide, strong ? ui.light.panel : ui.light.panelInk, Paint.Align.CENTER, 0); ui.hit(id, 0, x, t - 12 * u, r, ui.h);
    }

    // ---------- par-dessus le panneau : bouton du bas, relevé ----------
    void over(Canvas c) {
        Can k = ui.can; if (!raw) { if (k.step == Can.READY) button(c, "Tout est fermé", CLOSED, true); else if (k.step == Can.OPEN || k.step == Can.CLOSE) button(c, "Passer", SKIP, false); else if (k.step == Can.DONE) button(c, "Terminer", END, true); return; }
        float u = ui.u, m = 48 * u, top = ui.padT + 104 * u, lh = 27 * u, cw = (ui.w - 2 * m - 32 * u) / 2, y = top + 20 * u - ui.scroll; int ink = ui.light.panelInk, soft = ui.light.panelSoft; c.drawColor(ui.light.panel); ui.hit(SHUT, 0, 0, 0, ui.w, ui.h);
        c.save(); c.clipRect(0, top - 6 * u, ui.w, ui.h); String[] tech = ui.scene.card(); for (int j = 0; j < 3; j++) { String[] l = j == 0 ? k.info : j == 1 ? k.log : tech; for (int i = 0; i < l.length; i++) ui.label(c, l[i], m + j % 2 * (cw + 32 * u), y + (i + (j == 2 ? k.info.length : 0)) * lh, 20 * u, ui.fText, soft, Paint.Align.LEFT, cw); } y += Math.max(k.info.length + tech.length, k.log.length) * lh + 14 * u; int i = 0;
        for (Can.Msg q : k.msgs.values()) { float x = m + i % 2 * (cw + 32 * u), yy = y + i / 2 * lh; i++; if (yy < top - lh || yy > ui.h + lh) continue; String n = q.key.startsWith("a:") ? q.key.substring(q.key.lastIndexOf('.') + 1) : q.key; float used = ui.label(c, n, x, yy, 20 * u, ui.fText, ink, Paint.Align.LEFT, cw * .46f); ui.label(c, Can.hex(q.now, 0, 12).replaceAll("(..)(?=.)", "$1 "), x + Math.max(cw * .30f, used + 12 * u), yy, 20 * u, ui.fText, ink, Paint.Align.LEFT, cw - Math.max(cw * .30f, used + 12 * u) - 70 * u); ui.label(c, "×" + q.count, x + cw, yy, 20 * u, ui.fText, soft, Paint.Align.RIGHT, 0); }
        if (i == 0) ui.label(c, "Aucun signal reçu pour l’instant.", m, y, 24 * u, ui.fText, ink, Paint.Align.LEFT, 0); ui.scrollMax = Math.max(0, y + ui.scroll + (i + 1) / 2 * lh + 40 * u - ui.h); c.restore();
        ui.label(c, "Relevé", m, ui.padT + 66 * u, 36 * u, ui.fWide, ink, Paint.Align.LEFT, 0); ui.label(c, "Prends l’écran en photo pour le dépannage", ui.w - m - 90 * u, ui.padT + 64 * u, 22 * u, ui.fText, soft, Paint.Align.RIGHT, 0); ui.close(c, 1, ink); ui.host.later(300);
    }

    boolean tap(int id, int arg) {
        Can k = ui.can; long now = ui.host.now(); switch (id) {
            case START: k.prepare(); ui.scroll = 0; break;
            case CLOSED: k.begin(now); asked = now; break;
            case SKIP: k.skip(now); asked = now; if (k.step == Can.DONE) ui.host.changed("signals"); break;
            case END: k.stop(); ui.scroll = 0; break;
            case RAW: raw = true; ui.scroll = 0; break;
            case FORGET: k.forget(); ui.host.changed("signals"); ui.say("Signaux oubliés"); break;
            case SHUT: break;
            default: return false;
        }
        return true;
    }
}
