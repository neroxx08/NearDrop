import QtQuick
import Quickshell
import Quickshell.Wayland
import qs.Common
import qs.DCommon.Widgets

// Hyper Island style pill that appears at the top of the screen when a phone
// asks to send files to this PC. It pops in as a small capsule, expands to a
// dark island card with Allow once / Always trust / Block, and is surrounded
// by small drifting stars and sparkle bursts.
Item {
    id: root

    property bool active: false
    property var requests: []
    property bool starsEnabled: true
    property real starDensity: 1.0
    property real starSpeed: 1.0
    property color accentColor: "#6FD3FF"

    signal resolveRequest(string id, string decision)
    signal openNearDrop()

    readonly property var requestList: (requests && requests.length !== undefined) ? requests : []
    readonly property var currentRequest: requestList.length > 0 ? requestList[0] : null
    readonly property int requestCount: requestList.length
    readonly property bool hasRequest: active && requestCount > 0
    readonly property string requestId: currentRequest ? String(currentRequest.id || "") : ""
    readonly property string requestSig: {
        var parts = [];
        for (var i = 0; i < requestList.length; i++)
            parts.push(String(requestList[i].id || i));
        return parts.join("|");
    }
    readonly property string reqName: currentRequest ? String(currentRequest.name || "Unknown device") : ""
    readonly property int reqFiles: currentRequest ? Math.max(1, Number(currentRequest.files) || 1) : 0
    readonly property bool reqFromPc: currentRequest ? String(currentRequest.kind || "") === "pc" : false
    readonly property string reqDetail: {
        if (!currentRequest)
            return "";
        var parts = [];
        if (currentRequest.first_file)
            parts.push(String(currentRequest.first_file));
        if (Number(currentRequest.bytes) > 0)
            parts.push(fmtBytes(currentRequest.bytes));
        return parts.length > 0 ? parts.join(" · ") : "Open NearDrop for details";
    }

    property bool expanded: false
    property bool hovered: false
    property bool appeared: false
    property bool uiReady: false
    property string burstKey: ""
    readonly property bool motionOn: !(typeof Theme !== "undefined" && Theme && Theme.reduceMotion)

    readonly property real compactW: 214
    readonly property real compactH: 46
    readonly property real expandedW: 416
    readonly property real expandedH: 178

    function fmtBytes(value) {
        var n = Number(value) || 0;
        if (n < 1024)
            return Math.round(n) + " B";
        var units = ["KB", "MB", "GB", "TB"];
        var index = -1;
        do {
            n /= 1024;
            index++;
        } while (n >= 1024 && index < units.length - 1);
        return (n >= 100 ? n.toFixed(0) : n >= 10 ? n.toFixed(1) : n.toFixed(2)) + " " + units[index];
    }

    function answer(decision) {
        if (!root.currentRequest || !root.requestId)
            return;
        root.burstKey = "act-" + decision + "-" + Date.now();
        root.resolveRequest(root.requestId, decision);
    }

    function expandNow() {
        if (root.requestCount <= 0)
            return;
        root.expanded = true;
        collapseTimer.restart();
    }

    function collapseNow() {
        root.expanded = false;
        collapseTimer.stop();
    }

    function refresh() {
        if (!root.uiReady)
            return;
        if (!root.hasRequest) {
            root.expanded = false;
            root.appeared = false;
            expandTimer.stop();
            collapseTimer.stop();
            return;
        }
        if (!root.appeared) {
            root.appeared = true;
            appearAnim.restart();
        }
        if (!root.expanded)
            expandTimer.restart();
    }

    onHasRequestChanged: refresh()

    onRequestSigChanged: {
        if (!root.uiReady)
            return;
        if (!root.hasRequest) {
            refresh();
            return;
        }
        root.burstKey = "req-" + root.requestSig + "-" + Date.now();
        if (!root.appeared) {
            root.appeared = true;
            appearAnim.restart();
        }
        if (root.expanded) {
            collapseTimer.restart();
        } else {
            expandTimer.restart();
        }
    }

    Component.onCompleted: {
        root.uiReady = true;
        refresh();
    }


    Timer {
        id: expandTimer
        interval: 260
        repeat: false
        onTriggered: root.expandNow()
    }

    Timer {
        id: collapseTimer
        interval: 9000
        repeat: false
        onTriggered: {
            if (!root.hovered && root.expanded)
                root.expanded = false;
        }
    }

    NumberAnimation {
        id: appearAnim
        target: island
        property: "appear"
        from: 0.0
        to: 1.0
        duration: root.motionOn ? 460 : 0
        easing.type: Easing.OutBack
        easing.overshoot: 1.15
    }

    // ------------------------------------------------------------------
    // Island action button (round icon + caption, Hyper Island style)
    // ------------------------------------------------------------------

    component IslandAction: Item {
        id: act
        property string iconName: "check"
        property string label: ""
        property bool primary: false
        property bool danger: false
        signal clicked()

        width: 96
        height: 60

        Item {
            id: face
            anchors.horizontalCenter: parent.horizontalCenter
            y: 0
            width: 44
            height: 44
            scale: actMouse.pressed ? 0.9 : (actMouse.containsMouse ? 1.07 : 1.0)
            Behavior on scale {
                enabled: root.motionOn
                NumberAnimation {
                    duration: 150
                    easing.type: Easing.OutBack
                    easing.overshoot: 1.4
                }
            }

            Rectangle {
                id: primaryFace
                anchors.fill: parent
                radius: width / 2
                visible: act.primary
                gradient: Gradient {
                    GradientStop { position: 0.0; color: "#A6ECFF" }
                    GradientStop { position: 0.55; color: root.accentColor }
                    GradientStop { position: 1.0; color: "#4C93FF" }
                }
            }

            Rectangle {
                id: glassFace
                anchors.fill: parent
                radius: width / 2
                visible: !act.primary
                color: act.danger ? "#39161A" : "#1C1D24"
                border.width: 1
                border.color: act.danger ? "#66FF6B72" : "#33FFFFFF"
            }

            DIcon {
                anchors.centerIn: parent
                name: act.iconName
                size: 21
                color: act.primary ? "#05141C" : (act.danger ? "#FF8A8E" : "#F4F7FB")
                filled: act.primary || act.danger
            }
        }

        Text {
            anchors.horizontalCenter: parent.horizontalCenter
            y: 48
            text: act.label
            color: act.danger ? "#FFA3A7" : (act.primary ? "#FFFFFF" : "#D1FFFFFF")
            font.pixelSize: 11
            font.weight: act.primary ? Font.DemiBold : Font.Medium
            textFormat: Text.PlainText
        }

        MouseArea {
            id: actMouse
            anchors.fill: parent
            hoverEnabled: true
            cursorShape: Qt.PointingHandCursor
            onClicked: act.clicked()
        }
    }

    // ------------------------------------------------------------------
    // Overlay window at the top of the screen
    // ------------------------------------------------------------------

    PanelWindow {
        id: win

        visible: root.hasRequest
        color: "transparent"
        anchors.top: true
        anchors.left: true
        anchors.right: true
        margins.top: 6
        implicitHeight: 250
        exclusionMode: ExclusionMode.Ignore
        focusable: false
        WlrLayershell.namespace: "neardrop-hyper-island"
        WlrLayershell.layer: WlrLayer.Overlay
        WlrLayershell.keyboardFocus: WlrKeyboardFocus.None
        mask: Region {
            id: islandMask
            item: hitArea
        }

        Item {
            id: scene
            anchors.fill: parent

            // Drifting stars behind the island.
            NearDropSparkles {
                id: ambient
                anchors.horizontalCenter: parent.horizontalCenter
                y: 0
                width: Math.min(parent.width, 760)
                height: 240
                running: root.hasRequest && root.starsEnabled
                density: root.starDensity * 1.15
                speed: root.starSpeed
                maxAlpha: root.expanded ? 0.85 : 1.0
                starColor: "#FFF3CF"
                accentColor: root.accentColor
                coolColor: "#C7B9FF"
                burstKey: root.burstKey
                burstOriginX: 0.5
                burstOriginY: 0.28
                burstSize: root.expanded ? 1.15 : 0.85
            }

            // Input mask: only the visible island captures clicks.
            Item {
                id: hitArea
                x: island.x
                y: island.y
                width: island.width
                height: island.height
            }

            Item {
                id: island
                property real appear: 0

                x: Math.round((parent.width - width) / 2)
                y: 14
                width: root.expanded ? root.expandedW : root.compactW
                height: root.expanded ? root.expandedH : root.compactH
                opacity: appear
                scale: 0.76 + 0.24 * appear
                transformOrigin: Item.Top

                Behavior on width {
                    enabled: root.motionOn && island.appear > 0.99
                    NumberAnimation {
                        duration: root.expanded ? 430 : 280
                        easing.type: Easing.OutBack
                        easing.overshoot: 1.12
                    }
                }
                Behavior on height {
                    enabled: root.motionOn && island.appear > 0.99
                    NumberAnimation {
                        duration: root.expanded ? 450 : 280
                        easing.type: Easing.OutBack
                        easing.overshoot: 1.08
                    }
                }

                HoverHandler {
                    id: islandHover
                    onHoveredChanged: {
                        root.hovered = islandHover.hovered;
                        if (islandHover.hovered)
                            root.collapseTimer.stop();
                        else if (root.expanded)
                            collapseTimer.restart();
                    }
                }

                // Soft colored glow around the dark capsule.
                Rectangle {
                    anchors.fill: islandSurface
                    anchors.margins: -18
                    radius: islandSurface.radius + 18
                    color: root.accentColor
                    opacity: root.expanded ? 0.045 : 0.07
                }
                Rectangle {
                    anchors.fill: islandSurface
                    anchors.margins: -9
                    radius: islandSurface.radius + 9
                    color: root.accentColor
                    opacity: root.expanded ? 0.08 : 0.12
                }
                Rectangle {
                    anchors.fill: islandSurface
                    anchors.margins: -3
                    radius: islandSurface.radius + 3
                    color: root.accentColor
                    opacity: root.expanded ? 0.16 : 0.24
                }

                Rectangle {
                    id: islandSurface
                    anchors.fill: parent
                    radius: root.expanded ? 40 : height / 2
                    color: "#0A0A0D"
                    border.width: 1
                    border.color: "#2BFFFFFF"
                    gradient: Gradient {
                        GradientStop { position: 0.0; color: "#18181E" }
                        GradientStop { position: 0.5; color: "#0C0C10" }
                        GradientStop { position: 1.0; color: "#060608" }
                    }
                    Behavior on radius {
                        enabled: root.motionOn && island.appear > 0.99
                        NumberAnimation {
                            duration: 320
                            easing.type: Easing.OutCubic
                        }
                    }
                }

                // Subtle accent ring breathing while a request waits.
                Rectangle {
                    anchors.fill: islandSurface
                    radius: islandSurface.radius
                    color: "transparent"
                    border.width: 1
                    border.color: root.accentColor
                    opacity: 0.22
                    visible: root.hasRequest && !root.expanded
                    SequentialAnimation on opacity {
                        loops: Animation.Infinite
                        running: root.motionOn && root.hasRequest && !root.expanded
                        NumberAnimation {
                            from: 0.14
                            to: 0.55
                            duration: 900
                            easing.type: Easing.InOutSine
                        }
                        NumberAnimation {
                            from: 0.55
                            to: 0.14
                            duration: 900
                            easing.type: Easing.InOutSine
                        }
                    }
                }

                // Clicking the empty part of the capsule expands it.
                MouseArea {
                    anchors.fill: parent
                    z: 0
                    enabled: !root.expanded
                    cursorShape: Qt.PointingHandCursor
                    onClicked: root.expandNow()
                }

                // ------------------------------------------------------
                // Compact pill
                // ------------------------------------------------------
                Item {
                    id: compactContent
                    anchors.fill: parent
                    opacity: root.expanded ? 0 : 1
                    visible: opacity > 0.01
                    Behavior on opacity {
                        NumberAnimation {
                            duration: root.motionOn ? 180 : 0
                        }
                    }

                    Row {
                        anchors.centerIn: parent
                        spacing: 9

                        Rectangle {
                            id: compactIcon
                            width: 30
                            height: 30
                            radius: 15
                            anchors.verticalCenter: parent.verticalCenter
                            gradient: Gradient {
                                GradientStop { position: 0.0; color: "#A6ECFF" }
                                GradientStop { position: 0.6; color: root.accentColor }
                                GradientStop { position: 1.0; color: "#5B7CFF" }
                            }

                            DIcon {
                                anchors.centerIn: parent
                                name: "send"
                                size: 16
                                color: "#06131B"
                                filled: true
                            }
                        }

                        Text {
                            anchors.verticalCenter: parent.verticalCenter
                            text: "NearDrop"
                            color: "#FFFFFF"
                            font.pixelSize: 13
                            font.weight: Font.DemiBold
                            textFormat: Text.PlainText
                        }

                        Rectangle {
                            id: compactDot
                            anchors.verticalCenter: parent.verticalCenter
                            width: 7
                            height: 7
                            radius: 3.5
                            color: "#FFD36E"

                            SequentialAnimation on opacity {
                                loops: Animation.Infinite
                                running: root.motionOn && root.hasRequest
                                NumberAnimation {
                                    from: 1.0
                                    to: 0.3
                                    duration: 650
                                    easing.type: Easing.InOutSine
                                }
                                NumberAnimation {
                                    from: 0.3
                                    to: 1.0
                                    duration: 650
                                    easing.type: Easing.InOutSine
                                }
                            }
                        }

                        Text {
                            anchors.verticalCenter: parent.verticalCenter
                            text: root.requestCount > 1 ? root.requestCount + " requests" : "Request"
                            color: "#A8FFFFFF"
                            font.pixelSize: 12
                            textFormat: Text.PlainText
                        }
                    }
                }

                // ------------------------------------------------------
                // Expanded island
                // ------------------------------------------------------
                Item {
                    id: expandedContent
                    anchors.fill: parent
                    anchors.margins: 14
                    opacity: root.expanded ? 1 : 0
                    visible: opacity > 0.01
                    Behavior on opacity {
                        NumberAnimation {
                            duration: root.motionOn ? 230 : 0
                            easing.type: Easing.OutCubic
                        }
                    }

                    Column {
                        anchors.fill: parent
                        spacing: 9

                        // Header: app icon, title, subtitle, counter, collapse
                        Item {
                            width: parent.width
                            height: 44

                            Rectangle {
                                id: appIcon
                                x: 0
                                y: 0
                                width: 44
                                height: 44
                                radius: 15
                                gradient: Gradient {
                                    GradientStop { position: 0.0; color: "#A6ECFF" }
                                    GradientStop { position: 0.55; color: root.accentColor }
                                    GradientStop { position: 1.0; color: "#6B6CFF" }
                                }

                                DIcon {
                                    anchors.centerIn: parent
                                    name: root.reqFromPc ? "computer" : "phone_android"
                                    size: 22
                                    color: "#06131B"
                                    filled: true
                                }

                                MouseArea {
                                    anchors.fill: parent
                                    cursorShape: Qt.PointingHandCursor
                                    onClicked: {
                                        root.openNearDrop();
                                        collapseTimer.restart();
                                    }
                                }
                            }

                            Row {
                                id: headerControls
                                anchors.right: parent.right
                                anchors.top: parent.top
                                spacing: 6

                                Rectangle {
                                    visible: root.requestCount > 1
                                    height: 28
                                    width: Math.max(28, countLabel.implicitWidth + 14)
                                    radius: 14
                                    color: "#17FFFFFF"

                                    Text {
                                        id: countLabel
                                        anchors.centerIn: parent
                                        text: "1 / " + root.requestCount
                                        color: "#D1FFFFFF"
                                        font.pixelSize: 11
                                        font.weight: Font.Medium
                                        textFormat: Text.PlainText
                                    }
                                }

                                Rectangle {
                                    id: collapseButton
                                    width: 28
                                    height: 28
                                    radius: 14
                                    color: collapseMouse.containsMouse ? "#29FFFFFF" : "#14FFFFFF"

                                    DIcon {
                                        anchors.centerIn: parent
                                        name: "keyboard_arrow_up"
                                        size: 18
                                        color: "#C7FFFFFF"
                                    }

                                    MouseArea {
                                        id: collapseMouse
                                        anchors.fill: parent
                                        hoverEnabled: true
                                        cursorShape: Qt.PointingHandCursor
                                        onClicked: root.collapseNow()
                                    }
                                }
                            }

                            Column {
                                anchors.left: appIcon.right
                                anchors.leftMargin: 10
                                anchors.right: headerControls.left
                                anchors.rightMargin: 8
                                anchors.verticalCenter: parent.verticalCenter
                                spacing: 2

                                Text {
                                    width: parent.width
                                    text: root.requestCount > 1 ? "Transfer requests" : "Transfer request"
                                    color: "#FFFFFF"
                                    font.pixelSize: 15
                                    font.weight: Font.DemiBold
                                    elide: Text.ElideRight
                                    textFormat: Text.PlainText
                                }

                                Text {
                                    width: parent.width
                                    text: root.reqName + " wants to send " + root.reqFiles + (root.reqFiles === 1 ? " file" : " files")
                                    color: "#A3FFFFFF"
                                    font.pixelSize: 12
                                    elide: Text.ElideRight
                                    textFormat: Text.PlainText
                                }
                            }
                        }

                        // File chip
                        Rectangle {
                            width: parent.width
                            height: 30
                            radius: 15
                            color: detailMouse.containsMouse ? "#1AFFFFFF" : "#0FFFFFFF"
                            border.width: 1
                            border.color: "#12FFFFFF"

                            Item {
                                anchors.fill: parent
                                anchors.leftMargin: 11
                                anchors.rightMargin: 12

                                DIcon {
                                    id: detailIcon
                                    anchors.left: parent.left
                                    anchors.verticalCenter: parent.verticalCenter
                                    name: "description"
                                    size: 14
                                    color: "#8CFFFFFF"
                                }

                                Text {
                                    anchors.left: detailIcon.right
                                    anchors.leftMargin: 6
                                    anchors.right: parent.right
                                    anchors.verticalCenter: parent.verticalCenter
                                    text: root.reqDetail
                                    color: "#BDFFFFFF"
                                    font.pixelSize: 12
                                    elide: Text.ElideMiddle
                                    textFormat: Text.PlainText
                                }
                            }

                            MouseArea {
                                id: detailMouse
                                anchors.fill: parent
                                hoverEnabled: true
                                cursorShape: Qt.PointingHandCursor
                                onClicked: {
                                    root.openNearDrop();
                                    collapseTimer.restart();
                                }
                            }
                        }

                        // Actions: Allow once / Always trust / Block
                        Item {
                            width: parent.width
                            height: 60

                            Row {
                                anchors.horizontalCenter: parent.horizontalCenter
                                spacing: 34

                                IslandAction {
                                    iconName: "check"
                                    label: "Allow once"
                                    primary: true
                                    onClicked: root.answer("once")
                                }
                                IslandAction {
                                    iconName: "verified_user"
                                    label: "Always trust"
                                    onClicked: root.answer("trust")
                                }
                                IslandAction {
                                    iconName: "block"
                                    label: "Block"
                                    danger: true
                                    onClicked: root.answer("block")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
