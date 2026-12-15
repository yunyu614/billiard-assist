package com.liancan.billiardx;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;

public class MainActivity extends Activity {

    private SharedPreferences sp;
    private TextView statusChip;
    private TextView statusLine;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences(BilliardsModule.PREFS, MODE_PRIVATE);

        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Theme.BG);
        sc.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        Theme.pad(root, this, 16, 18, 16, 34);
        root.addView(hero());
        root.addView(mainCard());
        root.addView(displayCard());
        root.addView(guideCard());
        root.addView(aboutCard());
        root.addView(logCard());
        root.addView(footer());

        sc.addView(root);
        setContentView(sc);
    }

    // ---------------- hero ----------------
    private View hero() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(Theme.hero(this));
        Theme.pad(h, this, 18, 18, 18, 16);
        cardMargin(h);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        int s = Theme.dp(this, 52);
        top.addView(logo, new LinearLayout.LayoutParams(s, s));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(Theme.dp(this, 12), 0, 0, 0);
        titles.addView(Theme.text(this, "桌球辅助", 22, Theme.TEXT, true));
        titles.addView(Theme.text(this, "by " + AppInfo.AUTHOR + " · v" + AppInfo.VERSION, 12, Theme.SUB, false));
        top.addView(titles);

        LinearLayout.LayoutParams flex = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(new View(this), flex);

        statusChip = Theme.text(this, "", 11.5f, Color.parseColor("#062019"), true);
        Theme.pad(statusChip, this, 10, 4, 10, 4);
        top.addView(statusChip);
        h.addView(top);

        statusLine = Theme.text(this, "", 12, Theme.SUB, false);
        statusLine.setPadding(0, Theme.dp(this, 14), 0, 0);
        h.addView(statusLine);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, Theme.dp(this, 12), 0, 0);
        chips.addView(chip("作用域 cn.soulapp.android", Theme.round(this, 0x1A35E0A1, 40, 0, 0), Theme.ACCENT));
        chips.addView(space(8));
        chips.addView(chip("不含自动击球", Theme.round(this, 0x1A63F5FF, 40, 0, 0), Theme.CYAN));
        h.addView(chips);
        return h;
    }

    private TextView chip(String text, GradientDrawable bg, int color) {
        TextView t = Theme.text(this, text, 11, color, false);
        t.setBackground(bg);
        Theme.pad(t, this, 10, 5, 10, 5);
        return t;
    }

    private View space(int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(Theme.dp(this, dp), 1));
        return v;
    }

    private void refreshStatus() {
        if (statusChip == null) return;
        boolean on = sp.getBoolean("enabled", true);
        statusChip.setText(on ? "已开启" : "已暂停");
        statusChip.setBackground(Theme.chip(this, on ? Theme.ACCENT : Theme.GOLD));
        statusLine.setText(on
                ? "去 LSPosed 里勾选本模块并作用域选中 Soul，重启 Soul 后进桌球对局即可出线。"
                : "开关已关闭，Soul 里不会画任何东西；重新打开后下一局生效。");
    }

    // ---------------- cards ----------------
    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Theme.card(this));
        Theme.pad(l, this, 16, 8, 16, 10);
        cardMargin(l);
        return l;
    }

    private void cardMargin(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Theme.dp(this, 14);
        v.setLayoutParams(lp);
    }

    private View mainCard() {
        LinearLayout c = card();
        c.addView(row("台球辅助线", "瞄准时叠加母球轨迹、目标球分支、反弹段与落袋预测",
                toggle("enabled", true, new SwitchView.OnChange() {
                    @Override public void onChange(boolean checked) { refreshStatus(); }
                })));
        return c;
    }

    private View displayCard() {
        LinearLayout c = card();
        c.addView(section("显示"));
        c.addView(row("只给自己的回合", "对手回合不画线，少挡视线", toggle("my_turn_only", false, null)));
        c.addView(divider());
        c.addView(row("显示反弹段", "库边反弹之后的预测路径", toggle("show_bounce", true, null)));
        c.addView(divider());
        c.addView(row("落袋标注", "袋口画圈并标注「预测落袋」", toggle("show_pot", true, null)));
        c.addView(divider());
        c.addView(widthRow());
        return c;
    }

    private View guideCard() {
        LinearLayout c = card();
        c.addView(section("接入三步"));
        c.addView(step("1", "LSPosed 模块页启用「桌球辅助」"));
        c.addView(step("2", "作用域里勾选 Soul"));
        c.addView(step("3", "强制停止 Soul 再打开，进入桌球对局"));
        Button open = button("打开 LSPosed 管理器", new View.OnClickListener() {
            @Override public void onClick(View v) {
                String[] pkgs = {"org.lsposed.manager", "me.weishu.kernelsu", "com.topjohnwu.magisk"};
                for (String p : pkgs) {
                    Intent i = getPackageManager().getLaunchIntentForPackage(p);
                    if (i != null) {
                        startActivity(i);
                        return;
                    }
                }
                Toast.makeText(MainActivity.this, "没找到管理器，请手动打开", Toast.LENGTH_SHORT).show();
            }
        });
        c.addView(open);
        return c;
    }

    private View aboutCard() {
        LinearLayout c = card();
        c.addView(section("关于与声明"));
        c.addView(linkRow("作者", AppInfo.AUTHOR, AppInfo.GITHUB_USER));
        c.addView(divider());
        c.addView(linkRow("项目主页", AppInfo.GITHUB_REPO.replace("https://", ""), AppInfo.GITHUB_REPO));
        c.addView(divider());
        TextView d = Theme.text(this, AppInfo.DISCLAIMER, 11.5f, Theme.FAINT, false);
        d.setLineSpacing(Theme.dp(this, 3), 1f);
        d.setPadding(0, Theme.dp(this, 12), 0, Theme.dp(this, 8));
        c.addView(d);
        c.addView(Theme.text(this, "MIT License · 与 Soul 官方无任何关联", 11f, Theme.FAINT, false));
        return c;
    }

    private View logCard() {
        LinearLayout c = card();
        c.addView(section("运行日志"));
        TextView lv = Theme.text(this, GameLog.dump(), 11.5f, Theme.SUB, false);
        lv.setTypeface(android.graphics.Typeface.MONOSPACE);
        lv.setMaxLines(6);
        lv.setPadding(0, Theme.dp(this, 6), 0, Theme.dp(this, 10));
        c.addView(lv);
        c.addView(button("导出日志", new View.OnClickListener() {
            @Override public void onClick(View v) { exportLog(); }
        }));
        return c;
    }

    private View footer() {
        TextView t = Theme.text(this, "桌面轨迹算法参考公开台球物理模型实现 · 无网络权限 · 不上传任何数据",
                11, Theme.FAINT, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Theme.dp(this, 4), 0, 0);
        return t;
    }

    // ---------------- rows ----------------
    private TextView section(String s) {
        TextView t = Theme.text(this, s, 12.5f, Theme.ACCENT, true);
        t.setPadding(0, Theme.dp(this, 10), 0, Theme.dp(this, 2));
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(0x14FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, Theme.dp(this, 0.6f)));
        v.setLayoutParams(lp);
        return v;
    }

    private View row(String title, String sub, View right) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, Theme.dp(this, 14), 0, Theme.dp(this, 14));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Theme.text(this, title, 15f, Theme.TEXT, false));
        TextView s = Theme.text(this, sub, 11.5f, Theme.SUB, false);
        s.setPadding(0, Theme.dp(this, 3), 0, 0);
        texts.addView(s);
        l.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) l.addView(right);
        return l;
    }

    private View linkRow(String title, String value, final String url) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, Theme.dp(this, 14), 0, Theme.dp(this, 14));
        l.addView(Theme.text(this, title, 14.5f, Theme.TEXT, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = Theme.text(this, value + "  ›", 12.5f, Theme.CYAN, false);
        l.addView(v);
        l.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, url, Toast.LENGTH_LONG).show();
                }
            }
        });
        return l;
    }

    private View step(String no, String text) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, Theme.dp(this, 7), 0, Theme.dp(this, 7));
        TextView n = Theme.text(this, no, 11, Color.parseColor("#062019"), true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(Theme.chip(this, Theme.CYAN));
        int s = Theme.dp(this, 20);
        n.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        TextView t = Theme.text(this, text, 13, Theme.SUB, false);
        t.setPadding(Theme.dp(this, 10), 0, 0, 0);
        l.addView(n);
        l.addView(t);
        return l;
    }

    private SwitchView toggle(final String key, boolean def, final SwitchView.OnChange extra) {
        SwitchView sv = new SwitchView(this);
        sv.setChecked(sp.getBoolean(key, def));
        sv.setOnChange(new SwitchView.OnChange() {
            @Override public void onChange(boolean checked) {
                sp.edit().putBoolean(key, checked).apply();
                if (extra != null) extra.onChange(checked);
            }
        });
        sv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ((SwitchView) v).toggle(); }
        });
        return sv;
    }

    private View widthRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);

        Button minus = smallButton("−");
        final TextView val = Theme.text(this, String.valueOf(sp.getInt("line_width", 2)), 14, Theme.TEXT, true);
        val.setPadding(Theme.dp(this, 14), 0, Theme.dp(this, 14), 0);
        Button plus = smallButton("+");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putInt("line_width", Math.max(1, sp.getInt("line_width", 2) - 1)).apply();
                val.setText(String.valueOf(sp.getInt("line_width", 2)));
            }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putInt("line_width", Math.min(4, sp.getInt("line_width", 2) + 1)).apply();
                val.setText(String.valueOf(sp.getInt("line_width", 2)));
            }
        });
        box.addView(minus);
        box.addView(val);
        box.addView(plus);
        return row("线宽", "预测线的基础粗细", box);
    }

    // ---------------- buttons ----------------
    private Button smallButton(String t) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTextColor(Theme.TEXT);
        b.setBackground(Theme.round(this, Theme.CARD_HI, 10, 0, 0));
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(Theme.dp(this, 34));
        b.setMinimumWidth(Theme.dp(this, 34));
        b.setMinHeight(Theme.dp(this, 34));
        b.setMinimumHeight(Theme.dp(this, 34));
        return b;
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(Color.parseColor("#062019"));
        b.setBackground(Theme.round(this, Theme.ACCENT, 12, 0, 0));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Theme.dp(this, 44));
        lp.topMargin = Theme.dp(this, 10);
        b.setLayoutParams(lp);
        return b;
    }

    private void exportLog() {
        try {
            File dir = new File(getExternalFilesDir(null), "logs");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "billiardx.log");
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(GameLog.dump().getBytes("UTF-8"));
            fos.close();
            Toast.makeText(this, "已导出：" + f.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "导出失败：" + t, Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
    }
}
