import QtQuick
import qs.Common
import qs.DCommon.Widgets
import qs.Modules.Plugins

PluginSettings {
    id: root
    pluginId: "nearDrop"

    StyledText {
        width: parent.width
        text: "NearDrop"
        font.pixelSize: Theme.fontSizeLarge
        font.weight: Font.Bold
        color: Theme.surfaceText
    }

    StyledText {
        width: parent.width
        text: "AirDrop-like transfers between this PC and Android over Wi-Fi. The bar pill has a fixed width and shows the NearDrop logo mark with a short state (NearDrop, Receiving 42%, NearDrop request blinking white, Received). Click it to open the bottom navigation bar: Send (files, folders, nearby phones), Receive (requests with Allow once / Deny / Always trust, shared text, incoming progress and received files), the optional Device tab (Labs) and Settings (menu with sub-pages: This PC, Trusted & blocked, Appearance, Updates, Labs, About)."
        font.pixelSize: Theme.fontSizeSmall
        color: Theme.surfaceVariantText
        wrapMode: Text.WordWrap
    }

    StringSetting {
        settingKey: "port"
        label: "Service port"
        description: "Local port of neardropd. Keep 8787 unless you changed NEARDROP_PORT."
        placeholder: "8787"
        defaultValue: "8787"
    }

    ToggleSetting {
        settingKey: "islandStars"
        label: "Star animations"
        description: "Show small drifting stars and sparkle bursts on the Send and Receive hero cards."
        defaultValue: true
    }

    StyledText {
        width: parent.width
        text: "Drag files or folders onto the pill: hold them 2 seconds and the pill turns into Send, then drop to open Choose device. Right-click a file or folder in Dolphin, Files or Nemo and choose Send with NearDrop. The CLI fallback is neardropctl (status, nearby, send, clip, trusted, blocked, trust, block, untrust, unblock, allow, always, deny, folder, name, check-update, beta, experimental, experiment, update)."
        font.pixelSize: Theme.fontSizeSmall
        color: Theme.surfaceVariantText
        wrapMode: Text.WordWrap
    }
}
