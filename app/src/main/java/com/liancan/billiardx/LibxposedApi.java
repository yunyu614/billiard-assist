package com.liancan.billiardx;

import android.content.SharedPreferences;
import android.util.Log;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/** libxposed API 101/102 实现。 */
final class LibxposedApi extends HookApi {

    private final XposedModule module;

    LibxposedApi(XposedModule module) { this.module = module; }

    @Override SharedPreferences prefs() {
        try {
            return module.getRemotePreferences(BilliardsModule.PREFS);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override void log(String msg) {
        GameLog.add(msg);
        module.log(Log.INFO, BilliardsModule.TAG, msg);
    }

    @Override void logError(String msg, Throwable t) {
        GameLog.add(msg);
        module.log(Log.ERROR, BilliardsModule.TAG, msg, t);
    }

    @Override void hookUrlLoader(Class<?> cls, final UrlSink sink) {
        for (final Method m : cls.getDeclaredMethods()) {
            if (!"loadUrl".equals(m.getName())) continue;
            if (m.getParameterCount() < 1 || m.getParameterTypes()[0] != String.class) continue;
            try {
                module.hook(m).setExceptionMode(XposedInterface.ExceptionMode.PASSTHROUGH)
                        .intercept(new XposedInterface.Hooker() {
                            @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                try {
                                    Object a = chain.getArg(0);
                                    if (a instanceof String) sink.onCall((String) a, chain.getThisObject());
                                } catch (Throwable ignored) {
                                }
                                return chain.proceed();
                            }
                        });
            } catch (Throwable ignored) {
            }
        }
    }

    @Override void hookResume(Class<?> activityClass, final ResumeSink sink) {
        try {
            Method m = activityClass.getDeclaredMethod("onResumed");
            module.hook(m).intercept(new XposedInterface.Hooker() {
                @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object r = chain.proceed();
                    try { sink.onCall(chain.getThisObject()); } catch (Throwable ignored) { }
                    return r;
                }
            });
        } catch (Throwable ignored) {
        }
    }
}
