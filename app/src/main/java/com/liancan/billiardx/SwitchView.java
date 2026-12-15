package com.liancan.billiardx;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** 自绘开关（不用 AndroidX）。 */
final class SwitchView extends View {

    interface OnChange { void onChange(boolean checked); }

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private boolean checked;
    private float anim = 0f;
    private OnChange listener;

    SwitchView(Context c) {
        super(c);
        knob.setColor(0xFFFFFFFF);
        knob.setShadowLayer(Theme.dp(c, 2), 0, Theme.dp(c, 1), 0x55000000);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    void setChecked(boolean v) {
        checked = v;
        anim = v ? 1f : 0f;
        invalidate();
    }

    boolean isChecked() { return checked; }

    void setOnChange(OnChange l) { listener = l; }

    void toggle() {
        setChecked(!checked, true);
        if (listener != null) listener.onChange(checked);
    }

    private void setChecked(boolean v, boolean animate) {
        if (checked == v) return;
        checked = v;
        if (animate) {
            ValueAnimator a = ValueAnimator.ofFloat(anim, v ? 1f : 0f);
            a.setDuration(160);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator animation) {
                    anim = (Float) animation.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        } else {
            anim = v ? 1f : 0f;
            invalidate();
        }
    }

    @Override protected void onMeasure(int w, int h) {
        int W = Theme.dp(getContext(), 48), H = Theme.dp(getContext(), 28);
        setMeasuredDimension(W, H);
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight(), r = h / 2f;
        int c = blend(Theme.dp(getContext(), 1) > 0 ? 0xFF24343D : 0, Theme.ACCENT, anim);
        track.setColor(c);
        rect.set(0, 0, w, h);
        cv.drawRoundRect(rect, r, r, track);
        float pad = Theme.dp(getContext(), 3);
        float kr = r - pad;
        float cx = pad + kr + (w - 2 * pad - 2 * kr) * anim;
        cv.drawCircle(cx, h / 2f, kr, knob);
    }

    private static int blend(int from, int to, float t) {
        int fr = (from >> 16) & 0xFF, fg = (from >> 8) & 0xFF, fb = from & 0xFF;
        int tr = (to >> 16) & 0xFF, tg = (to >> 8) & 0xFF, tb = to & 0xFF;
        int r = (int) (fr + (tr - fr) * t), g = (int) (fg + (tg - fg) * t), b = (int) (fb + (tb - fb) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
