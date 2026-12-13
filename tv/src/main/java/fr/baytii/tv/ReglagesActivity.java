package fr.baytii.tv;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Écran de réglages (ouvert depuis l'accueil de la TV).
 * La connexion peut aussi être envoyée par ADB :
 *   am start -n fr.baytii.tv/.ReglagesActivity --es url http://IP:8123 --es jeton JETON [--es masquer a.b,c.d] [--ei touche 183]
 */
public class ReglagesActivity extends Activity {
    private static final int FOND = Color.parseColor("#10232A");
    private static final int ARDOISE = Color.parseColor("#3D4D55");
    private static final int BEIGE = Color.parseColor("#D3C3B9");
    private static final int CARAMEL = Color.parseColor("#B58863");

    private Reglages reglages;
    private TextView etat;
    private Button boutonTouche;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        reglages = new Reglages(this);
        lireIntent(getIntent());
        construire();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        lireIntent(i);
        rafraichir();
    }

    @Override
    protected void onResume() {
        super.onResume();
        rafraichir();
    }

    @Override
    protected void onPause() {
        PanneauService.apprentissage = false;
        super.onPause();
    }

    private void lireIntent(Intent i) {
        if (i == null) return;
        String url = i.getStringExtra("url");
        String jeton = i.getStringExtra("jeton");
        if (!TextUtils.isEmpty(url) && !TextUtils.isEmpty(jeton)) reglages.enregistrerConnexion(url, jeton);
        String masquer = i.getStringExtra("masquer");
        if (masquer != null) reglages.enregistrerMasquer(masquer);
        int touche = i.getIntExtra("touche", 0);
        if (touche > 0) reglages.enregistrerTouche(touche);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView texte(String s, float taille, int couleur, boolean gras) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(taille);
        t.setTextColor(couleur);
        if (gras) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(6), 0, dp(6));
        return t;
    }

    private Button bouton(String s, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(s);
        btn.setAllCaps(false);
        btn.setTextColor(BEIGE);
        btn.setTextSize(16);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ARDOISE);
        g.setCornerRadius(dp(10));
        btn.setBackground(g);
        btn.setOnFocusChangeListener((v, f) -> {
            g.setStroke(f ? dp(3) : 0, CARAMEL);
            v.setScaleX(f ? 1.03f : 1f);
            v.setScaleY(f ? 1.03f : 1f);
        });
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        btn.setLayoutParams(lp);
        return btn;
    }

    private EditText champ(String indice, boolean secret) {
        EditText e = new EditText(this);
        e.setHint(indice);
        e.setHintTextColor(Color.parseColor("#A79E9C"));
        e.setTextColor(BEIGE);
        e.setSingleLine(true);
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        return e;
    }

    private void construire() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(FOND);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(48), dp(32), dp(48), dp(32));
        sv.addView(col);

        col.addView(texte("Baytii TV", 30, CARAMEL, true));
        col.addView(texte("Appuie sur la touche rouge de la télécommande pour ouvrir le panneau de ta maison, par-dessus n'importe quelle appli.", 16, BEIGE, false));
        etat = texte("", 16, BEIGE, false);
        col.addView(etat);

        col.addView(bouton("1. Activer Baytii TV dans l'accessibilité", v -> {
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception ignore) { }
        }));

        boutonTouche = bouton("2. Changer de touche", v -> {
            PanneauService.apprentissage = true;
            boutonTouche.setText("Appuie maintenant sur la touche voulue…");
        });
        col.addView(boutonTouche);

        col.addView(texte("3. Connexion à Home Assistant (facultatif si déjà configuré)", 16, CARAMEL, true));
        EditText url = champ("Adresse, ex. http://192.168.1.x:8123", false);
        url.setText(reglages.url());
        EditText jeton = champ("Jeton d'accès longue durée", true);
        col.addView(url);
        col.addView(jeton);
        col.addView(bouton("Enregistrer la connexion", v -> {
            if (url.getText().length() > 0 && jeton.getText().length() > 0) {
                reglages.enregistrerConnexion(url.getText().toString(), jeton.getText().toString());
                jeton.setText("");
                rafraichir();
            }
        }));
        setContentView(sv);
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent ev) {
        if (PanneauService.apprentissage && code != KeyEvent.KEYCODE_BACK
                && code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_ENTER
                && code != KeyEvent.KEYCODE_DPAD_UP && code != KeyEvent.KEYCODE_DPAD_DOWN
                && code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) {
            reglages.enregistrerTouche(code);
            PanneauService.apprentissage = false;
            boutonTouche.setText("2. Changer de touche");
            rafraichir();
            return true;
        }
        return super.onKeyDown(code, ev);
    }

    private boolean serviceActif() {
        String actifs = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        String moi = new ComponentName(this, PanneauService.class).flattenToString();
        return actifs != null && actifs.contains(moi);
    }

    private void rafraichir() {
        if (etat == null) return;
        int t = reglages.touche();
        String nomTouche = t == Reglages.TOUCHE_PAR_DEFAUT ? "rouge" : KeyEvent.keyCodeToString(t).replace("KEYCODE_", "");
        etat.setText(
                (serviceActif() ? "✅ Touche active" : "⚠️ Service d'accessibilité désactivé") + "\n"
                + (reglages.pret() ? "✅ Connecté à " + reglages.url() : "⚠️ Home Assistant non configuré") + "\n"
                + "Touche : " + nomTouche);
        etat.setGravity(Gravity.START);
    }
}
