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
 *   [--es horaires "Fajr 07:00,Dhuhr 12:52,…"] [--es test 1] [--es son /chemin/adhan.mp3]
 * En test, OK ou Retour arrête l'adhan ; pour un vrai adhan, l'écran reste jusqu'à la fin.
 * Son : le fichier « son » s'il est lisible, sinon /data/local/tmp/baytii-adhan.mp3, sinon le son intégré.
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
    private boolean test;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        afficher();
        jouer();
    }

    // déjà ouvert (ex. un test encore affiché) : on remplace par la nouvelle prière
    @Override
    protected void onNewIntent(android.content.Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        arreter();
        afficher();
        jouer();
    }

    private void afficher() {
        test = "1".equals(valeur("test", ""));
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
        String horaires = valeur("horaires", "");
        if (!horaires.isEmpty()) carte.addView(ligneHoraires(horaires, priere));
        if (test) {
            TextView aide = texte("Test · OK ou Retour pour arrêter l'adhan", 13, GRIS, false);
            aide.setPadding(0, dp(18), 0, 0);
            carte.addView(aide);
        }

        fond.addView(carte, new LinearLayout.LayoutParams(dp(560), LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(fond);

        carte.setAlpha(0f);
        carte.setTranslationY(dp(16));
        carte.animate().alpha(1f).translationY(0).setDuration(260).start();
    }

    /* Les cinq prières du jour, celle de maintenant en ambre */
    private LinearLayout ligneHoraires(String horaires, String priere) {
        LinearLayout ligne = new LinearLayout(this);
        ligne.setOrientation(LinearLayout.HORIZONTAL);
        ligne.setPadding(0, dp(22), 0, 0);
        for (String p : horaires.split(",")) {
            String[] m = p.trim().split(" ");
            if (m.length < 2) continue;
            boolean ici = priere.toLowerCase().contains(m[0].toLowerCase());
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, dp(8), 0, dp(8));
            if (ici) {
                GradientDrawable f = new GradientDrawable();
                f.setColor(Color.parseColor("#F4ECE5"));
                f.setCornerRadius(dp(14));
                col.setBackground(f);
            }
            col.addView(texte(m[0], 13, ici ? AMBRE : GRIS, ici));
            col.addView(texte(m[1], 17, ici ? AMBRE : ENCRE, ici));
            ligne.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        return ligne;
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
        reglerVolume();
        try {
            lecteur = new MediaPlayer();
            lecteur.setAudioAttributes(attributs);
            java.io.File perso = sonPerso();
            if (perso != null) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(perso)) {
                    lecteur.setDataSource(in.getFD());
                    lecteur.prepare();
                } catch (Exception e) {
                    android.util.Log.w("BaytiiTV", "son perso illisible, son intégré", e);
                    lecteur.reset();
                    lecteur.setAudioAttributes(attributs);
                    perso = null;
                }
            }
            if (perso == null) {
                android.content.res.AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.adhan);
                lecteur.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
                lecteur.prepare();
            }
            lecteur.setOnCompletionListener(m -> finish());
            lecteur.start();
        } catch (Exception e) {
            android.util.Log.e("BaytiiTV", "adhan", e);
            finish();
        }
    }

    /* Volume demandé (--es volume 20) : on essaie de le fixer d'un coup, puis par petits pas comme la télécommande
       (la TCL ignore parfois le réglage direct). Fait dans un fil à part pour ne pas bloquer l'écran. */
    private void reglerVolume() {
        final int cible;
        try { cible = Integer.parseInt(valeur("volume", "-1")); } catch (Exception e) { return; }
        if (cible < 0 || audio == null) return;
        final AudioManager am = audio;
        new Thread(() -> {
            try {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int v = Math.min(cible, max);
                // le son part vers l'appareil HDMI (CEC) : un pas à la fois, en attendant que la TV ait pris le précédent
                long debut = System.currentTimeMillis();
                for (int n = 0; n < 80 && System.currentTimeMillis() - debut < 15000; n++) {
                    int c = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                    if (c == v) break;
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, c < v ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
                    for (int t = 0; t < 40 && am.getStreamVolume(AudioManager.STREAM_MUSIC) == c; t++) Thread.sleep(25);
                }
                android.util.Log.i("BaytiiTV", "volume " + am.getStreamVolume(AudioManager.STREAM_MUSIC) + " en " + (System.currentTimeMillis() - debut) + " ms");
            } catch (Exception e) { android.util.Log.w("BaytiiTV", "volume", e); }
        }).start();
    }

    /* Son choisi : copié dans le stockage de l'appli (le lecteur du système ne lit pas /data/local/tmp) */
    private java.io.File sonPerso() {
        java.io.File src = new java.io.File(valeur("son", "/data/local/tmp/baytii-adhan.mp3"));
        java.io.File local = new java.io.File(getFilesDir(), "adhan.mp3");
        try {
            if (src.canRead() && src.length() > 10000 && (local.length() != src.length() || local.lastModified() < src.lastModified())) {
                try (java.io.InputStream in = new java.io.FileInputStream(src); java.io.OutputStream out = new java.io.FileOutputStream(local)) {
                    byte[] t = new byte[65536]; int n;
                    while ((n = in.read(t)) > 0) out.write(t, 0, n);
                }
            }
        } catch (Exception e) { android.util.Log.w("BaytiiTV", "copie du son", e); }
        return local.length() > 10000 ? local : null;
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent ev) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_BACK) {
            if (test) finish(); // vrai adhan : on ne peut pas l'arrêter
            return true;
        }
        return super.onKeyDown(code, ev);
    }

    @Override
    public void onBackPressed() { if (test) finish(); }

    @Override
    protected void onDestroy() {
        arreter();
        super.onDestroy();
    }

    private void arreter() {
        if (lecteur != null) {
            try { lecteur.stop(); } catch (Exception ignore) { }
            lecteur.release();
            lecteur = null;
        }
        if (audio != null && focus != null && Build.VERSION.SDK_INT >= 26) audio.abandonAudioFocusRequest(focus);
    }
}
