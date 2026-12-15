package com.liancan.billiardx;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/** 统一的暗色卡片风格。 */
public final class Theme {
    public static final int BG = Color.parseColor("#0A1216");
    public static final int BG_TOP = Color.parseColor("#0E2A24");
    public static final int CARD = Color.parseColor("#121F27");
    public static final int CARD_HI = Color.parseColor("#16272F");
    public static final int STROKE = Color.parseColor("#1E303A");
    public static final int ACCENT = Color.parseColor("#35E0A1");
    public static final int CYAN = Color.parseColor("#63F5FF");
    public static final int GOLD = Color.parseColor("#FFD45A");
    public static final int DANGER = Color.parseColor("#FF5263");
    public static final int TEXT = Color.parseColor("#EDF6F9");
    public static final int SUB = Color.parseColor("#8AA3B0");
    public static final int FAINT = Color.parseColor("#5C7280");

    private Theme() { }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable round(Context c, int color, float radius, int strokeWidth, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        if (strokeWidth > 0) d.setStroke(Math.max(1, dp(c, strokeWidth)), strokeColor);
        return d;
    }

    public static GradientDrawable card(Context c) {
        return round(c, CARD, 20, 1, STROKE);
    }

    public static GradientDrawable chip(Context c, int color) {
        return round(c, color, 40, 0, 0);
    }

    public static GradientDrawable hero(Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#15453A"), Color.parseColor("#0A1216")});
        d.setCornerRadius(dp(c, 24));
        d.setStroke(Math.max(1, dp(c, 1)), Color.parseColor("#1F4A3F"));
        return d;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }
}
