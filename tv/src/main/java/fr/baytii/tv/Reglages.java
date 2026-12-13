package fr.baytii.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

/** Réglages enregistrés sur la TV (rien n'est écrit dans le code ni dans le dépôt). */
final class Reglages {
    static final int TOUCHE_PAR_DEFAUT = KeyEvent.KEYCODE_PROG_RED;

    private final SharedPreferences p;

    Reglages(Context c) { p = c.getSharedPreferences("baytii", Context.MODE_PRIVATE); }

    String url() { return p.getString("url", ""); }
    String jeton() { return p.getString("jeton", ""); }
    int touche() { return p.getInt("touche", TOUCHE_PAR_DEFAUT); }
    /** Entités à cacher dans le panneau, séparées par des virgules. */
    String masquer() { return p.getString("masquer", ""); }
    boolean pret() { return !url().isEmpty() && !jeton().isEmpty(); }

    /** L'adresse et le jeton vont toujours ensemble : on ne peut pas changer l'adresse sans redonner un jeton. */
    void enregistrerConnexion(String url, String jeton) {
        String u = url.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        p.edit().putString("url", u).putString("jeton", jeton.trim()).apply();
    }

    void enregistrerTouche(int code) { p.edit().putInt("touche", code).apply(); }
    void enregistrerMasquer(String liste) { p.edit().putString("masquer", liste.trim()).apply(); }
}
