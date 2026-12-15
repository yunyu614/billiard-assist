package com.liancan.billiardx;

import android.content.SharedPreferences;

/** 统一读取设置（框架差异由 HookApi 抹平）。 */
final class Prefs {

    private static HookApi api;

    static void bind(HookApi a) { api = a; }

    static boolean enabled() { return get("enabled", true); }
    static boolean myTurnOnly() { return get("my_turn_only", false); }
    static boolean showBounce() { return get("show_bounce", true); }
    static boolean showPot() { return get("show_pot", true); }
    static int lineWidth() { return num("line_width", 2); }
    static boolean verbose() { return get("verbose", false); }

    private static boolean get(String k, boolean def) {
        try {
            SharedPreferences s = api == null ? null : api.prefs();
            return s == null ? def : s.getBoolean(k, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static int num(String k, int def) {
        try {
            SharedPreferences s = api == null ? null : api.prefs();
            return s == null ? def : s.getInt(k, def);
        } catch (Throwable t) {
            return def;
        }
    }
}
