# NearDrop

[English](README.md) · **Français**

Partage des fichiers, des photos et du texte presse-papiers entre ton téléphone et ton PC, comme AirDrop — sur ton Wi-Fi local. Pas de compte, pas de cloud, pas de câble.

[![Dernière version](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=version)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Android](https://img.shields.io/badge/Android-0.8.0-3ddc84?style=flat-square&logo=android&logoColor=white)](#versions-actuelles)
[![Linux](https://img.shields.io/badge/Linux-0.4.0-fcc624?style=flat-square&logo=linux&logoColor=black)](#versions-actuelles)

## Versions actuelles

| Plateforme | Version | Téléchargement | Prérequis |
| --- | --- | --- | --- |
| **Android** | **0.8.0** | [`NearDrop-android-0.8.0.apk`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-android-0.8.0.apk) | Android 9 (API 28) ou plus récent |
| **Linux (PC)** | **0.4.0** | [`NearDrop-pc-0.4.0.tar.gz`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-pc-0.4.0.tar.gz) | Python 3 et les services utilisateur systemd |

Tous les fichiers et les aperçus sont sur la page [Releases](https://github.com/neroxx08/NearDrop/releases/latest).

## Vue d'ensemble

- **NearDrop pour Android** — une app en Liquid Glass avec trois onglets : **Send**, **Receive** et **Settings**. Appaire tes appareils, envoie par NFC ou Wi-Fi et suis les transferts en direct.
- **NearDrop pour PC** — un petit service en arrière-plan et `neardropctl` pour Linux. Il reçoit les fichiers par Wi-Fi, appaire les téléphones avec un code à 6 chiffres et expose le presse-papiers du PC.

> NearDrop s'appelait **SimpleDrop** avant la 0.4.0. Les anciennes releases SimpleDrop restent sur la page [Releases](https://github.com/neroxx08/NearDrop/releases), avec le préfixe `Archive` dans leur titre.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-share.png" width="180" alt="Écran Send"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-receive.png" width="180" alt="Écran Receive"><br><sub><b>Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-settings.png" width="180" alt="Écran Settings"><br><sub><b>Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-animation.png" width="180" alt="Animation d'envoi NFC"><br><sub><b>Tap NFC</b></sub></td>
  </tr>
</table>

## Vérification des distributions Linux

| Distribution | Service + CLI | Installateur | Statut |
| --- | --- | --- | --- |
| **Fedora Workstation** | Fonctionne | Fonctionne | Cible principale |
| **Ubuntu 24.04** | Testé : découverte, appairage, transfert, réception | Testé : fichiers copiés | Service et installateur fonctionnels |
| **Debian, Arch, openSUSE, autres** | Non testé | Non testé | Devrait fonctionner ; pas de test officiel |

- **Le widget de bureau DMS n'est pas encore disponible.** Il fonctionnait mal aux tests, donc il n'est pas pris en charge pour le moment. Côté PC, utilise le service en arrière-plan et `neardropctl` (statut, code d'appairage, renommer, désappairer).
- Le service n'utilise que la bibliothèque standard de Python 3. Les notifications de bureau passent par `notify-send`.
- Sur Ubuntu 24.04, l'installateur copie le service, le CLI et l'unité systemd. L'étape pare-feu ne gère que `firewalld` ; si `ufw` est actif, ouvre les ports `8787/tcp` et `8787/udp` toi-même (`sudo ufw allow 8787`).
- Ubuntu 24.04 a été testé avec le service et l'installateur seulement, pas avec l'app Android sur un vrai réseau Wi-Fi.

## Fonctionnalités

### Envoi

- **Onglet Send** — choisis un ou plusieurs fichiers ; les miniatures restent centrées (jusqu'à 3, puis une tuile `+N`). Des onglets liquides basculent entre **Tap-to-share** (NFC) et **Local** (Wi-Fi ou PC appairé).
- **Choisir la destination** — en mode Local, le flow d'envoi liste tes appareils : choisis **PC** ou **Android**, sélectionne l'appareil exact, et le bouton d'envoi affiche son nom. Les téléphones Android apparaissent tant que NearDrop est ouvert sur leur onglet Receive ou tant que leur mode arrière-plan est activé.
- **Menu de partage** — NearDrop accepte tous les types de fichiers, plusieurs fichiers à la fois, le texte partagé et le menu de sélection de texte.
- **Téléphone à téléphone par NFC** — ouvre Receive sur le téléphone qui reçoit, partage depuis celui qui envoie et approche les deux téléphones. Une onde de tap et un éclat de la lumière du haut se jouent, puis les photos volent dans la lumière et arrivent sur l'autre téléphone. Le NFC échange seulement l'adresse et la clé de session à usage unique ; les fichiers passent par le Wi-Fi.
- **Transfert en direct** — pourcentage, vitesse, compteur de fichiers, écran de succès et historique.

### Réception

- **Onglet Receive** — reçoit par NFC ou Wi-Fi, avec une carte qui glisse et un aperçu pour chaque nouveau fichier.
- **Dossiers de réception** — les photos vont dans `Pictures/NearDrop`, les vidéos dans `Movies/NearDrop` et les autres fichiers dans `Download/NearDrop`.
- **Mode arrière-plan** — continue de recevoir quand l'app est en arrière-plan. Les téléphones du même Wi-Fi voient toujours ce téléphone. Une notification persistante indique que NearDrop est prêt, et une notification arrive à chaque fichier reçu.

### Interface

- **Liquid Glass** — flou, vibrance et réfraction en lentille, un menu de teinte (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) et un curseur d'intensité de la teinte.
- **Lumière et étoiles en haut** — une lumière douce brille depuis le bord supérieur. Les étoiles descendent dans la lumière sur Receive, jaillissent quand tu tapes Share et suivent ton glissement sur swipe-to-send avec des pulsations haptiques douces.
- **Éventail de photos** — jusqu'à 6 photos en éventail qui tourne doucement ; un badge `+X` compte le reste, et les cartes sont aspirées une par une dans la lumière pendant l'envoi.
- **Thèmes et accents** — sombre, clair ou système ; couleurs d'accent Ocean, Violet, Emerald et Sunset ; un curseur Background en mode sombre va du noir AMOLED pur au gris foncé doux. L'icône suit la couleur d'accent.
- **Appairage et setup liquides** — l'appairage d'un PC montre un radar qui pulse, des cartes PC en verre, un champ d'adresse manuel qui se déplie et six cases de code avec un tremblement en cas de mauvais code. L'écran Setup au premier lancement couvre le nom de l'appareil, la couleur d'accent, le mode et les options ; il se rouvre depuis Settings.
- **Settings en grille** — des cases carrées pour Appearance, Send animation, Devices, Experience, Updates, About et Permissions. Send animation a des curseurs de vitesse, nombre d'étoiles et force d'aspiration, plus un bouton Preview. Options en plus : Liquid glass activé/désactivé, 120 Hz et haptics.

### Mises à jour et permissions

- **Mises à jour intégrées** — vérifie les releases GitHub, télécharge l'APK avec une barre de progression, puis affiche What's new après la mise à jour. Un toast en verre descend en haut quand une version plus récente est disponible.
- **Options de mise à jour** — dans **Settings → Updates**, active **Receive Beta Version** (peut être instable ou planter) et **Update Automatically** (télécharge en arrière-plan et installe au prochain démarrage de NearDrop).
- **Sélecteur de couleur d'accent** — glisse pour l'aperçu, puis tape **Apply** pour changer l'app.
- **Page Permissions** — état en direct du mode arrière-plan, des notifications, de l'optimisation batterie, du NFC, de l'installation des mises à jour, de la synchro du presse-papiers, du Wi-Fi et des vibrations, avec un raccourci vers le bon écran Android pour chaque réglage.

### Côté PC

- **Service et CLI** — découverte UDP, appairage à 6 chiffres, envois HTTP sur le port 8787, une notification de bureau par lot, et `neardropctl` pour le statut, le code d'appairage, renommer et désappairer.
- **Presse-papiers partagé** — le côté PC est prêt (`wl-clipboard`, avec repli sur `dms cl copy` ; les 20 derniers clips restent en mémoire). L'onglet Clipboard Android est masqué pour le moment.
- **Widget DMS** — pas encore disponible (voir les notes de compatibilité ci-dessus).

## Installation

### Android

**Prérequis :** Android 9 (API 28) ou plus récent.

1. Télécharge le dernier APK depuis [Releases](https://github.com/neroxx08/NearDrop/releases/latest).
2. Ouvre-le et autorise l'installation depuis cette source quand Android le demande.
3. Pour mettre à jour plus tard, utilise **Settings → Updates → Check for updates**, ou installe le nouvel APK par-dessus l'ancien. Tes données sont conservées.

- SimpleDrop 0.3.3-rev5 et les versions plus anciennes sont une app à part : désinstalle SimpleDrop après le passage, puis réappaire ton PC dans NearDrop.
- En option : active **NearDrop clipboard sync** dans les réglages d'accessibilité d'Android pour synchroniser le presse-papiers en arrière-plan tant que l'écran est allumé.
- En option : active le **mode arrière-plan** dans **Settings → Permissions** ; autorise les notifications et règle l'optimisation batterie sur Unrestricted pour une meilleure fiabilité.

### Linux (PC)

**Prérequis :** Linux avec Python 3 et les services utilisateur systemd, et `curl`. Pour le presse-papiers partagé, installe `wl-clipboard` (`sudo dnf install wl-clipboard` sur Fedora, `sudo apt install wl-clipboard` sur Ubuntu). `firewalld` est optionnel : l'installateur ouvre les ports `8787/tcp` et `8787/udp` s'il est actif ; sur un autre pare-feu (par exemple `ufw`), ouvre ces ports toi-même.

```bash
tar -xzf NearDrop-pc-0.4.0.tar.gz
cd NearDrop-pc-0.4.0
./install.sh
```

Sans argument, `./install.sh` ouvre un menu : installer ou mettre à jour, statut, vérification complète, redémarrer, journaux, ouvrir le pare-feu, désinstaller. Les mêmes actions existent en commandes :

```bash
./install.sh install      # installe ou met à jour tout
./install.sh update       # met à jour et redémarre le service
./install.sh status       # versions : dossier, fichiers installés, service
./install.sh doctor       # vérification complète : versions, service, pare-feu
./install.sh uninstall    # retire NearDrop (garde les réglages et les fichiers)
```

Mise à jour depuis SimpleDrop : `./install.sh install` retire l'ancien service et les anciens binaires SimpleDrop. L'ancienne config et les fichiers reçus sont conservés.

- **Fichiers reçus** — dans ton dossier Images, sous `NearDrop` (`neardropctl status` affiche le chemin exact).
- **Config et téléphones appairés** — `~/.config/neardrop/config.json` (mode 600).
- **Code d'appairage** — `neardropctl code` ou `neardropctl status`.
- **Journaux du service** — `journalctl --user -u neardropd -f`.

Plus de détails PC dans `pc/README.md`, à l'intérieur de l'archive de la release.

## Appairer et envoyer

1. Mets les deux appareils sur le même Wi-Fi. Évite les réseaux invités avec isolation des clients.
2. Sur le PC, récupère le code à 6 chiffres : lance `neardropctl code` ou `neardropctl status`.
3. Sur le téléphone : **Settings → Devices → Pair a PC**, choisis ton PC dans la liste (ou ouvre **Enter the PC address manually** et tape son adresse IP), puis saisis le code.
4. Partage des fichiers depuis n'importe quelle app vers NearDrop et glisse vers le haut, ou ouvre **Send**, tape **Pick one or multiple files**, garde **Local** sélectionné et tape **Share**. Dans le flow d'envoi, choisis PC ou Android, sélectionne l'appareil exact et tape **Send to <device>**.
5. Les fichiers arrivent sur le PC, `neardropctl status` montre les fichiers récents, et une seule notification apparaît pour tout le lot.

**Téléphone à téléphone par Wi-Fi (sans NFC) :** ouvre **Receive** sur le téléphone qui reçoit. Sur celui qui envoie, ouvre **Send**, choisis les fichiers, garde **Local**, tape **Share**, choisis **Android** et sélectionne le téléphone. Le receveur apparaît tant que son onglet Receive est ouvert, ou tout le temps tant que son **mode arrière-plan** est activé.

Si le PC n'apparaît pas sur le téléphone, vérifie que les deux appareils sont sur le même Wi-Fi, puis tape l'adresse IP du PC (affichée par `neardropctl status`).

## Comment ça marche

- **Découverte** — diffusion UDP sur le port 8787. Le téléphone envoie `NEARDROP_DISCOVER_V1` ; le PC répond avec son nom, son id et son port. Un téléphone Android sur l'onglet Receive (ou en mode arrière-plan) répond avec `kind: "android"` et un jeton de session à usage unique. Tu peux aussi taper l'adresse IP du PC.
- **Appairage** — `POST /v1/pair` avec le code à 6 chiffres. Le PC renvoie un jeton secret pour ce téléphone et tire un nouveau code.
- **Transferts** — envois HTTP sur le port 8787, un fichier à la fois (`POST /v1/transfer`), avec des en-têtes de lot en option. Le PC enregistre chaque fichier dans son dossier de réception et envoie une seule notification pour le lot.
- **Téléphone à téléphone** — tant que NearDrop tourne, le téléphone fait tourner un petit serveur HTTP sur un port aléatoire et répond aux lecteurs NFC via l'émulation de carte hôte (AID personnalisé `NEARDROP-ANDROID`). L'expéditeur lit le nom, l'adresse Wi-Fi, le port et le jeton de session à usage unique du receveur dans la charge NFC, puis envoie chaque fichier avec ce jeton.
- **Presse-papiers** — `GET /v1/clip` et `POST /v1/clip`, authentifiés avec le jeton du téléphone. Le PC utilise `wl-clipboard`, avec repli sur `dms cl copy` pour l'écriture. Les 20 derniers clips restent en mémoire.
- **API d'admin** — une API locale (`/v1/admin/status` et d'autres) renvoie l'état du service pour `neardropctl` et le futur widget de bureau.

## Confidentialité

- Tout reste sur ton réseau local. NearDrop n'a ni compte, ni télémétrie, ni cloud.
- Seuls les téléphones appairés avec un jeton valide peuvent envoyer des fichiers ou utiliser le presse-papiers sur le PC. En téléphone à téléphone, seul un téléphone ayant lu la clé de session à usage unique du receveur par NFC, ou l'ayant reçue dans la réponse de découverte tant que l'onglet Receive ou le mode arrière-plan du receveur est actif, peut envoyer.
- Le PC garde le presse-papiers partagé en mémoire seulement (20 derniers clips) ; il est vidé au redémarrage du service.
- La seule requête réseau externe est la vérification des mises à jour, de l'app Android vers GitHub.
- NearDrop ne demande ni Bluetooth ni localisation : la découverte passe uniquement par ton réseau Wi-Fi local. Les autres téléphones NearDrop du même Wi-Fi voient ce téléphone seulement tant que tu restes sur l'onglet Receive ou tant que le mode arrière-plan est activé.

## Versions

Les versions suivent la forme `0.X.Y-revZ`. Les petites mises à jour incrémentent la révision (`rev1`, `rev2`, ...), et le `versionCode` Android augmente de 1 à chaque release. Après chaque mise à jour, l'app affiche **What's new** avec les vrais changements ; les mêmes notes sont sur la page de la release.

## Feuille de route

- [x] App Android et compagnon Linux (Fedora)
- [ ] Widget de bureau DMS : pas encore pris en charge (fonctionnait mal aux tests)
- [x] Renommage en NearDrop (0.4.0)
- [x] Service Linux vérifié sur Ubuntu 24.04
- [ ] Linux pour toutes les distributions : version PC portable et paquets officiels
- [ ] Android : optimisation et finitions
- [ ] Windows
- [ ] Plateformes suivantes (iOS et autres) : à décider

## Crédits

- Composants Liquid Glass adaptés d'AndroidLiquidGlass (`com.kyant.backdrop` et shapes).

---

Fait par [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
