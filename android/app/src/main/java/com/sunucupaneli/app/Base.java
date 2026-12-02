package com.sunucupaneli.app;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Ortak renkler ve görünüm yardımcıları (arayüz kodla kurulur, ek kütüphane yok) */
public abstract class Base extends Activity {
    protected boolean dark;
    protected int cBg, cCard, cFg, cMute, cLine, cOk, cBad, cWarn, cAcc;

    protected void colors() {
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        cBg = dark ? 0xFF0F172A : 0xFFF1F5F9;
        cCard = dark ? 0xFF1E293B : 0xFFFFFFFF;
        cFg = dark ? 0xFFE2E8F0 : 0xFF0F172A;
        cMute = dark ? 0xFF94A3B8 : 0xFF64748B;
        cLine = dark ? 0xFF334155 : 0xFFE2E8F0;
        cOk = dark ? 0xFF22C55E : 0xFF16A34A;
        cBad = dark ? 0xFFF87171 : 0xFFDC2626;
        cWarn = dark ? 0xFFFBBF24 : 0xFFD97706;
        cAcc = dark ? 0xFF60A5FA : 0xFF2563EB;
    }

    protected int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    protected TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    protected GradientDrawable round(int fill, int stroke, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    protected Button button(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : cFg);
        b.setBackground(round(primary ? cAcc : cCard, primary ? 0 : cLine, 10));
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setMinHeight(dp(40));
        b.setMinimumHeight(dp(40));
        b.setMinWidth(0);
        b.setMinimumWidth(dp(44));
        b.setStateListAnimator(null);
        return b;
    }

    protected LinearLayout.LayoutParams lp(int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        return p;
    }

    protected EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextColor(cFg);
        e.setHintTextColor(cMute);
        e.setBackground(round(cCard, cLine, 10));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setInputType(type == InputType.TYPE_TEXT_VARIATION_PASSWORD ? InputType.TYPE_CLASS_TEXT | type : type == InputType.TYPE_TEXT_VARIATION_URI ? InputType.TYPE_CLASS_TEXT | type : type);
        e.setTypeface(Typeface.DEFAULT);
        return e;
    }

    protected View dot(int color) {
        View v = new View(this);
        v.setBackground(round(color, 0, 5));
        return v;
    }
}
