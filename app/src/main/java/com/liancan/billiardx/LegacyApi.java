package com.liancan.billiardx;

import android.content.SharedPreferences;

import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** 经典 de.robv Xposed API 实现（LSPosed / 各种分支都认）。 */
final class LegacyApi extends HookApi {

    private final String modulePkg;
    private XSharedPreferences sp;

    LegacyApi(String modulePkg) { this.modulePkg = modulePkg; }

    @Override SharedPreferences prefs() {
        try {
            if (sp == null) sp = new XSharedPreferences(modulePkg, BilliardsModule.PREFS);
            sp.reload();
            return sp;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override void log(String msg) {
        GameLog.add(msg);
        try { XposedBridge.log("[BilliardX] " + msg); } catch (Throwable ignored) { }
    }

    @Override void logError(String msg, Throwable t) {
        GameLog.add(msg + " " + t);
        try { XposedBridge.log("[BilliardX] " + msg); XposedBridge.log(t); } catch (Throwable ignored) { }
    }

    @Override void hookUrlLoader(Class<?> cls, final UrlSink sink) {
        for (final Method m : cls.getDeclaredMethods()) {
            if (!"loadUrl".equals(m.getName())) continue;
            if (m.getParameterCount() < 1 || m.getParameterTypes()[0] != String.class) continue;
            try {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            Object a = param.args[0];
                            if (a instanceof String) sink.onCall((String) a, param.thisObject);
                        } catch (Throwable ignored) {
                        }
                    }
                });
            } catch (Throwable ignored) {
            }
        }
    }

    @Override void hookResume(Class<?> activityClass, final ResumeSink sink) {
        try {
            XposedHelpers.findAndHookMethod(activityClass, "onResumed", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    try { sink.onCall(param.thisObject); } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) {
        }
    }
}
