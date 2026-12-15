package com.liancan.billiardx;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** 经典 Xposed 入口（LSPosed 等各分支都支持）。 */
public final class LegacyEntry implements IXposedHookLoadPackage {

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!BilliardsModule.SOUL.equals(lpparam.packageName)) return;
        if (lpparam.classLoader == null) return;
        try {
            Injector.install(new LegacyApi("com.liancan.billiardx"), lpparam.classLoader);
        } catch (Throwable t) {
            try { de.robv.android.xposed.XposedBridge.log(t); } catch (Throwable ignored) { }
        }
    }
}
