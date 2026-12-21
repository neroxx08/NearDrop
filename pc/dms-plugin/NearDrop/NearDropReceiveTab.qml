import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Receive page: pending requests (Allow once / Always trust / Deny, Block after
// repeated requests), live incoming progress, shared text and received files.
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

    function clipPreview() {
        var t = clipText;
        return t.length > 1200 ? t.substring(0, 1200) + "…" : t;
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
                text: "Receive"
                font.pixelSize: Theme.fontSizeXL
                font.weight: Font.DemiBold
                color: Theme.surfaceText
            }

            StyledText {
                visible: !tab.online
                width: parent.width
                text: "NearDrop service is offline. Start it: systemctl --user start neardropd"
                font.pixelSize: Theme.fontSizeSmall
                color: Theme.error
                wrapMode: Text.WordWrap
            }

            // Pending transfer requests.
            Repeater {
                model: tab.requests

                delegate: StyledRect {
                    id: requestCard
                    property var req: modelData

                    width: col.width
                    height: reqBody.implicitHeight + Theme.spacingM * 2
                    radius: tab.cardRadiusL
                    color: Theme.primaryContainer
                    clip: true

                    Item {
                        anchors.fill: parent
                        clip: true
                        visible: tab.active && tab.starsOn

                        NearDropSparkles {
                            anchors.fill: parent
                            running: tab.active && tab.starsOn && tab.requests.length > 0
                            density: tab.starDensity * 3.0
                            speed: tab.starSpeed
                            maxAlpha: 0.85
                            starColor: Theme.tertiary
                            coolColor: Theme.secondary
                            burstKey: tab.burstKey
                            burstOriginX: 0.5
                            burstOriginY: 0.3
                            burstSize: 0.9
                            trailEnabled: tab.appearTrail
                            motionEnabled: tab.appearMotion
                            glow: tab.appearGlow
                            accentColor: tab.accentColor
                        }
                    }

                    Column {
                        id: reqBody
                        x: Theme.spacingM
                        y: Theme.spacingM
                        width: parent.width - Theme.spacingM * 2
                        spacing: Theme.spacingS

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            StyledRect {
                                Layout.preferredWidth: 40
                                Layout.preferredHeight: 40
                                radius: 20
                                color: Theme.primary

                                DIcon {
                                    anchors.centerIn: parent
                                    name: tab.popout.kindIcon(requestCard.req.kind)
                                    size: 20
                                    color: Theme.onPrimary
                                }
                            }

                            Column {
                                Layout.fillWidth: true
                                spacing: 1

                                StyledText {
                                    width: parent.width
                                    text: "NearDrop request"
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.DemiBold
                                    color: Theme.onPrimaryContainer
                                    elide: Text.ElideRight
                                }
                                StyledText {
                                    width: parent.width
                                    text: (requestCard.req.name || "Unknown device") + " wants to send "
                                        + (Number(requestCard.req.files || 1) === 1 ? "1 file" : Number(requestCard.req.files || 1) + " files")
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.onPrimaryContainer
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        StyledText {
                            width: parent.width
                            visible: text.length > 0
                            text: tab.popout.requestDetail(requestCard.req)
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.onPrimaryContainer
                            opacity: 0.8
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
                                buttonHeight: 40
                                onClicked: tab.popout.resolveRequest(requestCard.req.id, "once")
                            }
                            DButton {
                                Layout.fillWidth: true
                                text: "Deny"
                                iconName: "close"
                                variant: "outlined"
                                buttonHeight: 40
                                onClicked: tab.popout.resolveRequest(requestCard.req.id, "deny")
                            }
                        }

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DButton {
                                Layout.fillWidth: true
                                text: "Always trust"
                                iconName: "verified_user"
                                variant: "tonal"
                                buttonHeight: 38
                                onClicked: tab.popout.resolveRequest(requestCard.req.id, "trust")
                            }
                            DButton {
                                Layout.fillWidth: true
                                visible: requestCard.req.can_block === true
                                text: "Block"
                                iconName: "block"
                                variant: "outlined"
                                danger: true
                                buttonHeight: 38
                                onClicked: tab.popout.resolveRequest(requestCard.req.id, "block")
                            }
                        }
                    }
                }
            }

            // Live incoming transfer.
            StyledRect {
                visible: tab.receiving
                width: parent.width
                height: recvBody.implicitHeight + Theme.spacingM * 2
                radius: tab.cardRadiusL
                color: Theme.primaryContainer
                clip: true

                Item {
                    anchors.fill: parent
                    clip: true
                    visible: tab.active && tab.starsOn

                    NearDropSparkles {
                        anchors.fill: parent
                        running: tab.active && tab.starsOn && tab.receiving
                        density: tab.starDensity * 1.8
                        speed: tab.starSpeed
                        maxAlpha: 0.7
                        starColor: Theme.tertiary
                        coolColor: Theme.secondary
                        burstOriginX: 0.5
                        burstOriginY: 0.5
                        trailEnabled: tab.appearTrail
                        motionEnabled: tab.appearMotion
                        glow: tab.appearGlow
                        accentColor: tab.accentColor
                    }
                }

                Column {
                    id: recvBody
                    x: Theme.spacingM
                    y: Theme.spacingM
                    width: parent.width - Theme.spacingM * 2
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        StyledText {
                            Layout.fillWidth: true
                            text: "Receiving" + (tab.transfer.from ? " from " + tab.transfer.from : "")
                            font.pixelSize: Theme.fontSizeMedium
                            font.weight: Font.Medium
                            color: Theme.onPrimaryContainer
                            elide: Text.ElideRight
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
                        text: tab.receiving
                            ? (tab.transfer.file || "Incoming file")
                                + (Number(tab.transfer.total) > 1 ? " · " + (Number(tab.transfer.index) || 1) + " of " + tab.transfer.total : "")
                            : ""
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.onPrimaryContainer
                        elide: Text.ElideRight
                        wrapMode: Text.NoWrap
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

            // Text shared from a phone (/v1/clip).
            StyledRect {
                visible: tab.clipText.length > 0
                width: parent.width
                height: clipBody.implicitHeight + Theme.spacingM * 2
                radius: tab.cardRadiusL
                color: Theme.surfaceContainerHigh

                Column {
                    id: clipBody
                    x: Theme.spacingM
                    y: Theme.spacingM
                    width: parent.width - Theme.spacingM * 2
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "content_paste"
                            size: 18
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Text from " + (tab.clipInfo.from || "phone")
                            font.pixelSize: Theme.fontSizeMedium
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                            elide: Text.ElideRight
                        }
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

            // Received files.
            StyledRect {
                visible: tab.online
                width: parent.width
                height: listBody.implicitHeight + Theme.spacingM * 2
                radius: tab.cardRadiusL
                color: Theme.surfaceContainerHigh

                Column {
                    id: listBody
                    x: Theme.spacingM
                    y: Theme.spacingM
                    width: parent.width - Theme.spacingM * 2
                    spacing: Theme.spacingS

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "folder_open"
                            size: 18
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Received"
                            font.pixelSize: Theme.fontSizeMedium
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
                        text: "Nothing received yet. Files sent to this PC will appear here."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Repeater {
                        model: tab.recentList.slice(0, 8)

                        delegate: StyledRect {
                            id: recentRow
                            property var item: modelData

                            width: listBody.width
                            height: 50
                            radius: tab.cardRadiusM
                            color: Theme.chipSurface

                            RowLayout {
                                anchors.fill: parent
                                anchors.leftMargin: Theme.spacingM
                                anchors.rightMargin: Theme.spacingXS
                                spacing: Theme.spacingS

                                DIcon {
                                    name: tab.popout.fileIcon(recentRow.item)
                                    size: 18
                                    color: Theme.onSurfaceVariant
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
                                    buttonHeight: 30
                                    minimumWidth: 34
                                    maximumWidth: 38
                                    tooltipText: "Open"
                                    onClicked: tab.popout.openPath(recentRow.item.path || "")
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
