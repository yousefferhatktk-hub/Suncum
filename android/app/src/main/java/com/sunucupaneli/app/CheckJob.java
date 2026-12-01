package com.sunucupaneli.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 15 dakikada bir sunucuyu denetler; yeni bir sorun çıkınca ya da düzelince bildirim gösterir. */
public class CheckJob extends JobService {
    static final int JOB_ID = 1;
    static final String CHANNEL = "uyarilar";

    public static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        JobInfo info = new JobInfo.Builder(JOB_ID, new ComponentName(c, CheckJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build();
        js.schedule(info);
    }

    public static void cancel(Context c) {
        c.getSystemService(JobScheduler.class).cancel(JOB_ID);
    }

    /** Sunucu durumundaki sorunlar: anahtar -> açıklama */
    public static Map<String, String> problems(JSONObject d) {
        Map<String, String> p = new LinkedHashMap<>();
        JSONArray sites = d.optJSONArray("sites");
        for (int i = 0; sites != null && i < sites.length(); i++) {
            JSONObject s = sites.optJSONObject(i);
            int code = parseInt(s.optString("code"));
            if (code == 0 || code >= 500) p.put("site:" + s.optString("name"), s.optString("name") + " açılmıyor (HTTP " + s.optString("code") + ")");
            String days = s.optString("cert_days");
            if (!days.isEmpty() && parseInt(days) < 7) p.put("ssl:" + s.optString("name"), s.optString("name") + " SSL sertifikası " + days + " gün içinde bitiyor");
        }
        JSONArray svc = d.optJSONArray("services");
        for (int i = 0; svc != null && i < svc.length(); i++) {
            JSONObject s = svc.optJSONObject(i);
            if (!"active".equals(s.optString("active"))) p.put("svc:" + s.optString("name"), s.optString("name") + " servisi çalışmıyor");
        }
        JSONArray dk = d.optJSONArray("docker");
        for (int i = 0; dk != null && i < dk.length(); i++) {
            JSONObject s = dk.optJSONObject(i);
            String st = s.optString("state");
            if ("exited".equals(st) || "dead".equals(st) || "restarting".equals(st)) p.put("docker:" + s.optString("name"), s.optString("name") + " konteyneri durdu");
        }
        JSONObject status = d.optJSONObject("status");
        if (status != null && parseInt(status.optString("disk_pct")) >= 90) p.put("disk", "Disk %" + status.optString("disk_pct") + " dolu");
        return p;
    }

    static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    /** Önceki denetimle karşılaştırıp bildirim gösterir; yeni sorun anahtarlarını kaydeder. */
    public static void compareAndNotify(Context c, Api api, JSONObject d, boolean show) {
        Map<String, String> now = problems(d);
        Set<String> before = new HashSet<>(api.prefs().getStringSet("problems", new HashSet<>()));
        String host = d.optJSONObject("status") != null ? d.optJSONObject("status").optString("host") : "Sunucu";
        int id = 100;
        if (show) for (Map.Entry<String, String> e : now.entrySet()) {
            if (!before.contains(e.getKey())) notify(c, id++, "🔴 " + host, e.getValue());
        }
        if (show) for (String k : before) {
            if (!now.containsKey(k)) notify(c, id++, "🟢 " + host, k.substring(k.indexOf(':') + 1) + " düzeldi");
        }
        api.prefs().edit().putStringSet("problems", new HashSet<>(now.keySet())).apply();
    }

    static void notify(Context c, int id, String title, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Sunucu uyarıları", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (System.currentTimeMillis() % 100000) + id, n);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Api api = new Api(this);
        if (!api.loggedIn()) return false;
        new Thread(() -> {
            try {
                compareAndNotify(this, api, api.all(), true);
            } catch (Api.Unauthorized e) {
                notify(this, 1, "Sunucu Paneli", "Oturum süresi doldu; bildirimler için uygulamaya tekrar giriş yapın");
                api.prefs().edit().remove("token").apply();
                cancel(this);
            } catch (Exception ignored) {
                // Ağ hatası: bir sonraki denetimde tekrar denenir
            }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
