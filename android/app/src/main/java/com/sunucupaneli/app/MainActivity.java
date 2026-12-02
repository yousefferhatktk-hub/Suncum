package com.sunucupaneli.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Base {
    private Api api;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean loading, demo;
    private JSONArray screens;
    private static final String SAMPLE = "{\"readonly\":false,\"status\":{\"host\":\"sunucum\",\"load\":[\"0.42\",\"0.30\",\"0.25\"],\"cores\":\"4\",\"mem_total\":\"7900\",\"mem_free\":\"3100\",\"disk_pct\":\"63\",\"uptime\":\"1234567\",\"updates\":\"12\",\"security\":\"3\",\"reboot\":false},"
            + "\"sites\":[{\"name\":\"ornek.com\",\"code\":\"200\",\"ms\":84,\"ssl\":true,\"cert_days\":\"61\"},{\"name\":\"blog.ornek.com\",\"code\":\"502\",\"ms\":12,\"ssl\":true,\"cert_days\":\"9\"}],"
            + "\"services\":[{\"name\":\"nginx\",\"active\":\"active\",\"restartable\":true},{\"name\":\"php8.4-fpm\",\"active\":\"failed\",\"restartable\":true},{\"name\":\"mariadb\",\"active\":\"active\",\"restartable\":true}],"
            + "\"docker\":[{\"name\":\"uptime-kuma\",\"image\":\"louislam/uptime-kuma:1\",\"state\":\"running\",\"status\":\"Up 3 days\"}],"
            + "\"backups\":{\"schedule\":true,\"remote\":true,\"running\":false,\"count\":14,\"latest\":[{\"name\":\"ornek.com-20261201-033000.tar.gz\",\"size\":48211000,\"time\":1796095800}]}}";
    private LinearLayout content;
    private Button refresh;
    private final Runnable auto = () -> { if (api.loggedIn()) load(); };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        api = new Api(this);
        colors();
        // Örnek veriyle ekran (test ve ekran görüntüsü için): adb shell am start -n ... --ez ornek true
        if (getIntent().getBooleanExtra("ornek", false)) {
            demo = true;
            showMain();
            try { render(new JSONObject(SAMPLE)); } catch (Exception e) { throw new RuntimeException(e); }
            return;
        }
        // Test: yönetim ekranını örnek veriyle aç (--es panel64 <base64 json>)
        String p64 = getIntent().getStringExtra("panel64");
        if (p64 != null) {
            android.content.Intent in = new android.content.Intent(this, PanelActivity.class);
            in.putExtra("ornek", new String(android.util.Base64.decode(p64, android.util.Base64.DEFAULT), java.nio.charset.StandardCharsets.UTF_8));
            startActivity(in);
            finish();
            return;
        }
        if (handleLink(getIntent())) return;
        if (api.loggedIn()) showMain(); else showLogin(null);
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLink(intent);
    }

    /** sunucupaneli://baglan?s=adres&t=kod (bilgisayardaki QR kod) ile gelindiyse bağlanır */
    private boolean handleLink(android.content.Intent intent) {
        android.net.Uri u = intent == null ? null : intent.getData();
        if (u == null || !"sunucupaneli".equals(u.getScheme()) || !"baglan".equals(u.getHost())) return false;
        String s = u.getQueryParameter("s"), t = u.getQueryParameter("t");
        intent.setData(null);
        if (s == null || t == null || s.isEmpty() || t.isEmpty()) {
            showLogin("QR kod eksik okundu; tekrar okutun");
            return true;
        }
        ui.removeCallbacks(auto);
        content = null;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(cBg);
        l.setPadding(dp(24), dp(24), dp(24), dp(24));
        l.addView(new ProgressBar(this));
        l.addView(text("Sunucuya bağlanıyor...", 18, cFg, true), lp(-2, -2, 16));
        l.addView(text(s, 14, cMute, false), lp(-2, -2, 4));
        setContentView(l);
        new Thread(() -> {
            try {
                api.pair(s, t);
                ui.post(() -> {
                    Toast.makeText(this, "Telefon bağlandı", Toast.LENGTH_SHORT).show();
                    askNotifications();
                    CheckJob.schedule(this);
                    showMain();
                });
            } catch (Exception e) {
                ui.post(() -> {
                    if (api.loggedIn()) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                        showMain();
                    } else showLogin(e.getMessage());
                });
            }
        }).start();
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!demo && api.loggedIn() && content != null) load();
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(auto);
    }

    // ---- Giriş ----

    private void showLogin(String error) {
        ui.removeCallbacks(auto);
        content = null;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(cBg);
        sv.setFitsSystemWindows(true);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(24), dp(48), dp(24), dp(24));
        sv.addView(l);
        l.addView(text("Sunucu Paneli", 28, cFg, true));
        TextView err = text(error == null ? "" : error, 14, cBad, false);
        if (error != null) l.addView(err, lp(-1, -2, 12));
        LinearLayout how = new LinearLayout(this);
        how.setOrientation(LinearLayout.VERTICAL);
        how.setBackground(round(cCard, cLine, 14));
        how.setPadding(dp(16), dp(14), dp(16), dp(16));
        how.addView(text("Telefonu bağlamak için", 17, cFg, true));
        how.addView(text("1. Bilgisayarda Sunucu Paneli programını açın.", 15, cFg, false), lp(-1, -2, 10));
        how.addView(text("2. Telefondan yönetim sekmesinde \"Telefonu bağla\" düğmesine basın.", 15, cFg, false), lp(-1, -2, 6));
        how.addView(text("3. Ekrandaki QR kodu telefonun kamerasıyla okutun ve \"Uygulamada aç\" deyin.", 15, cFg, false), lp(-1, -2, 6));
        how.addView(text("Başka bir şey girmenize gerek yok.", 14, cMute, false), lp(-1, -2, 10));
        l.addView(how, lp(-1, -2, 20));
        Button manual = button("Şifreyle giriş (gelişmiş)", false);
        l.addView(manual, lp(-1, dp(44), 24));
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setVisibility(View.GONE);
        l.addView(form, lp(-1, -2, 0));
        manual.setOnClickListener(v -> { form.setVisibility(View.VISIBLE); manual.setVisibility(View.GONE); });
        form.addView(text("Masaüstünde elle kurulumda belirlediğiniz adres, şifre ve doğrulama kodu.", 14, cMute, false), lp(-1, -2, 8));
        EditText server = field("Sunucu adresi (ör. panel.ornek.com)", InputType.TYPE_TEXT_VARIATION_URI);
        server.setText(api.server().replace("https://", ""));
        EditText pw = field("Şifre", InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText code = field("Doğrulama kodu (6 hane)", InputType.TYPE_CLASS_NUMBER);
        form.addView(server, lp(-1, -2, 16));
        form.addView(pw, lp(-1, -2, 12));
        form.addView(code, lp(-1, -2, 12));
        Button go = button("Giriş", true);
        form.addView(go, lp(-1, dp(48), 20));
        if (error == null) form.addView(err, lp(-1, -2, 12));
        go.setOnClickListener(v -> {
            String s = server.getText().toString(), p = pw.getText().toString(), c = code.getText().toString();
            if (s.trim().isEmpty() || p.isEmpty() || c.trim().length() != 6) {
                err.setText("Adres, şifre ve 6 haneli kodu girin");
                return;
            }
            go.setEnabled(false);
            go.setText("Bağlanıyor...");
            err.setText("");
            new Thread(() -> {
                try {
                    api.login(s, p, c);
                    ui.post(() -> {
                        askNotifications();
                        CheckJob.schedule(this);
                        showMain();
                    });
                } catch (Exception e) {
                    ui.post(() -> {
                        go.setEnabled(true);
                        go.setText("Giriş");
                        err.setText(e.getMessage());
                    });
                }
            }).start();
        });
        setContentView(sv);
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    // ---- Ana ekran ----

    private void showMain() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);
        root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(10), dp(12), dp(10));
        TextView title = text("Sunucu", 20, cFg, true);
        title.setTag("title");
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        refresh = button("↻", false);
        refresh.setTextSize(20);
        bar.addView(refresh);
        Button more = button("⋮", false);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.leftMargin = dp(8);
        bar.addView(more, mp);
        root.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(cLine);
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(24));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        content.addView(text("Yükleniyor...", 14, cMute, false), lp(-1, -2, 16));
        refresh.setOnClickListener(v -> load());
        more.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(api.server().replace("https://", ""))
                .setItems(new String[]{"Çıkış yap"}, (d, w) -> new AlertDialog.Builder(this)
                        .setMessage("Çıkış yapılsın mı? Bildirimler de durur.")
                        .setPositiveButton("Çıkış", (d2, w2) -> new Thread(() -> {
                            api.logout();
                            CheckJob.cancel(this);
                            ui.post(() -> showLogin(null));
                        }).start())
                        .setNegativeButton("Vazgeç", null).show())
                .show());
        setContentView(root);
        load();
    }

    private void load() {
        if (demo || loading || content == null) return;
        loading = true;
        refresh.setEnabled(false);
        refresh.setText("...");
        ui.removeCallbacks(auto);
        new Thread(() -> {
            try {
                JSONObject d = api.all();
                CheckJob.compareAndNotify(this, api, d, false);
                if (d.optBoolean("ajan") && screens == null) {
                    try { screens = api.screens().optJSONArray("ekranlar"); } catch (Exception ignored) {}
                }
                ui.post(() -> {
                    loading = false;
                    refresh.setEnabled(true);
                    refresh.setText("↻");
                    if (content != null) render(d);
                    ui.postDelayed(auto, 60000);
                });
            } catch (Api.Unauthorized e) {
                ui.post(() -> {
                    loading = false;
                    api.prefs().edit().remove("token").apply();
                    showLogin(e.getMessage());
                });
            } catch (Exception e) {
                ui.post(() -> {
                    loading = false;
                    refresh.setEnabled(true);
                    refresh.setText("↻");
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    ui.postDelayed(auto, 60000);
                });
            }
        }).start();
    }

    /** Yönetim ekranları: 3 sütunlu kutular */
    private void grid(JSONArray list) {
        LinearLayout rowL = null;
        for (int i = 0; i < list.length(); i++) {
            JSONObject x = list.optJSONObject(i);
            if (i % 3 == 0) {
                rowL = new LinearLayout(this);
                content.addView(rowL, lp(-1, -2, 8));
            }
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setBackground(round(cCard, cLine, 14));
            tile.setPadding(dp(6), dp(12), dp(6), dp(10));
            TextView ic = text(x.optString("simge"), 24, cFg, false);
            ic.setGravity(Gravity.CENTER);
            tile.addView(ic);
            TextView t = text(x.optString("baslik"), 12, cFg, false);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(2);
            tile.addView(t, lp(-1, -2, 4));
            String id = x.optString("id"), title = x.optString("baslik");
            tile.setOnClickListener(v -> {
                if (demo) return;
                android.content.Intent in = new android.content.Intent(this, PanelActivity.class);
                in.putExtra("ekran", id);
                in.putExtra("args", "{}");
                in.putExtra("baslik", title);
                startActivity(in);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(92), 1);
            if (i % 3 != 0) p.leftMargin = dp(8);
            rowL.addView(tile, p);
        }
        if (rowL != null) {
            for (int k = list.length() % 3; k != 0 && k < 3; k++) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(92), 1);
                p.leftMargin = dp(8);
                rowL.addView(new View(this), p);
            }
        }
    }

    private void heading(String s) {
        TextView t = text(s.toUpperCase(new Locale("tr")), 12, cMute, true);
        t.setLetterSpacing(0.05f);
        content.addView(t, lp(-1, -2, 18));
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(cCard, cLine, 14));
        c.setPadding(dp(14), dp(4), dp(14), dp(4));
        content.addView(c, lp(-1, -2, 8));
        return c;
    }

    /** Kart içi satır: renkli nokta, başlık, alt yazı, isteğe bağlı düğme */
    private void row(LinearLayout card, int dotColor, String name, String sub, Button btn) {
        if (card.getChildCount() > 0) {
            View l = new View(this);
            l.setBackgroundColor(cLine);
            card.addView(l, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));
        if (dotColor != 0) {
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dp(10), dp(10));
            dp.rightMargin = dp(10);
            r.addView(dot(dotColor), dp);
        }
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(text(name, 15, cFg, true));
        if (sub != null && !sub.isEmpty()) t.addView(text(sub, 13, cMute, false));
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (btn != null) {
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, dp(38));
            bp.leftMargin = dp(8);
            r.addView(btn, bp);
        }
        card.addView(r);
    }

    private Button actionButton(boolean readonly, String label, String action, String name, String confirm) {
        if (readonly) return null;
        Button b = button(label, false);
        b.setOnClickListener(v -> {
            Runnable go = () -> {
                b.setEnabled(false);
                new Thread(() -> {
                    try {
                        String m = api.action(action, name);
                        ui.post(() -> {
                            Toast.makeText(this, m, Toast.LENGTH_LONG).show();
                            ui.postDelayed(this::load, 1500);
                        });
                    } catch (Exception e) {
                        ui.post(() -> {
                            b.setEnabled(true);
                            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                        });
                    }
                }).start();
            };
            if (confirm == null) go.run();
            else new AlertDialog.Builder(this).setMessage(confirm).setPositiveButton("Evet", (d, w) -> go.run()).setNegativeButton("Vazgeç", null).show();
        });
        return b;
    }

    private View stat(String label, String value, String sub, int pct) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setBackground(round(cCard, cLine, 14));
        s.setPadding(dp(12), dp(10), dp(12), dp(12));
        s.addView(text(label, 13, cMute, false));
        s.addView(text(value, 22, cFg, true));
        if (pct >= 0) {
            ProgressBar p = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            p.setMax(100);
            p.setProgress(pct);
            p.setProgressTintList(android.content.res.ColorStateList.valueOf(pct >= 90 ? cBad : cAcc));
            p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(cLine));
            s.addView(p, lp(-1, dp(6), 6));
        }
        if (sub != null) s.addView(text(sub, 13, cMute, false));
        return s;
    }

    private void statRow(View a, View b) {
        LinearLayout r = new LinearLayout(this);
        LinearLayout.LayoutParams pa = new LinearLayout.LayoutParams(0, -1, 1);
        pa.rightMargin = dp(5);
        LinearLayout.LayoutParams pb = new LinearLayout.LayoutParams(0, -1, 1);
        pb.leftMargin = dp(5);
        r.addView(a, pa);
        r.addView(b, pb);
        content.addView(r, lp(-1, -2, 8));
    }

    private static String duration(String secs) {
        long s = CheckJob.parseInt(secs);
        long d = s / 86400, h = s % 86400 / 3600;
        return d > 0 ? d + " gün " + h + " sa" : h + " sa " + (s % 3600 / 60) + " dk";
    }

    private static String size(long b) {
        if (b > 1e9) return String.format(Locale.US, "%.1f GB", b / 1e9);
        if (b > 1e6) return String.format(Locale.US, "%.1f MB", b / 1e6);
        return (b / 1000) + " KB";
    }

    private void render(JSONObject d) {
        content.removeAllViews();
        boolean ro = d.optBoolean("readonly");
        JSONObject s = d.optJSONObject("status");
        if (s == null) s = new JSONObject();
        View root = (View) content.getParent().getParent();
        TextView title = root.findViewWithTag("title");
        if (title != null) title.setText(s.optString("host", "Sunucu"));

        int sec = CheckJob.parseInt(s.optString("security"));
        if (sec > 0 || s.optBoolean("reboot")) {
            heading("Dikkat");
            LinearLayout c = card();
            c.setBackground(round(cCard, cWarn, 14));
            if (sec > 0) row(c, cWarn, sec + " güvenlik güncellemesi bekliyor", screens != null ? "Yönetim > Güncellemeler'den yapabilirsiniz" : "Masaüstü programından yapın", null);
            if (s.optBoolean("reboot")) row(c, cWarn, "Yeniden başlatma gerekiyor", "Güncellemelerin tamamlanması için", null);
        }

        heading("Genel");
        int memTotal = CheckJob.parseInt(s.optString("mem_total")), memFree = CheckJob.parseInt(s.optString("mem_free"));
        int mem = memTotal > 0 ? Math.round(100f - 100f * memFree / memTotal) : 0;
        int disk = CheckJob.parseInt(s.optString("disk_pct"));
        JSONArray load = s.optJSONArray("load");
        statRow(stat("İşlemci yükü", load != null ? load.optString(0) : "-", s.optString("cores") + " çekirdek", -1), stat("Bellek", "%" + mem, null, mem));
        statRow(stat("Disk", "%" + disk, null, disk), stat("Açık kalma", duration(s.optString("uptime")), s.optString("updates") + " güncelleme", -1));

        heading("Yönetim");
        if (screens != null && screens.length() > 0) grid(screens);
        else if (demo) {
            try { grid(new JSONArray("[{\"id\":\"siteler\",\"baslik\":\"Siteler\",\"simge\":\"🌐\"},{\"id\":\"dosyalar\",\"baslik\":\"Dosyalar\",\"simge\":\"📁\"},{\"id\":\"komut\",\"baslik\":\"Komut çalıştır\",\"simge\":\"⌨️\"},{\"id\":\"asistan\",\"baslik\":\"Yapay zekâ asistanı\",\"simge\":\"🤖\"},{\"id\":\"yedek\",\"baslik\":\"Yedekler\",\"simge\":\"💾\"},{\"id\":\"docker\",\"baslik\":\"Docker\",\"simge\":\"🐳\"}]")); } catch (Exception ignored) {}
        } else {
            LinearLayout yc = card();
            row(yc, cWarn, "Tam yönetim kapalı", "Bilgisayardaki programda Telefondan yönetim > Güncelle'ye basın (ya da \"Telefonu bağla\"). Sonra burada siteler, dosyalar, komut, asistan ve diğer her şey görünür.", null);
        }

        heading("Siteler");
        LinearLayout c = card();
        JSONArray sites = d.optJSONArray("sites");
        if (sites == null || sites.length() == 0) row(c, 0, "Site yok", null, null);
        for (int i = 0; sites != null && i < sites.length(); i++) {
            JSONObject x = sites.optJSONObject(i);
            int code = CheckJob.parseInt(x.optString("code"));
            String days = x.optString("cert_days");
            boolean ok = code > 0 && code < 500, certSoon = !days.isEmpty() && CheckJob.parseInt(days) < 15;
            row(c, ok ? (certSoon ? cWarn : cOk) : cBad, x.optString("name"), "HTTP " + x.optString("code") + " · " + x.optInt("ms") + " ms" + (days.isEmpty() ? "" : " · SSL " + days + " gün"), null);
        }

        heading("Servisler");
        c = card();
        JSONArray svc = d.optJSONArray("services");
        for (int i = 0; svc != null && i < svc.length(); i++) {
            JSONObject x = svc.optJSONObject(i);
            boolean on = "active".equals(x.optString("active"));
            String n = x.optString("name");
            row(c, on ? cOk : cBad, n, on ? "Çalışıyor" : x.optString("active"), x.optBoolean("restartable") ? actionButton(ro, "Yeniden başlat", "service", n, n + " yeniden başlatılsın mı?") : null);
        }

        JSONArray dk = d.optJSONArray("docker");
        if (dk != null) {
            heading("Docker");
            c = card();
            if (dk.length() == 0) row(c, 0, "Konteyner yok", null, null);
            for (int i = 0; i < dk.length(); i++) {
                JSONObject x = dk.optJSONObject(i);
                boolean run = "running".equals(x.optString("state"));
                String n = x.optString("name");
                row(c, run ? cOk : cBad, n, x.optString("image") + " · " + x.optString("status"), run ? actionButton(ro, "Yeniden başlat", "docker-restart", n, n + " yeniden başlatılsın mı?") : actionButton(ro, "Başlat", "docker-start", n, null));
            }
        }

        JSONObject b = d.optJSONObject("backups");
        if (b != null) {
            heading("Yedekler");
            c = card();
            boolean sched = b.optBoolean("schedule"), running = b.optBoolean("running");
            String sub = b.optInt("count") + " yedek" + (b.optBoolean("remote") ? " · uzak kopya açık" : "") + (running ? " · şu an yedekleniyor" : "");
            row(c, sched ? cOk : cWarn, sched ? "Otomatik yedek açık" : "Otomatik yedek kapalı", sub, sched && !running ? actionButton(ro, "Şimdi yedek al", "backup", "", "Tüm siteler ve veritabanları şimdi yedeklensin mi?") : null);
            JSONArray latest = b.optJSONArray("latest");
            SimpleDateFormat f = new SimpleDateFormat("dd.MM.yyyy HH:mm", new Locale("tr"));
            for (int i = 0; latest != null && i < Math.min(5, latest.length()); i++) {
                JSONObject x = latest.optJSONObject(i);
                row(c, 0, x.optString("name"), f.format(new Date(x.optLong("time") * 1000)) + " · " + size(x.optLong("size")), null);
            }
        }
        if (ro) content.addView(text("Salt okunur mod: telefondan değişiklik yapılamaz.", 13, cMute, false), lp(-1, -2, 14));
        content.addView(text("Son yenileme: " + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " · Sorun çıkınca bildirim gelir (15 dakikada bir denetlenir).", 12, cMute, false), lp(-1, -2, 14));
    }
}
