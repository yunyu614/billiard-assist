package com.liancan.billiardx;

import android.util.Log;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/** libxposed API 101/102 入口；只对 Soul 生效。 */
public final class BilliardsModule extends XposedModule {

    public static final String TAG = "BilliardX";
    public static final String SOUL = "cn.soulapp.android";
    public static final String PREFS = "billiardx";

    private final Set<ClassLoader> installed = Collections.newSetFromMap(new WeakHashMap<ClassLoader, Boolean>());

    @Override
    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam param) {
        if (!SOUL.equals(param.getPackageName())) return;
        ClassLoader cl = param.getDefaultClassLoader();
        if (cl == null || !installed.add(cl)) return;
        try {
            Injector.install(new LibxposedApi(this), cl);
            log(Log.INFO, TAG, "libxposed 入口已加载");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "初始化失败", t);
        }
    }

    @Override
    public void onPackageReady(XposedModuleInterface.PackageReadyParam param) {
        if (!SOUL.equals(param.getPackageName())) return;
        Injector.kick();
    }
}
