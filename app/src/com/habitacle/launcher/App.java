package com.habitacle.launcher;

import android.graphics.Bitmap;

public final class App {
    public final String label, pkg, cls; public Bitmap icon;
    public App(String label, String pkg, String cls) { this.label = label; this.pkg = pkg; this.cls = cls; }
    public String key() { return pkg + "/" + cls; }
}
