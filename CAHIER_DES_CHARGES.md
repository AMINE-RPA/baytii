# Appli mobile Home Assistant — cahier des charges

*Brouillon du 13/12/2026 — rien n'est codé.*

## 1. Objectif

Une application Android codée en React, pour contrôler Home Assistant :
- **à la maison comme dehors**, sans rien faire à la main ;
- **sans VPN pour tout le téléphone** : seule l'appli passe par ZeroTier, le reste du Wi-Fi et de la 4G n'est pas touché ;
- plus tard, avec une interface « à mon image » (écrans à définir dans un second temps).

## 2. Point n° 1 : la connexion automatique

| Situation | Ce que fait l'appli |
|---|---|
| Ouverture de l'appli ou changement de réseau | Elle lit le **nom du Wi-Fi** |
| Wi-Fi = le Wi-Fi de la maison (réglé dans l'appli) → **à la maison** | Connexion directe à l'adresse locale de Home Assistant, sans tunnel |
| Autre Wi-Fi ou 4G → **dehors** | Elle démarre un nœud ZeroTier **intégré à l'appli** et se connecte à l'adresse ZeroTier de Home Assistant |
| Sécurité | Si le Wi-Fi est le bon mais que le Pi ne répond pas en 1 s, l'appli essaie quand même le tunnel |
| Appli en arrière-plan plus de 2 min | Le nœud ZeroTier s'arrête pour économiser la batterie |
| Réseau qui change pendant l'utilisation (Wi-Fi ↔ 4G) | Nouveau test et bascule automatique |

- Un **indicateur** visible en permanence : 🏠 Maison / 🌐 À distance / ⏳ Connexion / ⚠️ Injoignable.
- **Autorisation de localisation demandée dès le premier lancement** : Android l'exige pour lire le nom du Wi-Fi, et elle servira à de futures fonctions.

### Comment l'appli fait sans VPN système

- Elle embarque **libzt**, la bibliothèque officielle de ZeroTier qui fonctionne à l'intérieur d'une appli.
- L'appli devient elle-même un membre de votre réseau ZeroTier. Il faut l'**autoriser une seule fois** sur my.zerotier.com.
- Un petit relais interne fait passer les échanges avec Home Assistant (WebSocket + API) par ce tunnel.
- Aucune icône 🔑 VPN, aucun effet sur les autres applis. L'appli ZeroTier officielle peut être désinstallée.

**Risque :** libzt sur Android demande un module natif (Kotlin). C'est la partie la plus technique. On teste ZeroTier intégré en premier. **Si ça bloque, le plan B doit être gratuit** (pas de Cloudflare, pas de Nabu Casa). Piste : un VPN propre à l'appli (VpnService Android limité à l'appli seule) vers WireGuard ou ZeroTier.

## 3. Connexion au compte Home Assistant

- Connexion avec **votre compte HA** (écran de connexion officiel de HA, OAuth2), une seule fois.
- Les jetons sont rangés dans le stockage sécurisé du téléphone.
- Pas de jeton longue durée écrit en dur dans l'appli.

## 4. Technique

- **React Native + TypeScript**, avec Expo en « dev build ». Expo Go ne suffit pas à cause du module natif ZeroTier.
- **home-assistant-js-websocket** pour parler à HA, en temps réel.
- **Android uniquement** pour l'instant. L'appli s'installe directement (fichier APK), sans Play Store.
- Le code est dans ce dossier : `appli-mobile/`.

## 5. Notifications : elles passent dans la nouvelle appli

- **L'appli Companion officielle sera supprimée** : la nouvelle appli reçoit toutes les notifications (adhan, rappels de prière, Ramadan, alertes), avec son propre design.
- Envoi gratuit par Firebase Cloud Messaging. Home Assistant envoie la notification, Google la livre au téléphone, même hors de la maison et sans tunnel.
- Il faudra **adapter les automatisations** qui envoient les notifications à l'appli Companion. On ne fait cette bascule qu'une fois la nouvelle appli fiable.
- Le design est limité par Android (icône, couleur, image, boutons d'action), mais on peut s'approcher du style de l'appli.

### Prières et adhan

- **Horaires : uniquement Mawaqit** (Mosquée Sahaba - Créteil), jamais un calcul. La maquette embarque le calendrier annuel extrait de mawaqit.net. L'appli lira les capteurs Mawaqit de Home Assistant.
- Rappel avant la prière : durée réglable de 5 à 60 min.
- Adhan : deux adhans inclus, libres de droits (CC0, Wikimedia Commons), dont celui d'Aaqib Azeez par défaut. On peut aussi choisir un fichier audio du téléphone (MP3, M4A, OGG, WAV), et activer l'adhan prière par prière.
- Pas d'audio tiré de YouTube : ce n'est pas autorisé par YouTube, et une notification Android a besoin d'un fichier audio local.

## 5 bis. Hors v1

- iPhone, montre, widgets.

## 6. Étapes

0. **Maquette HTML** (`maquette/index.html`) : on fixe le design et les fonctions avant de coder l'appli.
1. **Préparer le PC** : Node.js, Android Studio + SDK, JDK 17, débogage USB sur le téléphone.
2. **Squelette de l'appli** : connexion HA en local + indicateur + un écran de test (allumer/éteindre une lumière).
3. **Tunnel ZeroTier intégré** + bascule automatique. Test en 4G.
4. **Interface « à mon image »** : style, écrans, scènes (Cinéma, Détente, Dodo…), prières, TV, énergie.
5. APK final, installé sur le téléphone.

## 6 bis. GitHub et site du projet

- Tout le projet est sur **GitHub** : code de l'appli, maquette, cahier des charges.
- La maquette devient le **site de présentation** du projet (GitHub Pages, gratuit) :
  - le téléphone simulé, comme démo interactive ;
  - une description de ce que fait l'appli ;
  - une section **Télécharger** qui pointe vers l'APK publié dans les **Releases** GitHub.
- **Pas de données personnelles dans le dépôt** s'il est public : ni le Network ID ZeroTier, ni les adresses IP, ni le nom du Wi-Fi, ni les jetons. L'appli doit donc se **configurer au premier lancement** (adresse HA, Wi-Fi de la maison, réseau ZeroTier), et le site montre des données d'exemple.

## 7. À décider

- [x] Accès à distance : ZeroTier intégré d'abord, plan B gratuit uniquement.
- [x] Détection par nom du Wi-Fi + autorisation de localisation.
- [x] Notifications dans la nouvelle appli, sans Companion.
- [x] Style : blanc minimaliste, noir, cartes arrondies (références ronasit / Kakao).
- [ ] Nom de l'appli et icône.
- [ ] Valider la maquette écran par écran.
