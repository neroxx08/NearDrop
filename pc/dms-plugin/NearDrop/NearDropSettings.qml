import QtQuick
import qs.Common
import qs.Widgets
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
        text: "Bar widget for the NearDrop PC service. The capsule shows Receiving… with percent and speed, or a ? while an unpaired transfer request waits for Allow / Deny. Click it to open Receive, Send, Devices and Settings (PC name, pair code, save folder, paired phones, updates and appearance)."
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

    StyledText {
        width: parent.width
        text: "The CLI fallback is neardropctl (status, code, folder, check-update)."
        font.pixelSize: Theme.fontSizeSmall
        color: Theme.surfaceVariantText
        wrapMode: Text.WordWrap
    }
}
