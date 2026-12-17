# NearDrop

[English](README.md) · **Français**

[![Dernière version](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=version)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Plateformes](https://img.shields.io/badge/plateformes-Android%20%7C%20Linux%20%C2%B7%20Fedora%20%C2%B7%20DMS-4f8cff?style=flat-square)](#téléchargement)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3ddc84?style=flat-square&logo=android&logoColor=white)](#android)

NearDrop partage des fichiers, des photos et du texte presse-papiers entre ton téléphone et ton PC, dans l'esprit d'AirDrop. Tout passe par ton Wi-Fi local : pas de compte, pas de cloud, pas de câble.

NearDrop s'appelait SimpleDrop avant la 0.4.0. Les anciennes releases SimpleDrop restent sur la page [Releases](https://github.com/neroxx08/NearDrop/releases), avec le préfixe `Archive` dans leur titre.

Le projet a deux parties :

- **NearDrop pour Android** — une app en Liquid Glass avec trois onglets : Send, Receive et Settings. Envoie vers un PC appairé, tape un autre téléphone Android en NFC, et vois les appareils AirDrop à proximité sur l'onglet Send (lecture seule pour le moment). Les appareils et l'appairage sont dans Settings ; Clipboard est masqué pour le moment.
- **NearDrop pour PC** — un petit service et un widget de bureau. Pour l'instant, il tourne sur Fedora avec Niri et DMS. Le support de toutes les distributions Linux est la prochaine étape.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-share.png" width="180" alt="Écran Send"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-receive.png" width="180" alt="Écran Receive"><br><sub><b>Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-settings.png" width="180" alt="Écran Settings"><br><sub><b>Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-animation.png" width="180" alt="Animation d'envoi NFC"><br><sub><b>Tap NFC</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-airdrop.png" width="180" alt="Section Nearby AirDrop"><br><sub><b>Nearby AirDrop</b></sub></td>
  </tr>
</table>

## Fonctionnalités

- **Nearby AirDrop (lecture seule)** : l'onglet Send scanne les annonces Bluetooth Low Energy et liste les appareils Apple autour, avec leur état AirDrop (`AirDrop on` ou `AirDrop off`), leur distance approximative et ce qu'ils font. Sur iPhone, règle AirDrop sur Everyone for 10 minutes pour apparaître en `AirDrop on`. NearDrop voit les appareils AirDrop mais ne peut pas encore envoyer de fichiers vers AirDrop.
- **Envoyer des fichiers** depuis l'app ou depuis n'importe quel menu de partage : tous types de fichiers, plusieurs fichiers à la fois, et texte partagé.
- **Téléphone à téléphone avec un tap NFC** : garde NearDrop ouvert sur l'onglet Receive du téléphone qui reçoit, ouvre Share sur celui qui envoie et approche les deux téléphones. Une onde lumineuse de tap et un éclat de la lumière du haut se jouent, puis les photos sont aspirées seules dans la lumière et arrivent sur l'autre téléphone. Les deux téléphones doivent être sur le même Wi-Fi ; le NFC ne transmet que l'adresse et la clé de session. Le receveur range les photos dans `Pictures/NearDrop`, les vidéos dans `Movies/NearDrop` et les autres fichiers dans `Download/NearDrop`, et montre chaque arrivée avec une carte qui glisse et un aperçu.
- **Éventail de photos** : plusieurs photos s'affichent en éventail, jusqu'à 6 cartes qui tournent doucement. Au-delà de 6, un badge `+X` indique combien sont cachées. Pendant l'envoi, les cartes sont aspirées une par une dans la lumière en tournant.
- **Lumière et étoiles en haut** : une lumière douce brille depuis le bord supérieur sur le quart haut de l'écran, et de petites étoiles réparties sur toute la largeur sont aspirées vers le haut, sur l'onglet Receive et sur l'écran swipe-to-send. Quand tu glisses vers le haut pour envoyer, la photo est aspirée dans la lumière de la même façon (avec des pulsations haptiques douces pendant le glissement). La vitesse, le nombre d'étoiles et la force d'aspiration se règlent dans Settings → Send animation, avec un bouton Preview qui ouvre une photo d'exemple.
- **Settings en grille** : des cases carrées pour Appearance, Send animation, Devices, Experience, Updates et About ; les cases apparaissent l'une après l'autre et chaque panneau d'options glisse à l'ouverture. Chaque case ouvre ses options.
- **Progression en direct** : pourcentage, vitesse, compteur de fichiers, écran de succès et historique des envois.
- **Presse-papiers partagé** : le côté PC est prêt ; l'onglet Clipboard Android est masqué pour le moment et reviendra plus tard.
- **Appairage unique** avec un code à 6 chiffres. Le PC garde un jeton secret pour chaque téléphone appairé.
- **Interface Liquid Glass** : flou, vibrance et réfraction en lentille, avec un menu de teinte (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) et un curseur d'intensité de la teinte.
- **Thèmes** : sombre, clair ou système, choisis avec un sélecteur à onglets en verre liquide ; couleurs d'accent Ocean, Violet, Emerald et Sunset ; en mode sombre, un curseur Background va du noir AMOLED pur au gris foncé doux.
- **L'icône suit la couleur d'accent** : Ocean, Violet, Emerald ou Sunset.
- **Réglages en plus** : Liquid glass activé/désactivé, 120 Hz et haptics.
- **Écran de Setup** au premier lancement : nom de l'appareil, couleur d'accent, mode et options. Il se rouvre depuis Settings.
- **Mises à jour intégrées** : vérification des releases GitHub, téléchargement de l'APK avec barre de progression, puis écran What's new après la mise à jour.
- **Widget DMS (PC)** : caché au repos ; il apparaît pendant un transfert avec anneau de progression, pourcentage et vitesse, et ouvre un centre de contrôle avec les onglets Live, Pair et Files. Une seule notification par lot.

## Téléchargement

| Quoi | Fichier | Remarques |
| --- | --- | --- |
| **Android 9+** | `NearDrop-android-0.5.1.apk` | Dernière version Android |
| **PC** — Fedora · Niri · DMS | `NearDrop-pc-0.4.0.tar.gz` | Service, outil en ligne de commande, widget DMS et installateur |

Tous les fichiers et les aperçus sont sur la page [Releases](https://github.com/neroxx08/NearDrop/releases/latest).

## Android

**Prérequis :** Android 9 (API 28) ou plus récent.

1. Télécharge le dernier APK depuis [Releases](https://github.com/neroxx08/NearDrop/releases/latest).
2. Ouvre-le et autorise l'installation depuis cette source quand Android le demande.
3. Pour mettre à jour plus tard, utilise **Settings → Updates → Check for updates** dans l'app, ou installe le nouvel APK par-dessus l'ancien. Tes données sont conservées.

NearDrop a un nouveau nom de paquet. SimpleDrop 0.3.3-rev5 et les versions plus anciennes restent une app à part : désinstalle SimpleDrop après le passage, puis réappaire ton PC dans NearDrop.

Clipboard est masqué pour le moment et reviendra dans une prochaine version.

En option : active **NearDrop clipboard sync** dans les réglages d'accessibilité d'Android pour synchroniser le presse-papiers en arrière-plan tant que l'écran est allumé.

## PC (Fedora · Niri · DMS)

**Prérequis :** Fedora Workstation, Python 3, `curl` et DMS (DankMaterialShell) sur Niri ou un autre compositeur Wayland. Pour le presse-papiers partagé, installe `wl-clipboard` (`sudo dnf install wl-clipboard`). `firewalld` est optionnel : l'installateur ouvre les ports `8787/tcp` et `8787/udp` s'il est actif. Mise à jour depuis SimpleDrop : lance `./install.sh install` ; il retire l'ancien service, les anciens binaires et le plugin DMS SimpleDrop. L'ancienne config et les fichiers reçus sont conservés.

```bash
tar -xzf NearDrop-pc-0.4.0.tar.gz
cd NearDrop-pc-0.4.0
./install.sh
```

Sans argument, `./install.sh` ouvre un menu : installer ou mettre à jour, statut, vérification complète, redémarrer le service, journaux, réinstaller le plugin DMS, ouvrir le pare-feu, désinstaller. Les mêmes actions existent en commandes :

```bash
./install.sh install      # installe ou met à jour tout
./install.sh update       # met à jour et redémarre le service
./install.sh status       # versions : dossier, fichiers installés, service, plugin
./install.sh doctor       # vérification complète : versions, service, plugin, pare-feu
./install.sh uninstall    # retire NearDrop (garde les réglages et les fichiers)
```

Puis dans DMS : **Settings → Plugins → Scan for Plugins**, active **NearDrop**, et ajoute-le à ta DankBar.

- **Fichiers reçus** : dans ton dossier Images, sous `NearDrop` (`neardropctl status` affiche le chemin exact).
- **Config et téléphones appairés** : `~/.config/neardrop/config.json` (mode 600).
- **Code d'appairage** : `neardropctl code` ou `neardropctl status`.
- **Journaux du service** : `journalctl --user -u neardropd -f`.

Plus de détails PC dans le fichier `pc/README.md`, à l'intérieur de l'archive de la release.

## Appairer et envoyer

1. Mets les deux appareils sur le même Wi-Fi. Évite les réseaux invités avec isolation des clients.
2. Sur le PC, récupère le code à 6 chiffres : lance `neardropctl code`, ou ouvre l'onglet Pair du widget NearDrop pendant ou juste après un transfert.
3. Sur le téléphone : **Settings → Manage devices → Pair a PC**, choisis ton PC dans la liste (ou tape son adresse IP), puis saisis le code.
4. Partage des fichiers depuis n'importe quelle app vers NearDrop et glisse vers le haut, ou ouvre NearDrop → **Send → Choose files**.
5. Les fichiers arrivent sur le PC, la capsule DMS montre la progression, et une seule notification apparaît pour tout le lot.

Téléphone à téléphone (les deux sous Android 9+ avec NFC, même Wi-Fi) : garde NearDrop ouvert sur l'onglet **Receive** du téléphone qui reçoit, ouvre le menu de partage sur celui qui envoie, choisis NearDrop, puis approche les deux téléphones. Le téléphone qui envoie montre une onde lumineuse de tap, les photos volent seules dans la lumière du haut, et elles apparaissent sur l'autre téléphone un instant plus tard. Le NFC sert seulement à transmettre l'adresse et la clé de session à usage unique ; les fichiers passent par le Wi-Fi.

Si le PC n'apparaît pas sur le téléphone, vérifie que les deux appareils sont sur le même Wi-Fi, puis tape l'adresse IP du PC (affichée par `neardropctl status`).

## Comment ça marche

- **Découverte** : diffusion UDP sur le port 8787. Le téléphone envoie `NEARDROP_DISCOVER_V1` ; le PC répond avec son nom, son id et son port. Tu peux aussi taper l'adresse IP du PC.
- **Appairage** : `POST /v1/pair` avec le code à 6 chiffres. Le PC renvoie un jeton secret pour ce téléphone et tire un nouveau code.
- **Transferts** : envois HTTP sur le port 8787, un fichier à la fois (`POST /v1/transfer`), avec des en-têtes de lot en option. Le PC enregistre chaque fichier dans son dossier de réception et envoie une seule notification pour le lot.
- **Nearby AirDrop** : scan Bluetooth Low Energy des annonces Apple Continuity (company ID `0x004C`) tant que l'onglet Send est ouvert. Nearby Info (`0x10`) est envoyé en permanence par iPhone, iPad et Mac, et son bit de réception AirDrop marque l'appareil comme `AirDrop on` ; les annonces AirDrop (`0x05`) marquent un appareil dont la feuille de partage est ouverte, et Handoff (`0x0C`) ajoute les autres appareils Apple. La détection est en lecture seule : Android standard ne donne pas accès à la liaison AWDL d'Apple, donc les fichiers passent toujours par un PC appairé ou un autre téléphone NearDrop.
- **Téléphone à téléphone (Android)** : tant que NearDrop est ouvert, le téléphone fait tourner un petit serveur HTTP sur un port aléatoire et répond aux lecteurs NFC via l'émulation de carte hôte (AID personnalisé `NEARDROP-ANDROID`). Le téléphone qui envoie lit le nom, l'adresse Wi-Fi, le port et le jeton de session à usage unique du receveur dans la charge NFC, puis envoie chaque fichier sur `POST /v1/transfer` avec ce jeton.
- **Presse-papiers** : `GET /v1/clip` et `POST /v1/clip`, authentifiés avec le jeton du téléphone. Le PC lit et écrit le presse-papiers avec `wl-clipboard` (repli sur `dms cl copy` pour l'écriture). Les 20 derniers clips restent en mémoire.
- **Widget** : une API d'admin locale (`/v1/admin/status`, `/v1/admin/pill` et d'autres) pilote la capsule DMS et son popout.

## Confidentialité

- Tout reste sur ton réseau local. NearDrop n'a ni compte, ni télémétrie, ni cloud.
- Seuls les téléphones appairés avec un jeton valide peuvent envoyer des fichiers ou utiliser le presse-papiers sur le PC. En téléphone à téléphone, seul un téléphone ayant lu la clé de session à usage unique du receveur par NFC peut envoyer.
- Le PC garde le presse-papiers partagé en mémoire seulement (20 derniers clips) ; il est vidé au redémarrage du service.
- La seule requête réseau externe est la vérification des mises à jour, de l'app Android vers GitHub.
- Nearby AirDrop lit seulement les annonces Bluetooth autour de toi tant que l'onglet Send est ouvert et au premier plan. Rien n'est envoyé, conservé ni téléversé ; les appareils sont oubliés après 15 secondes sans annonce.

## Versions

Les versions suivent la forme `0.X.Y-revZ`. Les petites mises à jour incrémentent la révision (`rev1`, `rev2`, ...), et le `versionCode` Android augmente de 1 à chaque release. Après chaque mise à jour, l'app affiche **What's new** avec les vrais changements ; les mêmes notes sont sur la page de la release.

## Feuille de route

- [x] App Android et compagnon Fedora (Niri + DMS)
- [x] Renommage en NearDrop (0.4.0)
- [ ] Linux pour toutes les distributions : version PC portable
- [ ] Android : optimisation et finitions
- [ ] Windows
- [ ] Plateformes suivantes (iOS et autres) : à décider

## Crédits

- Composants Liquid Glass adaptés d'AndroidLiquidGlass (`com.kyant.backdrop` et shapes).

---

Fait par [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
