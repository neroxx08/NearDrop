# NearDrop

[English](README.md) · **Français**

NearDrop partage des fichiers, des photos et du texte presse-papiers entre ton téléphone et ton PC, dans l'esprit d'AirDrop. Tout passe par ton Wi-Fi local : pas de compte, pas de cloud, pas de câble.

[![Dernière version](https://img.shields.io/github/v/release/neroxx08/NearDrop?style=flat-square&label=version)](https://github.com/neroxx08/NearDrop/releases/latest)
[![Android](https://img.shields.io/badge/Android-0.8.0-3ddc84?style=flat-square&logo=android&logoColor=white)](#versions-actuelles)
[![Linux](https://img.shields.io/badge/Linux-0.4.0-fcc624?style=flat-square&logo=linux&logoColor=black)](#versions-actuelles)

## Versions actuelles

| Plateforme | Version | Téléchargement | Prérequis |
| --- | --- | --- | --- |
| **Android** | **0.8.0** | [`NearDrop-android-0.8.0.apk`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-android-0.8.0.apk) | Android 9 (API 28) ou plus récent |
| **Linux (PC)** | **0.4.0** | [`NearDrop-pc-0.4.0.tar.gz`](https://github.com/neroxx08/NearDrop/releases/latest/download/NearDrop-pc-0.4.0.tar.gz) | Python 3 et les services utilisateur systemd |

Tous les fichiers et les aperçus sont sur la page [Releases](https://github.com/neroxx08/NearDrop/releases/latest).

## Vérification des distributions Linux

| Distribution | Service + CLI | Installateur | Statut |
| --- | --- | --- | --- |
| **Fedora Workstation** | Fonctionne | Fonctionne | Cible principale |
| **Ubuntu 24.04** | Testé : découverte, appairage, transfert, réception | Testé : fichiers copiés | Service et installateur fonctionnels |
| **Debian, Arch, openSUSE, autres** | Non testé | Non testé | Devrait fonctionner ; pas de test officiel |

- **Le widget de bureau DMS n'est pas encore disponible.** Il fonctionnait mal aux tests, donc il n'est pas pris en charge pour le moment et ne sort pas comme fonctionnalité utilisable. Côté PC, il y a le service en arrière-plan et `neardropctl` (statut, code d'appairage, renommer, désappairer).
- Le service n'utilise que la bibliothèque standard de Python 3. Les notifications de bureau passent par `notify-send`.
- Sur Ubuntu 24.04, l'installateur copie le service, le CLI et l'unité systemd. L'étape pare-feu ne gère que `firewalld`. Si `ufw` est actif, ouvre les ports `8787/tcp` et `8787/udp` toi-même (`sudo ufw allow 8787`).
- Ubuntu 24.04 a été testé avec le service et l'installateur seulement : pas avec l'app Android sur un vrai Wi-Fi.

NearDrop s'appelait SimpleDrop avant la 0.4.0. Les anciennes releases SimpleDrop restent sur la page [Releases](https://github.com/neroxx08/NearDrop/releases), avec le préfixe `Archive` dans leur titre.

Le projet a deux parties :

- **NearDrop pour Android** — une app en Liquid Glass avec trois onglets : Send, Receive et Settings. Choisis un ou plusieurs fichiers, bascule entre Tap-to-share (NFC) et Local (Wi-Fi ou PC appairé) avec les onglets liquides en bas, puis tape Share. Les appareils et l'appairage sont dans Settings ; Clipboard est masqué pour le moment.
- **NearDrop pour PC** — un petit service en arrière-plan et `neardropctl`. Il cible Fedora ; le service tourne aussi sur d'autres distributions Linux (voir la vérification ci-dessus). Le widget de bureau DMS n'est pas encore disponible (il fonctionnait mal aux tests). Le support de toutes les distributions Linux est la prochaine étape.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-share.png" width="180" alt="Écran Send"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-receive.png" width="180" alt="Écran Receive"><br><sub><b>Receive</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-settings.png" width="180" alt="Écran Settings"><br><sub><b>Settings</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/NearDrop/releases/latest/download/preview-animation.png" width="180" alt="Animation d'envoi NFC"><br><sub><b>Tap NFC</b></sub></td>
  </tr>
</table>

## Fonctionnalités

- **Nouvel écran Send** : un seul bouton **Pick one or multiple files** et les miniatures des fichiers choisis, centrées (jusqu'à 3, avec une tuile `+N` s'il y en a plus). Une barre d'onglets liquide en bas bascule entre **Tap-to-share** (approche deux téléphones avec le NFC, puis tape **Share**) et **Local** (les étoiles montent vers la lumière du haut, et un bouton **Choose device** ouvre un panneau avec tes PC appairés et les téléphones NearDrop du même Wi-Fi).
- **Choisir où partent les fichiers** : en mode Local, après avoir choisi des fichiers et tapé Share, le flow d'envoi les liste dans une carte bornée qui reste dans l'écran, puis un dock liquide apparaît. Des onglets liquides basculent entre PC et Android, la liste montre les appareils correspondants, et tu choisis l'appareil exact : le bouton d'envoi affiche son nom. Un bouton Cancel liquide est placé juste à côté des onglets. Les téléphones Android du même Wi-Fi apparaissent dans l'onglet Android tant que NearDrop est ouvert sur leur onglet Receive, ou tant que leur mode arrière-plan est activé.
- **Envoyer des fichiers** depuis l'app ou depuis n'importe quel menu de partage : tous types de fichiers, plusieurs fichiers à la fois, et texte partagé.
- **Téléphone à téléphone avec un tap NFC** : garde NearDrop ouvert sur l'onglet Receive du téléphone qui reçoit, ouvre Share sur celui qui envoie et approche les deux téléphones. Une onde lumineuse de tap et un éclat de la lumière du haut se jouent, puis les photos sont aspirées seules dans la lumière et arrivent sur l'autre téléphone. Les deux téléphones doivent être sur le même Wi-Fi ; le NFC ne transmet que l'adresse et la clé de session. Le receveur range les photos dans `Pictures/NearDrop`, les vidéos dans `Movies/NearDrop` et les autres fichiers dans `Download/NearDrop`, et montre chaque arrivée avec une carte qui glisse et un aperçu.
- **Éventail de photos** : plusieurs photos s'affichent en éventail, jusqu'à 6 cartes qui tournent doucement. Au-delà de 6, un badge `+X` indique combien sont cachées. Pendant l'envoi, les cartes sont aspirées une par une dans la lumière en tournant. Avec beaucoup de photos, l'éventail rétrécit pour rester dans les bords de l'écran.
- **Lumière et étoiles en haut** : une lumière douce brille depuis le bord supérieur sur le quart haut de l'écran. Sur l'onglet Receive, les étoiles quittent la lumière et descendent vers le bas de l'écran, comme si elles entraient dans le téléphone ; sur l'écran swipe-to-send, elles sont aspirées vers le haut dans la lumière. Quand tu tapes **Share** dans l'onglet Send, les étoiles jaillissent de la lumière du haut et descendent sur l'écran, comme si les fichiers quittaient le téléphone. Quand tu glisses vers le haut pour envoyer, la photo est aspirée dans la lumière de la même façon (avec des pulsations haptiques douces pendant le glissement). La vitesse, le nombre d'étoiles et la force d'aspiration se règlent dans Settings → Send animation, avec un bouton Preview qui ouvre une photo d'exemple.
- **Settings en grille** : des cases carrées pour Appearance, Send animation, Devices, Experience, Updates, About et Permissions ; les cases apparaissent l'une après l'autre avec une lueur douce qui respire, chaque panneau d'options glisse à l'ouverture, et un bouton Apply glisse à l'écran quand une nouvelle couleur d'accent attend d'être appliquée. Chaque case ouvre ses options.
- **Appairage et setup liquides** : l'appairage d'un PC a un radar qui pulse pendant le scan, des cartes PC en verre, un champ d'adresse manuel qui se déplie et six cases de code qui éclatent à la saisie, avec un tremblement en cas de mauvais code. Setup, Devices et Settings partagent les mêmes cases en verre, avec une lumière colorée douce qui dérive derrière chaque écran en mode clair, et un fond noir uni en mode sombre.
- **Plus d'animations** : les onglets glissent et s'estompent, les panneaux révèlent leur contenu, les étapes d'envoi se croisent en fondu, le badge de succès éclate en anneaux et petites étoiles, et le flow d'envoi monte à l'ouverture.
- **Options de mise à jour** : dans **Settings → Updates**, active **Receive Beta Version** pour recevoir aussi les versions bêta (peut être instable ou planter), et **Update Automatically** pour télécharger une nouvelle version en arrière-plan et l'installer au prochain démarrage de NearDrop. Le sélecteur de couleur d'accent a un bouton **Apply** : l'aperçu ne change plus toute l'app pendant le glissement.
- **Toast de mise à jour** : quand une release plus récente est sur GitHub, un petit toast en verre animé descend en haut quand tu ouvres l'app. Il montre la nouvelle version et une fine ligne qui se vide pendant qu'il attend ; tape dessus pour ouvrir Updates.
- **Page Permissions** : **Settings → Permissions** montre l'état en direct du mode arrière-plan, des notifications, de l'optimisation batterie, du NFC, de l'installation des mises à jour, de la synchro du presse-papiers, du Wi-Fi et des vibrations, avec un raccourci vers le bon écran Android pour ceux qui se règlent. Les états se mettent à jour quand tu reviens.
- **Mode arrière-plan** : active-le dans **Settings → Permissions** et NearDrop continue de recevoir pendant que l'app est en arrière-plan. Les téléphones du même Wi-Fi voient toujours ce téléphone et peuvent lui envoyer des fichiers. Une notification persistante indique que NearDrop est prêt, et une autre notification arrive quand un fichier est reçu ; un tap ouvre l'onglet Receive. La page Permissions a aussi des raccourcis pour les notifications et l'optimisation batterie.
- **Progression en direct** : pourcentage, vitesse, compteur de fichiers, écran de succès et historique des envois.
- **Presse-papiers partagé** : le côté PC est prêt ; l'onglet Clipboard Android est masqué pour le moment et reviendra plus tard.
- **Appairage unique** avec un code à 6 chiffres, maintenant dans un panneau liquide avec un radar qui scanne, des cartes PC en verre et des cases de code qui éclatent à la saisie. Le PC garde un jeton secret pour chaque téléphone appairé.
- **Interface Liquid Glass** : flou, vibrance et réfraction en lentille, avec un menu de teinte (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) et un curseur d'intensité de la teinte.
- **Thèmes** : sombre, clair ou système, choisis avec un sélecteur à onglets en verre liquide ; couleurs d'accent Ocean, Violet, Emerald et Sunset ; en mode sombre, un curseur Background va du noir AMOLED pur au gris foncé doux.
- **L'icône suit la couleur d'accent** : Ocean, Violet, Emerald ou Sunset.
- **Réglages en plus** : Liquid glass activé/désactivé, 120 Hz et haptics.
- **Écran de Setup** au premier lancement : nom de l'appareil, couleur d'accent, mode et options. Il se rouvre depuis Settings.
- **Mises à jour intégrées** : vérification des releases GitHub, téléchargement de l'APK avec barre de progression, puis écran What's new après la mise à jour.
- **Service PC (pas encore de widget)** : le service en arrière-plan et `neardropctl` gèrent l'appairage, la réception, le statut et la vérification du pare-feu. Le widget de bureau DMS fonctionnait mal aux tests, donc il n'est pas encore pris en charge.

## Android

**Prérequis :** Android 9 (API 28) ou plus récent.

1. Télécharge le dernier APK depuis [Releases](https://github.com/neroxx08/NearDrop/releases/latest).
2. Ouvre-le et autorise l'installation depuis cette source quand Android le demande.
3. Pour mettre à jour plus tard, utilise **Settings → Updates → Check for updates** dans l'app, ou installe le nouvel APK par-dessus l'ancien. Tes données sont conservées.

NearDrop a un nouveau nom de paquet. SimpleDrop 0.3.3-rev5 et les versions plus anciennes restent une app à part : désinstalle SimpleDrop après le passage, puis réappaire ton PC dans NearDrop.

Clipboard est masqué pour le moment et reviendra dans une prochaine version.

En option : active **NearDrop clipboard sync** dans les réglages d'accessibilité d'Android pour synchroniser le presse-papiers en arrière-plan tant que l'écran est allumé.

En option : active le **mode arrière-plan** dans **Settings → Permissions** pour continuer à recevoir des fichiers d'autres téléphones NearDrop quand l'app est en arrière-plan. Autorise les notifications et règle l'optimisation batterie sur Unrestricted dans la même page pour une meilleure fiabilité.

## PC (Linux)

**Prérequis :** Linux avec Python 3 et les services utilisateur systemd, et `curl`. Voir la [vérification des distributions Linux](#vérification-des-distributions-linux) plus haut. Pour le presse-papiers partagé, installe `wl-clipboard` (`sudo dnf install wl-clipboard` sur Fedora, `sudo apt install wl-clipboard` sur Ubuntu). `firewalld` est optionnel : l'installateur ouvre les ports `8787/tcp` et `8787/udp` s'il est actif. Sur un autre pare-feu (par exemple `ufw`), ouvre ces deux ports toi-même. Le widget de bureau DMS n'est pas encore disponible. Mise à jour depuis SimpleDrop : lance `./install.sh install` ; il retire l'ancien service et les anciens binaires SimpleDrop. L'ancienne config et les fichiers reçus sont conservés.

```bash
tar -xzf NearDrop-pc-0.4.0.tar.gz
cd NearDrop-pc-0.4.0
./install.sh
```

Sans argument, `./install.sh` ouvre un menu : installer ou mettre à jour, statut, vérification complète, redémarrer le service, journaux, ouvrir le pare-feu, désinstaller. Les mêmes actions existent en commandes :

```bash
./install.sh install      # installe ou met à jour tout
./install.sh update       # met à jour et redémarre le service
./install.sh status       # versions : dossier, fichiers installés, service, plugin
./install.sh doctor       # vérification complète : versions, service, plugin, pare-feu
./install.sh uninstall    # retire NearDrop (garde les réglages et les fichiers)
```

- **Fichiers reçus** : dans ton dossier Images, sous `NearDrop` (`neardropctl status` affiche le chemin exact).
- **Config et téléphones appairés** : `~/.config/neardrop/config.json` (mode 600).
- **Code d'appairage** : `neardropctl code` ou `neardropctl status`.
- **Journaux du service** : `journalctl --user -u neardropd -f`.

Plus de détails PC dans le fichier `pc/README.md`, à l'intérieur de l'archive de la release.

## Appairer et envoyer

1. Mets les deux appareils sur le même Wi-Fi. Évite les réseaux invités avec isolation des clients.
2. Sur le PC, récupère le code à 6 chiffres : lance `neardropctl code` ou `neardropctl status`.
3. Sur le téléphone : **Settings → Devices → Pair a PC**, choisis ton PC dans la liste (ou ouvre **Enter the PC address manually** et tape son adresse IP), puis saisis le code.
4. Partage des fichiers depuis n'importe quelle app vers NearDrop et glisse vers le haut, ou ouvre NearDrop → **Send**, tape **Pick one or multiple files**, garde **Local** sélectionné et tape **Share**. Dans le flow d'envoi, choisis PC ou Android, sélectionne l'appareil exact et tape **Send to <device>**.
5. Les fichiers arrivent sur le PC, `neardropctl status` montre les fichiers récents, et une seule notification apparaît pour tout le lot.

Téléphone à téléphone (les deux sous Android 9+ avec NFC, même Wi-Fi) : garde NearDrop ouvert sur l'onglet **Receive** du téléphone qui reçoit, ouvre le menu de partage sur celui qui envoie, choisis NearDrop, puis approche les deux téléphones. Le téléphone qui envoie montre une onde lumineuse de tap, les photos volent seules dans la lumière du haut, et elles apparaissent sur l'autre téléphone un instant plus tard. Le NFC sert seulement à transmettre l'adresse et la clé de session à usage unique ; les fichiers passent par le Wi-Fi.

Téléphone à téléphone en Wi-Fi sans NFC : garde NearDrop ouvert sur l'onglet **Receive** du téléphone qui reçoit, puis sur celui qui envoie ouvre **Send**, choisis les fichiers, garde **Local** sélectionné, tape **Share**, tape **Android** dans le dock et choisis le téléphone dans la liste. Le téléphone apparaît tant que son onglet Receive est ouvert, ou tout le temps tant que le **mode arrière-plan** est activé (Settings → Permissions sur le téléphone qui reçoit, avec la permission notifications et l'exemption batterie pour une meilleure fiabilité).

Si le PC n'apparaît pas sur le téléphone, vérifie que les deux appareils sont sur le même Wi-Fi, puis tape l'adresse IP du PC (affichée par `neardropctl status`).

## Comment ça marche

- **Découverte** : diffusion UDP sur le port 8787. Le téléphone envoie `NEARDROP_DISCOVER_V1` ; le PC répond avec son nom, son id et son port. Un téléphone Android qui a NearDrop ouvert sur l'onglet Receive, ou son mode arrière-plan activé, répond à la même requête avec `kind: "android"` et un jeton de session à usage unique, pour que l'onglet Android de l'expéditeur puisse le lister et lui envoyer des fichiers par Wi-Fi. Tu peux aussi taper l'adresse IP du PC.
- **Appairage** : `POST /v1/pair` avec le code à 6 chiffres. Le PC renvoie un jeton secret pour ce téléphone et tire un nouveau code.
- **Transferts** : envois HTTP sur le port 8787, un fichier à la fois (`POST /v1/transfer`), avec des en-têtes de lot en option. Le PC enregistre chaque fichier dans son dossier de réception et envoie une seule notification pour le lot.
- **Téléphone à téléphone (Android)** : tant que NearDrop est ouvert ou que son mode arrière-plan tourne, le téléphone fait tourner un petit serveur HTTP sur un port aléatoire et répond aux lecteurs NFC via l'émulation de carte hôte (AID personnalisé `NEARDROP-ANDROID`). Le téléphone qui envoie lit le nom, l'adresse Wi-Fi, le port et le jeton de session à usage unique du receveur dans la charge NFC, puis envoie chaque fichier sur `POST /v1/transfer` avec ce jeton.
- **Presse-papiers** : `GET /v1/clip` et `POST /v1/clip`, authentifiés avec le jeton du téléphone. Le PC lit et écrit le presse-papiers avec `wl-clipboard` (repli sur `dms cl copy` pour l'écriture). Les 20 derniers clips restent en mémoire.
- **API d'admin** : une API locale (`/v1/admin/status` et d'autres) renvoie l'état du service pour `neardropctl` et le futur widget de bureau.

## Confidentialité

- Tout reste sur ton réseau local. NearDrop n'a ni compte, ni télémétrie, ni cloud.
- Seuls les téléphones appairés avec un jeton valide peuvent envoyer des fichiers ou utiliser le presse-papiers sur le PC. En téléphone à téléphone, seul un téléphone ayant lu la clé de session à usage unique du receveur par NFC, ou l'ayant reçue dans la réponse de découverte tant que l'onglet Receive ou le mode arrière-plan du receveur est actif, peut envoyer.
- Le PC garde le presse-papiers partagé en mémoire seulement (20 derniers clips) ; il est vidé au redémarrage du service.
- La seule requête réseau externe est la vérification des mises à jour, de l'app Android vers GitHub.
- NearDrop ne demande ni Bluetooth ni localisation : la découverte passe uniquement par ton réseau Wi-Fi local. Les autres téléphones NearDrop du même Wi-Fi voient ce téléphone seulement tant que tu restes sur l'onglet Receive ou tant que le mode arrière-plan est activé. La page Permissions dans Settings liste chaque capacité et renvoie vers les réglages Android.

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

Fait par [neroxx08](https://github.com/neroxx08/NearDrop/releases) · [Releases](https://github.com/neroxx08/NearDrop/releases) · [Issues](https://github.com/neroxx08/NearDrop/issues)
