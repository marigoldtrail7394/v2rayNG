package com.reyhon.autoclicker;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences("clicker", Context.MODE_PRIVATE);
    }
    public static int cps(Context c) { return get(c).getInt("cps", 10); }
    public static int jitter(Context c) { return get(c).getInt("jitter", 0); }
    public static int countLimit(Context c) { return get(c).getInt("count", 0); }
    public static int hold(Context c) { return get(c).getInt("hold", 1); }
    public static int points(Context c) { return get(c).getInt("points", 1); }
    // mode: 0 tap, 1 long-press, 2 swipe (point1 -> point2), 3 macro
    public static int mode(Context c) { return get(c).getInt("mode", 0); }
    public static int swipeDur(Context c) { return get(c).getInt("swipeDur", 300); }
    public static int offset(Context c) { return get(c).getInt("offset", 0); }
    public static int delaySec(Context c) { return get(c).getInt("delaySec", 0); }
    public static int autoStopMin(Context c) { return get(c).getInt("autoStopMin", 0); }
    public static int macroRepeat(Context c) { return get(c).getInt("macroRepeat", 0); }
    public static String macro(Context c) { return get(c).getString("macro", ""); }
    public static String lastError(Context c) { return get(c).getString("lastError", ""); }
    public static void setLastError(Context c, String e) {
        get(c).edit().putString("lastError", e == null ? "" : e).apply();
    }
}
