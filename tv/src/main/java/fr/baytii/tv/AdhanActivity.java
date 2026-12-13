package fr.baytii.tv;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Écran de l'adhan : affiché en plein écran à l'heure de la prière, joue l'adhan puis se referme.
 * Lancé par Home Assistant (ADB) :
 *   am start -n fr.baytii.tv/.AdhanActivity --es priere Dhuhr --es heure 12:50 [--es lieu "Mosquée …"]
 * OK ou Retour arrête l'adhan.
 */
public class AdhanActivity extends Activity {
    private static final int FOND = Color.parseColor("#F7F4F1");
    private static final int CARTE = Color.WHITE;
    private static final int ENCRE = Color.parseColor("#10232A");
    private static final int GRIS = Color.parseColor("#8F8684");
    private static final int AMBRE = Color.parseColor("#B58863");

    private MediaPlayer lecteur;
    private AudioManager audio;
    private AudioFocusRequest focus;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String priere = valeur("priere", "la prière");
        String heure = valeur("heure", "");
        String lieu = valeur("lieu", "");

        LinearLayout fond = new LinearLayout(this);
        fond.setBackgroundColor(FOND);
        fond.setGravity(Gravity.CENTER);

        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setGravity(Gravity.CENTER_HORIZONTAL);
        carte.setPadding(dp(56), dp(40), dp(56), dp(36));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARTE);
        g.setCornerRadius(dp(28));
        g.setStroke(dp(1), Color.parseColor("#E9E1DB"));
        carte.setBackground(g);
        carte.setElevation(dp(10));

        carte.addView(texte("🕌", 44, ENCRE, false));
        carte.addView(texte("C'est l'heure de", 18, GRIS, false));
        carte.addView(texte(priere, 54, ENCRE, true));
        if (!heure.isEmpty()) carte.addView(texte(heure, 26, AMBRE, false));
        if (!lieu.isEmpty()) carte.addView(texte(lieu, 15, GRIS, false));
        TextView aide = texte("OK ou Retour pour arrêter l'adhan", 13, GRIS, false);
        aide.setPadding(0, dp(22), 0, 0);
        carte.addView(aide);

        fond.addView(carte, new LinearLayout.LayoutParams(dp(460), LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(fond);

        carte.setAlpha(0f);
        carte.setTranslationY(dp(16));
        carte.animate().alpha(1f).translationY(0).setDuration(260).start();

        jouer();
    }

    private String valeur(String cle, String defaut) {
        String v = getIntent() != null ? getIntent().getStringExtra(cle) : null;
        return TextUtils.isEmpty(v) ? defaut : v;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView texte(String s, float taille, int couleur, boolean gras) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(taille);
        t.setTextColor(couleur);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif", gras ? Typeface.BOLD : Typeface.NORMAL));
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private void jouer() {
        AudioAttributes attributs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        // prend la main sur le son : l'appli en cours (YouTube, Netflix…) se met en pause
        if (Build.VERSION.SDK_INT >= 26) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributs).build();
            audio.requestAudioFocus(focus);
        }
        try {
            lecteur = MediaPlayer.create(this, R.raw.adhan, attributs, audio.generateAudioSessionId());
            lecteur.setOnCompletionListener(m -> finish());
            lecteur.start();
        } catch (Exception e) {
            finish();
        }
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent ev) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(code, ev);
    }

    @Override
    protected void onDestroy() {
        if (lecteur != null) {
            try { lecteur.stop(); } catch (Exception ignore) { }
            lecteur.release();
            lecteur = null;
        }
        if (audio != null && focus != null && Build.VERSION.SDK_INT >= 26) audio.abandonAudioFocusRequest(focus);
        super.onDestroy();
    }
}
