# SimpleDrop

[English](README.md) · **Français**

[![Dernière version](https://img.shields.io/github/v/release/neroxx08/SimpleDrop?style=flat-square&label=version)](https://github.com/neroxx08/SimpleDrop/releases/latest)
[![Plateformes](https://img.shields.io/badge/plateformes-Android%20%7C%20Linux%20%C2%B7%20Fedora%20%C2%B7%20DMS-4f8cff?style=flat-square)](#téléchargement)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3ddc84?style=flat-square&logo=android&logoColor=white)](#android)

SimpleDrop partage des fichiers, des photos et du texte presse-papiers entre ton téléphone et ton PC, dans l'esprit d'AirDrop. Tout passe par ton Wi-Fi local : pas de compte, pas de cloud, pas de câble.

Le projet a deux parties :

- **SimpleDrop pour Android** — une app en Liquid Glass avec cinq onglets : Send, Receive, Clipboard, Devices et Settings.
- **SimpleDrop pour PC** — un petit service et un widget de bureau. Pour l'instant, il tourne sur Fedora avec Niri et DMS. Le support de toutes les distributions Linux est la prochaine étape.

<table>
  <tr>
    <td align="center"><img src="https://github.com/neroxx08/SimpleDrop/releases/latest/download/preview-share.png" width="180" alt="Écran Send"><br><sub><b>Send</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/SimpleDrop/releases/latest/download/preview-clipboard.png" width="180" alt="Écran Clipboard"><br><sub><b>Clipboard</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/SimpleDrop/releases/latest/download/preview-glass.png" width="180" alt="Réglages Liquid glass"><br><sub><b>Réglages Liquid glass</b></sub></td>
    <td align="center"><img src="https://github.com/neroxx08/SimpleDrop/releases/latest/download/preview-config.png" width="180" alt="Écran Settings"><br><sub><b>Settings</b></sub></td>
  </tr>
</table>

## Fonctionnalités

- **Envoyer des fichiers** depuis l'app ou depuis n'importe quel menu de partage : tous types de fichiers, plusieurs fichiers à la fois, et texte partagé.
- **Progression en direct** : pourcentage, vitesse, compteur de fichiers, écran de succès et historique des envois.
- **Presse-papiers partagé** : PC vers téléphone et téléphone vers PC, avec boutons manuels et historique. Synchronisation automatique en arrière-plan en option avec un service d'accessibilité ; les textes marqués comme sensibles par les apps sont ignorés.
- **Appairage unique** avec un code à 6 chiffres. Le PC garde un jeton secret pour chaque téléphone appairé.
- **Interface Liquid Glass** : flou, vibrance et réfraction en lentille, avec un menu de teinte (Smoke, Accent, Blue, Violet, Rose, Mint, Amber) et un curseur d'intensité de la teinte.
- **Thèmes** : sombre, clair ou système ; couleurs d'accent Ocean, Violet, Emerald et Sunset ; en mode sombre, un curseur Background va du noir AMOLED pur au gris foncé doux.
- **L'icône suit la couleur d'accent** : Ocean, Violet, Emerald ou Sunset.
- **Réglages en plus** : Liquid glass activé/désactivé, 120 Hz et haptics.
- **Écran de Setup** au premier lancement : nom de l'appareil, couleur d'accent, mode et options. Il se rouvre depuis Settings.
- **Mises à jour intégrées** : vérification des releases GitHub, téléchargement de l'APK avec barre de progression, puis écran What's new après la mise à jour.
- **Widget DMS (PC)** : caché au repos ; il apparaît pendant un transfert avec anneau de progression, pourcentage et vitesse, et ouvre un centre de contrôle avec les onglets Live, Pair et Files. Une seule notification par lot.

## Téléchargement

| Quoi | Fichier | Remarques |
| --- | --- | --- |
| **Android 9+** | `SimpleDrop-android-0.3.3-rev5.apk` | Dernière version Android |
| **PC** — Fedora · Niri · DMS | `SimpleDrop-fedora-0.2.3.tar.gz` | Service, outil en ligne de commande, widget DMS et installateur |

Tous les fichiers et les aperçus sont sur la page [Releases](https://github.com/neroxx08/SimpleDrop/releases/latest).

## Android

**Prérequis :** Android 9 (API 28) ou plus récent.

1. Télécharge le dernier APK depuis [Releases](https://github.com/neroxx08/SimpleDrop/releases/latest).
2. Ouvre-le et autorise l'installation depuis cette source quand Android le demande.
3. Pour mettre à jour plus tard, utilise **Settings → Check for updates** dans l'app, ou installe le nouvel APK par-dessus l'ancien. Tes données sont conservées.

En option : active **SimpleDrop clipboard sync** dans les réglages d'accessibilité d'Android pour synchroniser le presse-papiers en arrière-plan tant que l'écran est allumé.

## PC (Fedora · Niri · DMS)

**Prérequis :** Fedora Workstation, Python 3, `curl` et DMS (DankMaterialShell) sur Niri ou un autre compositeur Wayland. Pour le presse-papiers partagé, installe `wl-clipboard` (`sudo dnf install wl-clipboard`). `firewalld` est optionnel : l'installateur ouvre les ports `8787/tcp` et `8787/udp` s'il est actif.

```bash
tar -xzf SimpleDrop-fedora-0.2.3.tar.gz
cd SimpleDrop-fedora-0.2.3
./install.sh
```

Sans argument, `./install.sh` ouvre un menu : installer ou mettre à jour, statut, vérification complète, redémarrer le service, journaux, réinstaller le plugin DMS, ouvrir le pare-feu, désinstaller. Les mêmes actions existent en commandes :

```bash
./install.sh install      # installe ou met à jour tout
./install.sh update       # met à jour et redémarre le service
./install.sh status       # versions : dossier, fichiers installés, service, plugin
./install.sh doctor       # vérification complète : versions, service, plugin, pare-feu
./install.sh uninstall    # retire SimpleDrop (garde les réglages et les fichiers)
```

Puis dans DMS : **Settings → Plugins → Scan for Plugins**, active **SimpleDrop**, et ajoute-le à ta DankBar.

- **Fichiers reçus** : dans ton dossier Images, sous `SimpleDrop` (`simpledropctl status` affiche le chemin exact).
- **Config et téléphones appairés** : `~/.config/simpledrop/config.json` (mode 600).
- **Code d'appairage** : `simpledropctl code` ou `simpledropctl status`.
- **Journaux du service** : `journalctl --user -u simpledropd -f`.

Plus de détails PC dans le fichier `fedora/README.md`, à l'intérieur de l'archive de la release.

## Appairer et envoyer

1. Mets les deux appareils sur le même Wi-Fi. Évite les réseaux invités avec isolation des clients.
2. Sur le PC, récupère le code à 6 chiffres : lance `simpledropctl code`, ou ouvre l'onglet Pair du widget SimpleDrop pendant ou juste après un transfert.
3. Sur le téléphone : **Devices → Pair a PC**, choisis ton PC dans la liste (ou tape son adresse IP), puis saisis le code.
4. Partage des fichiers depuis n'importe quelle app vers SimpleDrop et glisse vers le haut, ou ouvre SimpleDrop → **Send → Choose files**.
5. Les fichiers arrivent sur le PC, la capsule DMS montre la progression, et une seule notification apparaît pour tout le lot.

Si le PC n'apparaît pas sur le téléphone, vérifie que les deux appareils sont sur le même Wi-Fi, puis tape l'adresse IP du PC (affichée par `simpledropctl status`).

## Comment ça marche

- **Découverte** : diffusion UDP sur le port 8787. Le téléphone envoie `SIMPLEDROP_DISCOVER_V1` ; le PC répond avec son nom, son id et son port. Tu peux aussi taper l'adresse IP du PC.
- **Appairage** : `POST /v1/pair` avec le code à 6 chiffres. Le PC renvoie un jeton secret pour ce téléphone et tire un nouveau code.
- **Transferts** : envois HTTP sur le port 8787, un fichier à la fois (`POST /v1/transfer`), avec des en-têtes de lot en option. Le PC enregistre chaque fichier dans son dossier de réception et envoie une seule notification pour le lot.
- **Presse-papiers** : `GET /v1/clip` et `POST /v1/clip`, authentifiés avec le jeton du téléphone. Le PC lit et écrit le presse-papiers avec `wl-clipboard` (repli sur `dms cl copy` pour l'écriture). Les 20 derniers clips restent en mémoire.
- **Widget** : une API d'admin locale (`/v1/admin/status`, `/v1/admin/pill` et d'autres) pilote la capsule DMS et son popout.

## Confidentialité

- Tout reste sur ton réseau local. SimpleDrop n'a ni compte, ni télémétrie, ni cloud.
- Seuls les téléphones appairés avec un jeton valide peuvent envoyer des fichiers ou utiliser le presse-papiers.
- Le PC garde le presse-papiers partagé en mémoire seulement (20 derniers clips) ; il est vidé au redémarrage du service.
- La seule requête réseau externe est la vérification des mises à jour, de l'app Android vers GitHub.

## Versions

Les versions suivent la forme `0.X.Y-revZ`. Les petites mises à jour incrémentent la révision (`rev1`, `rev2`, ...), et le `versionCode` Android augmente de 1 à chaque release. Après chaque mise à jour, l'app affiche **What's new** avec les vrais changements ; les mêmes notes sont sur la page de la release.

## Feuille de route

- [x] App Android et compagnon Fedora (Niri + DMS)
- [ ] Linux pour toutes les distributions : version PC portable
- [ ] Android : optimisation et finitions
- [ ] Windows
- [ ] Plateformes suivantes (iOS et autres) : à décider

## Crédits

- Composants Liquid Glass adaptés d'AndroidLiquidGlass (`com.kyant.backdrop` et shapes).

---

Fait par [neroxx08](https://github.com/neroxx08) · [Releases](https://github.com/neroxx08/SimpleDrop/releases) · [Issues](https://github.com/neroxx08/SimpleDrop/issues)
