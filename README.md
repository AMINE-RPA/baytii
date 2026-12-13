# Baytii

Application Android personnelle pour piloter Home Assistant, avec une interface sur mesure.

- **Lumières** : arc de luminosité, préréglages, programmation, LED avec couleur au choix.
- **Prières** : horaires Mawaqit, rappel avant la prière, adhan au choix.
- **Énergie** : consommation par jour et par appareil.
- **Connexion automatique** : en local sur le Wi-Fi de la maison, via ZeroTier intégré à l'appli en dehors.
- **Thème** clair, sombre ou automatique.

Aucune donnée personnelle (prénom, adresses, réseau ZeroTier, Wi-Fi) n'est écrite dans le code : tout se renseigne dans l'appli au premier lancement et se modifie ensuite dans les Réglages.

## Contenu

- `maquette/index.html` : maquette interactive (ouvrir dans un navigateur).
- `site/index.html` : site de présentation (publié sur GitHub Pages avec la maquette).
- `app/` : appli Android. Pour l'instant, la maquette dans une WebView (Capacitor), en attendant l'appli React Native.
- `tv/` : **Baytii TV**, appli Android TV : la touche rouge de la télécommande ouvre un panneau latéral pour piloter la maison par-dessus n'importe quelle appli.
- `CAHIER_DES_CHARGES.md` : choix techniques et fonctionnalités.

## Compiler l'APK

Rien à installer sur le PC : l'APK est compilé par GitHub Actions (`.github/workflows/android.yml`).

- À chaque envoi sur `main`, l'APK est disponible dans l'onglet **Actions** (artefact `baytii-apk`).
- Pour publier une version dans les **Releases** : créer un tag, par exemple `git tag v0.3.0 && git push --tags`.

## ZeroTier

L'accès à distance utilise [libzt](https://github.com/zerotier/libzt) (licence BSL 1.1, usage personnel non commercial), compilée pour Android par GitHub Actions. Le téléphone rejoint votre réseau ZeroTier depuis l'appli seulement, sans VPN système. Au premier usage, autorisez l'identifiant affiché dans Réglages → Accès sur my.zerotier.com.

## Baytii TV

Panneau latéral pour Android TV / Google TV, compilé en `baytii-tv.apk` (artefact `baytii-tv-apk` et Releases).

- La touche rouge de la télécommande (modifiable dans l'appli) ouvre ou ferme le panneau ; ▲▼ pour choisir, OK pour activer, ◀▶ pour l'intensité des lumières, Retour pour fermer.
- Le panneau affiche les scènes, lumières, interrupteurs et modes de Home Assistant, la météo, la prochaine prière et la consommation.
- La touche est captée par un service d'accessibilité, à activer une fois dans Paramètres → Accessibilité → Baytii TV. Il n'écoute que cette touche et ne lit pas l'écran.
- La connexion (adresse + jeton) se saisit dans l'appli, ou s'envoie par ADB :
  `am start -n fr.baytii.tv/.ReglagesActivity --es url http://IP:8123 --es jeton JETON --es masquer input_boolean.exemple`
