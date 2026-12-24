package com.habitacle.launcher;

import android.content.BroadcastReceiver; import android.content.Context; import android.content.Intent;

/** Reçoit les réponses d'Android pendant une mise à jour, puis rouvre l'accueil une fois la nouvelle version en place. */
public final class UpdateReceiver extends BroadcastReceiver {
    static final String INSTALL = "com.habitacle.launcher.INSTALL";
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) Habitacle.show(c);
        else if (INSTALL.equals(i.getAction()) && MainActivity.shown != null) MainActivity.shown.installStatus(i);
    }
}
