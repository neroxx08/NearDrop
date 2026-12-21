import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets
import qs.Modules.Plugins

// NearDrop popout: Material 3 Expressive tabs (Send, Receive, optional Device,
// Settings) with a sliding pill indicator and a live notice strip.
PopoutComponent {
    id: pop

    property var status: ({})
    property var nearby: []
    property bool nearbyBusy: false
    property bool online: true
    property string notice: ""
    property string updatePhase: "idle"
    property bool starsEnabled: true
    property real starDensity: 1.0
    property real starSpeed: 1.0
    property bool appearGlow: true
    property bool appearMotion: true
    property bool appearTrail: true
    property bool appearTabAnimation: true
    property real cornerAmount: 0.5
    property color accentColor: Theme.primary
    property real viewportHeight: 500

    property string activeTab: "send"
    property string starsBurstKey: ""
    property string feedbackNote: ""

    property string nameDraft: ""
    property bool nameDirty: false

    // First-run device check (capabilities loading + summary).
    property var capabilitiesData: ({})
    property bool capabilitiesLoading: false
    property string capabilitiesError: ""
    property bool capabilitiesChecked: true
    property bool deviceCheckOpen: false
    property bool deviceCheckAutoOpened: false
    property var checkItems: []
    property var checkProtocols: []
    property int checkRevealed: 0
    property bool checkFinished: false
    property bool checkFailed: false
    readonly property real checkProgress: checkItems.length > 0
        ? Math.min(1, checkRevealed / checkItems.length)
        : (checkFinished ? 1 : 0)

    signal resolveRequest(string id, string decision)
    signal trustDevice(string deviceId, string name, string kind, string decision)
    signal sendTo(string deviceId)
    signal refresh()
    signal refreshNearby()
    signal pickFiles()
    signal pickSendFolder()
    signal removeStaged(string path)
    signal clearStaged()
    signal openPath(string path)
    signal renamePc(string name)
    signal pickReceiveFolder()
    signal checkUpdate()
    signal updateNow()
    signal setUpdateBeta(bool enabled)
    signal setExperimental(bool enabled)
    signal setExperiment(string experimentId, bool enabled)
    signal setAppearance(var patch)
    signal reloadPlugin()
    signal dismissNotice()
    signal loadCapabilities()
    signal finishCapabilities()

    readonly property var safeStatus: status || ({})
    readonly property var appearanceInfo: safeStatus.appearance || ({})
    readonly property bool animationsOn: appearMotion && !Theme.reduceMotion
    readonly property bool glowOn: appearGlow && appearMotion && !Theme.reduceMotion
    readonly property real cornerScale: 0.35 + Math.max(0.0, Math.min(1.0, cornerAmount)) * 1.3
    readonly property real cornerRadiusL: Math.round(Theme.cornerRadiusL * cornerScale)
    readonly property real cornerRadiusM: Math.round(Theme.cornerRadiusM * cornerScale)
    readonly property real cornerRadiusSmall: Math.round(Theme.cornerRadiusSmall * cornerScale)

    function updateAppearance(patch) {
        if (patch && typeof patch === "object")
            setAppearance(patch);
    }
    readonly property var transfer: safeStatus.transfer || ({})
    readonly property var sendJob: safeStatus.send || ({})
    readonly property var lastDone: safeStatus.last_done || ({})
    readonly property var requests: {
        var list = safeStatus.requests;
        if (list && list.length !== undefined)
            return list;
        return safeStatus.request ? [safeStatus.request] : [];
    }
    readonly property var staged: safeStatus.staged || []
    readonly property var trustList: safeStatus.trusted || []
    readonly property var blockedList: safeStatus.blocked || []
    readonly property var recentList: safeStatus.recent || []
    readonly property var updateInfo: safeStatus.update || ({})
    readonly property var updateLast: updateInfo.last || ({})
    readonly property var prepareInfo: safeStatus.prepare || ({})
    readonly property var experiments: safeStatus.experiments || ({})
    readonly property var clipInfo: safeStatus.clip || ({})
    readonly property var pluginInfo: safeStatus.plugin || ({})
    readonly property string deviceName: safeStatus.name || "NearDrop PC"
    readonly property var addresses: safeStatus.addresses || []
    readonly property string version: safeStatus.version || ""
    readonly property int port: Number(safeStatus.port) || 8787
    readonly property string receiveDir: safeStatus.receive_dir || ""
    readonly property bool receiving: transfer.active === true
    readonly property bool sending: sendJob.active === true
    readonly property bool sendWaiting: sendJob.waiting === true
    readonly property bool hasSendResult: !sending && (sendJob.error || sendJob.done === true)
    readonly property bool updateInstalling: updateInfo.installing === true || updateLast.running === true
    readonly property bool updateChecking: updateInfo.checking === true
    readonly property bool updateBusy: updateChecking || updateInstalling || updatePhase === "checking" || updatePhase === "installing"
    readonly property bool pluginMismatch: online && ((pluginInfo.version && pluginInfo.version !== version) || pluginInfo.complete === false)
    readonly property bool canSaveName: nameDirty && nameDraft.trim().length > 0 && nameDraft.trim() !== deviceName
    readonly property string requestsSig: {
        var parts = [];
        for (var i = 0; i < requests.length; i++)
            parts.push(String(requests[i].id || i));
        return parts.join("|");
    }

    headerText: "NearDrop"
    detailsText: online
        ? "AirDrop-like transfers between this PC and Android over Wi-Fi."
        : "NearDrop service is offline. Start it: systemctl --user start neardropd. Not installed? Run ./install.sh, then ./install.sh doctor."
    headerActions: Component {
        DButton {
            text: "Refresh"
            iconName: "refresh"
            variant: "tonal"
            buttonHeight: 34
            busy: pop.nearbyBusy
            onClicked: {
                pop.refresh();
                pop.refreshNearby();
            }
        }
    }

    Component.onCompleted: {
        nameDraft = deviceName;
        if (requests.length > 0)
            activeTab = "receive";
    }

    onVisibleChanged: {
        if (visible)
            maybeAutoOpenDeviceCheck();
    }

    onOnlineChanged: {
        if (visible && online)
            maybeAutoOpenDeviceCheck();
        if (!online && deviceCheckOpen && checkItems.length === 0)
            checkFailed = true;
    }

    onSafeStatusChanged: {
        if (visible)
            maybeAutoOpenDeviceCheck();
    }

    onCapabilitiesDataChanged: {
        if (!deviceCheckOpen)
            return;
        var items = capabilitiesData && capabilitiesData.items ? capabilitiesData.items : [];
        if (items.length === 0)
            return;
        checkItems = items;
        checkProtocols = capabilitiesData.protocols || [];
        checkRevealed = 0;
        checkFinished = false;
        checkFailed = false;
        revealTimer.restart();
    }

    onCapabilitiesErrorChanged: {
        if (deviceCheckOpen && capabilitiesError.length > 0 && checkItems.length === 0)
            checkFailed = true;
    }

    onCapabilitiesLoadingChanged: {
        if (deviceCheckOpen && capabilitiesLoading)
            checkFailed = false;
    }

    onDeviceNameChanged: {
        if (nameDraft.trim() === deviceName) {
            nameDirty = false;
        } else if (!nameDirty) {
            nameDraft = deviceName;
        }
    }

    onRequestsSigChanged: {
        if (requestsSig.length > 0) {
            activeTab = "receive";
            starsBurstKey = "req-" + requestsSig + "-" + Date.now();
        }
    }

    onActiveTabChanged: {
        if (activeTab === "receive")
            starsBurstKey = "tab-" + Date.now();
    }

    onExperimentsChanged: {
        // The Device tab only exists while the "device_tab" experiment is on.
        if (activeTab === "device" && !experimentOn("device_tab"))
            activeTab = "settings";
    }

    // ------------------------------------------------------------------
    // Experimental features (Labs) and test feedback
    // ------------------------------------------------------------------

    function experimentOn(id) {
        return experiments.enabled === true && (experiments.active || []).indexOf(id) >= 0;
    }

    function isBetaVersion() {
        var v = String(version || "").toLowerCase();
        return v.indexOf("-beta") >= 0 || v.indexOf("-rc") >= 0;
    }

    function openFeedbackUrl(title, body, labels) {
        // Only labels that exist in the repository: unknown labels are ignored by GitHub.
        var url = "https://github.com/neroxx08/NearDrop/issues/new"
            + "?title=" + encodeURIComponent(title)
            + "&body=" + encodeURIComponent(body)
            + (labels && labels.length > 0 ? "&labels=" + encodeURIComponent(labels) : "");
        var opened = Qt.openUrlExternally(url);
        feedbackNote = opened
            ? "Opening GitHub in your browser. Review the issue before submitting."
            : "Could not open a browser.";
        return opened;
    }

    function reportExperiment(expId) {
        var item = null;
        var items = experiments.items || [];
        for (var i = 0; i < items.length; i++)
            if (items[i].id === expId)
                item = items[i];
        if (!item)
            return;
        var title = (isBetaVersion() ? "[Beta] " : "[Experimental] ") + item.name + ": bug report";
        var lines = [
            "### What happened",
            "Describe what worked, what broke, or what should change.",
            "",
            "### Test details",
            "- Type: Experimental feature feedback",
            "- Experiment: " + item.name + " (" + item.id + ")",
            "- Version: " + (version || "?"),
            "- Channel: " + (isBetaVersion() ? "beta" : "stable"),
            "- Beta channel option: " + (updateInfo.beta === true ? "on" : "off"),
            "- Experimental features option: " + (experiments.enabled === true ? "on" : "off"),
            "- System: Linux (DMS widget)",
            "- PC: " + (deviceName || "NearDrop PC")
        ];
        openFeedbackUrl(title, lines.join("\n"), "bug");
    }

    function sendBetaFeedback() {
        var title = "[Beta] Feedback on NearDrop " + (version || "");
        var lines = [
            "### What worked, what broke, or what should change",
            "",
            "### Test details",
            "- Type: Beta feedback",
            "- Version: " + (version || "?"),
            "- Channel: " + (isBetaVersion() ? "beta" : "stable"),
            "- Beta channel option: " + (updateInfo.beta === true ? "on" : "off"),
            "- System: Linux (DMS widget)",
            "- PC: " + (deviceName || "NearDrop PC")
        ];
        openFeedbackUrl(title, lines.join("\n"), "bug");
    }

    function changeTab(id) {
        if (activeTab !== id)
            activeTab = id;
    }

    // ------------------------------------------------------------------
    // Device check: loading screen, capability reveal and summary
    // ------------------------------------------------------------------

    function openDeviceCheck() {
        deviceCheckOpen = true;
        checkItems = [];
        checkProtocols = [];
        checkRevealed = 0;
        checkFinished = false;
        checkFailed = false;
        revealTimer.stop();
        if (!online) {
            checkFailed = true;
            return;
        }
        loadCapabilities();
    }

    function retryDeviceCheck() {
        openDeviceCheck();
    }

    function closeDeviceCheck() {
        revealTimer.stop();
        deviceCheckOpen = false;
    }

    function markDeviceCheckDone() {
        revealTimer.stop();
        deviceCheckOpen = false;
        finishCapabilities();
    }

    function maybeAutoOpenDeviceCheck() {
        if (deviceCheckAutoOpened || deviceCheckOpen)
            return;
        if (!online || !safeStatus || Object.keys(safeStatus).length === 0)
            return;
        if (safeStatus.capabilities && safeStatus.capabilities.checked === true)
            return;
        deviceCheckAutoOpened = true;
        openDeviceCheck();
    }

    Timer {
        id: revealTimer
        interval: 320
        repeat: true
        onTriggered: {
            if (!pop.deviceCheckOpen) {
                stop();
                return;
            }
            if (pop.checkRevealed < pop.checkItems.length)
                pop.checkRevealed += 1;
            if (pop.checkRevealed >= pop.checkItems.length) {
                stop();
                pop.checkFinished = true;
            }
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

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

    function fmtSpeed(bytesPerSec) {
        var n = Number(bytesPerSec) || 0;
        if (n <= 0)
            return "";
        var units = ["B/s", "KB/s", "MB/s", "GB/s"];
        var index = 0;
        while (n >= 1024 && index < units.length - 1) {
            n /= 1024;
            index++;
        }
        return (index === 0 ? n.toFixed(0) : n.toFixed(1)) + " " + units[index];
    }

    function relTime(seconds) {
        var sec = Number(seconds) || 0;
        if (sec <= 0)
            return "";
        var delta = Math.max(0, Date.now() / 1000 - sec);
        if (delta < 60)
            return "just now";
        if (delta < 3600)
            return Math.floor(delta / 60) + " min ago";
        if (delta < 86400)
            return Math.floor(delta / 3600) + " h ago";
        return Math.floor(delta / 86400) + " d ago";
    }

    function kindLabel(kind) {
        return kind === "pc" ? "PC" : "Android phone";
    }

    function kindIcon(kind) {
        return kind === "pc" ? "computer" : "phone_android";
    }

    function fileIcon(item) {
        if (!item)
            return "description";
        if (item.is_dir || item.mime === "inode/directory")
            return "folder";
        if (item.is_image)
            return "image";
        var mime = String(item.mime || "");
        if (mime.indexOf("video/") === 0)
            return "movie";
        if (mime.indexOf("audio/") === 0)
            return "music_note";
        return "description";
    }

    function percentText(value) {
        var n = Number(value);
        if (isNaN(n))
            return "0%";
        return Math.round(Math.max(0, Math.min(100, n))) + "%";
    }

    function receivePercent() {
        var p = transfer.overall_percent;
        if (p === null || p === undefined)
            p = transfer.percent;
        return Number(p) || 0;
    }

    function sendPercent() {
        return Number(sendJob.percent) || 0;
    }

    function sendErrorText(raw) {
        var text = String(raw || "");
        if (!text)
            return "";
        var key = text.toLowerCase();
        if (key.indexOf("blocked") >= 0)
            return "Blocked on the phone.";
        if (key.indexOf("declined") >= 0)
            return "Declined on the phone.";
        if (key.indexOf("expired") >= 0)
            return "The request expired on the phone. Try again.";
        if (key.indexOf("no answer") >= 0)
            return "No answer from the phone. Accept the request on the phone.";
        if (key.indexOf("not trusted") >= 0)
            return "This phone no longer trusts this PC. Send again to ask.";
        if (key.indexOf("needs the new") >= 0)
            return "Update NearDrop on the phone first.";
        return text.charAt(0).toUpperCase() + text.slice(1) + (text.endsWith(".") ? "" : ".");
    }

    function requestDetail(req) {
        var parts = [];
        if (req.first_file)
            parts.push(req.first_file);
        if (Number(req.bytes) > 0)
            parts.push(fmtBytes(req.bytes));
        return parts.join(" · ");
    }

    function receiveDetail() {
        var parts = [percentText(receivePercent())];
        var received = Number(transfer.received) || 0;
        var size = Number(transfer.size) || 0;
        parts.push(size > 0 ? fmtBytes(received) + " / " + fmtBytes(size) : fmtBytes(received));
        var speed = fmtSpeed(transfer.speed);
        if (speed)
            parts.push(speed);
        if (Number(transfer.total) > 1)
            parts.push("File " + (Number(transfer.index) || 1) + " of " + Number(transfer.total));
        if (transfer.from)
            parts.push("from " + transfer.from);
        return parts.join(" · ");
    }

    function recentDetail(item) {
        var parts = [];
        if (item.from)
            parts.push("from " + item.from);
        if (item.mime === "inode/directory")
            parts.push((Number(item.files) || 0) + (item.files === 1 ? " file" : " files"));
        else if (Number(item.size) > 0)
            parts.push(fmtBytes(item.size));
        var when = relTime(item.at);
        if (when)
            parts.push(when);
        return parts.join(" · ");
    }

    function trustDetail(dev) {
        var parts = [kindLabel(dev.kind)];
        if (Number(dev.last_seen) > 0)
            parts.push("seen " + relTime(dev.last_seen));
        else if (Number(dev.added_at) > 0)
            parts.push("added " + relTime(dev.added_at));
        return parts.join(" · ");
    }

    function addressText() {
        if (addresses.length > 0)
            return deviceName + " · " + addresses.join(", ") + ":" + port;
        return deviceName + " · no Wi-Fi address (port " + port + ")";
    }

    function sendJobTitle() {
        if (sending) {
            if (sendWaiting)
                return "Waiting for " + (sendJob.to || "phone");
            return "Sending to " + (sendJob.to || "phone");
        }
        if (sendJob.error)
            return "Could not send";
        return "Sent to " + (sendJob.to || "phone");
    }

    function sendJobDetail() {
        if (sending) {
            if (sendWaiting)
                return "Accept the request on the phone.";
            var parts = [];
            if (sendJob.file)
                parts.push(sendJob.file);
            if (Number(sendJob.total) > 1)
                parts.push((Number(sendJob.index) || 1) + " of " + Number(sendJob.total));
            if (Number(sendJob.total_bytes) > 0)
                parts.push(fmtBytes(sendJob.sent) + " / " + fmtBytes(sendJob.total_bytes));
            else
                parts.push(fmtBytes(sendJob.sent));
            var speed = fmtSpeed(sendJob.speed);
            if (speed)
                parts.push(speed);
            return parts.join(" · ");
        }
        if (sendJob.error)
            return sendErrorText(sendJob.error);
        var name = sendJob.file || "";
        if (name && Number(sendJob.total_bytes) > 0)
            return name + " · " + fmtBytes(sendJob.total_bytes);
        return name;
    }

    function updateText() {
        if (updatePhase === "installing" || updateInstalling)
            return "Updating NearDrop… The service restarts during the install. The widget stays open and updates by itself.";
        if (updatePhase === "checking" || updateChecking)
            return "Looking for the latest NearDrop release…";
        if (updatePhase === "done")
            return "NearDrop updated. Service and widget files are up to date.";
        if (updatePhase === "error")
            return "The automatic update failed. Read the notice for details.";
        if (pluginMismatch)
            return "Widget files " + (pluginInfo.version ? "v" + pluginInfo.version : "missing") + " do not match the service v" + (version || "?") + ". Run ./install.sh plugin, then reload DMS.";
        if (updateLast && updateLast.running === false && updateLast.ok === false && updateLast.error)
            return "Last update failed: " + updateLast.error;
        if (updateInfo.available === true) {
            var size = Number(updateInfo.size) > 0 ? " (" + fmtBytes(updateInfo.size) + ")" : "";
            return "NearDrop " + (updateInfo.latest || "update") + " is available" + size + ". It installs by itself when no transfer or queue is running.";
        }
        if (updateInfo.error)
            return "Update check failed: " + updateInfo.error;
        if (Number(updateInfo.checked_at) > 0)
            return "NearDrop " + (version || "") + " is up to date" + (updateInfo.beta === true ? " (beta channel)." : ".");
        return "NearDrop updates itself automatically: service and widget files.";
    }

    function saveName() {
        if (!canSaveName)
            return;
        renamePc(nameDraft.trim());
    }

    // ------------------------------------------------------------------
            // Layout: tab bar + notice + the tab pages
    // ------------------------------------------------------------------

    Item {
        id: rootArea
        width: parent.width
        height: pop.viewportHeight

        // Soft animated accent sheen behind the tabs (off with reduced motion).
        StyledRect {
            id: sheen
            visible: pop.animationsOn && pop.glowOn
            z: -1
            y: 0
            width: rootArea.width * 0.45
            height: rootArea.height
            radius: pop.cornerRadiusL
            color: pop.accentColor
            opacity: 0.08
            x: -width

            NumberAnimation on x {
                running: sheen.visible && pop.visible
                loops: Animation.Infinite
                from: -sheen.width
                to: rootArea.width
                duration: 5200
                easing.type: Easing.InOutSine
            }
        }

        // Material 3 Expressive tab bar with sliding pill indicator
        StyledRect {
            id: tabBar
            x: 0
            y: 0
            width: parent.width
            height: 48
            radius: 24
            color: Theme.surfaceContainerHigh

            readonly property var tabs: {
                var list = [
                    { id: "send", label: "Send", icon: "send" },
                    { id: "receive", label: "Receive", icon: "download" }
                ];
                // Experimental Device tab: only shown while the "device_tab" experiment is on.
                if (pop.experimentOn("device_tab"))
                    list.push({ id: "device", label: "Device", icon: "devices" });
                list.push({ id: "settings", label: "Settings", icon: "settings" });
                return list;
            }
            readonly property int currentIndex: {
                for (var i = 0; i < tabs.length; i++) {
                    if (tabs[i].id === pop.activeTab)
                        return i;
                }
                return 0;
            }
            readonly property real tabWidth: tabs.length > 0 ? width / tabs.length : width

            // Pulsing glow behind the selected tab pill.
            StyledRect {
                id: tabGlow
                visible: pop.animationsOn && pop.glowOn
                x: indicator.x - 2
                y: indicator.y - 1
                width: indicator.width + 4
                height: indicator.height + 2
                radius: height / 2
                color: pop.accentColor
                opacity: 0.22

                SequentialAnimation on opacity {
                    running: tabGlow.visible
                    loops: Animation.Infinite
                    NumberAnimation {
                        from: 0.14
                        to: 0.38
                        duration: 1700
                        easing.type: Easing.InOutSine
                    }
                    NumberAnimation {
                        from: 0.38
                        to: 0.14
                        duration: 1700
                        easing.type: Easing.InOutSine
                    }
                }
            }

            StyledRect {
                id: indicator
                x: tabBar.currentIndex * tabBar.tabWidth + 3
                y: 4
                width: tabBar.tabWidth - 6
                height: tabBar.height - 8
                radius: height / 2
                color: Theme.primaryContainer

                Behavior on x {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: Theme.expressiveDurations.expressiveFastSpatial
                        easing.type: Easing.OutBack
                        easing.overshoot: 1.1
                    }
                }
                Behavior on width {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: Theme.expressiveDurations.expressiveFastSpatial
                        easing.type: Easing.OutCubic
                    }
                }
            }

            Item {
                anchors.fill: parent

                Row {
                    anchors.fill: parent

                    Repeater {
                        model: tabBar.tabs

                        delegate: Item {
                            id: tabButton
                            property var tab: modelData
                            readonly property bool selected: pop.activeTab === tab.id

                            width: tabBar.tabWidth
                            height: tabBar.height

                            Row {
                                anchors.centerIn: parent
                                spacing: 6

                                DIcon {
                                    anchors.verticalCenter: parent.verticalCenter
                                    name: tabButton.tab.icon
                                    size: 18
                                    color: tabButton.selected ? Theme.onPrimaryContainer : Theme.surfaceVariantText
                                    filled: tabButton.selected
                                }
                                StyledText {
                                    anchors.verticalCenter: parent.verticalCenter
                                    text: tabButton.tab.label
                                    font.pixelSize: Theme.fontSizeSmall
                                    font.weight: tabButton.selected ? Font.DemiBold : Font.Medium
                                    color: tabButton.selected ? Theme.onPrimaryContainer : Theme.surfaceVariantText
                                    textFormat: Text.PlainText
                                }
                                StyledRect {
                                    visible: tabButton.tab.id === "receive" && pop.requests.length > 0
                                    anchors.verticalCenter: parent.verticalCenter
                                    width: badgeLabel.implicitWidth + 10
                                    height: 16
                                    radius: 8
                                    color: Theme.error

                                    StyledText {
                                        id: badgeLabel
                                        anchors.centerIn: parent
                                        text: String(pop.requests.length)
                                        font.pixelSize: 10
                                        font.weight: Font.Bold
                                        color: Theme.onError
                                    }
                                }
                            }

                            MouseArea {
                                anchors.fill: parent
                                cursorShape: Qt.PointingHandCursor
                                onClicked: pop.changeTab(tabButton.tab.id)
                            }
                        }
                    }
                }
            }
        }

        // Action notice (shared by all tabs)
        StyledRect {
            id: noticeBar
            visible: pop.notice.length > 0
            x: 0
            y: tabBar.height + Theme.spacingS
            width: parent.width
            height: noticeRow.implicitHeight + Theme.spacingS * 2
            radius: pop.cornerRadiusM
            color: Theme.secondaryContainer

            RowLayout {
                id: noticeRow
                x: Theme.spacingM
                y: Theme.spacingS
                width: parent.width - Theme.spacingM * 2
                spacing: Theme.spacingS

                DIcon {
                    name: "info"
                    size: 18
                    color: Theme.onSecondaryContainer
                }
                StyledText {
                    Layout.fillWidth: true
                    text: pop.notice
                    font.pixelSize: Theme.fontSizeSmall
                    color: Theme.onSecondaryContainer
                    wrapMode: Text.WordWrap
                }
                DButton {
                    text: "Dismiss"
                    variant: "text"
                    buttonHeight: 28
                    minimumWidth: 30
                    onClicked: pop.dismissNotice()
                }
            }
        }

        // Tab pages
        Item {
            id: tabHost
            x: 0
            y: noticeBar.visible ? noticeBar.y + noticeBar.height + Theme.spacingS : tabBar.height + Theme.spacingS
            width: parent.width
            height: parent.height - y

            NearDropSendTab {
                anchors.fill: parent
                popout: pop
                opacity: pop.activeTab === "send" ? 1 : 0
                visible: opacity > 0.01
                enabled: pop.activeTab === "send"
                scale: pop.activeTab === "send" ? 1 : (pop.animationsOn && pop.appearTabAnimation ? 0.97 : 1)
                transformOrigin: Item.Center

                Behavior on scale {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 190
                        easing.type: Easing.OutCubic
                    }
                }
                Behavior on opacity {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 170
                        easing.type: Easing.OutCubic
                    }
                }
            }

            NearDropReceiveTab {
                anchors.fill: parent
                popout: pop
                opacity: pop.activeTab === "receive" ? 1 : 0
                visible: opacity > 0.01
                enabled: pop.activeTab === "receive"
                scale: pop.activeTab === "receive" ? 1 : (pop.animationsOn && pop.appearTabAnimation ? 0.97 : 1)
                transformOrigin: Item.Center

                Behavior on scale {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 190
                        easing.type: Easing.OutCubic
                    }
                }
                Behavior on opacity {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 170
                        easing.type: Easing.OutCubic
                    }
                }
            }

            NearDropDeviceTab {
                anchors.fill: parent
                popout: pop
                opacity: pop.activeTab === "device" && pop.experimentOn("device_tab") ? 1 : 0
                visible: opacity > 0.01
                enabled: pop.activeTab === "device" && pop.experimentOn("device_tab")
                scale: (pop.activeTab === "device" && pop.experimentOn("device_tab")) ? 1 : (pop.animationsOn && pop.appearTabAnimation ? 0.97 : 1)
                transformOrigin: Item.Center

                Behavior on scale {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 190
                        easing.type: Easing.OutCubic
                    }
                }
                Behavior on opacity {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 170
                        easing.type: Easing.OutCubic
                    }
                }
            }

            NearDropSettingsTab {
                anchors.fill: parent
                popout: pop
                opacity: pop.activeTab === "settings" ? 1 : 0
                visible: opacity > 0.01
                enabled: pop.activeTab === "settings"
                scale: pop.activeTab === "settings" ? 1 : (pop.animationsOn && pop.appearTabAnimation ? 0.97 : 1)
                transformOrigin: Item.Center

                Behavior on scale {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 190
                        easing.type: Easing.OutCubic
                    }
                }
                Behavior on opacity {
                    enabled: pop.animationsOn && pop.appearTabAnimation
                    NumberAnimation {
                        duration: 170
                        easing.type: Easing.OutCubic
                    }
                }
            }
        }

        // First-run device check overlay: M3 Expressive loading bar, then
        // the full capability summary with a Done button at the bottom.
        StyledRect {
            id: deviceCheckScreen
            visible: pop.deviceCheckOpen
            z: 60
            x: 0
            y: 0
            width: rootArea.width
            height: rootArea.height
            radius: pop.cornerRadiusL
            color: Theme.surfaceContainerHigh

            ColumnLayout {
                anchors.fill: parent
                anchors.margins: Theme.spacingL
                spacing: Theme.spacingM

                RowLayout {
                    Layout.fillWidth: true
                    spacing: Theme.spacingM

                    StyledRect {
                        Layout.preferredWidth: 46
                        Layout.preferredHeight: 46
                        radius: 23
                        color: Theme.primaryContainer

                        DIcon {
                            anchors.centerIn: parent
                            name: "devices"
                            size: 24
                            color: Theme.onPrimaryContainer
                            filled: true
                        }
                    }
                    ColumnLayout {
                        Layout.fillWidth: true
                        spacing: 2

                        StyledText {
                            Layout.fillWidth: true
                            text: pop.checkFailed
                                ? "Device check"
                                : (pop.checkFinished ? "Your PC" : "Checking your PC…")
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.DemiBold
                            color: Theme.surfaceText
                            elide: Text.ElideRight
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: pop.checkFailed
                                ? "The check could not finish."
                                : (pop.checkFinished
                                    ? "NearDrop will use the protocols this PC supports."
                                    : (pop.checkItems.length > 0
                                        ? pop.checkRevealed + " of " + pop.checkItems.length + " checks"
                                        : "Detecting Wi-Fi, Wi-Fi Direct, clipboard and more…"))
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }
                    }
                }

                // M3 Expressive loading: wavy indicator + linear progress bar.
                ColumnLayout {
                    Layout.fillWidth: true
                    visible: !pop.checkFailed
                    spacing: Theme.spacingS

                    RowLayout {
                        Layout.fillWidth: true
                        spacing: Theme.spacingS
                        visible: !pop.checkFinished

                        DLoadingIndicator {
                            Layout.preferredWidth: 34
                            Layout.preferredHeight: 34
                            size: 34
                            running: pop.deviceCheckOpen && pop.appearMotion
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: pop.checkItems.length > 0 ? "Reading capabilities…" : "Starting the check…"
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                        }
                    }
                    DLinearProgress {
                        Layout.fillWidth: true
                        value: pop.checkProgress
                        thickness: 6
                        color: Theme.primary
                        trackColor: Theme.withAlpha(Theme.surfaceVariantText, 0.18)
                    }
                }

                // Error state (offline or request failed).
                StyledText {
                    Layout.fillWidth: true
                    visible: pop.checkFailed
                    text: pop.capabilitiesError.length > 0
                        ? pop.capabilitiesError
                        : "NearDrop service is offline. Start it, then tap Retry."
                    font.pixelSize: Theme.fontSizeSmall
                    color: Theme.error
                    wrapMode: Text.WordWrap
                }

                // Capability summary list, revealed one by one during the check.
                Item {
                    Layout.fillWidth: true
                    Layout.fillHeight: true
                    visible: !pop.checkFailed

                    DFlickable {
                        id: checkScroll
                        anchors.fill: parent
                        clip: true
                        contentWidth: width
                        contentHeight: checkCol.implicitHeight
                        showScrollBar: true

                        Column {
                            id: checkCol
                            width: checkScroll.width
                            spacing: Theme.spacingS

                            Repeater {
                                model: pop.checkItems.slice(0, pop.checkRevealed)

                                delegate: RowLayout {
                                    property var item: modelData
                                    width: checkCol.width
                                    spacing: Theme.spacingS

                                    DIcon {
                                        Layout.preferredWidth: 20
                                        Layout.preferredHeight: 20
                                        name: item.ok ? "check_circle" : (item.optional ? "info" : "error")
                                        size: 20
                                        color: item.ok
                                            ? Theme.success
                                            : (item.optional ? Theme.surfaceVariantText : Theme.error)
                                        filled: item.ok
                                    }
                                    ColumnLayout {
                                        Layout.fillWidth: true
                                        spacing: 1

                                        StyledText {
                                            Layout.fillWidth: true
                                            text: item.label || item.id || ""
                                            font.pixelSize: Theme.fontSizeSmall
                                            font.weight: Font.Medium
                                            color: Theme.surfaceText
                                            elide: Text.ElideRight
                                        }
                                        StyledText {
                                            Layout.fillWidth: true
                                            text: item.detail || ""
                                            font.pixelSize: Theme.fontSizeSmall
                                            color: Theme.surfaceVariantText
                                            wrapMode: Text.WordWrap
                                        }
                                    }
                                }
                            }

                            // Protocols picked from the check result.
                            StyledText {
                                visible: pop.checkFinished && pop.checkProtocols.length > 0
                                width: parent.width
                                text: "Compatible protocols: " + pop.checkProtocols.join(" · ")
                                font.pixelSize: Theme.fontSizeSmall
                                font.weight: Font.Medium
                                color: Theme.primary
                                wrapMode: Text.WordWrap
                            }
                        }
                    }
                }

                RowLayout {
                    Layout.fillWidth: true
                    spacing: Theme.spacingS

                    DButton {
                        visible: pop.checkFailed
                        Layout.fillWidth: true
                        text: "Retry"
                        iconName: "refresh"
                        variant: "tonal"
                        buttonHeight: 44
                        enabled: pop.online
                        onClicked: pop.retryDeviceCheck()
                    }
                    DButton {
                        Layout.fillWidth: true
                        text: pop.checkFailed ? "Close" : "Done"
                        iconName: "check_circle"
                        variant: "filled"
                        buttonHeight: 46
                        enabled: pop.checkFailed || pop.checkFinished
                        onClicked: {
                            if (pop.checkFailed)
                                pop.closeDeviceCheck();
                            else
                                pop.markDeviceCheckDone();
                        }
                    }
                }
            }
        }
    }
}
