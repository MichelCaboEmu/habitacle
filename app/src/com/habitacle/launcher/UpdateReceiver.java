package com.habitacle.launcher;

import android.content.BroadcastReceiver; import android.content.Context; import android.content.Intent;

/** Reçoit les réponses d'Android pendant une mise à jour, puis rouvre l'accueil une fois la nouvelle version en place. */
public final class UpdateReceiver extends BroadcastReceiver {
    static final String INSTALL = "com.habitacle.launcher.INSTALL";
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) try { c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* Android refuse : l'accueil revient au prochain appui */ }
        else if (INSTALL.equals(i.getAction()) && MainActivity.shown != null) MainActivity.shown.installStatus(i);
    }
}
