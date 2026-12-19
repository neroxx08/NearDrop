import QtQuick
import Quickshell
import qs.Common
import qs.Services
import qs.Widgets
import qs.Modules.Plugins

/*
 * NearDrop bar widget for DankMaterialShell / Dux Shell (0.7.0).
 *
 * Bar pill: icon + NearDrop at rest, live percent ring while receiving,
 * green check when a batch finishes. Click opens the popout with:
 *   Receive  - animated ring, live speed/size, recent files
 *   Devices  - pairing code, rename PC, paired phones
 *   Settings - service info, clipboard status, open the full PC app
 *
 * Talks to the local nearDropd service with XMLHttpRequest (no curl process
 * spawned per refresh) and polls gently: 320 ms while a transfer is live,
 * 1500 ms otherwise.
 */
PluginComponent {
    id: root

    property var popoutService: null

    readonly property string portText: (pluginData && pluginData.port) ? String(pluginData.port) : "8787"
    readonly property string baseUrl: "http://127.0.0.1:" + root.portText
    readonly property bool calm: Theme.reduceMotion === true
    readonly property color accent: Theme.primary
    readonly property color ink: Theme.surfaceText
    readonly property color muted: Theme.surfaceVariantText !== undefined ? Theme.surfaceVariantText : Qt.rgba(0.65, 0.69, 0.76, 1)
    readonly property color card: Theme.surfaceContainerHigh !== undefined ? Theme.surfaceContainerHigh : Theme.surfaceContainer
    readonly property color cardInner: Theme.surfaceContainer !== undefined ? Theme.surfaceContainer : Theme.surfaceContainerHigh
    readonly property color danger: "#ff8f87"

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------
    property bool online: false
    property bool pollBusy: false
    property var info: ({})
    property var transfer: ({})
    property var lastDone: ({})
    property string lastDoneKey: ""
    property bool showDone: false
    property int activeTab: 0
    property real shownPercent: 0
    property bool smoothPercent: true
    property int postSeq: 0
    property bool copied: false
    property bool actionOk: false
    property string actionMsg: ""
    property bool editingName: false
    property bool nameErr: false
    property string nameMsg: ""
    property string nameDraft: ""
    property int doneTick: 0
    property real donePulse: 0
    property real doneFlashOpacity: 0
    property real liveGlow: 0

    readonly property bool receiving: root.online && root.transfer.active === true
    readonly property string pcName: (root.info && root.info.name) ? root.info.name : "This PC"
    readonly property string pairCode: (root.info && root.info.code) ? root.info.code : "------"
    readonly property var devices: (root.info && root.info.devices) ? root.info.devices : []
    readonly property var recent: (root.info && root.info.recent) ? root.info.recent : []
    readonly property string receiveDir: (root.info && root.info.receive_dir) ? root.info.receive_dir : ""
    readonly property string versionText: (root.info && root.info.version) ? root.info.version : "0.7.0"
    readonly property string addressText: {
        const list = (root.info && root.info.addresses) ? root.info.addresses : [];
        return list.length > 0 ? list.join(", ") : "no Wi-Fi address";
    }
    readonly property real livePercent: {
        if (!root.receiving) return 0;
        const t = root.transfer || ({});
        let v = 0;
        if (typeof t.overall_percent === "number" && isFinite(t.overall_percent)) v = t.overall_percent;
        else if (t.size > 0 && typeof t.percent === "number" && isFinite(t.percent)) v = t.percent;
        return Math.max(0, Math.min(100, v));
    }
    readonly property bool hasDone: !!(root.lastDone && (root.lastDone.seq || root.lastDone.at))
    readonly property string pillDoneText: {
        const n = root.lastDone.count || 1;
        return n === 1 ? "Received" : (n + " received");
    }
    readonly property string doneTitle: {
        const n = root.lastDone.count || 1;
        return n === 1 ? "File received" : (n + " files received");
    }
    readonly property string doneSubtitle: {
        if (!root.hasDone) return "";
        const parts = [];
        if (root.lastDone.from) parts.push("From " + root.lastDone.from);
        if (root.lastDone.bytes > 0) parts.push(root.formatSize(root.lastDone.bytes));
        if (root.lastDone.duration > 0) parts.push(root.formatDuration(root.lastDone.duration));
        return parts.join(" · ");
    }

    Behavior on shownPercent {
        enabled: root.smoothPercent && !root.calm
        NumberAnimation { duration: 240; easing.type: Easing.OutCubic }
    }

    // ------------------------------------------------------------------
    // Formatting
    // ------------------------------------------------------------------
    function rgba(color, alpha) {
        const a = (alpha === undefined) ? ((color && color.a !== undefined) ? color.a : 1) : alpha;
        const r = Math.round(Math.max(0, Math.min(1, color.r)) * 255);
        const g = Math.round(Math.max(0, Math.min(1, color.g)) * 255);
        const b = Math.round(Math.max(0, Math.min(1, color.b)) * 255);
        return "rgba(" + r + "," + g + "," + b + "," + Math.max(0, Math.min(1, a)).toFixed(3) + ")";
    }
    function formatSize(bytes) {
        const b = Number(bytes || 0);
        if (!isFinite(b) || b <= 0) return "0 B";
        if (b >= 1073741824) return (b / 1073741824).toFixed(2) + " GB";
        if (b >= 1048576) return (b / 1048576).toFixed(1) + " MB";
        if (b >= 1024) return Math.round(b / 1024) + " KB";
        return Math.round(b) + " B";
    }
    function formatSpeed(bps) {
        const b = Number(bps || 0);
        if (!isFinite(b) || b <= 0) return "";
        return formatSize(b) + "/s";
    }
    function formatDuration(sec) {
        const s = Number(sec || 0);
        if (!isFinite(s) || s <= 0) return "";
        if (s < 60) return s.toFixed(1) + " s";
        const m = Math.floor(s / 60);
        return m + " min " + Math.round(s - m * 60) + " s";
    }
    function formatTime(sec) {
        if (!sec) return "";
        const d = new Date(sec * 1000);
        const now = new Date();
        const sameDay = d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth() && d.getDate() === now.getDate();
        return sameDay ? Qt.formatTime(d, "HH:mm") : Qt.formatDateTime(d, "dd/MM HH:mm");
    }
    function shortAddress(text) {
        const s = String(text || "");
        return s.length > 34 ? "…" + s.slice(-33) : s;
    }

    // ------------------------------------------------------------------
    // Network (local service, loopback only)
    // ------------------------------------------------------------------
    function request(method, path, body, cb) {
        const xhr = new XMLHttpRequest();
        let finished = false;
        function finish(data, code) {
            if (finished) return;
            finished = true;
            if (cb) cb(data, code);
        }
        xhr.open(method, root.baseUrl + path, true);
        xhr.timeout = 1600;
        if (body !== null) xhr.setRequestHeader("Content-Type", "application/json");
        xhr.onreadystatechange = function() {
            if (xhr.readyState !== XMLHttpRequest.DONE) return;
            let data = null;
            try { data = JSON.parse(xhr.responseText); } catch (e) { data = null; }
            finish(data, xhr.status);
        };
        xhr.ontimeout = function() { finish(null, 0); };
        xhr.onerror = function() { finish(null, 0); };
        try {
            xhr.send(body !== null ? JSON.stringify(body) : null);
        } catch (e) {
            finish(null, 0);
        }
    }

    function applyStatus(data) {
        root.info = data;
        root.online = true;
        root.transfer = data.transfer || ({});
        const done = data.last_done;
        if (done && (done.seq || done.at)) {
            const key = (done.seq || 0) + ":" + (done.at || 0);
            if (root.lastDoneKey === "") {
                root.lastDoneKey = key;
                root.lastDone = done;
                if (done.at && (Date.now() / 1000 - done.at) < 6) {
                    root.showDone = true;
                    doneHideTimer.restart();
                }
            } else if (key !== root.lastDoneKey) {
                root.lastDoneKey = key;
                root.lastDone = done;
                root.showDone = true;
                root.doneTick = root.doneTick + 1;
                doneHideTimer.restart();
                if (!root.calm) doneAnim.restart();
            }
        }
        if (root.receiving) {
            root.shownPercent = root.livePercent;
        }
    }

    function refresh() {
        if (root.pollBusy) return;
        root.pollBusy = true;
        root.request("GET", "/v1/admin/status", null, function(data, code) {
            root.pollBusy = false;
            if (code === 200 && data && data.ok) {
                root.applyStatus(data);
            } else {
                root.online = false;
            }
        });
    }

    function post(path, payload, cb) {
        root.postSeq = root.postSeq + 1;
        root.request("POST", path, payload || ({}), function(data, code) {
            root.refresh();
            if (cb) cb(data, code);
        });
    }

    function flashAction(message, ok) {
        root.actionMsg = message;
        root.actionOk = ok !== false;
        actionMsgTimer.restart();
    }

    function copyText(text) {
        Quickshell.execDetached(["dms", "cl", "copy", text]);
    }
    function copyCode() {
        root.copyText(root.pairCode);
        root.copied = true;
        copiedTimer.restart();
    }
    function newCode() {
        root.post("/v1/admin/code", {}, function(data, code) {
            if (code === 200 && data && data.code) {
                root.flashAction("New code ready.", true);
            }
        });
    }
    function saveName() {
        const name = (root.nameDraft || "").trim();
        if (!name) {
            root.nameErr = true;
            root.nameMsg = "Name cannot be empty.";
            return;
        }
        if (name === root.pcName) {
            root.editingName = false;
            root.nameMsg = "";
            return;
        }
        root.post("/v1/admin/name", { "name": name }, function(data, code) {
            if (code === 200 && data && data.ok) {
                root.editingName = false;
                root.nameErr = false;
                root.nameMsg = "";
                root.flashAction("PC renamed.", true);
            } else {
                root.nameErr = true;
                root.nameMsg = "Could not rename this PC.";
            }
        });
    }
    function unpair(device) {
        root.post("/v1/admin/unpair", { "id": device.id }, function(data, code) {
            if (code === 200 && data && data.ok) {
                root.flashAction("Removed " + (device.name || "phone") + ".", true);
            }
        });
    }
    function openFolder() {
        if (root.receiveDir) Quickshell.execDetached(["xdg-open", root.receiveDir]);
    }
    function openPath(path) {
        if (path) Quickshell.execDetached(["xdg-open", path]);
    }
    function testNotify() {
        root.post("/v1/admin/test-notify", {}, function(data, code) {
            if (code === 200 && data && data.ok) {
                root.flashAction(data.notifier === "none" ? "No notification tool found." : "Test notification sent.", data.notifier !== "none");
            }
        });
    }
    function openPcApp() {
        Quickshell.execDetached(["xdg-open", root.baseUrl + "/ui"]);
    }

    onReceivingChanged: {
        if (root.receiving) {
            root.showDone = false;
            root.smoothPercent = false;
            root.shownPercent = root.livePercent;
            Qt.callLater(function() { root.smoothPercent = true; });
        }
    }

    Timer {
        id: pollTimer
        interval: root.receiving ? 320 : 1500
        repeat: true
        running: true
        triggeredOnStart: true
        onTriggered: root.refresh()
    }
    Timer {
        id: doneHideTimer
        interval: 4500
        onTriggered: root.showDone = false
    }
    Timer {
        id: copiedTimer
        interval: 1500
        onTriggered: root.copied = false
    }
    Timer {
        id: actionMsgTimer
        interval: 2800
        onTriggered: root.actionMsg = ""
    }

    SequentialAnimation {
        id: doneAnim
        ParallelAnimation {
            NumberAnimation { target: root; property: "donePulse"; from: 0; to: 1; duration: 760; easing.type: Easing.OutCubic }
            NumberAnimation { target: root; property: "doneFlashOpacity"; from: 0.35; to: 0; duration: 800; easing.type: Easing.OutCubic }
        }
    }
    SequentialAnimation {
        loops: Animation.Infinite
        running: root.receiving && !root.calm
        NumberAnimation { target: root; property: "liveGlow"; from: 0; to: 1; duration: 720; easing.type: Easing.InOutSine }
        NumberAnimation { target: root; property: "liveGlow"; from: 1; to: 0; duration: 720; easing.type: Easing.InOutSine }
    }

    // ------------------------------------------------------------------
    // Reusable buttons
    // ------------------------------------------------------------------
    component PillButton: Rectangle {
        id: btn
        property string label: ""
        property bool primary: false
        property bool compact: false
        default property alias content: btnRow.data
        signal clicked()
        implicitHeight: compact ? 32 : 38
        implicitWidth: btnRow.implicitWidth + (compact ? 22 : 30)
        radius: height / 2
        color: btn.primary ? root.accent : root.rgba(root.ink, mouse.containsMouse ? 0.12 : 0.06)
        border.width: 1
        border.color: btn.primary ? root.rgba(root.ink, 0.22) : root.rgba(root.ink, 0.12)
        scale: mouse.pressed ? 0.97 : 1.0
        Behavior on scale { NumberAnimation { duration: 100 } }
        Row {
            id: btnRow
            anchors.centerIn: parent
            spacing: 6
        }
        MouseArea {
            id: mouse
            anchors.fill: parent
            hoverEnabled: true
            cursorShape: Qt.PointingHandCursor
            onClicked: btn.clicked()
        }
    }

    component InfoRow: Row {
        property string k: ""
        property string v: ""
        width: parent ? parent.width : 0
        spacing: 8
        StyledText {
            text: k
            width: 112
            color: root.muted
            font.pixelSize: Theme.fontSizeSmall
            elide: Text.ElideRight
        }
        StyledText {
            text: v
            width: parent.width - 120
            color: root.ink
            font.pixelSize: Theme.fontSizeSmall
            wrapMode: Text.WrapAnywhere
        }
    }

    // ------------------------------------------------------------------
    // Bar pills
    // ------------------------------------------------------------------
    horizontalBarPill: Component {
        Item {
            id: hRoot
            readonly property real th: (parent && parent.widgetThickness !== undefined) ? parent.widgetThickness : 30
            width: hCapsule.width
            height: th

            Rectangle {
                id: hCapsule
                width: hRow.implicitWidth + 18
                height: hRoot.th
                radius: height / 2
                clip: true
                color: root.card
                border.width: 1
                border.color: root.receiving
                    ? root.rgba(root.accent, 0.55)
                    : (root.showDone ? root.rgba("#3ddc84", 0.5) : root.rgba(root.ink, 0.12))
                Behavior on width { NumberAnimation { duration: 180; easing.type: Easing.OutCubic } }
                Behavior on border.color { ColorAnimation { duration: 220 } }

                Rectangle {
                    anchors.left: parent.left
                    anchors.top: parent.top
                    anchors.bottom: parent.bottom
                    width: Math.min(parent.width * 0.6, 88)
                    gradient: Gradient {
                        orientation: Gradient.Horizontal
                        GradientStop { position: 0.0; color: root.rgba(root.accent, root.receiving ? 0.28 : (root.showDone ? 0.16 : 0.10)) }
                        GradientStop { position: 1.0; color: root.rgba(root.accent, 0.0) }
                    }
                }
                Rectangle {
                    anchors.fill: parent
                    radius: parent.radius
                    color: "#3ddc84"
                    opacity: root.doneFlashOpacity * 0.45
                }
                Row {
                    id: hRow
                    anchors.centerIn: parent
                    spacing: 7
                    Item {
                        width: 20
                        height: 20
                        anchors.verticalCenter: parent.verticalCenter
                        Canvas {
                            id: hRing
                            anchors.fill: parent
                            property real value: root.receiving ? root.shownPercent : (root.showDone ? 100 : 0)
                            property bool doneState: root.showDone && !root.receiving
                            property bool liveState: root.receiving
                            property color accentColor: root.accent
                            property color inkColor: root.ink
                            onValueChanged: requestPaint()
                            onDoneStateChanged: requestPaint()
                            onLiveStateChanged: requestPaint()
                            onAccentColorChanged: requestPaint()
                            onInkColorChanged: requestPaint()
                            onWidthChanged: requestPaint()
                            onHeightChanged: requestPaint()
                            onPaint: {
                                const ctx = getContext("2d");
                                ctx.clearRect(0, 0, width, height);
                                const cx = width / 2, cy = height / 2;
                                const r = Math.min(width, height) / 2 - 2.4;
                                if (r <= 0) return;
                                ctx.lineCap = "round";
                                ctx.lineWidth = 2;
                                ctx.strokeStyle = root.rgba(root.ink, 0.15);
                                ctx.beginPath();
                                ctx.arc(cx, cy, r, 0, Math.PI * 2);
                                ctx.stroke();
                                const f = liveState ? Math.max(0, Math.min(1, value / 100)) : (doneState ? 1 : 0);
                                if (f > 0.004) {
                                    ctx.lineWidth = 2.6;
                                    ctx.strokeStyle = doneState ? "#3ddc84" : root.rgba(accentColor, 1);
                                    ctx.beginPath();
                                    ctx.arc(cx, cy, r, -Math.PI / 2, -Math.PI / 2 + f * Math.PI * 2);
                                    ctx.stroke();
                                }
                            }
                        }
                        DankIcon {
                            anchors.centerIn: parent
                            name: root.receiving ? "arrow_downward" : (root.showDone ? "check" : "send")
                            size: 12
                            color: root.receiving ? root.accent : (root.showDone ? "#3ddc84" : root.ink)
                        }
                    }
                    StyledText {
                        anchors.verticalCenter: parent.verticalCenter
                        visible: root.receiving
                        text: root.receiving ? (Math.round(root.shownPercent) + "%") : ""
                        color: root.ink
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Bold
                    }
                    StyledText {
                        anchors.verticalCenter: parent.verticalCenter
                        visible: !root.receiving && root.showDone
                        text: root.pillDoneText
                        color: root.ink
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Bold
                    }
                    StyledText {
                        anchors.verticalCenter: parent.verticalCenter
                        visible: !root.receiving && !root.showDone
                        text: root.online ? "NearDrop" : "NearDrop off"
                        color: root.online ? root.ink : root.muted
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                    }
                }
            }
        }
    }

    verticalBarPill: Component {
        Item {
            id: vRoot
            readonly property real th: (parent && parent.widgetThickness !== undefined) ? parent.widgetThickness : 34
            width: th
            height: vCapsule.height

            Rectangle {
                id: vCapsule
                width: vRoot.th
                height: vCol.implicitHeight + 12
                radius: width / 2
                clip: true
                color: root.card
                border.width: 1
                border.color: root.receiving
                    ? root.rgba(root.accent, 0.55)
                    : (root.showDone ? root.rgba("#3ddc84", 0.5) : root.rgba(root.ink, 0.12))
                Behavior on height { NumberAnimation { duration: 180; easing.type: Easing.OutCubic } }

                Column {
                    id: vCol
                    anchors.centerIn: parent
                    spacing: 2
                    Item {
                        width: 20
                        height: 20
                        anchors.horizontalCenter: parent.horizontalCenter
                        Canvas {
                            anchors.fill: parent
                            property real value: root.receiving ? root.shownPercent : (root.showDone ? 100 : 0)
                            property bool doneState: root.showDone && !root.receiving
                            property bool liveState: root.receiving
                            property color accentColor: root.accent
                            property color inkColor: root.ink
                            onValueChanged: requestPaint()
                            onDoneStateChanged: requestPaint()
                            onLiveStateChanged: requestPaint()
                            onAccentColorChanged: requestPaint()
                            onInkColorChanged: requestPaint()
                            onWidthChanged: requestPaint()
                            onHeightChanged: requestPaint()
                            onPaint: {
                                const ctx = getContext("2d");
                                ctx.clearRect(0, 0, width, height);
                                const cx = width / 2, cy = height / 2;
                                const r = Math.min(width, height) / 2 - 2;
                                if (r <= 0) return;
                                ctx.lineCap = "round";
                                ctx.lineWidth = 2;
                                ctx.strokeStyle = root.rgba(root.ink, 0.15);
                                ctx.beginPath();
                                ctx.arc(cx, cy, r, 0, Math.PI * 2);
                                ctx.stroke();
                                const f = liveState ? Math.max(0, Math.min(1, value / 100)) : (doneState ? 1 : 0);
                                if (f > 0.004) {
                                    ctx.lineWidth = 2.2;
                                    ctx.strokeStyle = doneState ? "#3ddc84" : root.rgba(accentColor, 1);
                                    ctx.beginPath();
                                    ctx.arc(cx, cy, r, -Math.PI / 2, -Math.PI / 2 + f * Math.PI * 2);
                                    ctx.stroke();
                                }
                            }
                        }
                        DankIcon {
                            anchors.centerIn: parent
                            name: root.receiving ? "arrow_downward" : (root.showDone ? "check" : "send")
                            size: 11
                            color: root.receiving ? root.accent : (root.showDone ? "#3ddc84" : root.ink)
                        }
                    }
                    StyledText {
                        anchors.horizontalCenter: parent.horizontalCenter
                        text: root.receiving ? (Math.round(root.shownPercent) + "%") : ""
                        visible: root.receiving
                        rotation: 90
                        color: root.ink
                        font.pixelSize: 9
                        font.weight: Font.Bold
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Popout
    // ------------------------------------------------------------------
    popoutWidth: 430
    popoutHeight: 690

    popoutContent: Component {
        PopoutComponent {
            id: pop
            headerText: "NearDrop"
            detailsText: !root.online
                ? "Service offline"
                : (root.pcName + " · " + root.addressText)

            Item {
                id: ui
                width: parent.width
                height: Math.max(480, root.popoutHeight - pop.headerHeight - pop.detailsHeight - 46)

                // ---------------- Offline ----------------
                Rectangle {
                    visible: !root.online
                    anchors.left: parent.left
                    anchors.right: parent.right
                    anchors.top: parent.top
                    height: offlineCol.implicitHeight + 40
                    radius: 20
                    color: root.card
                    border.width: 1
                    border.color: root.rgba(root.ink, 0.08)

                    Column {
                        id: offlineCol
                        anchors.left: parent.left
                        anchors.right: parent.right
                        anchors.verticalCenter: parent.verticalCenter
                        anchors.leftMargin: 18
                        anchors.rightMargin: 18
                        spacing: 8
                        DankIcon { name: "cloud_off"; size: 26; color: root.muted; anchors.horizontalCenter: parent.horizontalCenter }
                        StyledText {
                            text: "NearDrop is not running"
                            color: root.ink
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Bold
                            anchors.horizontalCenter: parent.horizontalCenter
                        }
                        StyledText {
                            width: parent.width
                            text: "Start the local service on this PC, then reopen the widget:"
                            color: root.muted
                            font.pixelSize: Theme.fontSizeSmall
                            wrapMode: Text.WordWrap
                            horizontalAlignment: Text.AlignHCenter
                        }
                        Rectangle {
                            width: parent.width
                            height: 36
                            radius: 10
                            color: root.rgba(root.accent, 0.10)
                            border.width: 1
                            border.color: root.rgba(root.accent, 0.25)
                            StyledText {
                                anchors.centerIn: parent
                                text: "systemctl --user start neardropd"
                                color: root.accent
                                font.pixelSize: Theme.fontSizeSmall
                                font.family: "monospace"
                            }
                        }
                    }
                }

                // ---------------- Online ----------------
                Item {
                    visible: root.online
                    anchors.fill: parent

                    // Segmented tabs
                    Rectangle {
                        id: tabBar
                        width: parent.width
                        height: 38
                        radius: 19
                        color: root.rgba(root.ink, 0.055)
                        border.width: 1
                        border.color: root.rgba(root.ink, 0.07)
                        Rectangle {
                            id: tabKnob
                            y: 3
                            height: tabBar.height - 6
                            width: tabBar.width / 3 - 6
                            radius: height / 2
                            x: 3 + root.activeTab * (tabBar.width / 3)
                            color: root.rgba(root.accent, 0.22)
                            border.width: 1
                            border.color: root.rgba(root.accent, 0.4)
                            Behavior on x { NumberAnimation { duration: 240; easing.type: Easing.OutCubic } }
                        }
                        Row {
                            anchors.fill: parent
                            Repeater {
                                model: ["Receive", "Devices", "Settings"]
                                Item {
                                    width: tabBar.width / 3
                                    height: tabBar.height
                                    StyledText {
                                        anchors.centerIn: parent
                                        text: modelData
                                        color: root.activeTab === index ? root.accent : root.muted
                                        font.pixelSize: Theme.fontSizeSmall
                                        font.weight: root.activeTab === index ? Font.Bold : Font.Medium
                                        Behavior on color { ColorAnimation { duration: 160 } }
                                    }
                                    MouseArea {
                                        anchors.fill: parent
                                        cursorShape: Qt.PointingHandCursor
                                        onClicked: root.activeTab = index
                                    }
                                }
                            }
                        }
                    }

                    Item {
                        id: pages
                        y: tabBar.y + tabBar.height + 12
                        width: parent.width
                        height: parent.height - y

                        // ================= RECEIVE =================
                        Flickable {
                            id: receivePage
                            anchors.fill: parent
                            visible: root.activeTab === 0
                            contentWidth: width
                            contentHeight: receiveCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds

                            Column {
                                id: receiveCol
                                width: receivePage.width
                                spacing: 12

                                Rectangle {
                                    id: heroCard
                                    width: parent.width
                                    height: 302
                                    radius: 22
                                    color: root.card
                                    border.width: 1
                                    border.color: root.receiving
                                        ? root.rgba(root.accent, 0.40)
                                        : (root.showDone ? root.rgba("#3ddc84", 0.30) : root.rgba(root.ink, 0.09))
                                    clip: true
                                    Behavior on border.color { ColorAnimation { duration: 240 } }

                                    Rectangle {
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.top: parent.top
                                        height: 130
                                        gradient: Gradient {
                                            GradientStop { position: 0.0; color: root.rgba(root.accent, root.receiving ? 0.20 : 0.09) }
                                            GradientStop { position: 1.0; color: root.rgba(root.accent, 0.0) }
                                        }
                                    }
                                    Rectangle {
                                        anchors.fill: parent
                                        radius: parent.radius
                                        color: "#3ddc84"
                                        opacity: root.doneFlashOpacity
                                    }

                                    Column {
                                        anchors.horizontalCenter: parent.horizontalCenter
                                        anchors.top: parent.top
                                        anchors.topMargin: 16
                                        spacing: 4

                                        Item {
                                            width: 176
                                            height: 176
                                            anchors.horizontalCenter: parent.horizontalCenter

                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 164
                                                height: 164
                                                radius: 82
                                                color: "transparent"
                                                border.width: 1.5
                                                border.color: root.rgba(root.accent, 0.35)
                                                visible: root.receiving
                                                opacity: 0.25 + 0.6 * root.liveGlow
                                            }
                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 150
                                                height: 150
                                                radius: 75
                                                color: "transparent"
                                                border.width: 2
                                                border.color: "#3ddc84"
                                                opacity: root.showDone && !root.receiving ? Math.max(0, 0.8 * (1 - root.donePulse)) : 0
                                                scale: 0.8 + 0.5 * root.donePulse
                                                visible: opacity > 0.01
                                            }
                                            Canvas {
                                                id: heroRing
                                                anchors.centerIn: parent
                                                width: 164
                                                height: 164
                                                property real value: root.receiving ? root.shownPercent : (root.showDone ? 100 : 0)
                                                property bool doneState: root.showDone && !root.receiving
                                                property bool liveState: root.receiving
                                                property color accentColor: root.accent
                                                property color inkColor: root.ink
                                                onValueChanged: requestPaint()
                                                onDoneStateChanged: requestPaint()
                                                onLiveStateChanged: requestPaint()
                                                onAccentColorChanged: requestPaint()
                                                onInkColorChanged: requestPaint()
                                                onWidthChanged: requestPaint()
                                                onHeightChanged: requestPaint()
                                                onPaint: {
                                                    const ctx = getContext("2d");
                                                    ctx.clearRect(0, 0, width, height);
                                                    const cx = width / 2, cy = height / 2;
                                                    const r = Math.min(width, height) / 2 - 12;
                                                    if (r <= 0) return;
                                                    // Soft inner glow
                                                    const glow = ctx.createRadialGradient(cx, cy, r * 0.1, cx, cy, r - 4);
                                                    glow.addColorStop(0, root.rgba(doneState ? "#3ddc84" : accentColor, liveState || doneState ? 0.13 : 0.05));
                                                    glow.addColorStop(1, root.rgba(accentColor, 0));
                                                    ctx.fillStyle = glow;
                                                    ctx.beginPath();
                                                    ctx.arc(cx, cy, r - 4, 0, Math.PI * 2);
                                                    ctx.fill();
                                                    // Tick ring
                                                    ctx.fillStyle = root.rgba(root.ink, 0.18);
                                                    for (let i = 0; i < 44; i++) {
                                                        const a = (i / 44) * Math.PI * 2;
                                                        const tx = cx + Math.cos(a) * (r + 5);
                                                        const ty = cy + Math.sin(a) * (r + 5);
                                                        ctx.beginPath();
                                                        ctx.arc(tx, ty, i % 4 === 0 ? 1.3 : 0.8, 0, Math.PI * 2);
                                                        ctx.fill();
                                                    }
                                                    // Track
                                                    ctx.lineCap = "round";
                                                    ctx.lineWidth = 5;
                                                    ctx.strokeStyle = root.rgba(root.ink, 0.10);
                                                    ctx.beginPath();
                                                    ctx.arc(cx, cy, r, 0, Math.PI * 2);
                                                    ctx.stroke();
                                                    // Progress arc
                                                    const f = doneState ? 1 : (liveState ? Math.max(0, Math.min(1, value / 100)) : 0);
                                                    if (f > 0.004) {
                                                        const start = -Math.PI / 2;
                                                        const end = start + f * Math.PI * 2;
                                                        ctx.lineWidth = 11;
                                                        ctx.strokeStyle = root.rgba(doneState ? "#3ddc84" : accentColor, 0.18);
                                                        ctx.beginPath();
                                                        ctx.arc(cx, cy, r, start, end);
                                                        ctx.stroke();
                                                        ctx.lineWidth = 5;
                                                        ctx.strokeStyle = doneState ? "#3ddc84" : root.rgba(accentColor, 1);
                                                        ctx.beginPath();
                                                        ctx.arc(cx, cy, r, start, end);
                                                        ctx.stroke();
                                                        if (!doneState) {
                                                            ctx.fillStyle = root.rgba(root.ink, 0.95);
                                                            ctx.beginPath();
                                                            ctx.arc(cx + Math.cos(end) * r, cy + Math.sin(end) * r, 3.2, 0, Math.PI * 2);
                                                            ctx.fill();
                                                        }
                                                    }
                                                }
                                            }
                                            Column {
                                                anchors.centerIn: parent
                                                spacing: 0
                                                DankIcon {
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    name: root.receiving ? "arrow_downward" : (root.showDone ? "check" : "wifi")
                                                    size: 30
                                                    color: root.receiving ? root.accent : (root.showDone ? "#3ddc84" : root.muted)
                                                }
                                                StyledText {
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    text: root.receiving ? (Math.round(root.shownPercent) + "%") : (root.showDone ? String(root.lastDone.count || 1) : "Ready")
                                                    color: root.ink
                                                    font.pixelSize: root.receiving || root.showDone ? 30 : 19
                                                    font.weight: Font.Bold
                                                }
                                                StyledText {
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    text: root.receiving
                                                        ? (root.transfer.total > 1 ? ((root.transfer.index || 1) + " of " + root.transfer.total) : "Receiving")
                                                        : (root.showDone ? ((root.lastDone.count || 1) === 1 ? "file" : "files") : "Waiting for phone")
                                                    color: root.muted
                                                    font.pixelSize: Theme.fontSizeSmall
                                                }
                                            }
                                        }

                                        StyledText {
                                            width: 300
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.receiving
                                                ? ("Receiving from " + (root.transfer.from || "Phone"))
                                                : (root.showDone ? root.doneTitle : "Ready for your phone")
                                            color: root.ink
                                            font.pixelSize: Theme.fontSizeLarge
                                            font.weight: Font.Bold
                                            elide: Text.ElideRight
                                        }
                                        StyledText {
                                            width: 320
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.receiving
                                                ? (root.transfer.file || "Incoming file…")
                                                : (root.showDone ? root.doneSubtitle : "Swipe up in the NearDrop Android app to send here.")
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                            elide: Text.ElideRight
                                        }
                                        Row {
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            spacing: 6
                                            visible: root.receiving || root.showDone
                                            Rectangle {
                                                visible: root.receiving && root.formatSpeed(root.transfer.speed) !== ""
                                                height: 24
                                                width: speedLabel.implicitWidth + 16
                                                radius: 12
                                                color: root.rgba(root.accent, 0.12)
                                                StyledText { id: speedLabel; anchors.centerIn: parent; text: root.formatSpeed(root.transfer.speed); color: root.accent; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                            }
                                            Rectangle {
                                                visible: root.receiving
                                                height: 24
                                                width: sizeLabel.implicitWidth + 16
                                                radius: 12
                                                color: root.rgba(root.ink, 0.06)
                                                StyledText {
                                                    id: sizeLabel
                                                    anchors.centerIn: parent
                                                    text: root.transfer.size > 0
                                                        ? (root.formatSize(root.transfer.received) + " / " + root.formatSize(root.transfer.size))
                                                        : root.formatSize(root.transfer.received)
                                                    color: root.ink
                                                    font.pixelSize: Theme.fontSizeSmall
                                                }
                                            }
                                        }
                                    }
                                }

                                Row {
                                    width: parent.width
                                    spacing: 8
                                    PillButton {
                                        width: (parent.width - 8) / 2
                                        label: "Show in folder"
                                        onClicked: root.openFolder()
                                        Row {
                                            spacing: 6
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "folder_open"; size: 16; color: root.ink }
                                            StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Show in folder"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                        }
                                    }
                                    PillButton {
                                        width: (parent.width - 8) / 2
                                        label: "Open PC app"
                                        primary: true
                                        onClicked: root.openPcApp()
                                        Row {
                                            spacing: 6
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "open_in_new"; size: 16; color: "#08121a" }
                                            StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Open PC app"; color: "#08121a"; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
                                        }
                                    }
                                }

                                // Recent files
                                Item {
                                    width: parent.width
                                    height: 26
                                    StyledText {
                                        anchors.left: parent.left
                                        anchors.verticalCenter: parent.verticalCenter
                                        text: "RECENT FILES"
                                        color: root.accent
                                        font.pixelSize: 10
                                        font.weight: Font.Bold
                                        font.letterSpacing: 1.2
                                    }
                                    StyledText {
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        text: root.recent.length > 0 ? (root.recent.length + " files") : ""
                                        color: root.muted
                                        font.pixelSize: Theme.fontSizeSmall
                                    }
                                }

                                Rectangle {
                                    visible: root.recent.length === 0
                                    width: parent.width
                                    height: 74
                                    radius: 16
                                    color: root.rgba(root.ink, 0.035)
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.07)
                                    StyledText {
                                        anchors.centerIn: parent
                                        width: parent.width - 32
                                        horizontalAlignment: Text.AlignHCenter
                                        text: "No files yet. They will appear here as soon as your phone sends one."
                                        color: root.muted
                                        font.pixelSize: Theme.fontSizeSmall
                                        wrapMode: Text.WordWrap
                                    }
                                }

                                Repeater {
                                    model: root.recent.slice(0, 6)
                                    delegate: Rectangle {
                                        required property var modelData
                                        width: receiveCol.width
                                        height: 54
                                        radius: 16
                                        color: fileMouse.containsMouse ? root.rgba(root.ink, 0.09) : root.rgba(root.ink, 0.045)
                                        border.width: 1
                                        border.color: root.rgba(root.ink, 0.06)
                                        Behavior on color { ColorAnimation { duration: 140 } }
                                        Row {
                                            anchors.fill: parent
                                            anchors.leftMargin: 10
                                            anchors.rightMargin: 12
                                            spacing: 10
                                            Rectangle {
                                                width: 34
                                                height: 34
                                                radius: 10
                                                anchors.verticalCenter: parent.verticalCenter
                                                color: root.rgba(root.accent, 0.12)
                                                border.width: 1
                                                border.color: root.rgba(root.accent, 0.22)
                                                DankIcon {
                                                    anchors.centerIn: parent
                                                    name: String(modelData.mime || "").indexOf("image/") === 0 ? "image" : "description"
                                                    size: 17
                                                    color: root.accent
                                                }
                                            }
                                            Column {
                                                anchors.verticalCenter: parent.verticalCenter
                                                width: parent.width - 44 - 24
                                                spacing: 1
                                                StyledText {
                                                    width: parent.width
                                                    text: modelData.name || "file"
                                                    color: root.ink
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    font.weight: Font.Medium
                                                    elide: Text.ElideMiddle
                                                }
                                                StyledText {
                                                    width: parent.width
                                                    text: root.formatSize(modelData.size) + " · " + (modelData.from || "Phone") + " · " + root.formatTime(modelData.at)
                                                    color: root.muted
                                                    font.pixelSize: 11
                                                    elide: Text.ElideRight
                                                }
                                            }
                                        }
                                        DankIcon {
                                            anchors.right: parent.right
                                            anchors.rightMargin: 12
                                            anchors.verticalCenter: parent.verticalCenter
                                            name: "chevron_right"
                                            size: 16
                                            color: root.muted
                                        }
                                        MouseArea {
                                            id: fileMouse
                                            anchors.fill: parent
                                            hoverEnabled: true
                                            cursorShape: Qt.PointingHandCursor
                                            onClicked: root.openPath(modelData.path)
                                        }
                                    }
                                }
                            }
                        }

                        // ================= DEVICES =================
                        Flickable {
                            id: devicesPage
                            anchors.fill: parent
                            visible: root.activeTab === 1
                            contentWidth: width
                            contentHeight: devicesCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds

                            Column {
                                id: devicesCol
                                width: devicesPage.width
                                spacing: 12

                                Rectangle {
                                    width: parent.width
                                    height: pairCol.implicitHeight + 34
                                    radius: 22
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.accent, 0.28)
                                    clip: true
                                    Rectangle {
                                        anchors.right: parent.right
                                        anchors.top: parent.top
                                        width: 210
                                        height: 190
                                        gradient: Gradient {
                                            orientation: Gradient.Horizontal
                                            GradientStop { position: 0.0; color: root.rgba(root.accent, 0.0) }
                                            GradientStop { position: 1.0; color: root.rgba(root.accent, 0.14) }
                                        }
                                    }
                                    Column {
                                        id: pairCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 8
                                        Row {
                                            spacing: 8
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "key"; size: 18; color: root.accent }
                                            StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Pair your phone"; color: root.ink; font.pixelSize: Theme.fontSizeMedium; font.weight: Font.Bold }
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: "On Android: Settings → Devices → Pair a PC, then type this code."
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                        Row {
                                            spacing: 6
                                            Repeater {
                                                model: root.pairCode.split("")
                                                Rectangle {
                                                    required property string modelData
                                                    required property int index
                                                    width: 47
                                                    height: 54
                                                    radius: 13
                                                    color: root.rgba(root.accent, 0.12)
                                                    border.width: 1
                                                    border.color: root.rgba(root.accent, 0.26)
                                                    StyledText {
                                                        anchors.centerIn: parent
                                                        text: modelData
                                                        color: root.ink
                                                        font.pixelSize: 24
                                                        font.weight: Font.Bold
                                                    }
                                                }
                                            }
                                        }
                                        Row {
                                            spacing: 8
                                            PillButton {
                                                compact: true
                                                primary: true
                                                onClicked: root.copyCode()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: root.copied ? "check" : "content_copy"; size: 14; color: "#08121a" }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: root.copied ? "Copied" : "Copy code"; color: "#08121a"; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
                                                }
                                            }
                                            PillButton {
                                                compact: true
                                                onClicked: root.newCode()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "refresh"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "New code"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                                }
                                            }
                                        }
                                    }
                                }

                                Rectangle {
                                    width: parent.width
                                    height: pcCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: pcCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 8
                                        StyledText { text: "THIS PC"; color: root.accent; font.pixelSize: 10; font.weight: Font.Bold; font.letterSpacing: 1.2 }
                                        InfoRow { k: "Address"; v: root.addressText }
                                        InfoRow { k: "Port"; v: root.portText }
                                        InfoRow { k: "Folder"; v: root.shortAddress(root.receiveDir) }
                                        Item { width: 1; height: 2 }
                                        Row {
                                            spacing: 8
                                            visible: !root.editingName
                                            PillButton {
                                                compact: true
                                                onClicked: { root.nameDraft = root.pcName; root.nameErr = false; root.nameMsg = ""; root.editingName = true; nameInput.forceActiveFocus(); }
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "edit"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Rename PC"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                                }
                                            }
                                        }
                                        Row {
                                            spacing: 8
                                            visible: root.editingName
                                            Rectangle {
                                                width: parent.width - 96
                                                height: 34
                                                radius: 10
                                                color: root.rgba("#000000", 0.25)
                                                border.width: 1
                                                border.color: root.rgba(root.accent, 0.4)
                                                TextInput {
                                                    id: nameInput
                                                    anchors.fill: parent
                                                    anchors.leftMargin: 10
                                                    anchors.rightMargin: 10
                                                    verticalAlignment: TextInput.AlignVCenter
                                                    text: root.nameDraft
                                                    color: root.ink
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    selectByMouse: true
                                                    maximumLength: 48
                                                    onTextChanged: root.nameDraft = text
                                                    onAccepted: root.saveName()
                                                    Keys.onEscapePressed: { root.editingName = false; root.nameMsg = ""; }
                                                }
                                            }
                                            PillButton {
                                                compact: true
                                                primary: true
                                                onClicked: root.saveName()
                                                StyledText { text: "Save"; color: "#08121a"; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
                                            }
                                            PillButton {
                                                compact: true
                                                onClicked: { root.editingName = false; root.nameMsg = ""; }
                                                StyledText { text: "Cancel"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                            }
                                        }
                                        StyledText {
                                            visible: root.nameMsg !== ""
                                            text: root.nameMsg
                                            color: root.nameErr ? root.danger : "#3ddc84"
                                            font.pixelSize: 11
                                        }
                                    }
                                }

                                Row {
                                    width: parent.width
                                    height: 26
                                    StyledText {
                                        anchors.left: parent.left
                                        anchors.verticalCenter: parent.verticalCenter
                                        text: "PAIRED PHONES"
                                        color: root.accent
                                        font.pixelSize: 10
                                        font.weight: Font.Bold
                                        font.letterSpacing: 1.2
                                    }
                                    StyledText {
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        text: root.devices.length > 0 ? (root.devices.length + " paired") : ""
                                        color: root.muted
                                        font.pixelSize: Theme.fontSizeSmall
                                    }
                                }
                                Rectangle {
                                    visible: root.devices.length === 0
                                    width: parent.width
                                    height: 62
                                    radius: 16
                                    color: root.rgba(root.ink, 0.035)
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.07)
                                    StyledText {
                                        anchors.centerIn: parent
                                        width: parent.width - 28
                                        horizontalAlignment: Text.AlignHCenter
                                        text: "No phone paired yet. Enter the code above in the Android app."
                                        color: root.muted
                                        font.pixelSize: Theme.fontSizeSmall
                                        wrapMode: Text.WordWrap
                                    }
                                }
                                Repeater {
                                    model: root.devices
                                    delegate: Rectangle {
                                        required property var modelData
                                        width: devicesCol.width
                                        height: 52
                                        radius: 16
                                        color: root.rgba(root.ink, 0.045)
                                        border.width: 1
                                        border.color: root.rgba(root.ink, 0.06)
                                        Row {
                                            anchors.fill: parent
                                            anchors.leftMargin: 12
                                            anchors.rightMargin: 8
                                            spacing: 10
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "smartphone"; size: 19; color: root.accent }
                                            Column {
                                                width: parent.width - 120
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 1
                                                StyledText { width: parent.width; text: modelData.name || "Phone"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium; elide: Text.ElideRight }
                                                StyledText { width: parent.width; text: "paired " + root.formatTime(modelData.paired_at); color: root.muted; font.pixelSize: 11; elide: Text.ElideRight }
                                            }
                                        }
                                        PillButton {
                                            anchors.right: parent.right
                                            anchors.rightMargin: 8
                                            anchors.verticalCenter: parent.verticalCenter
                                            compact: true
                                            onClicked: root.unpair(modelData)
                                            StyledText { text: "Unpair"; color: root.danger; font.pixelSize: 11; font.weight: Font.Medium }
                                        }
                                    }
                                }
                            }
                        }

                        // ================= SETTINGS =================
                        Flickable {
                            id: settingsPage
                            anchors.fill: parent
                            visible: root.activeTab === 2
                            contentWidth: width
                            contentHeight: settingsCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds

                            Column {
                                id: settingsCol
                                width: settingsPage.width
                                spacing: 12

                                Rectangle {
                                    width: parent.width
                                    height: aboutCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: aboutCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 7
                                        Row {
                                            spacing: 8
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "send"; size: 20; color: root.accent }
                                            StyledText { anchors.verticalCenter: parent.verticalCenter; text: "NearDrop PC " + root.versionText; color: root.ink; font.pixelSize: Theme.fontSizeMedium; font.weight: Font.Bold }
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: "Receives files from the NearDrop Android app over local Wi-Fi. The full PC app opens in your browser as a desktop window."
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                        Row {
                                            spacing: 8
                                            PillButton {
                                                compact: true
                                                primary: true
                                                onClicked: root.openPcApp()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "open_in_new"; size: 14; color: "#08121a" }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Open full PC app"; color: "#08121a"; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
                                                }
                                            }
                                        }
                                    }
                                }

                                Rectangle {
                                    width: parent.width
                                    height: infoCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: infoCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 8
                                        StyledText { text: "SERVICE"; color: root.accent; font.pixelSize: 10; font.weight: Font.Bold; font.letterSpacing: 1.2 }
                                        InfoRow { k: "Service"; v: "NearDrop " + root.versionText + " · " + root.portText }
                                        InfoRow { k: "Notifier"; v: (root.info && root.info.notifier) ? root.info.notifier : "unknown" }
                                        InfoRow { k: "Clipboard"; v: (root.info && root.info.clipboard && root.info.clipboard.tools) ? root.info.clipboard.tools : "unknown" }
                                        InfoRow { k: "Messages"; v: root.actionMsg !== "" ? root.actionMsg : "—" }
                                        Row {
                                            spacing: 8
                                            PillButton {
                                                compact: true
                                                onClicked: root.openFolder()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "folder_open"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Open folder"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                                }
                                            }
                                            PillButton {
                                                compact: true
                                                onClicked: root.testNotify()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "notifications"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Test notify"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                                }
                                            }
                                        }
                                    }
                                }

                                StyledText {
                                    width: parent.width
                                    text: "Tip: the bar pill stays visible. While files arrive it shows a live ring and percent; when the batch finishes it shows a green check for a few seconds."
                                    color: root.muted
                                    font.pixelSize: Theme.fontSizeSmall
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
