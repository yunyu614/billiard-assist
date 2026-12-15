package com.liancan.billiardx;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** 环形日志，供设置页导出。 */
public final class GameLog {

    private static final int MAX = 200;
    private static final ArrayDeque<String> BUF = new ArrayDeque<>();
    private static final SimpleDateFormat F = new SimpleDateFormat("HH:mm:ss", Locale.US);

    public static void add(String s) {
        synchronized (BUF) {
            BUF.addFirst(F.format(new Date()) + "  " + s);
            while (BUF.size() > MAX) BUF.removeLast();
        }
    }

    public static String dump() {
        StringBuilder sb = new StringBuilder();
        synchronized (BUF) {
            for (String s : BUF) sb.append(s).append('\n');
        }
        return sb.length() == 0 ? "（暂无日志）" : sb.toString();
    }
}
