import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Send tab: pick files or folders, then send them to a nearby Android phone.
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
    readonly property bool starsOn: popout ? popout.starsEnabled !== false : true
    readonly property real starDensity: popout ? popout.starDensity : 1.0
    readonly property real starSpeed: popout ? popout.starSpeed : 1.0
    readonly property bool appearGlow: popout ? popout.appearGlow !== false : true
    readonly property bool appearMotion: popout ? popout.appearMotion !== false : true
    readonly property bool appearTrail: popout ? popout.appearTrail !== false : true
    readonly property color accentColor: popout ? popout.accentColor : Theme.primary
    readonly property real cardRadiusL: popout ? popout.cornerRadiusL : Theme.cornerRadiusL
    readonly property real cardRadiusM: popout ? popout.cornerRadiusM : Theme.cornerRadiusM
    // Clearing a list needs a second tap so one stray click never drops staged files.
    property bool confirmClear: false

    onStagedChanged: confirmClear = false

    function heroIcon() {
        if (sending)
            return sendWaiting ? "schedule" : "upload";
        if (sendJob.error)
            return "error";
        if (sendJob.done === true)
            return "check_circle";
        if (staged.length > 0)
            return "inbox";
        return "send";
    }

    function heroTitle() {
        if (sending)
            return sendWaiting ? "Waiting for " + (sendJob.to || "phone") : "Sending to " + (sendJob.to || "phone");
        if (sendJob.error)
            return "Could not send";
        if (sendJob.done === true)
            return "Sent to " + (sendJob.to || "phone");
        if (staged.length > 0)
            return staged.length + (staged.length === 1 ? " item ready to send" : " items ready to send");
        return "Send files or folders";
    }

    function heroSubtitle() {
        if (sending)
            return sendWaiting ? "Accept the request on the phone to start the transfer." : popout.sendJobDetail();
        if (sendJob.error)
            return popout.sendErrorText(sendJob.error);
        if (sendJob.done === true)
            return popout.sendJobDetail();
        if (!online)
            return "NearDrop service is offline. Start it, then tap Refresh.";
        if (staged.length > 0)
            return "Pick a nearby phone below. You can drop more files on the NearDrop pill.";
        return "Drop files or folders on the NearDrop pill, use Send with NearDrop in your file manager, or add them below.";
    }

    function heroIconBg() {
        if (!online)
            return Theme.surfaceContainerHigh;
        if (sendJob.error && !sending)
            return Theme.errorContainer;
        if (sending || staged.length > 0)
            return Theme.primaryContainer;
        return Theme.secondaryContainer;
    }

    function heroIconColor() {
        if (!online)
            return Theme.onSurfaceVariant;
        if (sendJob.error && !sending)
            return Theme.onErrorContainer;
        if (sending)
            return Theme.primary;
        return Theme.onPrimaryContainer;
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

            // ----------------------------------------------------------
            // 1. Send hero
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: heroBody.implicitHeight + pad * 2

                Item {
                    anchors.fill: parent
                    clip: true
                    visible: tab.active && tab.starsOn && (tab.sending || tab.hasSendResult)

                    NearDropSparkles {
                        anchors.fill: parent
                        running: tab.active && tab.starsOn && (tab.sending || tab.hasSendResult)
                        density: tab.starDensity * 1.8
                        speed: tab.starSpeed
                        maxAlpha: 0.6
                        starColor: Theme.primary
                        accentColor: Theme.tertiary
                        coolColor: Theme.secondary
                        burstOriginX: 0.2
                        burstOriginY: 0.5
                        trailEnabled: tab.appearTrail
                        motionEnabled: tab.appearMotion
                        glow: tab.appearGlow
                        accentColor: tab.accentColor
                    }
                }

                Column {
                    id: heroBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingM

                        StyledRect {
                            Layout.preferredWidth: 44
                            Layout.preferredHeight: 44
                            radius: tab.cardRadiusL
                            color: tab.heroIconBg()

                            DIcon {
                                anchors.centerIn: parent
                                name: tab.heroIcon()
                                size: 22
                                color: tab.heroIconColor()
                                filled: tab.sending || tab.staged.length > 0
                            }
                        }

                        Column {
                            Layout.fillWidth: true
                            spacing: 2

                            StyledText {
                                width: parent.width
                                text: tab.heroTitle()
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                                elide: Text.ElideRight
                                wrapMode: Text.NoWrap
                            }
                            StyledText {
                                width: parent.width
                                text: tab.heroSubtitle()
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                                wrapMode: Text.WordWrap
                            }
                        }
                    }

                    // Live outgoing progress
                    StyledRect {
                        visible: tab.sending
                        width: parent.width
                        height: heroSend.implicitHeight + Theme.spacingM * 2
                        radius: tab.cardRadiusL
                        color: Theme.primaryContainer

                        Column {
                            id: heroSend
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingS

                            RowLayout {
                                width: parent.width
                                spacing: Theme.spacingS

                                DLoadingIndicator {
                                    visible: tab.sendWaiting
                                    Layout.preferredWidth: 20
                                    Layout.preferredHeight: 20
                                    size: 20
                                    running: visible
                                    color: Theme.primary
                                }
                                StyledText {
                                    Layout.fillWidth: true
                                    text: tab.sendWaiting ? "Waiting for approval on the phone" : (tab.sendJob.file || "Sending file")
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Medium
                                    color: Theme.onPrimaryContainer
                                    elide: Text.ElideRight
                                    wrapMode: Text.NoWrap
                                }
                                StyledText {
                                    visible: !tab.sendWaiting
                                    text: tab.popout.percentText(tab.popout.sendPercent())
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Medium
                                    color: Theme.onPrimaryContainer
                                }
                            }
                            DLinearProgress {
                                visible: !tab.sendWaiting
                                width: parent.width
                                value: Math.max(0, Math.min(1, tab.popout.sendPercent() / 100))
                                thickness: 6
                                color: Theme.primary
                                trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                            }
                            StyledText {
                                width: parent.width
                                text: tab.popout.sendJobDetail()
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.onPrimaryContainer
                                wrapMode: Text.WordWrap
                            }
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 2. Send card: staged items + nearby devices
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: sendBody.implicitHeight + pad * 2

                Column {
                    id: sendBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "upload"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Files to send"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        DButton {
                            text: "Refresh"
                            iconName: "refresh"
                            variant: "tonal"
                            buttonHeight: 32
                            busy: tab.nearbyBusy
                            onClicked: tab.popout.refreshNearby()
                        }
                    }

                    // Staged files and folders
                    StyledText {
                        width: parent.width
                        visible: tab.staged.length > 0
                        text: "Staged (" + tab.staged.length + ")"
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.surfaceVariantText
                    }

                    Column {
                        visible: tab.staged.length > 0
                        width: parent.width
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.staged

                            delegate: StyledRect {
                                id: stagedRow
                                property var item: modelData

                                width: parent.width
                                height: 46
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
                                        buttonHeight: 32
                                        minimumWidth: 36
                                        maximumWidth: 44
                                        tooltipText: "Remove"
                                        onClicked: tab.popout.removeStaged(stagedRow.item.path)
                                    }
                                }
                            }
                        }
                    }

                    StyledText {
                        visible: tab.staged.length === 0
                        width: parent.width
                        text: "No files selected yet. Drop files or folders on the NearDrop pill, or add them here."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DButton {
                            Layout.fillWidth: true
                            text: "Add files"
                            iconName: "note_add"
                            variant: "tonal"
                            buttonHeight: 36
                            onClicked: tab.popout.pickFiles()
                        }
                        DButton {
                            Layout.fillWidth: true
                            text: "Add folder"
                            iconName: "create_new_folder"
                            variant: "tonal"
                            buttonHeight: 36
                            onClicked: tab.popout.pickSendFolder()
                        }
                    }

                    DButton {
                        visible: tab.staged.length > 0
                        width: parent.width
                        text: tab.confirmClear ? "Tap again to clear all" : "Clear list"
                        iconName: "delete_sweep"
                        variant: tab.confirmClear ? "outlined" : "text"
                        danger: tab.confirmClear
                        buttonHeight: 32
                        onClicked: {
                            if (tab.confirmClear) {
                                tab.confirmClear = false;
                                tab.popout.clearStaged();
                            } else {
                                tab.confirmClear = true;
                            }
                        }
                    }

                    // Nearby devices
                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        StyledText {
                            Layout.fillWidth: true
                            text: "Nearby phones"
                            font.pixelSize: Theme.fontSizeSmall
                            font.weight: Font.Medium
                            color: Theme.surfaceVariantText
                        }
                        DLoadingIndicator {
                            visible: tab.nearbyBusy
                            Layout.preferredWidth: 18
                            Layout.preferredHeight: 18
                            size: 18
                            running: visible
                        }
                        StyledText {
                            visible: tab.nearbyBusy
                            text: "Scanning…"
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                        }
                    }

                                            StyledText {
                            visible: !tab.nearbyBusy && tab.nearby.length === 0
                            width: parent.width
                            text: tab.online
                            ? "No phones nearby. Open NearDrop on Android (keep it in the foreground), use the same Wi-Fi, then tap Refresh. Check that this PC allows ports 8787/tcp and 8787/udp (run ./install.sh doctor)."
                            : "NearDrop service is offline. Start it with systemctl --user start neardropd, or run ./install.sh if it is not installed yet."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        StyledText {
                            visible: tab.nearby.length > 0
                            width: parent.width
                            text: "Trust lets a phone send files to this PC without asking. Sending a file to a phone always asks for approval on that phone."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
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

                                width: parent.width
                                height: devCol.implicitHeight + Theme.spacingM * 2
                                radius: tab.cardRadiusL
                                color: Theme.chipSurface

                                Column {
                                    id: devCol
                                    x: Theme.spacingM
                                    y: Theme.spacingM
                                    width: parent.width - Theme.spacingM * 2
                                    spacing: Theme.spacingS

                                    RowLayout {
                                        width: parent.width
                                        spacing: Theme.spacingS

                                        DIcon {
                                            name: tab.popout.kindIcon(deviceRow.dev.kind)
                                            size: 20
                                            color: Theme.onSurfaceVariant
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
                                                text: (deviceRow.dev.host || "") + ":" + (deviceRow.dev.port || "")
                                                font.pixelSize: Theme.fontSizeSmall
                                                color: Theme.surfaceVariantText
                                                elide: Text.ElideRight
                                                wrapMode: Text.NoWrap
                                            }
                                        }
                                        DBadge {
                                            visible: deviceRow.dev.trusted === true
                                            text: "Trusted"
                                            color: Theme.secondaryContainer
                                            textColor: Theme.onSecondaryContainer
                                        }
                                        DBadge {
                                            visible: deviceRow.dev.blocked === true
                                            text: "Blocked"
                                            color: Theme.errorContainer
                                            textColor: Theme.onErrorContainer
                                        }
                                    }

                                    RowLayout {
                                        width: parent.width
                                        spacing: Theme.spacingS

                                        DButton {
                                            Layout.fillWidth: true
                                            text: "Send"
                                            iconName: "send"
                                            variant: "filled"
                                            buttonHeight: 34
                                            enabled: tab.online && tab.staged.length > 0 && !tab.sending && deviceRow.dev.blocked !== true
                                            tooltipText: deviceRow.dev.blocked === true ? "This device is blocked" : (tab.staged.length === 0 ? "Add files or folders first" : "")
                                            onClicked: tab.popout.sendTo(deviceRow.dev.id)
                                        }
                                        DButton {
                                            visible: deviceRow.dev.trusted === true
                                            text: "Untrust"
                                            variant: "tonal"
                                            buttonHeight: 34
                                            enabled: tab.online
                                            onClicked: tab.popout.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "untrust")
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
                                            visible: deviceRow.dev.trusted !== true && deviceRow.dev.blocked !== true
                                            text: "Trust"
                                            iconName: "verified_user"
                                            variant: "tonal"
                                            buttonHeight: 34
                                            enabled: tab.online
                                            tooltipText: "Allow this phone to send to this PC without asking"
                                            onClicked: tab.popout.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "trust")
                                        }
                                        DButton {
                                            visible: deviceRow.dev.trusted !== true && deviceRow.dev.blocked !== true
                                            text: "Block"
                                            iconName: "block"
                                            variant: "outlined"
                                            danger: true
                                            buttonHeight: 34
                                            enabled: tab.online
                                            onClicked: tab.popout.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "block")
                                        }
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
