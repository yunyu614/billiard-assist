package com.liancan.billiardx;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** 定位游戏页 WebView、注入/拆除三段 JS。框架差异由 HookApi 抹平。 */
final class Injector {

    private static final long TICK_MS = 1500L;

    private static final String STATUS_JS =
            "(window.__vsAimOverlay&&window.__vsAimOverlay.stats)?window.__vsAimOverlay.stats.status:null";

    private static final String CLEANUP_JS =
            "(function(){try{var o=window.__vsAimOverlay;if(o)o.stop();"
            + "var c=document.getElementById('vsoul-billiards-trajectory');if(c)c.remove();"
            + "delete window.__vsAimOverlay;delete window.__vsBilliardsMath;delete window.__vsProbe;"
            + "return 'cleaned';}catch(e){return 'err';}})()";

    private static HookApi api;
    private static Handler ui;
    private static volatile WeakReference<Object> target = new WeakReference<>(null);
    private static volatile String targetUrl;
    private static volatile boolean injected;
    private static volatile int injectCount;
    private static volatile boolean installed;
    private static String script;

    static void install(HookApi a, ClassLoader cl) {
        if (installed) return;
        installed = true;
        api = a;
        Prefs.bind(a);
        ui = new Handler(Looper.getMainLooper());

        for (String cls : new String[]{"android.webkit.WebView", "com.tencent.smtt.sdk.WebView"}) {
            try {
                hookLoader(Class.forName(cls, false, cl));
            } catch (Throwable ignored) {
            }
        }
        try {
            hookActivity(Class.forName("android.app.Activity", false, cl));
        } catch (Throwable ignored) {
        }
        ui.postDelayed(tick, TICK_MS);
        api.log("注入器就绪（" + a.getClass().getSimpleName() + "）");
    }

    static void kick() {
        if (ui != null) ui.postDelayed(tick, 800);
    }

    private static void hookLoader(Class<?> cls) {
        api.hookUrlLoader(cls, new HookApi.UrlSink() {
            @Override public void onCall(String url, Object view) {
                maybeGame(url, view);
            }
        });
    }

    private static void hookActivity(Class<?> act) {
        api.hookResume(act, new HookApi.ResumeSink() {
            @Override public void onCall(Object activity) {
                if (!(activity instanceof Activity)) return;
                if (!activity.getClass().getName().contains("SoulHouse")) return;
                final Activity a = (Activity) activity;
                if (ui == null) return;
                ui.post(new Runnable() {
                    @Override public void run() { scan(a); }
                });
            }
        });
    }

    private static void maybeGame(String url, Object view) {
        if (url == null || view == null) return;
        if (!url.startsWith("http://127.0.0.1:") || !url.contains("/index.html")) return;
        target = new WeakReference<>(view);
        if (!url.equals(targetUrl)) {
            targetUrl = url;
            injected = false;
            api.log("命中游戏页 " + url);
        }
        if (ui != null) {
            ui.removeCallbacks(tick);
            ui.postDelayed(tick, 600);
        }
    }

    private static void scan(Activity a) {
        try {
            Window w = a.getWindow();
            if (w != null) walk(w.getDecorView(), 0);
        } catch (Throwable ignored) {
        }
    }

    private static void walk(View v, int depth) {
        if (v == null || depth > 60) return;
        if (v.getClass().getName().contains("WebView")) {
            String u = urlOf(v);
            if (u != null && u.startsWith("http://127.0.0.1:") && u.contains("/index.html")) {
                maybeGame(u, v);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1);
        }
    }

    private static String urlOf(View v) {
        for (String nm : new String[]{"getUrl", "getOriginalUrl"}) {
            for (Class<?> c = v.getClass(); c != null; c = c.getSuperclass()) {
                try {
                    Method m = c.getDeclaredMethod(nm);
                    m.setAccessible(true);
                    Object r = m.invoke(v);
                    if (r instanceof String) return (String) r;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static final Runnable tick = new Runnable() {
        @Override public void run() {
            try {
                Object view = target.get();
                boolean alive = view instanceof View && ((View) view).isAttachedToWindow();
                if (!alive) {
                    if (injected) api.log("WebView 已销毁");
                    injected = false;
                } else if (!Prefs.enabled()) {
                    if (injected) {
                        evaluate(view, CLEANUP_JS, null);
                        injected = false;
                        api.log("开关关闭，已拆除");
                    }
                } else if (!injected) {
                    String s = script();
                    if (s != null) {
                        evaluate(view, s, null);
                        injected = true;
                        injectCount++;
                        api.log("注入 #" + injectCount + " → " + ((View) view).getClass().getSimpleName());
                    }
                } else if (Prefs.verbose()) {
                    evaluate(view, STATUS_JS, new ValueCb() {
                        @Override public void onValue(String v) { api.log("status=" + v); }
                    });
                }
            } catch (Throwable t) {
                api.log("tick 异常 " + t.getClass().getSimpleName());
            } finally {
                if (ui != null) ui.postDelayed(this, TICK_MS);
            }
        }
    };

    private interface ValueCb { void onValue(String v); }

    private static void evaluate(Object view, String js, final ValueCb cb) {
        try {
            Method m = evalMethod(view);
            if (m == null) {
                api.log("未找到 evaluateJavascript");
                return;
            }
            Class<?> cbType = m.getParameterTypes()[1];
            Object proxy = Proxy.newProxyInstance(cbType.getClassLoader(), new Class<?>[]{cbType},
                    new InvocationHandler() {
                        @Override public Object invoke(Object p, Method mm, Object[] args) {
                            if ("onReceiveValue".equals(mm.getName()) && args != null && args.length == 1) {
                                if (cb != null && args[0] != null) cb.onValue(String.valueOf(args[0]));
                                return null;
                            }
                            if ("hashCode".equals(mm.getName())) return System.identityHashCode(p);
                            if ("equals".equals(mm.getName())) return p == args[0];
                            if ("toString".equals(mm.getName())) return "BilliardXCb";
                            return null;
                        }
                    });
            m.invoke(view, js, proxy);
        } catch (Throwable t) {
            api.log("evaluate 失败 " + t.getClass().getSimpleName());
        }
    }

    private static Method evalMethod(Object view) {
        for (Class<?> c = view.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!"evaluateJavascript".equals(m.getName())) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 2 && pt[0] == String.class && pt[1].isInterface()) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }

    static String script() {
        if (script != null) return script;
        String probe = asset("js/game-probe.js");
        String math = asset("js/billiards-path.js");
        String overlay = asset("js/billiards-overlay.js");
        if (probe == null || math == null || overlay == null) {
            if (api != null) api.log("资产缺失，注入中止");
            return null;
        }
        String cfg = "window.__bxCfg={myTurnOnly:" + Prefs.myTurnOnly()
                + ",showBounce:" + Prefs.showBounce()
                + ",showPot:" + Prefs.showPot()
                + ",lineWidth:" + Prefs.lineWidth() + "};\n";
        script = cfg + probe + "\n" + math + "\n" + overlay + "\n;'bx-ok';";
        return script;
    }

    static void invalidate() { script = null; }

    /** 从模块 APK 自身读资产（classloader 直接把 APK 当 zip 用）。 */
    private static String asset(String name) {
        InputStream in = null;
        try {
            ClassLoader cl = Injector.class.getClassLoader();
            in = cl.getResourceAsStream("assets/" + name);
            if (in == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
        }
    }
}
