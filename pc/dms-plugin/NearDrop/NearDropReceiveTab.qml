import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Receive tab: pending requests with Allow once / Always trust / Deny (Block after repeated requests),
// live incoming progress and the list of received files.
Item {
    id: tab
    property var popout: null

    readonly property var safeStatus: popout ? popout.safeStatus : ({})
    readonly property var transfer: popout ? popout.transfer : ({})
    readonly property var requests: popout ? popout.requests : []
    readonly property var recentList: popout ? popout.recentList : []
    readonly property var prepareInfo: popout ? popout.prepareInfo : ({})
    readonly property var clipInfo: popout ? popout.clipInfo : ({})
    readonly property string clipText: String(clipInfo.text || "")

    function clipPreview() {
        var t = clipText;
        return t.length > 1200 ? t.substring(0, 1200) + "…" : t;
    }
    readonly property bool online: popout ? popout.online : true
    readonly property bool receiving: popout ? popout.receiving : false
    readonly property bool active: popout ? popout.activeTab === "receive" : false
    readonly property bool starsOn: popout ? popout.starsEnabled !== false : true
    readonly property real starDensity: popout ? popout.starDensity : 1.0
    readonly property real starSpeed: popout ? popout.starSpeed : 1.0
    readonly property string burstKey: popout ? popout.starsBurstKey : ""
    readonly property bool appearGlow: popout ? popout.appearGlow !== false : true
    readonly property bool appearMotion: popout ? popout.appearMotion !== false : true
    readonly property bool appearTrail: popout ? popout.appearTrail !== false : true
    readonly property color accentColor: popout ? popout.accentColor : Theme.primary
    readonly property real cardRadiusL: popout ? popout.cornerRadiusL : Theme.cornerRadiusL
    readonly property real cardRadiusM: popout ? popout.cornerRadiusM : Theme.cornerRadiusM

    function heroState() {
        if (!online)
            return "offline";
        if (receiving)
            return "receiving";
        if (requests.length > 0)
            return "request";
        if (prepareInfo.active === true)
            return "prepare";
        return "idle";
    }

    function heroIcon() {
        switch (heroState()) {
        case "offline":
            return "cloud_off";
        case "receiving":
            return "download";
        case "request":
            return "help";
        case "prepare":
            return "phone_android";
        default:
            return "download";
        }
    }

    function heroTitle() {
        switch (heroState()) {
        case "offline":
            return "Service offline";
        case "receiving":
            return "Receiving from " + (transfer.from || "device");
        case "request":
            return requests.length === 1 ? "Transfer request" : requests.length + " transfer requests";
        case "prepare":
            return "Ready to receive";
        default:
            return "Ready to receive";
        }
    }

    function heroSubtitle() {
        switch (heroState()) {
        case "offline":
            return "Start the NearDrop service, then tap Refresh. Old paired devices were reset in 1.2.";
        case "receiving":
            return (transfer.file || "Incoming file") + (Number(transfer.total) > 1 ? " · " + (Number(transfer.index) || 1) + " of " + transfer.total : "");
        case "request":
            return requests.length === 1
                ? (requests[0].name || "An unknown device") + " wants to send files to this PC."
                : "Review each request below.";
        case "prepare":
            return (prepareInfo.name || "Your phone") + " is getting ready to send.";
        default:
            return popout ? popout.addressText() : "";
        }
    }

    function heroIconBg() {
        if (heroState() === "offline")
            return Theme.surfaceContainerHigh;
        if (heroState() === "request" || heroState() === "receiving")
            return Theme.primaryContainer;
        return Theme.secondaryContainer;
    }

    function heroIconColor() {
        switch (heroState()) {
        case "offline":
            return Theme.onSurfaceVariant;
        case "request":
        case "receiving":
            return Theme.onPrimaryContainer;
        default:
            return Theme.onSecondaryContainer;
        }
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
            // 1. Receive hero (with stars when something is waiting)
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: heroBody.implicitHeight + pad * 2

                Item {
                    anchors.fill: parent
                    clip: true
                    visible: tab.active && tab.starsOn && (tab.requests.length > 0 || tab.receiving)

                    NearDropSparkles {
                        anchors.fill: parent
                        running: tab.active && tab.starsOn && (tab.requests.length > 0 || tab.receiving)
                        density: tab.starDensity * (tab.requests.length > 0 ? 4.2 : 2.2)
                        speed: tab.starSpeed
                        maxAlpha: tab.requests.length > 0 ? 1.0 : 0.75
                        starColor: Theme.tertiary
                        accentColor: Theme.primary
                        coolColor: Theme.secondary
                        burstKey: tab.burstKey
                        burstOriginX: 0.5
                        burstOriginY: 0.36
                        burstSize: 1.0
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
                                filled: tab.receiving || tab.requests.length > 0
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

                        DButton {
                            visible: tab.requests.length === 0 && !tab.receiving
                            text: "Open folder"
                            iconName: "folder_open"
                            variant: "tonal"
                            buttonHeight: 34
                            onClicked: tab.popout.openPath("")
                        }
                    }

                    // Live incoming progress
                    StyledRect {
                        visible: tab.receiving
                        width: parent.width
                        height: heroProgress.implicitHeight + Theme.spacingM * 2
                        radius: tab.cardRadiusL
                        color: Theme.primaryContainer

                        Column {
                            id: heroProgress
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingS

                            RowLayout {
                                width: parent.width
                                spacing: Theme.spacingS

                                StyledText {
                                    Layout.fillWidth: true
                                    text: "Receiving"
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Medium
                                    color: Theme.onPrimaryContainer
                                }
                                StyledText {
                                    text: tab.popout.percentText(tab.popout.receivePercent())
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Medium
                                    color: Theme.onPrimaryContainer
                                }
                            }
                            DLinearProgress {
                                width: parent.width
                                value: Math.max(0, Math.min(1, tab.popout.receivePercent() / 100))
                                thickness: 6
                                color: Theme.primary
                                trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                            }
                            StyledText {
                                width: parent.width
                                text: tab.popout.receiveDetail()
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.onPrimaryContainer
                                wrapMode: Text.WordWrap
                            }
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 2. Pending requests (Allow once / Always trust / Deny; Block after >3 requests in 5 min)
            // ----------------------------------------------------------
            Repeater {
                model: tab.requests

                delegate: DCard {
                    id: requestCard
                    property var req: modelData

                    width: col.width
                    pad: Theme.spacingL
                    height: reqBody.implicitHeight + pad * 2

                    Column {
                        id: reqBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingM

                            StyledRect {
                                Layout.preferredWidth: 40
                                Layout.preferredHeight: 40
                                radius: tab.cardRadiusM
                                color: Theme.primaryContainer

                                DIcon {
                                    anchors.centerIn: parent
                                    name: tab.popout.kindIcon(requestCard.req.kind)
                                    size: 20
                                    color: Theme.onPrimaryContainer
                                }
                            }

                            Column {
                                Layout.fillWidth: true
                                spacing: 2

                                StyledText {
                                    width: parent.width
                                    text: requestCard.req.name || "Unknown device"
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Medium
                                    color: Theme.surfaceText
                                    elide: Text.ElideRight
                                    wrapMode: Text.NoWrap
                                }
                                StyledText {
                                    width: parent.width
                                    text: "Wants to send " + (Number(requestCard.req.files || 1) === 1 ? "1 file" : Number(requestCard.req.files || 1) + " files") + " from " + tab.popout.kindLabel(requestCard.req.kind)
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        StyledText {
                            width: parent.width
                            visible: text.length > 0
                            text: tab.popout.requestDetail(requestCard.req)
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WrapAnywhere
                        }

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DButton {
                                Layout.fillWidth: true
                                text: "Allow once"
                                iconName: "check"
                                variant: "filled"
                                buttonHeight: 38
                                onClicked: tab.popout.resolveRequest(requestCard.req.id, "once")
                            }
                            DButton {
                                Layout.fillWidth: true
                                text: "Deny"
                                iconName: "close"
                                variant: "outlined"
                                buttonHeight: 38
                                onClicked: tab.popout.resolveRequest(requestCard.req.id, "deny")
                            }
                        }

                        DButton {
                            width: parent.width
                            text: "Always trust"
                            iconName: "verified_user"
                            variant: "tonal"
                            buttonHeight: 38
                            onClicked: tab.popout.resolveRequest(requestCard.req.id, "trust")
                        }

                        // Block is only offered after more than 3 requests from this device in 5 minutes.
                        StyledText {
                            width: parent.width
                            visible: requestCard.req.can_block === true
                            text: "Sent " + Number(requestCard.req.recent || 0) + " requests in 5 minutes."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        DButton {
                            width: parent.width
                            visible: requestCard.req.can_block === true
                            text: "Block this device"
                            iconName: "block"
                            variant: "outlined"
                            danger: true
                            buttonHeight: 38
                            onClicked: tab.popout.resolveRequest(requestCard.req.id, "block")
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 2b. Text shared from a phone (/v1/clip)
            // ----------------------------------------------------------
            DCard {
                visible: tab.clipText.length > 0
                width: parent.width
                pad: Theme.spacingL
                height: clipBody.implicitHeight + pad * 2

                Column {
                    id: clipBody
                    width: parent.width
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "content_paste"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Text from " + (tab.clipInfo.from || "phone")
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                            elide: Text.ElideRight
                            wrapMode: Text.NoWrap
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Shared from your phone. Select the text to copy it, or use it straight from the PC clipboard."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    StyledRect {
                        width: parent.width
                        height: clipEdit.contentHeight + Theme.spacingM * 2
                        radius: tab.cardRadiusM
                        color: Theme.chipSurface

                        TextEdit {
                            id: clipEdit
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            text: tab.clipPreview()
                            textFormat: TextEdit.PlainText
                            readOnly: true
                            selectByMouse: true
                            wrapMode: TextEdit.Wrap
                            color: Theme.surfaceText
                            selectionColor: Theme.primaryContainer
                            selectedTextColor: Theme.onPrimaryContainer
                            font.pixelSize: Theme.fontSizeMedium
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // 3. Received files
            // ----------------------------------------------------------
            DCard {
                width: parent.width
                pad: Theme.spacingL
                height: recvBody.implicitHeight + pad * 2

                Column {
                    id: recvBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "folder_open"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Received"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                        DButton {
                            text: "Open folder"
                            iconName: "folder_open"
                            variant: "tonal"
                            buttonHeight: 32
                            onClicked: tab.popout.openPath("")
                        }
                    }

                    StyledText {
                        visible: !tab.receiving && tab.recentList.length === 0
                        width: parent.width
                        text: "Nothing received yet. Files and folders sent to this PC appear here."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Column {
                        visible: tab.recentList.length > 0
                        width: parent.width
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.recentList.slice(0, 8)

                            delegate: StyledRect {
                                id: recentRow
                                property var item: modelData

                                width: parent.width
                                height: 50
                                radius: tab.cardRadiusM
                                color: Theme.chipSurface

                                RowLayout {
                                    anchors.fill: parent
                                    anchors.leftMargin: Theme.spacingM
                                    anchors.rightMargin: Theme.spacingXS
                                    spacing: Theme.spacingS

                                    StyledRect {
                                        Layout.preferredWidth: 32
                                        Layout.preferredHeight: 32
                                        radius: Math.round(Theme.cornerRadiusSmall * (popout ? popout.cornerScale : 1))
                                        color: Theme.chipSurfaceNested

                                        DIcon {
                                            anchors.centerIn: parent
                                            name: tab.popout.fileIcon(recentRow.item)
                                            size: 18
                                            color: Theme.onSurfaceVariant
                                        }
                                    }
                                    Column {
                                        Layout.fillWidth: true
                                        spacing: 1

                                        StyledText {
                                            width: parent.width
                                            text: recentRow.item.name || "File"
                                            font.pixelSize: Theme.fontSizeMedium
                                            color: Theme.surfaceText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: tab.popout.recentDetail(recentRow.item)
                                            font.pixelSize: Theme.fontSizeSmall
                                            color: Theme.surfaceVariantText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                    }
                                    DButton {
                                        text: ""
                                        iconName: "chevron_right"
                                        variant: "text"
                                        buttonHeight: 32
                                        minimumWidth: 36
                                        maximumWidth: 44
                                        tooltipText: "Open"
                                        onClicked: tab.popout.openPath(recentRow.item.path || "")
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
