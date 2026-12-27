import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Send page: pick files or folders, then send them to a nearby phone.
Item {
    id: tab
    property var popout: null

    readonly property var safeStatus: popout ? popout.safeStatus : ({})
    readonly property var sendJob: popout ? popout.sendJob : ({})
    readonly property var staged: popout ? popout.staged : []
    readonly property var nearby: popout ? popout.nearby : []
    readonly property bool nearbyBusy: popout ? popout.nearbyBusy : false
    readonly property bool online: popout ? popout.online : true
    readonly property bool sending: popout ? popout.sending : false
    readonly property bool sendWaiting: popout ? popout.sendWaiting : false
    readonly property bool hasSendResult: popout ? popout.hasSendResult : false
    readonly property bool active: popout ? popout.activeTab === "send" : false
    readonly property color accentColor: popout ? popout.accentColor : Theme.primary
    readonly property real cardRadiusL: popout ? popout.cornerRadiusL : Theme.cornerRadiusL
    readonly property real cardRadiusM: popout ? popout.cornerRadiusM : Theme.cornerRadiusM
    readonly property var airdropInfo: popout ? (popout.airdropInfo || ({})) : ({})
    readonly property var airdropSetup: airdropInfo.setup || ({})
    readonly property string airdropError: String(airdropInfo.error || "")
    readonly property int airdropMinutesLeft: {
        var now = (popout && popout.nowSec) ? popout.nowSec : Date.now() / 1000;
        return Math.max(0, Math.ceil((Number(airdropInfo.until || 0) - now) / 60));
    }
    // Clearing a list needs a second tap so one stray click never drops staged files.
    property bool confirmClear: false

    onStagedChanged: confirmClear = false

    // No periodic refresh: the phone list is refreshed when Send opens, after a
    // new pick and when the user taps the refresh icon.
    onActiveChanged: {
        if (active && online && popout)
            popout.refreshNearby();
    }

    Component.onCompleted: {
        if (active && online && popout)
            popout.refreshNearby();
    }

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

            StyledText {
                width: parent.width
                text: "Send"
                font.pixelSize: Theme.fontSizeXL
                font.weight: Font.DemiBold
                color: Theme.surfaceText
            }

            // Live outgoing status (sending, waiting, result or error).
            StyledRect {
                visible: tab.sending || tab.hasSendResult
                width: parent.width
                height: jobCol.implicitHeight + Theme.spacingM * 2
                radius: tab.cardRadiusL
                color: tab.sendJob.error && !tab.sending ? Theme.errorContainer : Theme.primaryContainer

                Column {
                    id: jobCol
                    x: Theme.spacingM
                    y: Theme.spacingM
                    width: parent.width - Theme.spacingM * 2
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DLoadingIndicator {
                            visible: tab.sending && tab.sendWaiting
                            Layout.preferredWidth: 18
                            Layout.preferredHeight: 18
                            size: 18
                            running: visible
                            color: tab.sendJob.error && !tab.sending ? Theme.onErrorContainer : Theme.onPrimaryContainer
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: tab.popout.sendJobTitle()
                            font.pixelSize: Theme.fontSizeMedium
                            font.weight: Font.Medium
                            color: tab.sendJob.error && !tab.sending ? Theme.onErrorContainer : Theme.onPrimaryContainer
                            elide: Text.ElideRight
                        }
                        StyledText {
                            visible: tab.sending && !tab.sendWaiting
                            text: tab.popout.percentText(tab.popout.sendPercent())
                            font.pixelSize: Theme.fontSizeMedium
                            font.weight: Font.Medium
                            color: Theme.onPrimaryContainer
                        }
                    }
                    DLinearProgress {
                        visible: tab.sending && !tab.sendWaiting
                        width: parent.width
                        value: Math.max(0, Math.min(1, tab.popout.sendPercent() / 100))
                        thickness: 6
                        color: Theme.primary
                        trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                    }
                    StyledText {
                        width: parent.width
                        visible: text.length > 0
                        text: tab.sending && tab.sendWaiting ? "Accept the request on the phone." : tab.popout.sendJobDetail()
                        font.pixelSize: Theme.fontSizeSmall
                        color: tab.sendJob.error && !tab.sending ? Theme.onErrorContainer : Theme.onPrimaryContainer
                        wrapMode: Text.WordWrap
                    }
                }
            }

            // Pick files or a folder.
            RowLayout {
                width: parent.width
                spacing: Theme.spacingS

                DButton {
                    Layout.fillWidth: true
                    text: "Files"
                    iconName: "note_add"
                    variant: "filled"
                    buttonHeight: 46
                    enabled: tab.online && !tab.sending
                    onClicked: tab.popout.pickFiles()
                }
                DButton {
                    Layout.fillWidth: true
                    text: "Folder"
                    iconName: "create_new_folder"
                    variant: "tonal"
                    buttonHeight: 46
                    enabled: tab.online && !tab.sending
                    onClicked: tab.popout.pickSendFolder()
                }
            }

            StyledText {
                width: parent.width
                text: "You can also hold a file on the NearDrop pill for 2 seconds, then drop it here to choose a device. Right-click a file and choose Send with NearDrop also works."
                font.pixelSize: Theme.fontSizeSmall
                color: Theme.surfaceVariantText
                wrapMode: Text.WordWrap
            }

            // Staged items.
            StyledRect {
                width: parent.width
                height: stagedCol.implicitHeight + Theme.spacingM * 2
                radius: tab.cardRadiusL
                color: Theme.surfaceContainerHigh

                Column {
                    id: stagedCol
                    x: Theme.spacingM
                    y: Theme.spacingM
                    width: parent.width - Theme.spacingM * 2
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "inbox"
                            size: 18
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: tab.staged.length > 0
                                ? tab.staged.length + (tab.staged.length === 1 ? " item ready" : " items ready")
                                : "Nothing to send yet"
                            font.pixelSize: Theme.fontSizeMedium
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        DButton {
                            visible: tab.staged.length > 0
                            text: tab.confirmClear ? "Confirm" : "Clear"
                            variant: "text"
                            buttonHeight: 30
                            danger: tab.confirmClear
                            enabled: tab.online
                            onClicked: {
                                if (tab.confirmClear) {
                                    tab.confirmClear = false;
                                    tab.popout.clearStaged();
                                } else {
                                    tab.confirmClear = true;
                                }
                            }
                        }
                    }

                    StyledText {
                        visible: tab.staged.length === 0
                        width: parent.width
                        text: "Choose Files or Folder above to start."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Repeater {
                        model: tab.staged

                        delegate: StyledRect {
                            id: stagedRow
                            property var item: modelData

                            width: stagedCol.width
                            height: 44
                            radius: tab.cardRadiusM
                            color: Theme.chipSurface

                            RowLayout {
                                anchors.fill: parent
                                anchors.leftMargin: Theme.spacingM
                                anchors.rightMargin: Theme.spacingXS
                                spacing: Theme.spacingS

                                DIcon {
                                    name: stagedRow.item.is_dir ? "folder" : "description"
                                    size: 18
                                    color: Theme.onSurfaceVariant
                                }
                                StyledText {
                                    Layout.fillWidth: true
                                    text: stagedRow.item.name || stagedRow.item.path
                                    font.pixelSize: Theme.fontSizeMedium
                                    color: Theme.surfaceText
                                    elide: Text.ElideRight
                                    wrapMode: Text.NoWrap
                                }
                                StyledText {
                                    visible: !stagedRow.item.is_dir && Number(stagedRow.item.size) > 0
                                    text: tab.popout.fmtBytes(stagedRow.item.size)
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                }
                                DButton {
                                    text: ""
                                    iconName: "close"
                                    variant: "text"
                                    buttonHeight: 30
                                    minimumWidth: 34
                                    maximumWidth: 38
                                    tooltipText: "Remove"
                                    onClicked: tab.popout.removeStaged(stagedRow.item.path)
                                }
                            }
                        }
                    }
                }
            }

            // AirDrop (beta): Apple devices over AWDL (Owly on Linux, NekoDrop radio on Windows).
            StyledRect {
                visible: tab.online
                width: parent.width
                height: airdropCol.implicitHeight + Theme.spacingM * 2
                radius: tab.cardRadiusL
                color: Theme.surfaceContainerHigh

                Column {
                    id: airdropCol
                    x: Theme.spacingM
                    y: Theme.spacingM
                    width: parent.width - Theme.spacingM * 2
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "phone_iphone"
                            size: 18
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: {
                                var state = String(tab.airdropInfo.state || "off");
                                if (state === "on")
                                    return "AirDrop on · " + tab.airdropMinutesLeft + " min left";
                                if (state === "starting")
                                    return "AirDrop starting…";
                                if (state === "stopping")
                                    return "AirDrop stopping…";
                                return "AirDrop (beta)";
                            }
                            font.pixelSize: Theme.fontSizeMedium
                            font.weight: Font.DemiBold
                            color: Theme.surfaceText
                            elide: Text.ElideRight
                            wrapMode: Text.NoWrap
                        }
                        DLoadingIndicator {
                            visible: tab.airdropInfo.state === "starting" || tab.airdropInfo.state === "stopping"
                            Layout.preferredWidth: 16
                            Layout.preferredHeight: 16
                            size: 16
                            running: visible
                            color: Theme.primary
                        }
                        DButton {
                            visible: String(tab.airdropInfo.state || "off") === "off"
                            text: "Turn on"
                            variant: "tonal"
                            buttonHeight: 32
                            enabled: tab.online
                            onClicked: tab.popout.setAirDrop(true, 15)
                        }
                        DButton {
                            visible: String(tab.airdropInfo.state || "off") === "on" || tab.airdropInfo.state === "starting"
                            text: "Turn off"
                            variant: "text"
                            buttonHeight: 32
                            enabled: tab.online
                            onClicked: tab.popout.setAirDrop(false, 0)
                        }
                    }

                    StyledText {
                        visible: String(tab.airdropInfo.state || "off") === "on" || tab.airdropInfo.state === "starting"
                        width: parent.width
                        text: tab.airdropInfo.note || "On the iPhone or Mac, choose AirDrop → Everyone for 10 Minutes, then pick this PC. Apple devices appear in the list below."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    StyledText {
                        visible: String(tab.airdropInfo.state || "off") === "off"
                        width: parent.width
                        text: {
                            if (tab.airdropError.length > 0)
                                return tab.airdropError;
                            if (tab.airdropSetup && tab.airdropSetup.say)
                                return String(tab.airdropSetup.say);
                            return "Send and receive with iPhone, iPad and Mac. Needs Owly on Linux, or NekoDrop's radio on Windows.";
                        }
                        font.pixelSize: Theme.fontSizeSmall
                        color: tab.airdropError.length > 0 ? Theme.error : Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }
                }
            }

            // Nearby devices: the title asks to pick a device once files are staged.
            RowLayout {
                width: parent.width
                spacing: Theme.spacingS

                StyledText {
                    Layout.fillWidth: true
                    text: tab.staged.length > 0 ? "Choose device" : "Nearby devices"
                    font.pixelSize: Theme.fontSizeMedium
                    font.weight: Font.DemiBold
                    color: Theme.surfaceText
                }
                DLoadingIndicator {
                    visible: tab.nearbyBusy
                    Layout.preferredWidth: 16
                    Layout.preferredHeight: 16
                    size: 16
                    running: visible
                    color: Theme.primary
                }
                DButton {
                    text: ""
                    iconName: "refresh"
                    variant: "text"
                    buttonHeight: 30
                    minimumWidth: 34
                    maximumWidth: 38
                    tooltipText: "Search again"
                    busy: tab.nearbyBusy
                    enabled: tab.online && !tab.nearbyBusy
                    onClicked: tab.popout.refreshNearby()
                }
            }

            StyledText {
                visible: tab.online && !tab.nearbyBusy && tab.nearby.length === 0
                width: parent.width
                text: "No device found. Open NearDrop on Android, or turn AirDrop on for an iPhone, use the same Wi-Fi, then tap the refresh icon."
                font.pixelSize: Theme.fontSizeSmall
                color: Theme.surfaceVariantText
                wrapMode: Text.WordWrap
            }

            StyledText {
                visible: !tab.online
                width: parent.width
                text: "NearDrop service is offline. Start it: systemctl --user start neardropd"
                font.pixelSize: Theme.fontSizeSmall
                color: Theme.error
                wrapMode: Text.WordWrap
            }

            Column {
                visible: tab.nearby.length > 0
                width: parent.width
                spacing: Theme.spacingS

                Repeater {
                    model: tab.nearby

                    delegate: StyledRect {
                        id: deviceRow
                        property var dev: modelData

                        width: col.width
                        height: 62
                        radius: tab.cardRadiusL
                        color: Theme.surfaceContainerHigh

                        RowLayout {
                            anchors.fill: parent
                            anchors.leftMargin: Theme.spacingM
                            anchors.rightMargin: Theme.spacingS
                            spacing: Theme.spacingM

                            StyledRect {
                                Layout.preferredWidth: 38
                                Layout.preferredHeight: 38
                                radius: 19
                                color: Theme.secondaryContainer

                                DIcon {
                                    anchors.centerIn: parent
                                    name: tab.popout.kindIcon(deviceRow.dev.kind)
                                    size: 20
                                    color: Theme.onSecondaryContainer
                                }
                            }
                            Column {
                                Layout.fillWidth: true
                                spacing: 1

                                StyledText {
                                    width: parent.width
                                    text: deviceRow.dev.name || "Device"
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Medium
                                    color: Theme.surfaceText
                                    elide: Text.ElideRight
                                    wrapMode: Text.NoWrap
                                }
                                StyledText {
                                    width: parent.width
                                    text: deviceRow.dev.blocked === true
                                        ? "Blocked"
                                        : (deviceRow.dev.trusted === true ? "Trusted · " : "")
                                            + (deviceRow.dev.host || "") + ":" + (deviceRow.dev.port || "")
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: deviceRow.dev.blocked === true ? Theme.error : Theme.surfaceVariantText
                                    elide: Text.ElideRight
                                    wrapMode: Text.NoWrap
                                }
                            }
                            DButton {
                                visible: deviceRow.dev.blocked === true
                                text: "Unblock"
                                variant: "tonal"
                                buttonHeight: 34
                                enabled: tab.online
                                onClicked: tab.popout.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "unblock")
                            }
                            DButton {
                                visible: deviceRow.dev.blocked !== true
                                text: "Send"
                                iconName: "send"
                                variant: "filled"
                                buttonHeight: 34
                                enabled: tab.online && tab.staged.length > 0 && !tab.sending
                                tooltipText: tab.staged.length === 0 ? "Choose files or a folder first" : ""
                                onClicked: tab.popout.sendTo(deviceRow.dev.id)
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
