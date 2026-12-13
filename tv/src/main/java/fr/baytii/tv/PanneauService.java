package fr.baytii.tv;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

/**
 * Écoute la touche choisie de la télécommande (rouge par défaut) et fait glisser
 * le panneau Baytii depuis la droite de l'écran, par-dessus l'appli en cours.
 */
public class PanneauService extends AccessibilityService {
    /** Vrai quand l'écran Réglages attend qu'on appuie sur une touche pour la choisir. */
    static volatile boolean apprentissage = false;

    private WindowManager wm;
    private FrameLayout cadre;
    private WebView web;
    private Reglages reglages;
    private boolean ouvert = false;
    private boolean pageChargee = false;
    private int largeur;

    @Override
    protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        reglages = new Reglages(this);
        Log.i("BaytiiTV", "service connecté, touche=" + reglages.touche());
        // prépare le panneau en avance : la première pression sur la touche l'affiche tout de suite
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            try { if (cadre == null) creer(); Log.i("BaytiiTV", "panneau préchargé"); }
            catch (Throwable e) { Log.e("BaytiiTV", "préchargement", e); }
        }, 1500);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    @Override
    protected boolean onKeyEvent(KeyEvent ev) {
        if (apprentissage) return false; // l'écran Réglages reçoit la touche
        int k = ev.getKeyCode();
        if (ev.getAction() == KeyEvent.ACTION_UP) Log.i("BaytiiTV", "touche " + k + " ouvert=" + ouvert);
        if (k == reglages.touche()) {
            if (ev.getAction() == KeyEvent.ACTION_UP) basculer();
            return true;
        }
        if (ouvert && k == KeyEvent.KEYCODE_BACK) {
            // Retour ferme d'abord une fenêtre ouverte dans le panneau (ex. « Adhan »), sinon le panneau
            if (ev.getAction() == KeyEvent.ACTION_UP) {
                if (web == null) { cacher(); return true; }
                web.evaluateJavascript("(window.retour && window.retour()) ? 1 : 0", v -> { if (!"1".equals(v)) cacher(); });
            }
            return true;
        }
        return false;
    }

    private void basculer() {
        try { if (ouvert) cacher(); else montrer(); }
        catch (Throwable e) { Log.e("BaytiiTV", "erreur panneau", e); }
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void creer() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        largeur = Math.round(m.widthPixels * 0.38f);
        cadre = new FrameLayout(this);
        cadre.setBackgroundColor(Color.TRANSPARENT);
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        Pont pont = new Pont(reglages, this::cacher);
        pont.attacher(web);
        web.addJavascriptInterface(pont, "Baytii");
        web.setWebViewClient(new android.webkit.WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                pageChargee = true;
                if (ouvert) v.evaluateJavascript("window.ouverture && window.ouverture()", null);
            }
        });
        web.loadUrl("file:///android_asset/panneau.html");
        cadre.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void montrer() {
        if (wm == null) return;
        if (cadre == null) creer();
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                largeur, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.END | Gravity.TOP;
        if (cadre.isAttachedToWindow()) {
            cadre.animate().cancel(); // rouvert pendant l'animation de fermeture
        } else {
            try {
                wm.addView(cadre, p);
            } catch (Exception e) {
                Log.e("BaytiiTV", "addView impossible", e);
                return;
            }
            cadre.setTranslationX(largeur * 0.6f);
            cadre.setAlpha(0f);
        }
        ouvert = true;
        cadre.animate().translationX(0).alpha(1f).setDuration(220).setInterpolator(new DecelerateInterpolator(2f)).start();
        web.requestFocus();
        if (pageChargee) web.evaluateJavascript("window.ouverture && window.ouverture()", null);
    }

    private void cacher() {
        if (!ouvert || cadre == null) return;
        ouvert = false;
        web.evaluateJavascript("window.fermeture && window.fermeture()", null);
        cadre.animate().translationX(largeur * 0.6f).alpha(0f).setDuration(150).setInterpolator(new AccelerateInterpolator(1.5f)).withEndAction(() -> {
            try { wm.removeView(cadre); } catch (Exception ignore) { }
        }).start();
    }

    @Override
    public void onDestroy() {
        if (ouvert && cadre != null) {
            try { wm.removeView(cadre); } catch (Exception ignore) { }
        }
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
