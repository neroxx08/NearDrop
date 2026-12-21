import QtQuick
import qs.Common
import qs.DCommon.Widgets

// Compact bar pill content for NearDrop (horizontal and vertical bars).
// The host BarPill draws the capsule; this item only lays out an icon and a
// short status label, with a hard maximum width so the capsule never overflows.
Item {
    id: pill

    property bool vertical: false
    property real iconPx: 16
    property real textPx: 12
    property string iconName: "send"
    // When set, the NearDrop app icon is drawn instead of the Material glyph.
    property string iconSource: ""
    property string label: "NearDrop"
    property color accentColor: Theme.primary
    property bool busy: false
    property bool attention: false
    property bool active: false
    // Request state: the pill content blinks in white with the "Request" label.
    property bool blink: false
    property string stateKey: ""
    property bool dragging: false
    property real blinkAlpha: 1.0

    signal urlsDropped(var urls)
    signal dragHoverStarted()
    signal dragHoverEnded()

    readonly property real maxPillWidth: vertical ? 58 : 128
    readonly property real iconBoxSize: Math.ceil(iconPx) + 4
    readonly property real contentGap: vertical ? 1 : Math.max(2, Theme.spacingXS)
    readonly property real maxTextWidth: vertical ? 56 : Math.max(24, maxPillWidth - iconBoxSize - contentGap)
    readonly property string displayLabel: vertical ? label.replace(/^(Receiving|Sending) /, "") : label
    readonly property color shownAccent: dragging ? Theme.primary : accentColor

    readonly property real layoutWidth: vertical ? Math.max(iconBoxSize, textWidth) : (iconBoxSize + contentGap + textWidth)
    readonly property real layoutHeight: vertical ? (iconBoxSize + contentGap + Math.ceil(labelMetrics.height)) : Math.max(iconBoxSize, Math.ceil(labelMetrics.height), 16)

    implicitWidth: Math.min(maxPillWidth, layoutWidth)
    implicitHeight: layoutHeight
    width: implicitWidth
    height: implicitHeight

    TextMetrics {
        id: labelMetrics
        font: Qt.font({
            family: hLabel.font.family,
            pixelSize: hLabel.font.pixelSize,
            weight: hLabel.font.weight
        })
        text: pill.displayLabel
    }

    readonly property real textWidth: Math.max(0, Math.min(Math.ceil(labelMetrics.advanceWidth || labelMetrics.width) + 1, maxTextWidth))

    Behavior on accentColor {
        enabled: !Theme.reduceMotion
        ColorAnimation {
            duration: Theme.expressiveDurations.expressiveEffects
        }
    }
    Behavior on implicitWidth {
        enabled: !Theme.reduceMotion && !pill.blink
        NumberAnimation {
            duration: Theme.expressiveDurations.expressiveFastSpatial
            easing.type: Easing.OutCubic
        }
    }
    Behavior on implicitHeight {
        enabled: !Theme.reduceMotion
        NumberAnimation {
            duration: Theme.expressiveDurations.expressiveEffects
            easing.type: Easing.OutCubic
        }
    }

    // Blink for an incoming request: the icon and the "Request" label flash white.
    SequentialAnimation {
        running: pill.blink && pill.visible && !Theme.reduceMotion
        loops: Animation.Infinite
        onRunningChanged: {
            if (!running)
                pill.blinkAlpha = 1.0;
        }
        NumberAnimation {
            target: pill
            property: "blinkAlpha"
            from: 1.0
            to: 0.18
            duration: 520
            easing.type: Easing.InOutSine
        }
        NumberAnimation {
            target: pill
            property: "blinkAlpha"
            from: 0.18
            to: 1.0
            duration: 520
            easing.type: Easing.InOutSine
        }
    }

    Item {
        id: contentRoot
        anchors.centerIn: parent
        width: pill.layoutWidth
        height: pill.layoutHeight
        opacity: pill.blink ? pill.blinkAlpha : 1.0
        scale: pill.dragging ? 1.06 : 1.0

        Behavior on scale {
            enabled: !Theme.reduceMotion
            NumberAnimation {
                duration: Theme.expressiveDurations.expressiveFastSpatial
                easing.type: Easing.OutBack
            }
        }

        // Horizontal layout
        Item {
            id: horizontalContent
            anchors.centerIn: parent
            width: pill.layoutWidth
            height: pill.layoutHeight
            visible: !pill.vertical

            Item {
                id: hIconBox
                width: pill.iconBoxSize
                height: pill.iconBoxSize
                anchors.left: parent.left
                anchors.verticalCenter: parent.verticalCenter
            }

            StyledText {
                id: hLabel
                anchors.left: hIconBox.right
                anchors.leftMargin: pill.contentGap
                anchors.verticalCenter: parent.verticalCenter
                width: pill.textWidth
                text: pill.displayLabel
                color: pill.shownAccent
                font.pixelSize: pill.textPx
                font.weight: Font.Medium
                wrapMode: Text.NoWrap
                elide: Text.ElideRight
                maximumLineCount: 1
                textFormat: Text.PlainText
            }
        }

        // Vertical layout
        Column {
            id: verticalContent
            anchors.centerIn: parent
            width: pill.layoutWidth
            spacing: pill.contentGap
            visible: pill.vertical

            Item {
                id: vIconBox
                width: pill.iconBoxSize
                height: pill.iconBoxSize
                anchors.horizontalCenter: parent.horizontalCenter
            }

            StyledText {
                id: vLabel
                width: pill.textWidth
                anchors.horizontalCenter: parent.horizontalCenter
                text: pill.displayLabel
                color: pill.shownAccent
                font.pixelSize: pill.textPx
                font.weight: Font.Medium
                wrapMode: Text.NoWrap
                elide: Text.ElideRight
                maximumLineCount: 1
                horizontalAlignment: Text.AlignHCenter
                textFormat: Text.PlainText
            }
        }
    }

    // Shared icon with pulse halo, busy spin and state pop.
    Item {
        id: iconSlot
        width: pill.iconBoxSize
        height: pill.iconBoxSize
        x: contentRoot.x + (pill.vertical ? (contentRoot.width - width) / 2 : 0)
        y: contentRoot.y + (pill.vertical ? 0 : (contentRoot.height - height) / 2)
        z: 2
        scale: 1.0
        opacity: pill.blink ? pill.blinkAlpha : 1.0

        Rectangle {
            id: halo
            anchors.centerIn: parent
            width: parent.width + 2
            height: width
            radius: width / 2
            color: "transparent"
            border.width: 1.5
            border.color: pill.shownAccent
            opacity: 0
            visible: (pill.busy || (pill.attention && !pill.blink)) && !Theme.reduceMotion

            SequentialAnimation on opacity {
                loops: Animation.Infinite
                running: halo.visible && pill.visible
                NumberAnimation {
                    from: 0
                    to: 0.55
                    duration: 650
                    easing.type: Easing.InOutSine
                }
                NumberAnimation {
                    from: 0.55
                    to: 0
                    duration: 650
                    easing.type: Easing.InOutSine
                }
            }
        }

        DIcon {
            id: glyph
            anchors.centerIn: parent
            visible: pill.iconSource.length === 0
            name: pill.iconName
            size: pill.iconPx
            color: pill.shownAccent
            filled: pill.active || pill.attention || pill.dragging

            RotationAnimator on rotation {
                from: 0
                to: 360
                duration: 1500
                loops: Animation.Infinite
                running: pill.busy && pill.visible && !Theme.reduceMotion
                onRunningChanged: {
                    if (!running)
                        glyph.rotation = 0;
                }
            }
        }

        // NearDrop app icon (same art as the Android launcher icon).
        Image {
            visible: pill.iconSource.length > 0
            anchors.centerIn: parent
            width: Math.ceil(pill.iconPx) + 2
            height: width
            source: pill.iconSource
            sourceSize.width: 128
            sourceSize.height: 128
            fillMode: Image.PreserveAspectFit
            smooth: true
            mipmap: true
        }

        SequentialAnimation {
            id: popAnim
            NumberAnimation {
                target: iconSlot
                property: "scale"
                from: 0.78
                to: 1.14
                duration: 140
                easing.type: Easing.OutQuad
            }
            NumberAnimation {
                target: iconSlot
                property: "scale"
                from: 1.14
                to: 1.0
                duration: 240
                easing.type: Easing.OutBack
            }
        }
    }

    onStateKeyChanged: {
        if (stateKey.length > 0 && visible && !Theme.reduceMotion && !pill.blink)
            popAnim.restart();
    }

    Timer {
        id: hoverOpenTimer
        interval: 260
        repeat: false
        onTriggered: pill.dragHoverStarted()
    }

    DropArea {
        anchors.fill: parent
        onEntered: drag => {
            if (drag && drag.hasUrls) {
                pill.dragging = true;
                hoverOpenTimer.restart();
            }
        }
        onExited: {
            pill.dragging = false;
            hoverOpenTimer.stop();
            pill.dragHoverEnded();
        }
        onDropped: drop => {
            pill.dragging = false;
            hoverOpenTimer.stop();
            pill.dragHoverEnded();
            if (drop && drop.hasUrls && drop.urls && drop.urls.length > 0)
                pill.urlsDropped(drop.urls);
        }
    }
}
