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
        text: "AirDrop-like transfers between this PC and Android over Wi-Fi. The bar pill shows a short live state (NearDrop, Receiving 42%, ?, Received). Click it to open three tabs: Send (files, folders and nearby phones), Receive (requests with Allow once / Always trust / Block, incoming progress and received files) and Settings (this PC, trusted and blocked devices, one-click update). An unknown phone request also pops a Hyper Island pill at the top of the screen with stars."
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
        settingKey: "hyperIsland"
        label: "Hyper Island pill"
        description: "Show a Hyper Island pill at the top of the screen when a phone asks to send files. It has Allow once, Always trust and Block buttons."
        defaultValue: true
    }

    ToggleSetting {
        settingKey: "islandStars"
        label: "Star animations"
        description: "Show small drifting stars and sparkle bursts around the Hyper Island pill and on the request card."
        defaultValue: true
    }

    StyledText {
        width: parent.width
        text: "Drag files or folders onto the pill to send them. Right-click a file or folder in Dolphin, Files or Nemo and choose Send with NearDrop. The CLI fallback is neardropctl (status, send, trusted, blocked, trust, block, untrust, unblock, allow, always, deny, folder, name, check-update)."
        font.pixelSize: Theme.fontSizeSmall
        color: Theme.surfaceVariantText
        wrapMode: Text.WordWrap
    }
}
