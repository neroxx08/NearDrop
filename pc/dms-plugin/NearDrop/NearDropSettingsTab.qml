import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Settings tab: this PC, one-click updates, trusted and blocked devices.
Item {
    id: tab
    property var popout: null

    readonly property var safeStatus: popout ? popout.safeStatus : ({})
    readonly property var trustList: popout ? popout.trustList : []
    readonly property var blockedList: popout ? popout.blockedList : []
    readonly property var updateInfo: popout ? popout.updateInfo : ({})
    readonly property var updateLast: popout ? popout.updateLast : ({})
    readonly property var pluginInfo: popout ? popout.pluginInfo : ({})
    readonly property bool online: popout ? popout.online : true
    readonly property bool active: popout ? popout.activeTab === "settings" : false
    readonly property string updatePhase: popout ? popout.updatePhase : "idle"
    readonly property bool updateBusy: popout ? popout.updateBusy : false
    readonly property bool updateInstalling: popout ? popout.updateInstalling : false
    readonly property bool pluginMismatch: popout ? popout.pluginMismatch : false
    readonly property bool canSaveName: popout ? popout.canSaveName : false
    readonly property bool experimentalOn: popout ? popout.experiments.enabled === true : false
    readonly property var experimentItems: popout ? (popout.experiments.items || []) : []

    DFlickable {
        id: scroller
        anchors.fill: parent
        clip: true
        contentWidth: width
        contentHeight: col.implicitHeight + Theme.spacingS
        showScrollBar: true

        Column {
            id: col
            width: scroller.width - Theme.spacingS
            spacing: Theme.spacingM

            // ----------------------------------------------------------
            // 1. This PC: name, address, save folder
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: thisPcBody.implicitHeight + pad * 2

                Column {
                    id: thisPcBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "computer"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "This PC"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        DBadge {
                            text: tab.online ? "Online" : "Offline"
                            color: tab.online ? Theme.secondaryContainer : Theme.errorContainer
                            textColor: tab.online ? Theme.onSecondaryContainer : Theme.onErrorContainer
                        }
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DTextField {
                            Layout.fillWidth: true
                            text: tab.popout.nameDraft
                            placeholderText: "PC name"
                            maximumLength: 48
                            onTextEdited: {
                                if (text !== tab.popout.nameDraft) {
                                    tab.popout.nameDraft = text;
                                    tab.popout.nameDirty = true;
                                }
                            }
                            onEditingFinished: tab.popout.saveName()
                        }
                        DButton {
                            text: "Save"
                            iconName: "check"
                            variant: "filled"
                            buttonHeight: 42
                            enabled: tab.canSaveName
                            onClicked: tab.popout.saveName()
                        }
                    }
                    StyledText {
                        width: parent.width
                        text: "Name shown on phones and in transfer requests."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Column {
                        width: parent.width
                        spacing: Theme.spacingXS

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            StyledText {
                                Layout.preferredWidth: 76
                                text: "Address"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: tab.popout.addresses.length > 0 ? tab.popout.addresses.join(", ") + ":" + tab.popout.port : "No Wi-Fi address (port " + tab.popout.port + ")"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                                wrapMode: Text.WrapAnywhere
                            }
                        }
                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            StyledText {
                                Layout.preferredWidth: 76
                                text: "Service"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: tab.popout.version ? "NearDrop " + tab.popout.version : "Unknown"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                            }
                        }
                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            StyledText {
                                Layout.preferredWidth: 76
                                text: "Widget"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: tab.pluginInfo.version
                                    ? "Plugin v" + tab.pluginInfo.version + (tab.pluginInfo.complete === false ? " (incomplete: run ./install.sh plugin)" : "")
                                    : "Plugin files not found"
                                font.pixelSize: Theme.fontSizeSmall
                                color: tab.pluginMismatch ? Theme.error : Theme.surfaceText
                                wrapMode: Text.WordWrap
                            }
                        }
                    }

                    // Plugin files and service do not match (half-updated plugin)
                    StyledRect {
                        visible: tab.pluginMismatch
                        width: parent.width
                        height: pluginWarnRow.implicitHeight + Theme.spacingM * 2
                        radius: Theme.cornerRadiusL
                        color: Theme.errorContainer

                        RowLayout {
                            id: pluginWarnRow
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingS

                            DIcon {
                                name: "warning"
                                size: 18
                                color: Theme.onErrorContainer
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Widget files and service versions differ. Reload the widget, or run ./install.sh plugin if files are missing."
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.onErrorContainer
                                wrapMode: Text.WordWrap
                            }
                            DButton {
                                text: "Reload"
                                iconName: "restart_alt"
                                variant: "tonal"
                                buttonHeight: 32
                                onClicked: tab.popout.reloadPlugin()
                            }
                        }
                    }

                    Column {
                        width: parent.width
                        spacing: Theme.spacingXS

                        StyledText {
                            text: "Save folder"
                            font.pixelSize: Theme.fontSizeSmall
                            font.weight: Font.Medium
                            color: Theme.surfaceVariantText
                        }
                        StyledText {
                            width: parent.width
                            text: tab.popout.receiveDir || "—"
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceText
                            wrapMode: Text.WrapAnywhere
                        }
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DButton {
                            Layout.fillWidth: true
                            text: "Change folder"
                            iconName: "folder"
                            variant: "tonal"
                            buttonHeight: 36
                            onClicked: tab.popout.pickReceiveFolder()
                        }
                        DButton {
                            Layout.fillWidth: true
                            text: "Open folder"
                            iconName: "folder_open"
                            variant: "outlined"
                            buttonHeight: 36
                            onClicked: tab.popout.openPath("")
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 2. One-click updates
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: updatesBody.implicitHeight + pad * 2

                Column {
                    id: updatesBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "system_update"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Updates"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        StyledText {
                            visible: tab.popout.version.length > 0
                            text: tab.popout.version ? "v" + tab.popout.version : ""
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: tab.popout.updateText()
                        font.pixelSize: Theme.fontSizeSmall
                        color: (tab.updateInfo.error || (tab.updateLast && tab.updateLast.ok === false && tab.updateLast.error)) ? Theme.error : Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    // One click: check, download, install service + plugin, reload widget.
                    DButton {
                        width: parent.width
                        text: tab.updateBusy
                            ? (tab.updatePhase === "checking" ? "Checking…" : (tab.updatePhase === "reloading" ? "Reloading widget…" : "Updating…"))
                            : (tab.updateInfo.available === true ? "Update to v" + tab.updateInfo.latest : "Update now")
                        iconName: tab.updateInfo.available === true ? "system_update_alt" : "system_update"
                        variant: "filled"
                        buttonHeight: 40
                        busy: tab.updateBusy
                        enabled: tab.online && !tab.updateBusy
                        onClicked: tab.popout.updateNow()
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DButton {
                            Layout.fillWidth: true
                            text: "Check only"
                            iconName: "refresh"
                            variant: "tonal"
                            buttonHeight: 34
                            enabled: tab.online && !tab.updateBusy
                            onClicked: tab.popout.checkUpdate()
                        }
                        DButton {
                            Layout.fillWidth: true
                            text: "Reload widget"
                            iconName: "restart_alt"
                            variant: "outlined"
                            buttonHeight: 34
                            enabled: tab.online && !tab.updateBusy
                            onClicked: tab.popout.reloadPlugin()
                        }
                    }

                    // Beta channel: off = stable releases only. Beta releases are pre-releases
                    // (or tags with a -beta / -rc suffix) and are ignored while this is off.
                    DButton {
                        width: parent.width
                        text: tab.updateInfo.beta === true
                            ? "Receive beta versions: on"
                            : "Receive beta versions: off"
                        iconName: "science"
                        variant: "tonal"
                        buttonHeight: 36
                        enabled: tab.online && !tab.updateBusy
                        onClicked: tab.popout.setUpdateBeta(!(tab.updateInfo.beta === true))
                    }

                    StyledText {
                        width: parent.width
                        text: "Beta versions may be unstable or crash (pre-release or -beta / -rc tags). Off: only stable releases."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    // Beta feedback: opens a prefilled GitHub issue. Nothing is sent without the user.
                    DButton {
                        width: parent.width
                        visible: tab.popout.isBetaVersion() || tab.updateInfo.beta === true
                        text: "Send beta feedback"
                        iconName: "bug_report"
                        variant: "tonal"
                        buttonHeight: 36
                        enabled: tab.online && !tab.updateBusy
                        onClicked: tab.popout.sendBetaFeedback()
                    }

                    StyledText {
                        width: parent.width
                        visible: tab.popout.feedbackNote.length > 0
                        text: tab.popout.feedbackNote
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.primary
                        wrapMode: Text.WordWrap
                    }

                    StyledText {
                        width: parent.width
                        text: "Star animations can be turned on or off in DMS Settings → Plugins → NearDrop."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }
                }
            }

            // ----------------------------------------------------------
            // 2b. Experimental features (Labs): off by default
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: experimentsBody.implicitHeight + pad * 2

                Column {
                    id: experimentsBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "science"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Experimental Features"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "These features may be unstable and cause crashes. Off by default."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    DButton {
                        width: parent.width
                        text: tab.experimentalOn ? "Experimental features: on" : "Experimental features: off"
                        iconName: tab.experimentalOn ? "toggle_on" : "toggle_off"
                        variant: tab.experimentalOn ? "tonal" : "filled"
                        buttonHeight: 38
                        enabled: tab.online
                        onClicked: tab.popout.setExperimental(!tab.experimentalOn)
                    }

                    Repeater {
                        model: tab.experimentalOn ? tab.experimentItems : []

                        delegate: Column {
                            id: expItem
                            property var exp: modelData

                            width: parent.width
                            spacing: Theme.spacingS

                            StyledRect {
                                width: parent.width
                                height: 1
                                color: Theme.chipSurface
                            }

                            StyledText {
                                width: parent.width
                                text: expItem.exp.name + (expItem.exp.remote_disabled === true ? " (turned off remotely)" : "")
                                font.pixelSize: Theme.fontSizeMedium
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                                wrapMode: Text.WordWrap
                            }

                            StyledText {
                                width: parent.width
                                text: expItem.exp.remote_disabled === true
                                    ? "Turned off remotely for now."
                                    : (expItem.exp.description || "")
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                                wrapMode: Text.WordWrap
                            }

                            DButton {
                                width: parent.width
                                text: (expItem.exp.enabled === true ? "Enable " + expItem.exp.name + ": on" : "Enable " + expItem.exp.name + ": off")
                                iconName: expItem.exp.enabled === true ? "toggle_on" : "toggle_off"
                                variant: "tonal"
                                buttonHeight: 34
                                enabled: tab.online && expItem.exp.remote_disabled !== true
                                onClicked: tab.popout.setExperiment(expItem.exp.id, expItem.exp.enabled !== true)
                            }

                            StyledText {
                                width: parent.width
                                visible: (expItem.exp.known_bugs || []).length > 0
                                text: "Known bugs"
                                font.pixelSize: Theme.fontSizeSmall
                                font.weight: Font.DemiBold
                                color: Theme.surfaceVariantText
                            }

                            Repeater {
                                model: expItem.exp.known_bugs || []

                                delegate: StyledText {
                                    width: parent.width
                                    text: "• " + modelData
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                    wrapMode: Text.WordWrap
                                }
                            }

                            DButton {
                                width: parent.width
                                text: "Report a bug"
                                iconName: "bug_report"
                                variant: "outlined"
                                buttonHeight: 34
                                enabled: tab.online
                                onClicked: tab.popout.reportExperiment(expItem.exp.id)
                            }
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 3. Trusted devices (whitelist)
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: trustedBody.implicitHeight + pad * 2

                Column {
                    id: trustedBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "verified_user"
                            size: 20
                            color: Theme.success
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Trusted devices"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        DBadge {
                            visible: tab.trustList.length > 0
                            text: String(tab.trustList.length)
                            color: Theme.secondaryContainer
                            textColor: Theme.onSecondaryContainer
                        }
                    }

                    StyledText {
                        visible: tab.trustList.length === 0
                        width: parent.width
                        text: "No trusted devices yet. Always trust a request or trust a nearby phone to let it send without asking."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Column {
                        visible: tab.trustList.length > 0
                        width: parent.width
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.trustList

                            delegate: StyledRect {
                                id: trustedRow
                                property var dev: modelData

                                width: parent.width
                                height: trustedLayout.implicitHeight + Theme.spacingM * 2
                                radius: Theme.cornerRadiusL
                                color: Theme.chipSurface

                                RowLayout {
                                    id: trustedLayout
                                    x: Theme.spacingM
                                    y: Theme.spacingM
                                    width: parent.width - Theme.spacingM * 2
                                    spacing: Theme.spacingS

                                    StyledRect {
                                        Layout.preferredWidth: 34
                                        Layout.preferredHeight: 34
                                        radius: Theme.cornerRadiusM
                                        color: Theme.secondaryContainer

                                        DIcon {
                                            anchors.centerIn: parent
                                            name: tab.popout.kindIcon(trustedRow.dev.kind)
                                            size: 18
                                            color: Theme.onSecondaryContainer
                                        }
                                    }
                                    Column {
                                        Layout.fillWidth: true
                                        spacing: 1

                                        StyledText {
                                            width: parent.width
                                            text: trustedRow.dev.name || "Device"
                                            font.pixelSize: Theme.fontSizeMedium
                                            font.weight: Font.Medium
                                            color: Theme.surfaceText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: tab.popout.trustDetail(trustedRow.dev)
                                            font.pixelSize: Theme.fontSizeSmall
                                            color: Theme.surfaceVariantText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                    }
                                    DButton {
                                        text: "Untrust"
                                        variant: "tonal"
                                        buttonHeight: 32
                                        onClicked: tab.popout.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "untrust")
                                    }
                                    DButton {
                                        text: "Block"
                                        variant: "outlined"
                                        danger: true
                                        buttonHeight: 32
                                        onClicked: tab.popout.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "block")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 4. Blocked devices (blacklist)
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: blockedBody.implicitHeight + pad * 2

                Column {
                    id: blockedBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "block"
                            size: 20
                            color: Theme.error
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Blocked devices"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        DBadge {
                            visible: tab.blockedList.length > 0
                            text: String(tab.blockedList.length)
                            color: Theme.errorContainer
                            textColor: Theme.onErrorContainer
                        }
                    }

                    StyledText {
                        visible: tab.blockedList.length === 0
                        width: parent.width
                        text: "No blocked devices. Blocked devices cannot send anything to this PC."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Column {
                        visible: tab.blockedList.length > 0
                        width: parent.width
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.blockedList

                            delegate: StyledRect {
                                id: blockedRow
                                property var dev: modelData

                                width: parent.width
                                height: blockedLayout.implicitHeight + Theme.spacingM * 2
                                radius: Theme.cornerRadiusL
                                color: Theme.chipSurface

                                RowLayout {
                                    id: blockedLayout
                                    x: Theme.spacingM
                                    y: Theme.spacingM
                                    width: parent.width - Theme.spacingM * 2
                                    spacing: Theme.spacingS

                                    StyledRect {
                                        Layout.preferredWidth: 34
                                        Layout.preferredHeight: 34
                                        radius: Theme.cornerRadiusM
                                        color: Theme.errorContainer

                                        DIcon {
                                            anchors.centerIn: parent
                                            name: tab.popout.kindIcon(blockedRow.dev.kind)
                                            size: 18
                                            color: Theme.onErrorContainer
                                        }
                                    }
                                    Column {
                                        Layout.fillWidth: true
                                        spacing: 1

                                        StyledText {
                                            width: parent.width
                                            text: blockedRow.dev.name || "Device"
                                            font.pixelSize: Theme.fontSizeMedium
                                            font.weight: Font.Medium
                                            color: Theme.surfaceText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: tab.popout.kindLabel(blockedRow.dev.kind) + (Number(blockedRow.dev.blocked_at) > 0 ? " · blocked " + tab.popout.relTime(blockedRow.dev.blocked_at) : "")
                                            font.pixelSize: Theme.fontSizeSmall
                                            color: Theme.surfaceVariantText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                    }
                                    DButton {
                                        text: "Unblock"
                                        variant: "tonal"
                                        buttonHeight: 32
                                        onClicked: tab.popout.trustDevice(blockedRow.dev.id, blockedRow.dev.name || "", blockedRow.dev.kind || "android", "unblock")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Item {
                width: 1
                height: Theme.spacingXS
            }
        }
    }
}
