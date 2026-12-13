package fr.baytii.tv;

import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Pont entre la page du panneau et Home Assistant.
 * Le jeton reste côté Java : la page ne le voit jamais, elle demande juste « appelle /api/... ».
 */
final class Pont {
    private final Reglages reglages;
    private final Runnable fermeture;
    private final Handler principal = new Handler(Looper.getMainLooper());

    private WebView web;

    Pont(Reglages reglages, Runnable fermeture) {
        this.reglages = reglages;
        this.fermeture = fermeture;
    }

    void attacher(WebView w) { web = w; }

    /** Appel en arrière-plan : la réponse revient dans window.reponse(numero, json) sans bloquer la page. */
    @JavascriptInterface
    public void appelAsync(int numero, String methode, String chemin, String corps) {
        new Thread(() -> {
            String r = appel(methode, chemin, corps);
            String js = "window.reponse(" + numero + "," + JSONObject.quote(r) + ")";
            principal.post(() -> { if (web != null) web.evaluateJavascript(js, null); });
        }).start();
    }

    @JavascriptInterface
    public String config() {
        try {
            return new JSONObject()
                    .put("pret", reglages.pret())
                    .put("masquer", reglages.masquer())
                    .toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    /** Appel synchrone à l'API REST de Home Assistant (les méthodes @JavascriptInterface tournent hors du fil principal). */
    @JavascriptInterface
    public String appel(String methode, String chemin, String corps) {
        JSONObject r = new JSONObject();
        HttpURLConnection c = null;
        try {
            if (!reglages.pret()) return r.put("statut", 0).put("erreur", "non configuré").toString();
            if (chemin == null || !chemin.startsWith("/api/")) return r.put("statut", 0).put("erreur", "chemin refusé").toString();
            c = (HttpURLConnection) new URL(reglages.url() + chemin).openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(8000);
            c.setRequestMethod("POST".equals(methode) ? "POST" : "GET");
            c.setRequestProperty("Authorization", "Bearer " + reglages.jeton());
            c.setRequestProperty("Content-Type", "application/json");
            if ("POST".equals(methode)) {
                c.setDoOutput(true);
                byte[] b = (corps == null ? "{}" : corps).getBytes(StandardCharsets.UTF_8);
                try (OutputStream o = c.getOutputStream()) { o.write(b); }
            }
            int statut = c.getResponseCode();
            InputStream in = statut >= 400 ? c.getErrorStream() : c.getInputStream();
            String texte = "";
            if (in != null) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] t = new byte[16384];
                int n;
                while ((n = in.read(t)) > 0) buf.write(t, 0, n);
                in.close();
                texte = buf.toString("UTF-8");
            }
            return r.put("statut", statut).put("corps", texte).toString();
        } catch (Exception e) {
            try { return r.put("statut", 0).put("erreur", String.valueOf(e.getMessage())).toString(); }
            catch (Exception ignore) { return "{\"statut\":0}"; }
        } finally {
            if (c != null) c.disconnect();
        }
    }

    @JavascriptInterface
    public void fermer() { principal.post(fermeture); }
}
