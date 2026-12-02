package com.sunucupaneli.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Sunucudaki mobil panel programıyla (mobil.py) HTTPS üzerinden konuşur. */
public class Api {
    public static class Unauthorized extends Exception {
        Unauthorized(String m) { super(m); }
    }

    private final SharedPreferences prefs;

    public Api(Context c) {
        prefs = c.getSharedPreferences("sunucu", Context.MODE_PRIVATE);
    }

    public String server() { return prefs.getString("server", ""); }
    public String token() { return prefs.getString("token", ""); }
    public boolean loggedIn() { return !server().isEmpty() && !token().isEmpty(); }
    public SharedPreferences prefs() { return prefs; }

    /** "panel.ornek.com" -> "https://panel.ornek.com"; çıplak IP -> 1-2-3-4.sslip.io (SSL IP'ye verilmez) */
    public static String normalize(String s) {
        s = s.trim();
        if (s.startsWith("http://")) s = s.substring(7);
        if (s.startsWith("https://")) s = s.substring(8);
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        if (s.matches("\\d{1,3}(\\.\\d{1,3}){3}")) s = s.replace('.', '-') + ".sslip.io";
        return "https://" + s.toLowerCase(java.util.Locale.ROOT);
    }

    /** Bilgisayardaki QR koddan gelen tek kullanımlık kodla bağlanır */
    public void pair(String server, String code) throws Exception {
        String base = normalize(server);
        JSONObject b = new JSONObject();
        b.put("code", code.trim());
        b.put("device", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
        JSONObject r;
        try {
            r = request(base, "/api/pair", b, "");
        } catch (Exception e) {
            String m = String.valueOf(e.getMessage());
            if (m.equals("Bulunamadı") || m.contains("(HTTP 404)")) throw new Exception("Sunucudaki mobil panel eski. Bilgisayardaki programı güncelleyip \"Telefonu bağla\"ya tekrar basın");
            throw e;
        }
        String t = r.optString("token", "");
        if (t.isEmpty()) throw new Exception("Bağlanılamadı");
        prefs.edit().putString("server", base).putString("token", t).remove("problems").apply();
    }

    public void login(String server, String password, String code) throws Exception {
        String base = normalize(server);
        JSONObject b = new JSONObject();
        b.put("password", password);
        b.put("code", code.trim());
        b.put("app", true);
        b.put("device", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
        JSONObject r = request(base, "/api/login", b, "");
        String t = r.optString("token", "");
        if (t.isEmpty()) throw new Exception("Sunucu uygulama girişini desteklemiyor; masaüstü programından mobil paneli güncelleyin");
        prefs.edit().putString("server", base).putString("token", t).apply();
    }

    public void logout() {
        try { request(server(), "/api/logout", new JSONObject(), token()); } catch (Exception ignored) {}
        prefs.edit().remove("token").remove("problems").apply();
    }

    public JSONObject all() throws Exception { return request(server(), "/api/all", null, token()); }

    public String action(String action, String name) throws Exception {
        JSONObject b = new JSONObject();
        b.put("action", action);
        b.put("name", name);
        return request(server(), "/api/action", b, token()).optString("message", "Tamam");
    }

    // ---- Tam yönetim (sunucudaki ajan) ----

    public JSONObject screens() throws Exception { return request(server(), "/api/ekranlar", null, token()); }

    public JSONObject screen(String id, JSONObject args) throws Exception {
        JSONObject b = new JSONObject();
        b.put("id", id);
        b.put("args", args == null ? new JSONObject() : args);
        return request(server(), "/api/ekran", b, token(), 300000);
    }

    /** İşlemi başlatır, iş kimliğini döndürür */
    public String start(String op, JSONObject args) throws Exception {
        JSONObject b = new JSONObject();
        b.put("op", op);
        b.put("args", args == null ? new JSONObject() : args);
        return request(server(), "/api/islem", b, token()).getString("is");
    }

    public JSONObject job(String id, int from) throws Exception {
        return request(server(), "/api/is?id=" + java.net.URLEncoder.encode(id, "UTF-8") + "&from=" + from, null, token());
    }

    private static JSONObject request(String base, String path, JSONObject body, String token) throws Exception {
        return request(base, path, body, token, 120000);
    }

    private static JSONObject request(String base, String path, JSONObject body, String token, int readTimeout) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(readTimeout);
        c.setRequestProperty("X-SP", "1");
        c.setRequestProperty("Accept", "application/json");
        if (!token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
        int code;
        try {
            if (body != null) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream o = c.getOutputStream()) { o.write(data); }
            }
            code = c.getResponseCode();
        } catch (javax.net.ssl.SSLException e) {
            throw new Exception("Güvenli bağlantı kurulamadı (SSL). Sunucuda mobil panelin SSL'i alınmış olmalı.");
        } catch (java.net.UnknownHostException e) {
            throw new Exception("Sunucu adresi bulunamadı. İnternet bağlantınızı ve adresi kontrol edin.");
        } catch (java.net.SocketTimeoutException e) {
            throw new Exception("Sunucu cevap vermedi (zaman aşımı).");
        } catch (java.net.ConnectException e) {
            throw new Exception("Sunucuya bağlanılamadı. Bilgisayardaki programda \"Telefonu bağla\" ile mobil panelin kurulu olduğundan emin olun.");
        }
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = "";
        if (in != null) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] tmp = new byte[8192];
            int n;
            while ((n = in.read(tmp)) > 0) buf.write(tmp, 0, n);
            in.close();
            text = buf.toString("UTF-8");
        }
        JSONObject j;
        try {
            j = new JSONObject(text);
        } catch (Exception e) {
            if (code == 404 || code == 502) throw new Exception("Bu adreste mobil panel bulunamadı (HTTP " + code + ")");
            throw new Exception("Sunucudan beklenmeyen cevap (HTTP " + code + ")");
        }
        if (code == 401) throw new Unauthorized(j.optString("error", "Oturum süresi doldu, tekrar giriş yapın"));
        if (code >= 400) throw new Exception(j.optString("error", "HTTP " + code));
        return j;
    }
}
