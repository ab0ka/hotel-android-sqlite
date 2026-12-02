package com.example.hotel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

/**
 * Код арқылы құрастырылатын экрандардың «кірпіштері»: тақырып, түсініктеме, шыны
 * панель, KPI плиткалары, тұрақ жолы, батырмалар. Барлығы бір стильде.
 */
final class Screen {

    private Screen() {
    }

    static TextView display(Context c, ViewGroup parent, String text, float sp) {
        TextView t = new TextView(c);
        t.setTextAppearance(R.style.Text_Hotel_Display);
        t.setTextSize(sp);
        t.setText(text);
        t.setPadding(Ui.dp(c, 16), Ui.dp(c, 20), Ui.dp(c, 16), 0);
        parent.addView(t, matchWrap());
        return t;
    }

    /** Бөлім тақырыбы: алтын түсті, кең аралықты кішкентай бас әріптер (eyebrow). */
    static TextView section(Context c, ViewGroup parent, String text) {
        TextView t = new TextView(c);
        t.setTextAppearance(R.style.Text_Hotel_Eyebrow);
        t.setText(text);
        t.setPadding(Ui.dp(c, 16), Ui.dp(c, 30), Ui.dp(c, 16), Ui.dp(c, 10));
        parent.addView(t, matchWrap());
        return t;
    }

    static TextView caption(Context c, ViewGroup parent, String text) {
        TextView t = new TextView(c);
        t.setTextAppearance(R.style.Text_Hotel_Caption);
        t.setText(text);
        t.setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 4));
        parent.addView(t, matchWrap());
        return t;
    }

    static TextView body(Context c, ViewGroup parent, String text) {
        TextView t = new TextView(c);
        t.setTextAppearance(R.style.Text_Hotel_Body);
        t.setText(text);
        t.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 8));
        parent.addView(t, matchWrap());
        return t;
    }

    /** Шыны панель (bg_stock), ішіне жолдар қосылады. */
    static LinearLayout panel(Context c, ViewGroup parent) {
        LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundResource(R.drawable.bg_stock);
        p.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), 0);
        parent.addView(p, lp);
        return p;
    }

    /** Диаграмма жолақтарына арналған панель: ішкі көлденең шегініспен. */
    static LinearLayout barPanel(Context c, ViewGroup parent) {
        LinearLayout p = panel(c, parent);
        p.setPadding(Ui.dp(c, 16), Ui.dp(c, 2), Ui.dp(c, 16), Ui.dp(c, 2));
        return p;
    }

    /** KPI плиткаларының қатары (2 немесе 3 плитка). */
    static LinearLayout kpiRow(Context c, ViewGroup parent) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), 0);
        parent.addView(row, lp);
        return row;
    }

    /** Бір KPI плиткасы: үлкен сан және астында атауы. Басылатын болуы мүмкін. */
    static TextView kpi(Context c, LinearLayout row, String value, String label, int color) {
        LinearLayout tile = new LinearLayout(c);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackgroundResource(R.drawable.bg_stock);
        tile.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12));
        TextView v = new TextView(c);
        v.setTextAppearance(R.style.Text_Hotel_Display);
        v.setTextSize(26);
        v.setTextColor(color);
        v.setText(value);
        v.setMaxLines(1);
        TextView l = new TextView(c);
        l.setTextAppearance(R.style.Text_Hotel_Caption);
        l.setText(label);
        tile.addView(v);
        tile.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(Ui.dp(c, 4), 0, Ui.dp(c, 4), 0);
        row.addView(tile, lp);
        return v;
    }

    /** Брондау жолы: сол жақта мәтін, оң жақта сома мен күй, қажет болса әрекет батырмасы. */
    static View bookingRow(Context c, ViewGroup parent, Booking b, String line,
                           String actionText, View.OnClickListener action,
                           View.OnClickListener open) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(c, 16), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12));
        row.setBackgroundResource(R.drawable.sel_row);
        row.setOnClickListener(open);

        TextView num = new TextView(c);
        num.setTextAppearance(R.style.Text_Hotel_Display);
        num.setTextSize(22);
        num.setText(b.getRoomNumber());
        num.setMinWidth(Ui.dp(c, 54));
        row.addView(num);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(c);
        name.setTextAppearance(R.style.Text_Hotel_Serif);
        name.setTextSize(17);
        name.setText(b.getGuest());
        name.setMaxLines(1);
        TextView info = new TextView(c);
        info.setTextAppearance(R.style.Text_Hotel_Caption);
        info.setText(line);
        col.addView(name);
        col.addView(info);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (actionText != null) {
            MaterialButton btn = new MaterialButton(c, null,
                    com.google.android.material.R.attr.materialButtonStyle);
            btn.setText(actionText);
            btn.setAllCaps(false);
            btn.setTextSize(13);
            btn.setCornerRadius(Ui.dp(c, 99));
            btn.setBackgroundTintList(ColorStateList.valueOf(c.getColor(R.color.accent)));
            btn.setTextColor(c.getColor(R.color.accent_ink));
            btn.setMinHeight(Ui.dp(c, 40));
            btn.setMinimumHeight(Ui.dp(c, 40));
            btn.setInsetTop(0);
            btn.setInsetBottom(0);
            btn.setPadding(Ui.dp(c, 14), 0, Ui.dp(c, 14), 0);
            btn.setOnClickListener(action);
            row.addView(btn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    Ui.dp(c, 40)));
        }
        parent.addView(row, matchWrap());
        divider(c, parent);
        return row;
    }

    static void divider(Context c, ViewGroup parent) {
        View v = new View(c);
        v.setBackgroundColor(c.getColor(R.color.rule));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1));
        lp.setMargins(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        parent.addView(v, lp);
    }

    static TextView empty(Context c, ViewGroup parent, String text) {
        TextView t = body(c, parent, text);
        t.setAlpha(0.7f);
        t.setTypeface(Typeface.create("sans-serif", Typeface.ITALIC));
        return t;
    }

    /** Контурлы батырма (шыны пилюля). */
    static MaterialButton outlineButton(Context c, ViewGroup parent, String text,
                                        View.OnClickListener l) {
        MaterialButton b = new MaterialButton(c, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setCornerRadius(Ui.dp(c, 99));
        b.setStrokeColor(ColorStateList.valueOf(c.getColor(R.color.card_edge)));
        b.setTextColor(c.getColor(R.color.ink));
        b.setMinHeight(Ui.dp(c, 52));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), 0);
        parent.addView(b, lp);
        return b;
    }

    static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
