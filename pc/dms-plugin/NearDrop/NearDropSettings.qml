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
        text: "Bar widget for the NearDrop PC service. The pill shows a live ring while files arrive; click it to see the transfer, recent files, pairing code and paired phones. PC name, save folder and phones are in the NearDrop settings window."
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
        text: "Open the NearDrop settings window with: neardropctl ui"
        font.pixelSize: Theme.fontSizeSmall
        color: Theme.surfaceVariantText
        wrapMode: Text.WordWrap
    }
}
