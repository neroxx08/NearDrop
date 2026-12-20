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
        text: "AirDrop-like transfers between this PC and Android over Wi-Fi. The bar pill shows a short live state (NearDrop, Receiving 42%, ?, Received). Click it to open the tabs: Send (files, folders and nearby phones), Receive (requests with Allow once / Deny / Always trust, shared text, incoming progress and received files), the optional Device tab (Labs) and Settings (searchable categories: This PC, Personalization, About & version, Sharing & trust, Experimental Features; the About & version card shows the NearDrop mark, version, big Check updates button and a collapsible Update and version settings dropdown with the beta toggle, feedback and About block). Personalization covers accent presets, custom accent hue, Stars, Animation speed, Corner roundness, Glow effects, Animations, Star trails and Tab animation."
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
        text: "Drag files or folders onto the pill to send them. Right-click a file or folder in Dolphin, Files or Nemo and choose Send with NearDrop. The CLI fallback is neardropctl (status, nearby, send, clip, trusted, blocked, trust, block, untrust, unblock, allow, always, deny, folder, name, check-update, beta, experimental, experiment, update)."
        font.pixelSize: Theme.fontSizeSmall
        color: Theme.surfaceVariantText
        wrapMode: Text.WordWrap
    }
}
