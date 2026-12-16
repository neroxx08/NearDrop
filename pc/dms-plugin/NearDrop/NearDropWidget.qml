import QtQuick
import Quickshell
import qs.Common
import qs.Services
import qs.Widgets
import qs.Modules.Plugins

/*
 * NearDrop V2 widget for DankMaterialShell.
 *
 * The pill does not exist on the bar at rest: the daemon exposes
 * /v1/admin/pill and the host only mounts the pill while a transfer is
 * running, while the "done" animation plays, or while this popout is open.
 * Everything else (pairing, devices, rename, files) lives in the popout.
 */
PluginComponent {
    id: root

    visibilityCommand: "curl -sf --max-time 0.5 http://127.0.0.1:8787/v1/admin/pill >/dev/null 2>&1"
    visibilityInterval: 1

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------
    property bool online: false
    property var info: ({})
    property var transfer: ({})
    property string lastDoneKey: ""
    property var doneInfo: ({})
    property int activeTab: 0

    // Host state (safe fallbacks for older DMS builds).
    property bool isLive: root.surfaceLive !== undefined ? root.surfaceLive : true
    property bool uiOpen: root.interactionActive === true

    // Animation state.
    property real shownPercent: 0
    property bool smoothPercent: true
    property int postSeq: 0
    property real spawn: 1.0

    Behavior on shownPercent {
        enabled: root.smoothPercent
        NumberAnimation { duration: 280; easing.type: Easing.OutCubic }
    }
    property real pulse: 0.0
    property real arrowPhase: 0.0
    property real sheenPos: 0.0
    property real orbitAngle: 0.0
    property real donePop: 1.0
    property real ringGrow: 0.0
    property real burst: 0.0
    property real flash: 0.0
    property real codeFlash: 0.0

    // Popout form state.
    property bool copied: false
    property bool editingName: false
    property string nameDraft: ""
    property string nameMsg: ""
    property bool nameErr: false
    property string actionMsg: ""

    readonly property string baseUrl: "http://127.0.0.1:8787"
    readonly property bool calm: Theme.reduceMotion === true
    readonly property color accentColor: Theme.primary
    readonly property color textColor: Theme.widgetTextColor !== undefined ? Theme.widgetTextColor : Theme.surfaceText
    readonly property color mutedColor: Theme.surfaceVariantText !== undefined ? Theme.surfaceVariantText : Qt.rgba(0.68, 0.70, 0.75, 1)
    readonly property color dangerColor: "#ff8a80"
    readonly property color pillBase: Theme.surfaceContainerHigh !== undefined ? Theme.surfaceContainerHigh : Theme.surfaceContainer
    readonly property color cardColor: Theme.surfaceContainerHigh !== undefined ? Theme.surfaceContainerHigh : Theme.surfaceContainer
    readonly property color innerColor: Theme.surfaceContainer !== undefined ? Theme.surfaceContainer : Theme.surfaceContainerHigh

    readonly property string pillMode: receiving ? "live" : "done"
    readonly property bool receiving: online && transfer.active === true
    readonly property bool hasDone: !!(doneInfo && (doneInfo.seq || doneInfo.at))
    readonly property string pcName: info.name || "This PC"
    readonly property string pairCode: info.code || "------"
    readonly property var devices: info.devices || []
    readonly property var recent: info.recent || []
    readonly property string receiveDir: info.receive_dir || ""
    readonly property string versionText: info.version || "0.2.3"
    readonly property string addressText: {
        const list = info.addresses || [];
        return list.length > 0 ? list.join(", ") : "no Wi-Fi address";
    }

    readonly property bool hasPercent: {
        if (!receiving) return false;
        const t = transfer || ({});
        if (typeof t.overall_percent === "number" && isFinite(t.overall_percent)) return true;
        return t.size > 0 && typeof t.percent === "number" && isFinite(t.percent);
    }
    readonly property real livePercent: {
        if (!receiving) return 0;
        const t = transfer || ({});
        let v = 0;
        if (typeof t.overall_percent === "number" && isFinite(t.overall_percent)) v = t.overall_percent;
        else if (t.size > 0 && typeof t.percent === "number" && isFinite(t.percent)) v = t.percent;
        return Math.max(0, Math.min(100, v));
    }
    readonly property string percentLabel: hasPercent ? (Math.round(shownPercent) + "%") : "…"
    readonly property string speedText: receiving ? formatSpeed(transfer.speed) : ""
    readonly property string sizeText: {
        if (!receiving) return "";
        const got = formatSize(transfer.received);
        if (transfer.size > 0) return got + " / " + formatSize(transfer.size);
        return got;
    }
    readonly property string liveTitle: {
        if (!receiving) return "";
        const total = transfer.total || 1;
        if (total > 1) return "Receiving " + (transfer.index || 1) + " of " + total;
        return "Receiving";
    }
    readonly property string pillDoneText: {
        const n = doneInfo.count || 1;
        return n === 1 ? "Received" : (n + " received");
    }
    readonly property string doneTitle: {
        const n = doneInfo.count || 1;
        return n === 1 ? "File received" : (n + " files received");
    }
    readonly property string doneSubtitle: {
        if (!hasDone) return "";
        const parts = [];
        if (doneInfo.from) parts.push("From " + doneInfo.from);
        if (doneInfo.bytes > 0) parts.push(formatSize(doneInfo.bytes));
        if (doneInfo.duration > 0) parts.push(formatDuration(doneInfo.duration));
        return parts.join(" · ");
    }
    readonly property var doneFiles: (doneInfo && doneInfo.files) ? doneInfo.files : []

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    function css(color, alpha) {
        let a = alpha;
        if (a === undefined) a = (color && color.a !== undefined) ? color.a : 1;
        const r = Math.round(Math.max(0, Math.min(1, color.r)) * 255);
        const g = Math.round(Math.max(0, Math.min(1, color.g)) * 255);
        const b = Math.round(Math.max(0, Math.min(1, color.b)) * 255);
        return "rgba(" + r + "," + g + "," + b + "," + Math.max(0, Math.min(1, a)).toFixed(3) + ")";
    }

    function formatSize(bytes) {
        const b = Number(bytes || 0);
        if (!isFinite(b) || b <= 0) return "0 B";
        if (b >= 1024 * 1024 * 1024) return (b / (1024 * 1024 * 1024)).toFixed(2) + " GB";
        if (b >= 1024 * 1024) return (b / (1024 * 1024)).toFixed(1) + " MB";
        if (b >= 1024) return (b / 1024).toFixed(0) + " KB";
        return Math.round(b) + " B";
    }

    function formatSpeed(bytesPerSec) {
        const b = Number(bytesPerSec || 0);
        if (!isFinite(b) || b <= 0) return "";
        return formatSize(b) + "/s";
    }

    function formatDuration(secs) {
        const s = Number(secs || 0);
        if (!isFinite(s) || s <= 0) return "";
        if (s < 60) return s.toFixed(1) + " s";
        const m = Math.floor(s / 60);
        return m + " min " + Math.round(s - m * 60) + " s";
    }

    function formatTime(secs) {
        if (!secs) return "";
        const date = new Date(secs * 1000);
        const now = new Date();
        const sameDay = date.getFullYear() === now.getFullYear() && date.getMonth() === now.getMonth() && date.getDate() === now.getDate();
        return sameDay ? Qt.formatTime(date, "HH:mm") : Qt.formatDateTime(date, "dd/MM HH:mm");
    }

    function pathToUrl(path) {
        if (!path) return "";
        return "file://" + path.split("/").map(encodeURIComponent).join("/");
    }

    function openPath(path) {
        if (path) Quickshell.execDetached(["xdg-open", path]);
    }

    function copyCode() {
        Quickshell.execDetached(["dms", "cl", "copy", root.pairCode]);
        root.copied = true;
        copiedTimer.restart();
    }

    function beginRename() {
        root.nameDraft = root.pcName;
        root.nameMsg = "";
        root.nameErr = false;
        root.editingName = true;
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
        root.post("/v1/admin/name", { "name": name }, (stdout, exitCode) => {
            let ok = false;
            try {
                const data = JSON.parse(stdout || "{}");
                ok = exitCode === 0 && data && data.ok === true;
            } catch (e) {
                ok = false;
            }
            if (ok) {
                root.nameErr = false;
                root.nameMsg = "Saved.";
                root.editingName = false;
                root.nameDraft = "";
                nameMsgTimer.restart();
            } else {
                root.nameErr = true;
                root.nameMsg = "Could not rename this PC.";
            }
        });
    }

    function newCode() {
        root.post("/v1/admin/code", {}, (stdout, exitCode) => {
            if (exitCode !== 0) return;
            codeFlashAnim.restart();
            root.actionMsg = "New code ready.";
            actionMsgTimer.restart();
        });
    }

    function unpairDevice(device) {
        root.post("/v1/admin/unpair", { "id": device.id }, (stdout, exitCode) => {
            if (exitCode !== 0) return;
            root.actionMsg = "Removed " + (device.name || "phone") + ".";
            actionMsgTimer.restart();
        });
    }

    function holdUi(seconds) {
        root.post("/v1/admin/hold", { "seconds": seconds }, null);
    }

    // ------------------------------------------------------------------
    // Network
    // ------------------------------------------------------------------
    function applyStatus(data) {
        root.info = data;
        root.online = true;
        root.transfer = data.transfer || ({});
        const done = data.last_done;
        if (done && typeof done.seq === "number") {
            const key = done.seq + ":" + (done.at || 0);
            if (root.lastDoneKey === "") {
                root.lastDoneKey = key;
                root.doneInfo = done;
                // The pill may have just spawned for this finished batch:
                // play the done animation instead of showing it frozen.
                if (done.at && (Date.now() / 1000 - done.at) < 2.5) {
                    root.startDoneAnimation();
                }
            } else if (key !== root.lastDoneKey) {
                root.lastDoneKey = key;
                root.doneInfo = done;
                root.startDoneAnimation();
            }
        }
        if (root.receiving) {
            root.shownPercent = root.livePercent;
        }
    }

    function refresh() {
        Proc.runCommand("nearDrop.status", ["curl", "-s", "--max-time", "1", baseUrl + "/v1/admin/status"], (stdout, exitCode) => {
            if (exitCode === 0 && stdout) {
                try {
                    const data = JSON.parse(stdout);
                    if (data && data.ok) {
                        root.applyStatus(data);
                        return;
                    }
                } catch (e) {
                }
            }
            root.online = false;
        }, 0, 1600);
    }

    function post(path, payload, done) {
        const body = JSON.stringify(payload || {});
        root.postSeq = root.postSeq + 1;
        Proc.runCommand("nearDrop.action" + root.postSeq, ["curl", "-s", "--max-time", "2", "-X", "POST", "-H", "Content-Type: application/json", "-d", body, baseUrl + path], (stdout, exitCode) => {
            root.refresh();
            if (done) done(stdout, exitCode);
        }, 0, 2500);
    }

    function startDoneAnimation() {
        root.shownPercent = 100;
        doneAnim.restart();
    }

    onReceivingChanged: {
        if (root.receiving) {
            // New batch: reset the ring without rewinding from 100%.
            root.smoothPercent = false;
            root.shownPercent = root.livePercent;
            Qt.callLater(() => { root.smoothPercent = true; });
            if (!root.calm) spawnAnim.restart();
        }
    }

    onIsLiveChanged: {
        if (isLive) refresh();
        if (isLive && root.receiving && !root.calm) spawnAnim.restart();
    }

    onUiOpenChanged: {
        if (root.uiOpen) {
            holdUi(300);
            refresh();
        } else {
            holdUi(0);
        }
    }

    Timer {
        id: pollTimer
        interval: root.receiving ? 260 : (root.uiOpen ? 1000 : 1400)
        repeat: true
        running: root.isLive || root.uiOpen
        triggeredOnStart: true
        onTriggered: root.refresh()
    }

    Timer {
        id: copiedTimer
        interval: 1400
        onTriggered: root.copied = false
    }

    Timer {
        id: actionMsgTimer
        interval: 2600
        onTriggered: root.actionMsg = ""
    }

    Timer {
        id: nameMsgTimer
        interval: 2600
        onTriggered: root.nameMsg = ""
    }

    // ------------------------------------------------------------------
    // Continuous animations (paused when the pill is not on screen)
    // ------------------------------------------------------------------
    NumberAnimation {
        target: root
        property: "arrowPhase"
        from: 0.0
        to: 1.0
        duration: 950
        loops: Animation.Infinite
        running: root.receiving && !root.calm
    }

    SequentialAnimation {
        loops: Animation.Infinite
        running: root.receiving && !root.calm
        NumberAnimation { target: root; property: "pulse"; from: 0.0; to: 1.0; duration: 760; easing.type: Easing.InOutSine }
        NumberAnimation { target: root; property: "pulse"; from: 1.0; to: 0.0; duration: 760; easing.type: Easing.InOutSine }
    }

    NumberAnimation {
        target: root
        property: "sheenPos"
        from: 0.0
        to: 1.0
        duration: 1600
        loops: Animation.Infinite
        running: root.isLive && !root.calm
    }

    NumberAnimation {
        target: root
        property: "orbitAngle"
        from: 0.0
        to: 6.283185307
        duration: 2400
        loops: Animation.Infinite
        running: root.receiving && !root.calm
    }

    SequentialAnimation {
        id: spawnAnim
        NumberAnimation { target: root; property: "spawn"; from: 0.72; to: 1.06; duration: 160; easing.type: Easing.OutCubic }
        NumberAnimation { target: root; property: "spawn"; to: 1.0; duration: 140; easing.type: Easing.OutCubic }
    }

    SequentialAnimation {
        id: doneAnim
        ParallelAnimation {
            SequentialAnimation {
                NumberAnimation { target: root; property: "donePop"; from: 0.55; to: 1.16; duration: 170; easing.type: Easing.OutBack }
                NumberAnimation { target: root; property: "donePop"; to: 1.0; duration: 130 }
            }
            NumberAnimation { target: root; property: "ringGrow"; from: 0.0; to: 1.0; duration: 850; easing.type: Easing.OutCubic }
            NumberAnimation { target: root; property: "burst"; from: 0.0; to: 1.0; duration: 950; easing.type: Easing.OutCubic }
            NumberAnimation { target: root; property: "flash"; from: 0.0; to: 0.38; duration: 140 }
        }
        NumberAnimation { target: root; property: "flash"; to: 0.0; duration: 700; easing.type: Easing.OutCubic }
    }

    SequentialAnimation {
        id: codeFlashAnim
        NumberAnimation { target: root; property: "codeFlash"; from: 0.0; to: 1.0; duration: 160; easing.type: Easing.OutCubic }
        NumberAnimation { target: root; property: "codeFlash"; to: 0.0; duration: 620; easing.type: Easing.OutCubic }
    }

    // ------------------------------------------------------------------
    // Bar pill (horizontal): capsule with progress ring, %, speed
    // ------------------------------------------------------------------
    horizontalBarPill: Component {
        Item {
            id: hRoot
            readonly property real th: (parent && parent.widgetThickness !== undefined) ? parent.widgetThickness : 30

            width: capsule.width
            height: th

            Rectangle {
                id: capsule
                width: hRow.implicitWidth + 22
                height: hRoot.th
                radius: height / 2
                clip: true
                border.width: 1
                border.color: root.css(root.accentColor, root.pillMode === "done" ? 0.55 : 0.32)
                gradient: Gradient {
                    GradientStop { position: 0.0; color: Qt.lighter(root.pillBase, 1.22) }
                    GradientStop { position: 1.0; color: root.pillBase }
                }
                Behavior on width {
                    NumberAnimation { duration: 180; easing.type: Easing.OutCubic }
                }

                // Accent wash on the left, behind the ring.
                Rectangle {
                    anchors.left: parent.left
                    anchors.top: parent.top
                    anchors.bottom: parent.bottom
                    width: Math.min(parent.width * 0.55, 84)
                    gradient: Gradient {
                        orientation: Gradient.Horizontal
                        GradientStop { position: 0.0; color: root.css(root.accentColor, root.receiving ? 0.26 + 0.08 * root.pulse : 0.20) }
                        GradientStop { position: 1.0; color: root.css(root.accentColor, 0.0) }
                    }
                }

                // Done flash.
                Rectangle {
                    anchors.fill: parent
                    radius: capsule.radius
                    color: root.accentColor
                    opacity: root.flash
                }

                // Moving light sheen.
                Rectangle {
                    visible: !root.calm
                    width: 44
                    height: capsule.height * 2.4
                    rotation: 20
                    y: -capsule.height * 0.7
                    x: -70 + root.sheenPos * (capsule.width + 140)
                    gradient: Gradient {
                        orientation: Gradient.Horizontal
                        GradientStop { position: 0.0; color: root.css(root.textColor, 0.0) }
                        GradientStop { position: 0.5; color: root.css(root.textColor, 0.11) }
                        GradientStop { position: 1.0; color: root.css(root.textColor, 0.0) }
                    }
                }

                // Thin progress bar along the bottom edge.
                Rectangle {
                    visible: root.receiving
                    anchors.left: parent.left
                    anchors.bottom: parent.bottom
                    height: 2
                    radius: 1
                    width: capsule.width * Math.max(0.0, Math.min(1.0, root.shownPercent / 100))
                    color: root.accentColor
                    opacity: 0.9
                }

                Row {
                    id: hRow
                    anchors.centerIn: parent
                    spacing: 7

                    Item {
                        id: hRingBox
                        width: 24
                        height: 24
                        anchors.verticalCenter: parent.verticalCenter

                        // Expanding ring after reception.
                        Rectangle {
                            anchors.centerIn: parent
                            width: 24
                            height: 24
                            radius: 12
                            color: "transparent"
                            border.width: 2
                            border.color: root.accentColor
                            opacity: Math.max(0.0, 0.9 * (1.0 - root.ringGrow))
                            scale: 1.0 + 1.15 * root.ringGrow
                        }

                        Canvas {
                            id: hRing
                            anchors.fill: parent
                            property real value: root.shownPercent
                            property bool doneState: root.pillMode === "done"
                            property color accent: root.accentColor
                            property color ink: root.textColor
                            onValueChanged: requestPaint()
                            onDoneStateChanged: requestPaint()
                            onAccentChanged: requestPaint()
                            onInkChanged: requestPaint()
                            onWidthChanged: requestPaint()
                            onHeightChanged: requestPaint()
                            onPaint: {
                                const ctx = getContext("2d");
                                ctx.clearRect(0, 0, width, height);
                                const cx = width / 2, cy = height / 2;
                                const r = Math.min(width, height) / 2 - 2.2;
                                if (r <= 0) return;
                                ctx.lineCap = "round";
                                ctx.lineWidth = 2;
                                ctx.strokeStyle = root.css(ink, 0.16);
                                ctx.beginPath();
                                ctx.arc(cx, cy, r, 0, Math.PI * 2);
                                ctx.stroke();
                                const f = doneState ? 1 : Math.max(0, Math.min(1, value / 100));
                                if (f > 0.004) {
                                    const start = -Math.PI / 2;
                                    const end = start + f * Math.PI * 2;
                                    ctx.lineWidth = 4.6;
                                    ctx.strokeStyle = root.css(accent, 0.22);
                                    ctx.beginPath();
                                    ctx.arc(cx, cy, r, start, end);
                                    ctx.stroke();
                                    ctx.lineWidth = 2.2;
                                    ctx.strokeStyle = root.css(accent, 1);
                                    ctx.beginPath();
                                    ctx.arc(cx, cy, r, start, end);
                                    ctx.stroke();
                                    if (!doneState) {
                                        ctx.fillStyle = root.css(accent, 1);
                                        ctx.beginPath();
                                        ctx.arc(cx + Math.cos(end) * r, cy + Math.sin(end) * r, 1.9, 0, Math.PI * 2);
                                        ctx.fill();
                                    }
                                }
                            }
                        }

                        StyledText {
                            anchors.centerIn: parent
                            text: root.pillMode === "done" ? "✓" : "↓"
                            color: root.accentColor
                            font.pixelSize: root.pillMode === "done" ? 14 : 13
                            font.weight: Font.Bold
                            opacity: root.pillMode === "done" ? 1.0 : (0.55 + 0.45 * Math.abs(Math.cos(Math.PI * root.arrowPhase)))
                            scale: root.pillMode === "done"
                                ? (0.8 + 0.2 * root.donePop)
                                : ((root.receiving ? root.spawn : 1.0) * (1.0 + 0.08 * Math.sin(Math.PI * root.arrowPhase)))
                        }
                    }

                    // File counter for batches.
                    StyledText {
                        visible: root.pillMode === "live" && root.transfer.total > 1
                        width: visible ? 26 : 0
                        anchors.verticalCenter: parent.verticalCenter
                        text: (root.transfer.index || 0) + "/" + (root.transfer.total || 0)
                        color: root.mutedColor
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                    }

                    // Percent while receiving.
                    StyledText {
                        visible: root.pillMode === "live"
                        width: visible ? 38 : 0
                        anchors.verticalCenter: parent.verticalCenter
                        text: root.percentLabel
                        color: root.textColor
                        font.pixelSize: Theme.fontSizeMedium
                        font.weight: Font.Bold
                    }

                    // Speed while receiving.
                    StyledText {
                        visible: root.pillMode === "live" && root.speedText !== ""
                        width: visible ? 62 : 0
                        anchors.verticalCenter: parent.verticalCenter
                        text: root.speedText
                        color: root.css(root.accentColor, 0.92)
                        font.pixelSize: Theme.fontSizeSmall
                        elide: Text.ElideRight
                    }

                    // Done title.
                    StyledText {
                        visible: root.pillMode === "done"
                        anchors.verticalCenter: parent.verticalCenter
                        text: root.hasDone ? root.pillDoneText : "NearDrop"
                        color: root.textColor
                        font.pixelSize: Theme.fontSizeMedium
                        font.weight: Font.Bold
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Bar pill (vertical)
    // ------------------------------------------------------------------
    verticalBarPill: Component {
        Item {
            id: vRoot
            readonly property real th: (parent && parent.widgetThickness !== undefined) ? parent.widgetThickness : 34

            width: th
            height: vCapsule.height

            Rectangle {
                id: vCapsule
                width: vRoot.th
                height: vCol.implicitHeight + 14
                radius: width / 2
                clip: true
                border.width: 1
                border.color: root.css(root.accentColor, root.pillMode === "done" ? 0.55 : 0.32)
                gradient: Gradient {
                    GradientStop { position: 0.0; color: Qt.lighter(root.pillBase, 1.22) }
                    GradientStop { position: 1.0; color: root.pillBase }
                }
                Behavior on height {
                    NumberAnimation { duration: 180; easing.type: Easing.OutCubic }
                }

                Rectangle {
                    anchors.left: parent.left
                    anchors.right: parent.right
                    anchors.top: parent.top
                    height: Math.min(parent.height * 0.5, 56)
                    gradient: Gradient {
                        GradientStop { position: 0.0; color: root.css(root.accentColor, root.receiving ? 0.26 + 0.08 * root.pulse : 0.20) }
                        GradientStop { position: 1.0; color: root.css(root.accentColor, 0.0) }
                    }
                }

                Rectangle {
                    anchors.fill: parent
                    radius: vCapsule.radius
                    color: root.accentColor
                    opacity: root.flash
                }

                Column {
                    id: vCol
                    anchors.centerIn: parent
                    spacing: 3

                    Item {
                        width: 22
                        height: 22
                        anchors.horizontalCenter: parent.horizontalCenter

                        Rectangle {
                            anchors.centerIn: parent
                            width: 22
                            height: 22
                            radius: 11
                            color: "transparent"
                            border.width: 2
                            border.color: root.accentColor
                            opacity: Math.max(0.0, 0.9 * (1.0 - root.ringGrow))
                            scale: 1.0 + 0.9 * root.ringGrow
                        }

                        Canvas {
                            anchors.fill: parent
                            property real value: root.shownPercent
                            property bool doneState: root.pillMode === "done"
                            property color accent: root.accentColor
                            property color ink: root.textColor
                            onValueChanged: requestPaint()
                            onDoneStateChanged: requestPaint()
                            onAccentChanged: requestPaint()
                            onInkChanged: requestPaint()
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
                                ctx.strokeStyle = root.css(ink, 0.16);
                                ctx.beginPath();
                                ctx.arc(cx, cy, r, 0, Math.PI * 2);
                                ctx.stroke();
                                const f = doneState ? 1 : Math.max(0, Math.min(1, value / 100));
                                if (f > 0.004) {
                                    ctx.lineWidth = 2.2;
                                    ctx.strokeStyle = root.css(accent, 1);
                                    ctx.beginPath();
                                    ctx.arc(cx, cy, r, -Math.PI / 2, -Math.PI / 2 + f * Math.PI * 2);
                                    ctx.stroke();
                                }
                            }
                        }

                        StyledText {
                            anchors.centerIn: parent
                            text: root.pillMode === "done" ? "✓" : "↓"
                            color: root.accentColor
                            font.pixelSize: root.pillMode === "done" ? 12 : 11
                            font.weight: Font.Bold
                            opacity: root.pillMode === "done" ? 1.0 : (0.55 + 0.45 * Math.abs(Math.cos(Math.PI * root.arrowPhase)))
                            scale: root.pillMode === "done"
                                ? (0.8 + 0.2 * root.donePop)
                                : (root.receiving ? root.spawn : 1.0)
                        }
                    }

                    StyledText {
                        anchors.horizontalCenter: parent.horizontalCenter
                        text: root.pillMode === "done"
                            ? (root.hasDone && (root.doneInfo.count || 1) > 1 ? (root.doneInfo.count + "×") : "✓")
                            : root.percentLabel
                        color: root.textColor
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        rotation: 90
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Popout: full control center (Live / Pair / Files)
    // ------------------------------------------------------------------
    popoutWidth: 440
    popoutHeight: 700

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
                height: 552

                // ---------------- Offline card ----------------
                Rectangle {
                    visible: !root.online
                    anchors.left: parent.left
                    anchors.right: parent.right
                    anchors.top: parent.top
                    height: offlineCol.implicitHeight + 36
                    radius: 20
                    color: root.cardColor
                    border.width: 1
                    border.color: root.css(root.textColor, 0.08)

                    Column {
                        id: offlineCol
                        anchors.left: parent.left
                        anchors.right: parent.right
                        anchors.leftMargin: 18
                        anchors.rightMargin: 18
                        anchors.verticalCenter: parent.verticalCenter
                        spacing: 8

                        StyledText {
                            text: "NearDrop is not running"
                            color: root.textColor
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Bold
                        }
                        StyledText {
                            width: parent.width
                            text: "Start the service on this PC, then reopen this widget:"
                            color: root.mutedColor
                            font.pixelSize: Theme.fontSizeSmall
                            wrapMode: Text.WordWrap
                        }
                        Rectangle {
                            width: parent.width
                            height: 38
                            radius: 10
                            color: root.css(root.accentColor, 0.10)
                            border.width: 1
                            border.color: root.css(root.accentColor, 0.25)
                            StyledText {
                                anchors.left: parent.left
                                anchors.leftMargin: 12
                                anchors.verticalCenter: parent.verticalCenter
                                text: "systemctl --user start neardropd"
                                color: root.accentColor
                                font.pixelSize: Theme.fontSizeSmall
                                font.family: "monospace"
                            }
                        }
                    }
                }

                // ---------------- Main UI ----------------
                Item {
                    visible: root.online
                    anchors.fill: parent

                    // Tab bar
                    Rectangle {
                        id: tabBar
                        x: 0
                        y: 0
                        width: parent.width
                        height: 38
                        radius: 19
                        color: root.css(root.textColor, 0.05)
                        border.width: 1
                        border.color: root.css(root.textColor, 0.07)

                        Rectangle {
                            id: tabGlow
                            y: 3
                            height: tabBar.height - 6
                            width: tabBar.width / 3 - 6
                            radius: height / 2
                            x: 3 + root.activeTab * (tabBar.width / 3)
                            color: root.css(root.accentColor, 0.20)
                            border.width: 1
                            border.color: root.css(root.accentColor, 0.38)
                            Behavior on x {
                                NumberAnimation { duration: 240; easing.type: Easing.OutCubic }
                            }
                        }

                        Row {
                            anchors.fill: parent
                            Repeater {
                                model: ["Live", "Pair", "Files"]
                                Item {
                                    width: tabBar.width / 3
                                    height: tabBar.height
                                    StyledText {
                                        anchors.centerIn: parent
                                        text: modelData
                                        color: root.activeTab === index ? root.accentColor : root.mutedColor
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
                        id: views
                        y: tabBar.y + tabBar.height + 12
                        width: parent.width
                        height: parent.height - y

                        // ==============================================
                        // TAB 0: LIVE
                        // ==============================================
                        Flickable {
                            id: liveView
                            anchors.fill: parent
                            visible: opacity > 0.01
                            opacity: root.activeTab === 0 ? 1 : 0
                            contentWidth: width
                            contentHeight: liveCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds
                            Behavior on opacity { NumberAnimation { duration: 170 } }

                            Column {
                                id: liveCol
                                width: liveView.width
                                spacing: 12

                                // Hero card
                                Rectangle {
                                    width: parent.width
                                    height: 336
                                    radius: 22
                                    color: root.cardColor
                                    border.width: 1
                                    border.color: root.receiving
                                        ? root.css(root.accentColor, 0.36)
                                        : root.css(root.textColor, 0.09)
                                    clip: true
                                    Behavior on border.color { ColorAnimation { duration: 240 } }

                                    // Soft top accent wash.
                                    Rectangle {
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.top: parent.top
                                        height: 140
                                        gradient: Gradient {
                                            GradientStop { position: 0.0; color: root.css(root.accentColor, root.receiving ? 0.16 + 0.06 * root.pulse : 0.08) }
                                            GradientStop { position: 1.0; color: root.css(root.accentColor, 0.0) }
                                        }
                                    }

                                    // Flash on done.
                                    Rectangle {
                                        anchors.fill: parent
                                        radius: parent.radius
                                        color: root.accentColor
                                        opacity: root.flash * 0.45
                                    }

                                    Column {
                                        anchors.horizontalCenter: parent.horizontalCenter
                                        anchors.verticalCenter: parent.verticalCenter
                                        spacing: 6

                                        // Hero ring with burst particles
                                        Item {
                                            width: 240
                                            height: 240
                                            anchors.horizontalCenter: parent.horizontalCenter

                                            Canvas {
                                                id: heroRing
                                                anchors.centerIn: parent
                                                width: 196
                                                height: 196
                                                property real value: root.shownPercent
                                                property real burstProgress: root.burst
                                                property real orbit: root.orbitAngle
                                                property real breath: root.pulse
                                                property bool doneState: !root.receiving && root.hasDone
                                                property bool liveState: root.receiving
                                                property color accent: root.accentColor
                                                property color ink: root.textColor
                                                onValueChanged: requestPaint()
                                                onBurstProgressChanged: requestPaint()
                                                onOrbitChanged: requestPaint()
                                                onBreathChanged: requestPaint()
                                                onDoneStateChanged: requestPaint()
                                                onLiveStateChanged: requestPaint()
                                                onAccentChanged: requestPaint()
                                                onInkChanged: requestPaint()
                                                onWidthChanged: requestPaint()
                                                onHeightChanged: requestPaint()
                                                onPaint: {
                                                    const ctx = getContext("2d");
                                                    ctx.clearRect(0, 0, width, height);
                                                    const cx = width / 2, cy = height / 2;
                                                    const r = Math.min(width, height) / 2 - 14;
                                                    if (r <= 0) return;

                                                    // Inner soft glow.
                                                    const glow = ctx.createRadialGradient(cx, cy, r * 0.10, cx, cy, r - 4);
                                                    const gA = 0.05 + (liveState ? 0.08 : 0.05) + 0.04 * breath;
                                                    glow.addColorStop(0, root.css(accent, gA));
                                                    glow.addColorStop(1, root.css(accent, 0.0));
                                                    ctx.fillStyle = glow;
                                                    ctx.beginPath();
                                                    ctx.arc(cx, cy, r - 4, 0, Math.PI * 2);
                                                    ctx.fill();

                                                    // Faint tick ring.
                                                    ctx.fillStyle = root.css(ink, 0.16);
                                                    for (let i = 0; i < 48; i++) {
                                                        const a = (i / 48) * Math.PI * 2;
                                                        const tx = cx + Math.cos(a) * (r + 8);
                                                        const ty = cy + Math.sin(a) * (r + 8);
                                                        ctx.beginPath();
                                                        ctx.arc(tx, ty, i % 4 === 0 ? 1.35 : 0.85, 0, Math.PI * 2);
                                                        ctx.fill();
                                                    }

                                                    // Orbit comet while receiving.
                                                    if (liveState && !root.calm) {
                                                        ctx.lineCap = "round";
                                                        ctx.lineWidth = 2.2;
                                                        ctx.strokeStyle = root.css(accent, 0.75);
                                                        ctx.beginPath();
                                                        ctx.arc(cx, cy, r + 7, orbit, orbit + 0.42);
                                                        ctx.stroke();
                                                    }

                                                    // Track.
                                                    ctx.lineCap = "round";
                                                    ctx.lineWidth = 5;
                                                    ctx.strokeStyle = root.css(ink, 0.10);
                                                    ctx.beginPath();
                                                    ctx.arc(cx, cy, r, 0, Math.PI * 2);
                                                    ctx.stroke();

                                                    // Progress arc.
                                                    const f = doneState ? 1 : (liveState ? (root.hasPercent ? Math.max(0, Math.min(1, value / 100)) : 0) : 0);
                                                    if (f > 0.003) {
                                                        const start = -Math.PI / 2;
                                                        const end = start + f * Math.PI * 2;
                                                        ctx.lineWidth = 13;
                                                        ctx.strokeStyle = root.css(accent, 0.16);
                                                        ctx.beginPath();
                                                        ctx.arc(cx, cy, r, start, end);
                                                        ctx.stroke();
                                                        ctx.lineWidth = 5.5;
                                                        ctx.strokeStyle = root.css(accent, 1);
                                                        ctx.beginPath();
                                                        ctx.arc(cx, cy, r, start, end);
                                                        ctx.stroke();
                                                        if (!doneState) {
                                                            ctx.fillStyle = root.css(ink, 0.95);
                                                            ctx.beginPath();
                                                            ctx.arc(cx + Math.cos(end) * r, cy + Math.sin(end) * r, 3.4, 0, Math.PI * 2);
                                                            ctx.fill();
                                                        }
                                                    }

                                                    // Burst particles on done.
                                                    const b = burstProgress;
                                                    if (b > 0 && b < 1) {
                                                        const fade = 1 - b;
                                                        const ease = 1 - Math.pow(1 - b, 3);
                                                        for (let j = 0; j < 20; j++) {
                                                            const ang = (j / 20) * Math.PI * 2 + 0.22;
                                                            const dist = 24 + ease * ((j % 2 === 0) ? 94 : 66);
                                                            const px = cx + Math.cos(ang) * dist;
                                                            const py = cy + Math.sin(ang) * dist;
                                                            const rad = Math.max(0.2, ((j % 3 === 0) ? 2.6 : 1.6) * fade);
                                                            ctx.fillStyle = root.css((j % 2 === 0) ? accent : ink, fade * 0.9);
                                                            ctx.beginPath();
                                                            ctx.arc(px, py, rad, 0, Math.PI * 2);
                                                            ctx.fill();
                                                        }
                                                    }
                                                }
                                            }

                                            // Center readout.
                                            Item {
                                                anchors.centerIn: parent
                                                width: 150
                                                height: 120

                                                StyledText {
                                                    visible: root.receiving
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    anchors.verticalCenterOffset: -6
                                                    text: root.percentLabel
                                                    color: root.textColor
                                                    font.pixelSize: 42
                                                    font.weight: Font.Bold
                                                }

                                                StyledText {
                                                    visible: root.receiving
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    anchors.bottom: parent.bottom
                                                    anchors.bottomMargin: 6
                                                    text: "RECEIVING"
                                                    color: root.css(root.accentColor, 0.85)
                                                    font.pixelSize: 10
                                                    font.weight: Font.Bold
                                                    font.letterSpacing: 1.8
                                                }

                                                StyledText {
                                                    visible: !root.receiving && root.hasDone
                                                    anchors.centerIn: parent
                                                    text: "✓"
                                                    color: root.accentColor
                                                    font.pixelSize: 64
                                                    font.weight: Font.Bold
                                                    scale: root.donePop
                                                }

                                                StyledText {
                                                    visible: !root.receiving && !root.hasDone
                                                    anchors.centerIn: parent
                                                    text: "↓"
                                                    color: root.css(root.accentColor, 0.85)
                                                    font.pixelSize: 52
                                                    font.weight: Font.Bold
                                                }
                                            }
                                        }

                                        // Title
                                        StyledText {
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            text: root.receiving ? root.liveTitle : (root.hasDone ? root.doneTitle : "Ready to receive")
                                            color: root.textColor
                                            font.pixelSize: Theme.fontSizeLarge
                                            font.weight: Font.Bold
                                        }

                                        // Live details
                                        StyledText {
                                            visible: root.receiving
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            width: Math.min(300, liveCol.width - 40)
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.transfer.file || "file"
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                            elide: Text.ElideMiddle
                                        }

                                        Row {
                                            visible: root.receiving
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            spacing: 8

                                            StyledText {
                                                text: root.speedText ? root.speedText : "…"
                                                color: root.accentColor
                                                font.pixelSize: Theme.fontSizeSmall
                                                font.weight: Font.Bold
                                            }
                                            StyledText {
                                                visible: root.sizeText !== ""
                                                text: "·"
                                                color: root.css(root.textColor, 0.35)
                                                font.pixelSize: Theme.fontSizeSmall
                                            }
                                            StyledText {
                                                text: root.sizeText
                                                color: root.mutedColor
                                                font.pixelSize: Theme.fontSizeSmall
                                            }
                                        }

                                        // Batch dots while receiving
                                        Row {
                                            visible: root.receiving && root.transfer.total > 1
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            spacing: 6

                                            Repeater {
                                                model: (root.receiving && root.transfer.total > 1) ? Math.min(root.transfer.total, 14) : 0
                                                Rectangle {
                                                    width: 7
                                                    height: 7
                                                    radius: 3.5
                                                    readonly property int got: root.transfer.received_files || 0
                                                    color: index < got
                                                        ? root.accentColor
                                                        : (index === got ? root.css(root.accentColor, 0.55 + 0.45 * root.pulse) : root.css(root.textColor, 0.14))
                                                    scale: index === got ? 1.0 + 0.35 * root.pulse : 1.0
                                                }
                                            }
                                        }

                                        // Done details
                                        StyledText {
                                            visible: !root.receiving && root.hasDone
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            width: Math.min(300, liveCol.width - 40)
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.doneSubtitle
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                            elide: Text.ElideRight
                                        }

                                        // Ready hint
                                        StyledText {
                                            visible: !root.receiving && !root.hasDone
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            width: Math.min(300, liveCol.width - 40)
                                            horizontalAlignment: Text.AlignHCenter
                                            text: "Share a photo from your phone and swipe up in NearDrop."
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                    }
                                }

                                // Latest files after a reception
                                Rectangle {
                                    visible: root.hasDone && !root.receiving && root.doneFiles.length > 0
                                    width: parent.width
                                    height: doneFilesCol.implicitHeight + 28
                                    radius: 18
                                    color: root.cardColor
                                    border.width: 1
                                    border.color: root.css(root.textColor, 0.08)

                                    Column {
                                        id: doneFilesCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        anchors.verticalCenter: parent.verticalCenter
                                        spacing: 9

                                        Repeater {
                                            model: (root.hasDone && !root.receiving) ? root.doneFiles.slice(0, 4) : []
                                            Item {
                                                width: doneFilesCol.width
                                                height: 20

                                                StyledText {
                                                    anchors.left: parent.left
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    text: "✓"
                                                    color: root.accentColor
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    font.weight: Font.Bold
                                                }
                                                StyledText {
                                                    anchors.left: parent.left
                                                    anchors.leftMargin: 22
                                                    anchors.right: parent.right
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    text: modelData
                                                    color: root.textColor
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    elide: Text.ElideMiddle
                                                }
                                            }
                                        }

                                        StyledText {
                                            visible: (root.doneInfo.files || []).length > 4
                                            width: parent.width
                                            text: "+" + Math.max(0, (root.doneInfo.files || []).length - 4) + " more"
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                        }
                                    }
                                }

                                // Quick stat tiles
                                Row {
                                    width: parent.width
                                    spacing: 10

                                    // Phones
                                    Rectangle {
                                        width: (parent.width - 20) / 3
                                        height: 78
                                        radius: 18
                                        color: root.cardColor
                                        border.width: 1
                                        border.color: root.css(root.textColor, 0.08)

                                        Column {
                                            anchors.centerIn: parent
                                            spacing: 2
                                            StyledText {
                                                anchors.horizontalCenter: parent.horizontalCenter
                                                text: root.devices.length
                                                color: root.accentColor
                                                font.pixelSize: Theme.fontSizeXLarge
                                                font.weight: Font.Bold
                                            }
                                            StyledText {
                                                anchors.horizontalCenter: parent.horizontalCenter
                                                text: root.devices.length === 1 ? "Phone" : "Phones"
                                                color: root.mutedColor
                                                font.pixelSize: Theme.fontSizeSmall
                                            }
                                        }
                                    }

                                    // Files
                                    Rectangle {
                                        width: (parent.width - 20) / 3
                                        height: 78
                                        radius: 18
                                        color: root.cardColor
                                        border.width: 1
                                        border.color: root.css(root.textColor, 0.08)

                                        Column {
                                            anchors.centerIn: parent
                                            spacing: 2
                                            StyledText {
                                                anchors.horizontalCenter: parent.horizontalCenter
                                                text: root.recent.length
                                                color: root.accentColor
                                                font.pixelSize: Theme.fontSizeXLarge
                                                font.weight: Font.Bold
                                            }
                                            StyledText {
                                                anchors.horizontalCenter: parent.horizontalCenter
                                                text: "Recent"
                                                color: root.mutedColor
                                                font.pixelSize: Theme.fontSizeSmall
                                            }
                                        }
                                    }

                                    // Service
                                    Rectangle {
                                        width: (parent.width - 20) / 3
                                        height: 78
                                        radius: 18
                                        color: root.cardColor
                                        border.width: 1
                                        border.color: root.css(root.textColor, 0.08)

                                        Column {
                                            anchors.centerIn: parent
                                            spacing: 2
                                            StyledText {
                                                anchors.horizontalCenter: parent.horizontalCenter
                                                text: "●"
                                                color: root.accentColor
                                                font.pixelSize: Theme.fontSizeMedium
                                            }
                                            StyledText {
                                                anchors.horizontalCenter: parent.horizontalCenter
                                                text: "Online"
                                                color: root.mutedColor
                                                font.pixelSize: Theme.fontSizeSmall
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ==============================================
                        // TAB 1: PAIR
                        // ==============================================
                        Flickable {
                            id: pairView
                            anchors.fill: parent
                            visible: opacity > 0.01
                            opacity: root.activeTab === 1 ? 1 : 0
                            contentWidth: width
                            contentHeight: pairCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds
                            Behavior on opacity { NumberAnimation { duration: 170 } }

                            onVisibleChanged: {
                                if (visible && root.editingName) {
                                    nameInput.text = root.nameDraft;
                                    nameInput.forceActiveFocus();
                                }
                            }

                            Connections {
                                target: root
                                function onEditingNameChanged() {
                                    if (root.editingName) {
                                        nameInput.text = root.nameDraft;
                                        nameInput.forceActiveFocus();
                                    }
                                }
                            }

                            Column {
                                id: pairCol
                                width: pairView.width
                                spacing: 12

                                // Pairing code card
                                Rectangle {
                                    width: parent.width
                                    height: codeCol.implicitHeight + 32
                                    radius: 22
                                    color: root.cardColor
                                    border.width: 1
                                    border.color: root.css(root.accentColor, 0.18 + 0.30 * root.codeFlash)

                                    Rectangle {
                                        anchors.fill: parent
                                        radius: parent.radius
                                        color: root.accentColor
                                        opacity: root.codeFlash * 0.14
                                    }

                                    Column {
                                        id: codeCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        anchors.verticalCenter: parent.verticalCenter
                                        spacing: 12

                                        Item {
                                            width: parent.width
                                            height: 20

                                            StyledText {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                text: "PAIRING CODE"
                                                color: root.mutedColor
                                                font.pixelSize: 10
                                                font.weight: Font.Bold
                                                font.letterSpacing: 1.6
                                            }

                                            StyledText {
                                                id: actionMsgText
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                visible: root.actionMsg !== ""
                                                text: root.actionMsg
                                                color: root.accentColor
                                                font.pixelSize: Theme.fontSizeSmall
                                                elide: Text.ElideLeft
                                                width: Math.min(parent.width * 0.55, actionMsgText.implicitWidth)
                                            }
                                        }

                                        Row {
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            spacing: 6

                                            Repeater {
                                                model: 6
                                                Rectangle {
                                                    width: 44
                                                    height: 56
                                                    radius: 13
                                                    color: root.css(root.accentColor, 0.09 + 0.10 * root.codeFlash)
                                                    border.width: 1
                                                    border.color: root.css(root.accentColor, 0.30 + 0.45 * root.codeFlash)
                                                    scale: 1.0 + 0.06 * root.codeFlash

                                                    StyledText {
                                                        anchors.centerIn: parent
                                                        text: root.pairCode.charAt(index) || "•"
                                                        color: root.accentColor
                                                        font.pixelSize: 28
                                                        font.weight: Font.Bold
                                                        font.family: "monospace"
                                                    }
                                                }
                                            }
                                        }

                                        Row {
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            spacing: 8

                                            // New code
                                            Rectangle {
                                                id: newCodeBtn
                                                width: newCodeLbl.implicitWidth + 32
                                                height: 38
                                                radius: 19
                                                color: root.css(root.accentColor, newCodeMouse.containsMouse ? 0.26 : 0.16)
                                                border.width: 1
                                                border.color: root.css(root.accentColor, newCodeMouse.containsMouse ? 0.60 : 0.35)
                                                scale: newCodeMouse.pressed ? 0.96 : 1.0
                                                Behavior on scale { NumberAnimation { duration: 90 } }
                                                Behavior on color { ColorAnimation { duration: 130 } }

                                                StyledText {
                                                    id: newCodeLbl
                                                    anchors.centerIn: parent
                                                    text: "New code"
                                                    color: root.accentColor
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    font.weight: Font.Bold
                                                }

                                                MouseArea {
                                                    id: newCodeMouse
                                                    anchors.fill: parent
                                                    hoverEnabled: true
                                                    cursorShape: Qt.PointingHandCursor
                                                    onClicked: root.newCode()
                                                }
                                            }

                                            // Copy code
                                            Rectangle {
                                                id: copyBtn
                                                width: copyLbl.implicitWidth + 32
                                                height: 38
                                                radius: 19
                                                color: root.css(root.textColor, copyMouse.containsMouse ? 0.11 : 0.06)
                                                border.width: 1
                                                border.color: root.css(root.textColor, copyMouse.containsMouse ? 0.24 : 0.12)
                                                scale: copyMouse.pressed ? 0.96 : 1.0
                                                Behavior on scale { NumberAnimation { duration: 90 } }
                                                Behavior on color { ColorAnimation { duration: 130 } }

                                                StyledText {
                                                    id: copyLbl
                                                    anchors.centerIn: parent
                                                    text: root.copied ? "Copied ✓" : "Copy code"
                                                    color: root.copied ? root.accentColor : root.textColor
                                                    font.pixelSize: Theme.fontSizeSmall
                                                }

                                                MouseArea {
                                                    id: copyMouse
                                                    anchors.fill: parent
                                                    hoverEnabled: true
                                                    cursorShape: Qt.PointingHandCursor
                                                    onClicked: root.copyCode()
                                                }
                                            }
                                        }

                                        StyledText {
                                            width: parent.width
                                            horizontalAlignment: Text.AlignHCenter
                                            text: "On your phone: open NearDrop, tap Pair device, pick this PC and type this code. Both devices must use the same Wi-Fi."
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                    }
                                }

                                // This PC card
                                Rectangle {
                                    width: parent.width
                                    height: pcCol.implicitHeight + 30
                                    radius: 22
                                    color: root.cardColor
                                    border.width: 1
                                    border.color: root.css(root.textColor, 0.08)

                                    Column {
                                        id: pcCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        anchors.verticalCenter: parent.verticalCenter
                                        spacing: 8

                                        StyledText {
                                            text: "THIS PC"
                                            color: root.mutedColor
                                            font.pixelSize: 10
                                            font.weight: Font.Bold
                                            font.letterSpacing: 1.6
                                        }

                                        // Read mode
                                        Item {
                                            visible: !root.editingName
                                            width: parent.width
                                            height: 34

                                            StyledText {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                anchors.right: renameBtn.left
                                                anchors.rightMargin: 10
                                                text: root.pcName
                                                color: root.textColor
                                                font.pixelSize: Theme.fontSizeMedium
                                                font.weight: Font.Bold
                                                elide: Text.ElideRight
                                            }

                                            Rectangle {
                                                id: renameBtn
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                width: renameLbl.implicitWidth + 24
                                                height: 30
                                                radius: 15
                                                color: root.css(root.textColor, renameMouse.containsMouse ? 0.12 : 0.06)
                                                border.width: 1
                                                border.color: root.css(root.textColor, 0.12)

                                                StyledText {
                                                    id: renameLbl
                                                    anchors.centerIn: parent
                                                    text: "Rename"
                                                    color: root.textColor
                                                    font.pixelSize: Theme.fontSizeSmall
                                                }

                                                MouseArea {
                                                    id: renameMouse
                                                    anchors.fill: parent
                                                    hoverEnabled: true
                                                    cursorShape: Qt.PointingHandCursor
                                                    onClicked: root.beginRename()
                                                }
                                            }
                                        }

                                        // Edit mode
                                        Row {
                                            visible: root.editingName
                                            width: parent.width
                                            spacing: 8

                                            Rectangle {
                                                width: parent.width - saveBtn.width - 8
                                                height: 42
                                                radius: 12
                                                color: root.css(root.textColor, 0.06)
                                                border.width: 1
                                                border.color: nameInput.activeFocus ? root.css(root.accentColor, 0.65) : root.css(root.textColor, 0.16)

                                                TextInput {
                                                    id: nameInput
                                                    anchors.fill: parent
                                                    anchors.leftMargin: 12
                                                    anchors.rightMargin: 12
                                                    verticalAlignment: TextInput.AlignVCenter
                                                    color: root.textColor
                                                    selectionColor: root.css(root.accentColor, 0.35)
                                                    selectedTextColor: root.textColor
                                                    font.pixelSize: Theme.fontSizeMedium
                                                    selectByMouse: true
                                                    clip: true
                                                    maximumLength: 48
                                                    text: root.nameDraft
                                                    onTextEdited: root.nameDraft = text
                                                    onAccepted: root.saveName()
                                                    Keys.onEscapePressed: {
                                                        root.editingName = false;
                                                        root.nameMsg = "";
                                                    }
                                                }
                                            }

                                            Rectangle {
                                                id: saveBtn
                                                width: saveLbl.implicitWidth + 30
                                                height: 42
                                                radius: 12
                                                color: root.css(root.accentColor, saveMouse.containsMouse ? 0.30 : 0.20)
                                                border.width: 1
                                                border.color: root.css(root.accentColor, 0.45)
                                                scale: saveMouse.pressed ? 0.96 : 1.0
                                                Behavior on scale { NumberAnimation { duration: 90 } }

                                                StyledText {
                                                    id: saveLbl
                                                    anchors.centerIn: parent
                                                    text: "Save"
                                                    color: root.accentColor
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    font.weight: Font.Bold
                                                }

                                                MouseArea {
                                                    id: saveMouse
                                                    anchors.fill: parent
                                                    hoverEnabled: true
                                                    cursorShape: Qt.PointingHandCursor
                                                    onClicked: root.saveName()
                                                }
                                            }
                                        }

                                        StyledText {
                                            visible: root.nameMsg !== ""
                                            width: parent.width
                                            text: root.nameMsg
                                            color: root.nameErr ? root.dangerColor : root.accentColor
                                            font.pixelSize: Theme.fontSizeSmall
                                        }

                                        StyledText {
                                            width: parent.width
                                            text: "NearDrop " + root.versionText + " · " + root.receiveDir
                                            color: root.css(root.textColor, 0.38)
                                            font.pixelSize: Theme.fontSizeSmall
                                            elide: Text.ElideMiddle
                                        }
                                    }
                                }

                                // Paired phones card
                                Rectangle {
                                    width: parent.width
                                    height: pairedCol.implicitHeight + 30
                                    radius: 22
                                    color: root.cardColor
                                    border.width: 1
                                    border.color: root.css(root.textColor, 0.08)

                                    Column {
                                        id: pairedCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        anchors.verticalCenter: parent.verticalCenter
                                        spacing: 8

                                        Item {
                                            width: parent.width
                                            height: 18

                                            StyledText {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                text: "PAIRED PHONES"
                                                color: root.mutedColor
                                                font.pixelSize: 10
                                                font.weight: Font.Bold
                                                font.letterSpacing: 1.6
                                            }

                                            StyledText {
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                text: root.devices.length
                                                color: root.mutedColor
                                                font.pixelSize: Theme.fontSizeSmall
                                                font.weight: Font.Bold
                                            }
                                        }

                                        StyledText {
                                            visible: root.devices.length === 0
                                            width: parent.width
                                            text: "No phones paired yet. Type the code above in the NearDrop app on your phone."
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }

                                        Repeater {
                                            model: root.devices

                                            Column {
                                                width: pairedCol.width
                                                spacing: 8

                                                Item {
                                                    width: parent.width
                                                    height: 40

                                                    Rectangle {
                                                        id: phoneAvatar
                                                        anchors.left: parent.left
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        width: 34
                                                        height: 34
                                                        radius: 12
                                                        color: root.css(root.accentColor, 0.12)
                                                        border.width: 1
                                                        border.color: root.css(root.accentColor, 0.22)

                                                        StyledText {
                                                            anchors.centerIn: parent
                                                            text: (modelData.name || "P").charAt(0).toUpperCase()
                                                            color: root.accentColor
                                                            font.pixelSize: Theme.fontSizeMedium
                                                            font.weight: Font.Bold
                                                        }
                                                    }

                                                    Column {
                                                        anchors.left: phoneAvatar.right
                                                        anchors.leftMargin: 10
                                                        anchors.right: unpairBtn.left
                                                        anchors.rightMargin: 8
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        spacing: 0

                                                        StyledText {
                                                            width: parent.width
                                                            text: modelData.name || "Phone"
                                                            color: root.textColor
                                                            font.pixelSize: Theme.fontSizeMedium
                                                            font.weight: Font.Medium
                                                            elide: Text.ElideRight
                                                        }
                                                        StyledText {
                                                            width: parent.width
                                                            text: modelData.paired_at ? ("Paired " + Qt.formatDateTime(new Date(modelData.paired_at * 1000), "dd/MM yyyy")) : "Paired"
                                                            color: root.mutedColor
                                                            font.pixelSize: Theme.fontSizeSmall
                                                            elide: Text.ElideRight
                                                        }
                                                    }

                                                    Rectangle {
                                                        id: unpairBtn
                                                        anchors.right: parent.right
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        width: unpairLbl.implicitWidth + 22
                                                        height: 30
                                                        radius: 15
                                                        color: root.css(unpairMouse.containsMouse ? root.dangerColor : root.textColor, unpairMouse.containsMouse ? 0.14 : 0.05)
                                                        border.width: 1
                                                        border.color: root.css(unpairMouse.containsMouse ? root.dangerColor : root.textColor, unpairMouse.containsMouse ? 0.45 : 0.12)
                                                        Behavior on color { ColorAnimation { duration: 130 } }

                                                        StyledText {
                                                            id: unpairLbl
                                                            anchors.centerIn: parent
                                                            text: "Unpair"
                                                            color: unpairMouse.containsMouse ? root.dangerColor : root.mutedColor
                                                            font.pixelSize: Theme.fontSizeSmall
                                                        }

                                                        MouseArea {
                                                            id: unpairMouse
                                                            anchors.fill: parent
                                                            hoverEnabled: true
                                                            cursorShape: Qt.PointingHandCursor
                                                            onClicked: root.unpairDevice(modelData)
                                                        }
                                                    }
                                                }

                                                Rectangle {
                                                    visible: index < root.devices.length - 1
                                                    width: parent.width
                                                    height: 1
                                                    color: root.css(root.textColor, 0.07)
                                                }
                                            }
                                        }
                                    }
                                }

                                StyledText {
                                    width: parent.width
                                    horizontalAlignment: Text.AlignHCenter
                                    text: "Tip: share a photo from your gallery, pick NearDrop and swipe up."
                                    color: root.css(root.textColor, 0.32)
                                    font.pixelSize: Theme.fontSizeSmall
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        // ==============================================
                        // TAB 2: FILES
                        // ==============================================
                        Item {
                            anchors.fill: parent
                            visible: opacity > 0.01
                            opacity: root.activeTab === 2 ? 1 : 0
                            Behavior on opacity { NumberAnimation { duration: 170 } }

                            Item {
                                id: filesHeader
                                width: parent.width
                                height: 34

                                StyledText {
                                    anchors.left: parent.left
                                    anchors.verticalCenter: parent.verticalCenter
                                    text: "Received files"
                                    color: root.textColor
                                    font.pixelSize: Theme.fontSizeMedium
                                    font.weight: Font.Bold
                                }

                                Row {
                                    anchors.right: parent.right
                                    anchors.verticalCenter: parent.verticalCenter
                                    spacing: 8

                                    Rectangle {
                                        width: refreshLbl.implicitWidth + 22
                                        height: 30
                                        radius: 15
                                        color: root.css(root.textColor, refreshMouse.containsMouse ? 0.12 : 0.05)
                                        border.width: 1
                                        border.color: root.css(root.textColor, 0.12)

                                        StyledText {
                                            id: refreshLbl
                                            anchors.centerIn: parent
                                            text: "Refresh"
                                            color: root.mutedColor
                                            font.pixelSize: Theme.fontSizeSmall
                                        }

                                        MouseArea {
                                            id: refreshMouse
                                            anchors.fill: parent
                                            hoverEnabled: true
                                            cursorShape: Qt.PointingHandCursor
                                            onClicked: root.refresh()
                                        }
                                    }

                                    Rectangle {
                                        width: openLbl.implicitWidth + 22
                                        height: 30
                                        radius: 15
                                        color: root.css(root.accentColor, openMouse.containsMouse ? 0.28 : 0.16)
                                        border.width: 1
                                        border.color: root.css(root.accentColor, openMouse.containsMouse ? 0.58 : 0.35)

                                        StyledText {
                                            id: openLbl
                                            anchors.centerIn: parent
                                            text: "Open folder"
                                            color: root.accentColor
                                            font.pixelSize: Theme.fontSizeSmall
                                            font.weight: Font.Bold
                                        }

                                        MouseArea {
                                            id: openMouse
                                            anchors.fill: parent
                                            hoverEnabled: true
                                            cursorShape: Qt.PointingHandCursor
                                            onClicked: root.openPath(root.receiveDir)
                                        }
                                    }
                                }
                            }

                            // Empty state
                            Rectangle {
                                visible: root.recent.length === 0
                                anchors.top: filesHeader.bottom
                                anchors.topMargin: 10
                                anchors.left: parent.left
                                anchors.right: parent.right
                                height: 190
                                radius: 20
                                color: root.cardColor
                                border.width: 1
                                border.color: root.css(root.textColor, 0.08)

                                Column {
                                    anchors.centerIn: parent
                                    spacing: 6

                                    StyledText {
                                        anchors.horizontalCenter: parent.horizontalCenter
                                        text: "↑"
                                        color: root.css(root.accentColor, 0.70)
                                        font.pixelSize: 34
                                        font.weight: Font.Bold
                                    }
                                    StyledText {
                                        anchors.horizontalCenter: parent.horizontalCenter
                                        text: "Nothing received yet"
                                        color: root.textColor
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                    }
                                    StyledText {
                                        anchors.horizontalCenter: parent.horizontalCenter
                                        width: Math.min(280, filesHeader.width - 40)
                                        horizontalAlignment: Text.AlignHCenter
                                        text: "Share a photo from your gallery, pick NearDrop and swipe up."
                                        color: root.mutedColor
                                        font.pixelSize: Theme.fontSizeSmall
                                        wrapMode: Text.WordWrap
                                    }
                                }
                            }

                            // File list
                            Flickable {
                                id: filesScroll
                                visible: root.recent.length > 0
                                anchors.top: filesHeader.bottom
                                anchors.topMargin: 10
                                anchors.left: parent.left
                                anchors.right: parent.right
                                anchors.bottom: parent.bottom
                                contentWidth: width
                                contentHeight: filesCol.height
                                clip: true
                                boundsBehavior: Flickable.StopAtBounds

                                Column {
                                    id: filesCol
                                    width: filesScroll.width
                                    spacing: 8

                                    Repeater {
                                        model: root.recent

                                        Rectangle {
                                            id: fileRow
                                            width: filesCol.width
                                            height: 64
                                            radius: 16
                                            color: fileMouse.containsMouse ? root.css(root.textColor, 0.09) : root.css(root.textColor, 0.045)
                                            border.width: 1
                                            border.color: fileMouse.containsMouse ? root.css(root.accentColor, 0.42) : root.css(root.textColor, 0.07)
                                            scale: fileMouse.pressed ? 0.985 : 1.0
                                            Behavior on scale { NumberAnimation { duration: 90 } }
                                            Behavior on color { ColorAnimation { duration: 130 } }

                                            Row {
                                                id: fileContent
                                                anchors.left: parent.left
                                                anchors.leftMargin: 10
                                                anchors.right: parent.right
                                                anchors.rightMargin: 12
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 10

                                                Rectangle {
                                                    width: 46
                                                    height: 46
                                                    radius: 11
                                                    color: root.innerColor
                                                    border.width: 1
                                                    border.color: root.css(root.textColor, 0.07)
                                                    clip: true

                                                    Image {
                                                        anchors.fill: parent
                                                        visible: modelData.is_image === true
                                                        source: modelData.is_image === true ? root.pathToUrl(modelData.path) : ""
                                                        fillMode: Image.PreserveAspectCrop
                                                        asynchronous: true
                                                        cache: false
                                                    }

                                                    StyledText {
                                                        anchors.centerIn: parent
                                                        visible: modelData.is_image !== true
                                                        text: "↑"
                                                        color: root.css(root.accentColor, 0.75)
                                                        font.pixelSize: Theme.fontSizeLarge
                                                        font.weight: Font.Bold
                                                    }
                                                }

                                                Column {
                                                    width: fileContent.width - 46 - 10 - chevron.width - 10
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    spacing: 2

                                                    StyledText {
                                                        width: parent.width
                                                        text: modelData.name || "file"
                                                        color: root.textColor
                                                        font.pixelSize: Theme.fontSizeSmall
                                                        font.weight: Font.Medium
                                                        elide: Text.ElideMiddle
                                                    }

                                                    StyledText {
                                                        width: parent.width
                                                        text: (modelData.from ? modelData.from + " · " : "") + root.formatTime(modelData.at) + (modelData.size ? " · " + root.formatSize(modelData.size) : "")
                                                        color: root.mutedColor
                                                        font.pixelSize: Theme.fontSizeSmall
                                                        elide: Text.ElideRight
                                                    }
                                                }

                                                StyledText {
                                                    id: chevron
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    text: "›"
                                                    color: root.css(root.accentColor, 0.75)
                                                    font.pixelSize: Theme.fontSizeLarge
                                                    font.weight: Font.Bold
                                                }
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

                                    StyledText {
                                        width: filesCol.width
                                        horizontalAlignment: Text.AlignHCenter
                                        text: root.receiveDir
                                        color: root.css(root.textColor, 0.32)
                                        font.pixelSize: Theme.fontSizeSmall
                                        elide: Text.ElideMiddle
                                        topPadding: 6
                                        bottomPadding: 8
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
