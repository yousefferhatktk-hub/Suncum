package com.sunucupaneli.app;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sunucudaki ajanın tarif ettiği ekranı çizer: bölümler, satırlar, işlem düğmeleri, formlar,
 * canlı çıktılı işler, metin düzenleyici ve yapay zekâ sohbeti. Masaüstündeki tüm sekmeler buradan açılır.
 */
public class PanelActivity extends Base {
    private static final int REQ_AUTH = 7;
    private Api api;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String screenId;
    private JSONObject args;
    private LinearLayout content;
    private TextView title;
    private Button refresh;
    private boolean loading, readonly;
    private Runnable afterAuth;

    public static void open(android.content.Context c, String id, JSONObject args) {
        Intent i = new Intent(c, PanelActivity.class);
        i.putExtra("ekran", id);
        i.putExtra("args", args == null ? "{}" : args.toString());
        c.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        api = new Api(this);
        colors();
        screenId = getIntent().getStringExtra("ekran");
        try { args = new JSONObject(getIntent().getStringExtra("args")); } catch (Exception e) { args = new JSONObject(); }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);
        root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(8), dp(12), dp(8));
        Button back = button("‹", false);
        back.setTextSize(22);
        back.setBackground(null);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        title = text(getIntent().getStringExtra("baslik") != null ? getIntent().getStringExtra("baslik") : "...", 19, cFg, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.START);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        refresh = button("↻", false);
        refresh.setTextSize(20);
        refresh.setOnClickListener(v -> load());
        bar.addView(refresh);
        root.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(cLine);
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        ScrollView sv = new ScrollView(this);
        sv.setTag("scroll");
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(32));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        root.setTag("root");
        setContentView(root);
        // Örnek ekran (test ve ekran görüntüsü için): --es ornek '<json>'
        String sample = getIntent().getStringExtra("ornek");
        if (sample != null) {
            try {
                JSONObject sc = new JSONObject(sample);
                if ("sohbet".equals(sc.optString("tur"))) renderChat(sc); else render(sc);
            } catch (Exception e) { throw new RuntimeException(e); }
            return;
        }
        load();
    }

    private void load() {
        if (loading) return;
        loading = true;
        refresh.setEnabled(false);
        if (content.getChildCount() == 0) {
            ProgressBar p = new ProgressBar(this);
            content.addView(p, lp(-2, -2, 40));
            content.setGravity(Gravity.CENTER_HORIZONTAL);
        }
        new Thread(() -> {
            try {
                JSONObject sc = api.screen(screenId, args);
                ui.post(() -> {
                    loading = false;
                    refresh.setEnabled(true);
                    content.setGravity(Gravity.NO_GRAVITY);
                    if ("sohbet".equals(sc.optString("tur"))) renderChat(sc);
                    else render(sc);
                });
            } catch (Api.Unauthorized e) {
                ui.post(() -> {
                    api.prefs().edit().remove("token").apply();
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    Intent i = new Intent(this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(i);
                    finish();
                });
            } catch (Exception e) {
                ui.post(() -> {
                    loading = false;
                    refresh.setEnabled(true);
                    content.removeAllViews();
                    content.setGravity(Gravity.NO_GRAVITY);
                    LinearLayout c = card(content);
                    row(c, cBad, "Yüklenemedi", e.getMessage(), null, null);
                });
            }
        }).start();
    }

    // ---- Çizim ----

    private void heading(LinearLayout into, String s) {
        TextView t = text(s.toUpperCase(new Locale("tr")), 12, cMute, true);
        t.setLetterSpacing(0.05f);
        into.addView(t, lp(-1, -2, 18));
    }

    private LinearLayout card(LinearLayout into) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(cCard, cLine, 14));
        c.setPadding(dp(14), dp(2), dp(10), dp(2));
        into.addView(c, lp(-1, -2, 8));
        return c;
    }

    private int dotColor(String n) {
        switch (n) {
            case "ok": return cOk;
            case "bad": return cBad;
            case "warn": return cWarn;
            default: return 0;
        }
    }

    private void row(LinearLayout card, int dotColor, String name, String sub, View.OnClickListener click, View.OnClickListener more) {
        if (card.getChildCount() > 0) {
            View l = new View(this);
            l.setBackgroundColor(cLine);
            card.addView(l, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));
        r.setMinimumHeight(dp(48));
        if (dotColor != 0) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(10), dp(10));
            p.rightMargin = dp(10);
            r.addView(dot(dotColor), p);
        }
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView n = text(name, 15, cFg, true);
        t.addView(n);
        if (sub != null && !sub.isEmpty()) {
            TextView st = text(sub, 13, cMute, false);
            st.setTextIsSelectable(click == null && more == null);
            t.addView(st);
        }
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (click != null) {
            TextView arrow = text("›", 22, cMute, false);
            arrow.setPadding(dp(8), 0, dp(4), 0);
            if (more == null) r.addView(arrow);
            r.setOnClickListener(click);
            r.setBackgroundResource(android.R.drawable.list_selector_background);
        }
        if (more != null) {
            Button m = button("⋯", false);
            m.setTextSize(18);
            m.setOnClickListener(more);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(48), dp(40));
            bp.leftMargin = dp(6);
            r.addView(m, bp);
            if (click == null) {
                r.setOnClickListener(more);
                r.setBackgroundResource(android.R.drawable.list_selector_background);
            }
        }
        card.addView(r);
    }

    private Button actionButton(JSONObject a) {
        Button b = button(a.optString("etiket"), false);
        if (a.optBoolean("tehlikeli")) b.setTextColor(cBad);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setOnClickListener(v -> runAction(a));
        return b;
    }

    private void addActions(LinearLayout into, JSONArray acts) {
        if (readonly || acts == null || acts.length() == 0) return;
        for (int i = 0; i < acts.length(); i++) {
            into.addView(actionButton(acts.optJSONObject(i)), lp(-1, dp(46), 8));
        }
    }

    private void render(JSONObject sc) {
        content.removeAllViews();
        readonly = sc.optBoolean("readonly");
        title.setText(sc.optString("baslik"));
        addActions(content, sc.optJSONArray("islemler"));
        JSONArray secs = sc.optJSONArray("bolumler");
        for (int i = 0; secs != null && i < secs.length(); i++) {
            JSONObject sec = secs.optJSONObject(i);
            JSONArray rows = sec.optJSONArray("satirlar");
            JSONArray acts = sec.optJSONArray("islemler");
            if ((rows == null || rows.length() == 0) && (acts == null || acts.length() == 0) && sec.optString("baslik").isEmpty()) continue;
            heading(content, sec.optString("baslik"));
            if (rows != null && rows.length() > 0) {
                LinearLayout c = card(content);
                for (int j = 0; j < rows.length(); j++) {
                    JSONObject r = rows.optJSONObject(j);
                    JSONObject ac = r.optJSONObject("ac");
                    JSONArray ra = r.optJSONArray("islemler");
                    View.OnClickListener click = ac == null ? null : v -> PanelActivity.open(this, ac.optString("ekran"), ac.optJSONObject("args"));
                    View.OnClickListener more = (ra == null || ra.length() == 0 || readonly) ? null : v -> chooser(r.optString("baslik"), ra);
                    row(c, dotColor(r.optString("nokta")), r.optString("baslik"), r.optString("alt"), click, more);
                }
            } else if (acts == null || acts.length() == 0) {
                LinearLayout c = card(content);
                row(c, 0, "Boş", null, null, null);
            }
            addActions(content, acts);
        }
    }

    private void chooser(String name, JSONArray acts) {
        String[] labels = new String[acts.length()];
        for (int i = 0; i < acts.length(); i++) labels[i] = acts.optJSONObject(i).optString("etiket");
        new AlertDialog.Builder(this).setTitle(name).setItems(labels, (d, w) -> runAction(acts.optJSONObject(w))).show();
    }

    // ---- İşlem akışı: form -> onay -> (tehlikeliyse) ekran kilidi -> çalıştır ----

    private void runAction(JSONObject a) {
        JSONArray form = a.optJSONArray("form");
        if (form != null && form.length() > 0) showForm(a, form);
        else confirmAndRun(a, copy(a.optJSONObject("args")));
    }

    private static JSONObject copy(JSONObject o) {
        try { return new JSONObject(o == null ? "{}" : o.toString()); } catch (Exception e) { return new JSONObject(); }
    }

    private void showForm(JSONObject a, JSONArray form) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(8), dp(20), dp(8));
        List<Runnable> collect = new ArrayList<>();
        JSONObject out = copy(a.optJSONObject("args"));
        for (int i = 0; i < form.length(); i++) {
            JSONObject f = form.optJSONObject(i);
            String key = f.optString("ad"), kind = f.optString("tur");
            if ("check".equals(kind)) {
                CheckBox cb = new CheckBox(this);
                cb.setText(f.optString("etiket"));
                cb.setTextColor(cFg);
                cb.setChecked(f.optBoolean("deger"));
                l.addView(cb, lp(-1, -2, 8));
                collect.add(() -> { try { out.put(key, cb.isChecked()); } catch (Exception ignored) {} });
            } else if ("select".equals(kind)) {
                l.addView(text(f.optString("etiket"), 13, cMute, false), lp(-1, -2, 10));
                JSONArray opts = f.optJSONArray("secenekler");
                List<String> vals = new ArrayList<>(), labels = new ArrayList<>();
                int sel = 0;
                for (int j = 0; opts != null && j < opts.length(); j++) {
                    JSONArray o = opts.optJSONArray(j);
                    vals.add(o.optString(0));
                    labels.add(o.optString(1));
                    if (o.optString(0).equals(f.optString("deger"))) sel = j;
                }
                Spinner sp = new Spinner(this);
                ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
                sp.setAdapter(ad);
                sp.setSelection(sel);
                l.addView(sp, lp(-1, -2, 2));
                collect.add(() -> { try { out.put(key, vals.isEmpty() ? "" : vals.get(sp.getSelectedItemPosition())); } catch (Exception ignored) {} });
            } else {
                l.addView(text(f.optString("etiket"), 13, cMute, false), lp(-1, -2, 10));
                int type = "password".equals(kind) ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                        : "number".equals(kind) ? InputType.TYPE_CLASS_NUMBER
                        : "area".equals(kind) ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
                EditText e = new EditText(this);
                e.setInputType(type);
                e.setTextColor(cFg);
                e.setHintTextColor(cMute);
                e.setBackground(round(cCard, cLine, 10));
                e.setPadding(dp(12), dp(10), dp(12), dp(10));
                Object v = f.opt("deger");
                if (v != null && v != JSONObject.NULL) e.setText(String.valueOf(v));
                if ("area".equals(kind)) {
                    e.setSingleLine(false);
                    e.setMinLines(3);
                    e.setGravity(Gravity.TOP | Gravity.START);
                    e.setTypeface(Typeface.MONOSPACE);
                } else e.setSingleLine(true);
                l.addView(e, lp(-1, -2, 4));
                collect.add(() -> { try { out.put(key, e.getText().toString()); } catch (Exception ignored) {} });
            }
            if (!f.optString("ipucu").isEmpty()) l.addView(text(f.optString("ipucu"), 12, cMute, false), lp(-1, -2, 2));
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(l);
        new AlertDialog.Builder(this)
                .setTitle(a.optString("etiket"))
                .setView(sv)
                .setPositiveButton("Tamam", (d, w) -> {
                    for (Runnable r : collect) r.run();
                    confirmAndRun(a, out);
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void confirmAndRun(JSONObject a, JSONObject runArgs) {
        Runnable go = () -> {
            if (a.optBoolean("tehlikeli")) authenticate(a.optString("etiket"), () -> execute(a.optString("op"), runArgs, a.optString("etiket"), null));
            else execute(a.optString("op"), runArgs, a.optString("etiket"), null);
        };
        String onay = a.optString("onay");
        if (onay.isEmpty()) go.run();
        else {
            AlertDialog d = new AlertDialog.Builder(this)
                    .setMessage(onay)
                    .setPositiveButton(a.optBoolean("tehlikeli") ? "Evet, yap" : "Evet", (x, w) -> go.run())
                    .setNegativeButton("Vazgeç", null)
                    .show();
            if (a.optBoolean("tehlikeli")) d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(cBad);
        }
    }

    /** Tehlikeli işlemler: telefonun ekran kilidi / parmak izi ile onay */
    private void authenticate(String why, Runnable then) {
        KeyguardManager km = getSystemService(KeyguardManager.class);
        if (km == null || !km.isDeviceSecure()) {
            then.run();
            return;
        }
        Intent i = km.createConfirmDeviceCredentialIntent("Onay gerekiyor", why);
        if (i == null) {
            then.run();
            return;
        }
        afterAuth = then;
        startActivityForResult(i, REQ_AUTH);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_AUTH) {
            Runnable r = afterAuth;
            afterAuth = null;
            if (res == RESULT_OK && r != null) r.run();
            else Toast.makeText(this, "Onaylanmadı", Toast.LENGTH_SHORT).show();
        }
    }

    interface Done { void on(JSONObject result); }

    /** İşi sunucuda başlatır, çıktısını canlı gösterir, bitince sonucu işler */
    private void execute(String op, JSONObject runArgs, String label, Done done) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        box.addView(pb, lp(-1, -2, 0));
        TextView out = new TextView(this);
        out.setTypeface(Typeface.MONOSPACE);
        out.setTextSize(12);
        out.setTextColor(cFg);
        out.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(out);
        box.addView(sv, new LinearLayout.LayoutParams(-1, dp(340)));
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(label + "...")
                .setView(box)
                .setCancelable(false)
                .setPositiveButton("Kapat", null)
                .show();
        Button close = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
        close.setText("Arka planda sürsün");
        final boolean[] finished = {false};
        final boolean[] reload = {false};
        close.setOnClickListener(v -> {
            dlg.dismiss();
            if (!finished[0]) Toast.makeText(this, "İşlem sunucuda sürüyor", Toast.LENGTH_SHORT).show();
            if (reload[0]) load();
        });
        new Thread(() -> {
            StringBuilder sb = new StringBuilder();
            try {
                String id = api.start(op, runArgs);
                int from = 0;
                while (true) {
                    JSONObject j = api.job(id, from);
                    String chunk = j.optString("cikti");
                    from = j.optInt("son", from);
                    if (!chunk.isEmpty()) {
                        sb.append(chunk);
                        if (sb.length() > 200000) sb.delete(0, sb.length() - 150000);
                        String t = sb.toString();
                        ui.post(() -> {
                            out.setText(t);
                            sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
                        });
                    }
                    if (j.optBoolean("bitti")) {
                        JSONObject r = j.optJSONObject("sonuc");
                        if (r == null) r = new JSONObject().put("hata", "Sonuç alınamadı");
                        JSONObject res = r;
                        ui.post(() -> {
                            finished[0] = true;
                            pb.setVisibility(View.GONE);
                            close.setText("Kapat");
                            dlg.setCancelable(true);
                            if (done != null) {
                                dlg.dismiss();
                                done.on(res);
                                return;
                            }
                            handleResult(res, dlg, out, sv, sb.length() > 0, label);
                            reload[0] = res.has("mesaj") || res.optBoolean("yenile");
                        });
                        return;
                    }
                    Thread.sleep(chunk.isEmpty() ? 900 : 400);
                }
            } catch (Exception e) {
                ui.post(() -> {
                    finished[0] = true;
                    pb.setVisibility(View.GONE);
                    close.setText("Kapat");
                    dlg.setTitle("Hata");
                    out.setText(sb + (sb.length() > 0 ? "\n\n" : "") + "❌ " + e.getMessage());
                    out.setTextColor(cBad);
                });
            }
        }).start();
    }

    private void handleResult(JSONObject r, AlertDialog dlg, TextView out, ScrollView sv, boolean hadOutput, String label) {
        if (r.has("hata")) {
            dlg.setTitle("Olmadı");
            out.setText((hadOutput ? out.getText() + "\n\n" : "") + "❌ " + r.optString("hata"));
            sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
            return;
        }
        if (r.has("duzenle")) {
            dlg.dismiss();
            openEditor(r.optJSONObject("duzenle"));
            return;
        }
        if (r.has("ac")) {
            dlg.dismiss();
            JSONObject ac = r.optJSONObject("ac");
            if (ac.optString("ekran").equals(screenId)) {
                args = ac.optJSONObject("args");
                load();
            } else PanelActivity.open(this, ac.optString("ekran"), ac.optJSONObject("args"));
            return;
        }
        if (r.has("metin")) {
            String t = r.optString("metin");
            dlg.setTitle(r.optString("baslik", label));
            if (r.has("kod")) t = t + (t.endsWith("\n") || t.isEmpty() ? "" : "\n") + (r.optInt("kod") == 0 ? "✅ tamam" : "⚠️ çıkış kodu " + r.optInt("kod"));
            out.setText(t.isEmpty() ? "(çıktı yok)" : t);
            sv.post(() -> sv.fullScroll(View.FOCUS_UP));
            return;
        }
        String m = r.optString("mesaj", "Tamam");
        if (!hadOutput) {
            dlg.dismiss();
            Toast.makeText(this, m, Toast.LENGTH_LONG).show();
            if (r.optBoolean("geri")) finish();
            else load();
            return;
        }
        dlg.setTitle(label);
        out.setText(out.getText() + "\n\n✅ " + m);
        sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
        if (r.optBoolean("geri")) dlg.setOnDismissListener(d -> finish());
    }

    // ---- Metin düzenleyici ----

    private void openEditor(JSONObject d) {
        Dialog dlg = new Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);
        root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));
        TextView t = text(d.optString("baslik"), 15, cFg, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.START);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Button close = button("Kapat", false);
        Button save = button("Kaydet", true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.leftMargin = dp(8);
        bar.addView(close);
        bar.addView(save, sp);
        root.addView(bar);
        EditText e = new EditText(this);
        e.setText(d.optString("icerik"));
        e.setTypeface(Typeface.MONOSPACE);
        e.setTextSize(13);
        e.setTextColor(cFg);
        e.setBackgroundColor(cCard);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setHorizontallyScrolling(true);
        e.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.addView(e, new LinearLayout.LayoutParams(-1, 0, 1));
        if (readonly) save.setVisibility(View.GONE);
        String original = d.optString("icerik");
        close.setOnClickListener(v -> {
            if (e.getText().toString().equals(original)) dlg.dismiss();
            else new AlertDialog.Builder(this).setMessage("Değişiklikler kaydedilmedi. Çıkılsın mı?").setPositiveButton("Çık", (x, w) -> dlg.dismiss()).setNegativeButton("Vazgeç", null).show();
        });
        save.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("Kaydedilsin mi?").setPositiveButton("Kaydet", (x, w) -> {
            JSONObject a = copy(d.optJSONObject("args"));
            try { a.put("icerik", e.getText().toString()); } catch (Exception ignored) {}
            execute(d.optString("op"), a, "Kaydediliyor", r -> {
                if (r.has("hata")) new AlertDialog.Builder(this).setTitle("Kaydedilemedi").setMessage(r.optString("hata")).setPositiveButton("Tamam", null).show();
                else {
                    Toast.makeText(this, r.optString("mesaj", "Kaydedildi"), Toast.LENGTH_SHORT).show();
                    dlg.dismiss();
                    load();
                }
            });
        }).setNegativeButton("Vazgeç", null).show());
        dlg.setContentView(root);
        dlg.show();
        Window w = dlg.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    // ---- Yapay zekâ sohbeti ----

    private final List<String[]> chat = new ArrayList<>();
    private LinearLayout chatList;
    private EditText chatInput;
    private Button chatSend;
    private ScrollView chatScroll;

    private void renderChat(JSONObject sc) {
        title.setText(sc.optString("baslik"));
        readonly = sc.optBoolean("readonly");
        if (chatList == null) {
            ViewGroup root = (ViewGroup) findViewById(android.R.id.content).findViewWithTag("root");
            ScrollView old = root.findViewWithTag("scroll");
            chatScroll = old;
            LinearLayout bottom = new LinearLayout(this);
            bottom.setPadding(dp(10), dp(8), dp(10), dp(10));
            bottom.setGravity(Gravity.CENTER_VERTICAL);
            bottom.setBackgroundColor(cCard);
            chatInput = new EditText(this);
            chatInput.setHint("Ne yapmak istiyorsun?");
            chatInput.setTextColor(cFg);
            chatInput.setHintTextColor(cMute);
            chatInput.setMaxLines(5);
            chatInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            chatInput.setBackground(round(cBg, cLine, 20));
            chatInput.setPadding(dp(14), dp(10), dp(14), dp(10));
            bottom.addView(chatInput, new LinearLayout.LayoutParams(0, -2, 1));
            chatSend = button("Gönder", true);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, dp(44));
            sp.leftMargin = dp(8);
            bottom.addView(chatSend, sp);
            root.addView(bottom);
            chatSend.setOnClickListener(v -> {
                String t = chatInput.getText().toString().trim();
                if (t.isEmpty()) return;
                chatInput.setText("");
                bubble(true, t, null);
                chat.add(new String[]{"user", t});
                ask();
            });
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        content.removeAllViews();
        chatList = content;
        LinearLayout top = new LinearLayout(this);
        JSONArray acts = sc.optJSONArray("islemler");
        if (acts != null && acts.length() > 0 && !readonly) {
            Button set = button("Ayarlar", false);
            set.setOnClickListener(v -> runAction(acts.optJSONObject(0)));
            top.addView(set);
        }
        Button clear = button("Yeni sohbet", false);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.leftMargin = dp(8);
        clear.setOnClickListener(v -> {
            chat.clear();
            load();
        });
        top.addView(clear, cp);
        content.addView(top, lp(-1, -2, 8));
        if (!sc.optBoolean("hazir")) {
            LinearLayout c = card(content);
            row(c, cWarn, "Önce API anahtarını girin", "Ayarlar'a basın. Gemini anahtarı Google AI Studio'dan ücretsiz alınır. Anahtar yalnızca sunucuda saklanır.", null, null);
        } else if (chat.isEmpty()) {
            bubble(false, "Merhaba! Sunucunda ne yapmak istediğini yaz. Komut önerirsem, sen \"Çalıştır\"a basmadan hiçbir şey çalışmaz.", null);
        }
        chatSend.setEnabled(!readonly && sc.optBoolean("hazir"));
    }

    private void scrollChat() {
        if (chatScroll != null) chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private LinearLayout bubble(boolean me, String t, String note) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setBackground(round(me ? cAcc : cCard, me ? 0 : cLine, 14));
        TextView tv = text(t, 15, me ? 0xFFFFFFFF : cFg, false);
        tv.setTextIsSelectable(true);
        b.addView(tv);
        if (note != null) b.addView(text(note, 11, cWarn, false), lp(-2, -2, 4));
        LinearLayout.LayoutParams p = lp(-2, -2, 8);
        p.gravity = me ? Gravity.END : Gravity.START;
        if (me) p.leftMargin = dp(40); else p.rightMargin = dp(16);
        chatList.addView(b, p);
        scrollChat();
        return b;
    }

    private void ask() {
        chatSend.setEnabled(false);
        TextView thinking = text("Düşünüyor...", 13, cMute, false);
        chatList.addView(thinking, lp(-2, -2, 8));
        scrollChat();
        JSONObject a = new JSONObject();
        try {
            JSONArray m = new JSONArray();
            for (String[] x : chat) m.put(new JSONArray().put(x[0]).put(x[1]));
            a.put("mesajlar", m);
        } catch (Exception ignored) {}
        new Thread(() -> {
            JSONObject res;
            try {
                String id = api.start("asistan.sor", a);
                while (true) {
                    Thread.sleep(1000);
                    JSONObject j = api.job(id, 0);
                    if (j.optBoolean("bitti")) {
                        res = j.optJSONObject("sonuc");
                        break;
                    }
                }
            } catch (Exception e) {
                res = new JSONObject();
                try { res.put("hata", e.getMessage()); } catch (Exception ignored) {}
            }
            JSONObject r = res == null ? new JSONObject() : res;
            ui.post(() -> {
                chatList.removeView(thinking);
                chatSend.setEnabled(true);
                if (r.has("hata")) {
                    LinearLayout b = bubble(false, "❌ " + r.optString("hata"), null);
                    b.setBackground(round(cCard, cBad, 14));
                    return;
                }
                chat.add(new String[]{"assistant", r.optString("ham")});
                String model = r.optString("model");
                LinearLayout b = bubble(false, r.optString("aciklama").isEmpty() ? "(boş cevap)" : r.optString("aciklama"), model.isEmpty() ? null : model);
                JSONArray cmds = r.optJSONArray("komutlar");
                for (int i = 0; cmds != null && i < cmds.length(); i++) {
                    JSONObject c = cmds.optJSONObject(i);
                    LinearLayout box = new LinearLayout(this);
                    box.setOrientation(LinearLayout.VERTICAL);
                    box.setPadding(dp(10), dp(8), dp(10), dp(8));
                    box.setBackground(round(cBg, c.optBoolean("tehlikeli") ? cBad : cLine, 10));
                    TextView ct = text("$ " + c.optString("komut"), 13, cFg, false);
                    ct.setTypeface(Typeface.MONOSPACE);
                    ct.setTextIsSelectable(true);
                    box.addView(ct);
                    if (!c.optString("neden").isEmpty()) box.addView(text(c.optString("neden"), 12, cMute, false), lp(-1, -2, 4));
                    if (!readonly) {
                        Button run = button(c.optBoolean("tehlikeli") ? "⚠️ Çalıştır (tehlikeli)" : "Çalıştır", !c.optBoolean("tehlikeli"));
                        if (c.optBoolean("tehlikeli")) run.setTextColor(cBad);
                        run.setOnClickListener(v -> {
                            JSONObject act = new JSONObject();
                            try {
                                act.put("etiket", "Komut");
                                act.put("op", "komut.calistir");
                                act.put("args", new JSONObject().put("komut", c.optString("komut")));
                                act.put("onay", "Bu komut sunucuda root olarak çalıştırılsın mı?\n\n" + c.optString("komut"));
                                act.put("tehlikeli", true);
                            } catch (Exception ignored) {}
                            run.setEnabled(false);
                            runCommandForChat(act, c.optString("komut"));
                        });
                        box.addView(run, lp(-2, dp(38), 8));
                    }
                    b.addView(box, lp(-1, -2, 8));
                }
                scrollChat();
            });
        }).start();
    }

    private void runCommandForChat(JSONObject act, String cmd) {
        Runnable go = () -> authenticate("Komut çalıştır", () -> execute("komut.calistir", act.optJSONObject("args"), "$ " + cmd, r -> {
            String out = r.has("hata") ? "HATA: " + r.optString("hata") : r.optString("metin");
            int code = r.optInt("kod", r.has("hata") ? 1 : 0);
            String shown = out.length() > 1500 ? "…" + out.substring(out.length() - 1500) : out;
            LinearLayout b = bubble(false, "$ " + cmd + "\n" + (shown.isEmpty() ? "(çıktı yok)" : shown) + "\n" + (code == 0 ? "✅" : "⚠️ çıkış kodu " + code), null);
            ((TextView) b.getChildAt(0)).setTypeface(Typeface.MONOSPACE);
            ((TextView) b.getChildAt(0)).setTextSize(12);
            String fed = out.length() > 6000 ? "…" + out.substring(out.length() - 6000) : out;
            chat.add(new String[]{"user", "KOMUT SONUÇLARI:\n$ " + cmd + "\n(çıkış kodu " + code + ")\n" + fed});
            ask();
        }));
        new AlertDialog.Builder(this).setMessage(act.optString("onay")).setPositiveButton("Evet, çalıştır", (d, w) -> go.run()).setNegativeButton("Vazgeç", null).show();
    }
}
