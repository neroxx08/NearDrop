import QtQuick
import qs.Common
import qs.DCommon.Widgets

// Compact bar pill content for NearDrop (horizontal and vertical bars).
// The host BarPill draws the capsule; this item lays out a logo/icon and a status label
// with a fixed width so every label is fully visible and the pill never resizes.
Item {
    id: pill

    property bool vertical: false
    property real iconPx: 16
    property real textPx: 12
    property string iconName: "send"
    // Logo mark without background (white on dark bars, dark on light bars).
    property string iconSource: ""
    // Dark logo mark shown while the white request flash is at full brightness.
    property string flashIconSource: ""
    property string label: "NearDrop"
    property color accentColor: Theme.primary
    // Text/logo color on the normal capsule (white on dark bars, dark on light bars).
    property color inkColor: "#FFFFFF"
    property bool busy: false
    property bool attention: false
    property bool active: false
    // Request state: the whole pill flashes white with "NearDrop request" and the logo.
    property bool blink: false
    property string stateKey: ""
    property bool dragging: false
    // After holding a dragged file over the pill for 2 s, it morphs into "Send".
    property bool sendHint: false
    property real blinkPhase: 0.0

    signal urlsDropped(var urls)

    // Fixed width, wide enough for every label ("NearDrop request", "Receiving 100%").
    readonly property real pillWidth: vertical ? 66 : 156
    readonly property real iconBoxSize: Math.ceil(iconPx) + 4
    readonly property real contentGap: vertical ? 1 : Math.max(3, Theme.spacingXS)
    readonly property real textWidth: vertical
        ? Math.max(0, pillWidth - 4)
        : Math.max(0, pillWidth - iconBoxSize - contentGap)
    readonly property string displayLabel: {
        if (sendHint)
            return "Send";
        if (vertical) {
            if (label === "NearDrop request")
                return "NearDrop\nrequest";
            return label.replace(/^(Receiving|Sending) /, "");
        }
        return label;
    }
    readonly property bool multiLineLabel: displayLabel.indexOf("\n") >= 0
    readonly property real layoutWidth: pillWidth
    readonly property real layoutHeight: vertical
        ? (iconBoxSize + contentGap + Math.ceil(labelMetrics.height))
        : Math.max(iconBoxSize, Math.ceil(labelMetrics.height), 16)
    readonly property bool showLogo: !sendHint && iconSource.length > 0
    // 0 = normal capsule, 1 = full white flash.
    readonly property real flashMix: blink ? (Theme.reduceMotion ? 1.0 : blinkPhase) : 0.0
    readonly property color flashInk: "#0F141C"
    readonly property color shownAccent: sendHint
        ? Theme.primary
        : (blink ? mixColor(inkColor, flashInk, flashMix) : (dragging ? Theme.primary : accentColor))

    function mixColor(a, b, t) {
        var k = Math.max(0, Math.min(1, t));
        return Qt.rgba(a.r + (b.r - a.r) * k, a.g + (b.g - a.g) * k, a.b + (b.b - a.b) * k, 1.0);
    }

    implicitWidth: pillWidth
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

    Behavior on accentColor {
        enabled: !Theme.reduceMotion
        ColorAnimation {
            duration: Theme.expressiveDurations.expressiveEffects
        }
    }
    Behavior on implicitHeight {
        enabled: !Theme.reduceMotion
        NumberAnimation {
            duration: Theme.expressiveDurations.expressiveEffects
            easing.type: Easing.OutCubic
        }
    }

    // Request flash: the white capsule and the dark ink alternate smoothly.
    SequentialAnimation {
        running: pill.blink && pill.visible && !Theme.reduceMotion
        loops: Animation.Infinite
        onRunningChanged: {
            if (!running)
                pill.blinkPhase = 0.0;
        }
        NumberAnimation {
            target: pill
            property: "blinkPhase"
            from: 0.0
            to: 1.0
            duration: 480
            easing.type: Easing.InOutSine
        }
        NumberAnimation {
            target: pill
            property: "blinkPhase"
            from: 1.0
            to: 0.0
            duration: 480
            easing.type: Easing.InOutSine
        }
    }

    // White flash over the whole collapsed pill (slightly larger than the content to also
    // cover the host capsule padding).
    Rectangle {
        id: flashBg
        anchors.fill: parent
        anchors.leftMargin: -6
        anchors.rightMargin: -6
        anchors.topMargin: -3
        anchors.bottomMargin: -3
        radius: height / 2
        color: "#FFFFFF"
        opacity: pill.blink ? (Theme.reduceMotion ? 0.85 : pill.blinkPhase * 0.96) : 0.0
        visible: opacity > 0.001
    }

    Item {
        id: contentRoot
        anchors.centerIn: parent
        width: pill.layoutWidth
        height: pill.layoutHeight
        scale: pill.sendHint ? 1.05 : (pill.dragging ? 1.06 : 1.0)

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
                maximumLineCount: pill.multiLineLabel ? 2 : 1
                horizontalAlignment: Text.AlignHCenter
                textFormat: Text.PlainText
            }
        }
    }

    // Shared icon/logo with pulse halo, busy spin and state pop.
    Item {
        id: iconSlot
        width: pill.iconBoxSize
        height: pill.iconBoxSize
        x: contentRoot.x + (pill.vertical ? (contentRoot.width - width) / 2 : 0)
        y: contentRoot.y + (pill.vertical ? 0 : (contentRoot.height - height) / 2)
        z: 2
        scale: 1.0

        Rectangle {
            id: halo
            anchors.centerIn: parent
            width: parent.width + 2
            height: width
            radius: width / 2
            color: "transparent"
            border.width: 1.5
            border.color: pill.sendHint ? Theme.primary : pill.shownAccent
            opacity: 0
            visible: (pill.busy || (pill.attention && !pill.blink) || pill.sendHint) && !Theme.reduceMotion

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

        // Expanding rings around the Send icon while a dragged file is held on the pill.
        Rectangle {
            id: sendRipple
            anchors.centerIn: parent
            width: parent.width + 2
            height: width
            radius: width / 2
            color: "transparent"
            border.width: 1.5
            border.color: Theme.primary
            visible: pill.sendHint && !Theme.reduceMotion
            opacity: 0

            SequentialAnimation on scale {
                loops: Animation.Infinite
                running: sendRipple.visible && pill.visible
                NumberAnimation {
                    from: 0.85
                    to: 1.9
                    duration: 900
                    easing.type: Easing.OutCubic
                }
            }
            SequentialAnimation on opacity {
                loops: Animation.Infinite
                running: sendRipple.visible && pill.visible
                NumberAnimation {
                    from: 0.7
                    to: 0
                    duration: 900
                    easing.type: Easing.OutCubic
                }
            }
        }

        DIcon {
            id: glyph
            anchors.centerIn: parent
            visible: !pill.showLogo
            name: pill.sendHint ? "send" : pill.iconName
            size: pill.iconPx
            color: pill.sendHint ? Theme.primary : pill.shownAccent
            filled: pill.active || pill.attention || pill.dragging || pill.sendHint
            scale: 1.0

            RotationAnimator on rotation {
                from: 0
                to: 360
                duration: 1500
                loops: Animation.Infinite
                running: pill.busy && pill.visible && !Theme.reduceMotion && !pill.sendHint
                onRunningChanged: {
                    if (!running)
                        glyph.rotation = 0;
                }
            }
        }

        // NearDrop logo mark: transparent background, white (or dark on light bars).
        Image {
            id: logoBase
            visible: pill.showLogo
            anchors.centerIn: parent
            width: Math.ceil(pill.iconPx) + 2
            height: width
            source: pill.iconSource
            sourceSize.width: 128
            sourceSize.height: 128
            fillMode: Image.PreserveAspectFit
            smooth: true
            mipmap: true
            opacity: pill.blink ? (1.0 - pill.flashMix) : 1.0
        }

        // Dark mark drawn over the white flash so the logo stays visible.
        Image {
            id: logoFlash
            visible: pill.showLogo && pill.blink && pill.flashMix > 0.001
            anchors.centerIn: parent
            width: Math.ceil(pill.iconPx) + 2
            height: width
            source: pill.flashIconSource.length > 0 ? pill.flashIconSource : pill.iconSource
            sourceSize.width: 128
            sourceSize.height: 128
            fillMode: Image.PreserveAspectFit
            smooth: true
            mipmap: true
            opacity: pill.flashMix
        }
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

    SequentialAnimation {
        id: sendPop
        NumberAnimation {
            target: glyph
            property: "scale"
            from: 0.55
            to: 1.28
            duration: 180
            easing.type: Easing.OutQuad
        }
        NumberAnimation {
            target: glyph
            property: "scale"
            from: 1.28
            to: 1.0
            duration: 240
            easing.type: Easing.OutBack
        }
    }

    onStateKeyChanged: {
        if (stateKey.length > 0 && visible && !Theme.reduceMotion && !pill.blink && !pill.sendHint)
            popAnim.restart();
    }

    onSendHintChanged: {
        if (sendHint) {
            popAnim.stop();
            iconSlot.scale = 1.0;
            if (visible && !Theme.reduceMotion)
                sendPop.restart();
            else
                glyph.scale = 1.0;
        } else {
            sendPop.stop();
            glyph.scale = 1.0;
        }
    }

    Timer {
        id: hoverSendTimer
        interval: 2000
        repeat: false
        onTriggered: {
            if (pill.dragging)
                pill.sendHint = true;
        }
    }

    DropArea {
        anchors.fill: parent
        onEntered: drag => {
            if (drag && drag.hasUrls) {
                pill.dragging = true;
                pill.sendHint = false;
                hoverSendTimer.restart();
            }
        }
        onExited: {
            pill.dragging = false;
            pill.sendHint = false;
            hoverSendTimer.stop();
        }
        onDropped: drop => {
            pill.dragging = false;
            pill.sendHint = false;
            hoverSendTimer.stop();
            if (drop && drop.hasUrls && drop.urls && drop.urls.length > 0)
                pill.urlsDropped(drop.urls);
        }
    }
}
