package com.liancan.billiardx;

import android.content.SharedPreferences;

/** 框架适配层：同一套注入逻辑同时跑在 libxposed 与经典 Xposed API 上。 */
abstract class HookApi {

    interface UrlSink { void onCall(String url, Object view); }

    interface ResumeSink { void onCall(Object activity); }

    abstract SharedPreferences prefs();

    abstract void log(String msg);

    abstract void logError(String msg, Throwable t);

    /** hook 目标类里所有 loadUrl(String...) 形态的方法 */
    abstract void hookUrlLoader(Class<?> cls, UrlSink sink);

    /** hook Activity.onResumed */
    abstract void hookResume(Class<?> activityClass, ResumeSink sink);
}
