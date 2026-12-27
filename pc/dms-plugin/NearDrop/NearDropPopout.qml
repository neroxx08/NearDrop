import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets
import qs.Modules.Plugins

// NearDrop popout: Android-like layout with a bottom navigation bar
// (Send, Receive, optional Device, Settings), a notice strip and pages.
PopoutComponent {
    id: pop

    property var status: ({})
    property var nearby: []
    property bool nearbyBusy: false
    property bool online: true
    property string notice: ""
    property string updatePhase: "idle"
    property int sendOpenTick: 0
    property bool starsEnabled: true
    property real starDensity: 1.0
    property real starSpeed: 1.0
    property bool appearGlow: true
    property bool appearMotion: true
    property bool appearTrail: true
    property real cornerAmount: 0.5
    property color accentColor: Theme.primary
    property real viewportHeight: 500

    property string activeTab: "send"
    property string starsBurstKey: ""
    property string feedbackNote: ""

    property string nameDraft: ""
    property bool nameDirty: false

    // Clock from the host widget (for the AirDrop remaining time).
    property real nowSec: 0

    // PC capability check (Settings -> This PC)
    property var capabilitiesData: ({})
    property bool capabilitiesLoading: false
    property string capabilitiesError: ""
    property bool capabilitiesChecked: true

    signal resolveRequest(string id, string decision)
    signal trustDevice(string deviceId, string name, string kind, string decision)
    signal sendTo(string deviceId)
    signal setAirDrop(bool on, int minutes)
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
    readonly property var airdropInfo: safeStatus.airdrop || ({})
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
        ? (deviceName + (addresses.length > 0 ? " · " + addresses.join(", ") : "") + " · " + version)
        : "NearDrop service is offline. Start it: systemctl --user start neardropd."
    headerActions: Component {
        DButton {
            text: ""
            iconName: "refresh"
            variant: "text"
            buttonHeight: 34
            minimumWidth: 36
            maximumWidth: 40
            busy: pop.nearbyBusy
            tooltipText: "Refresh"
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

    // Files dropped on the collapsed widget open the Send page on the device list.
    onSendOpenTickChanged: {
        if (sendOpenTick > 0) {
            activeTab = "send";
            refreshNearby();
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
        if (kind === "pc")
            return "PC";
        if (kind === "airdrop" || kind === "apple")
            return "Apple device";
        return "Android phone";
    }

    function kindIcon(kind) {
        if (kind === "pc")
            return "computer";
        if (kind === "airdrop" || kind === "apple")
            return "phone_iphone";
        return "phone_android";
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
        if (key.indexOf("declined") >= 0 || key.indexOf("denied") >= 0)
            return "Denied on the phone.";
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
            return /declined|denied|refus/i.test(String(sendJob.error)) ? "Denied" : "Could not send";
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
    // Layout: pages + notice + bottom navigation bar
    // ------------------------------------------------------------------

    Item {
        id: rootArea
        width: parent.width
        height: pop.viewportHeight

        // Pages
        Item {
            id: tabHost
            anchors.top: parent.top
            anchors.left: parent.left
            anchors.right: parent.right
            anchors.bottom: noticeBar.visible ? noticeBar.top : navBar.top
            anchors.bottomMargin: Theme.spacingS

            NearDropSendTab {
                anchors.fill: parent
                popout: pop
                visible: pop.activeTab === "send"
                enabled: visible
            }

            NearDropReceiveTab {
                anchors.fill: parent
                popout: pop
                visible: pop.activeTab === "receive"
                enabled: visible
            }

            NearDropDeviceTab {
                anchors.fill: parent
                popout: pop
                visible: pop.activeTab === "device" && pop.experimentOn("device_tab")
                enabled: visible
            }

            NearDropSettingsTab {
                anchors.fill: parent
                popout: pop
                visible: pop.activeTab === "settings"
                enabled: visible
            }
        }

        // Action notice (shared by all tabs), just above the navigation bar.
        StyledRect {
            id: noticeBar
            visible: pop.notice.length > 0
            anchors.left: parent.left
            anchors.right: parent.right
            anchors.bottom: navBar.top
            anchors.bottomMargin: visible ? Theme.spacingS : 0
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
                    text: "OK"
                    variant: "text"
                    buttonHeight: 28
                    minimumWidth: 30
                    onClicked: pop.dismissNotice()
                }
            }
        }

        // Bottom navigation bar, like the Android app.
        StyledRect {
            id: navBar
            anchors.left: parent.left
            anchors.right: parent.right
            anchors.bottom: parent.bottom
            height: 62
            radius: 26
            color: Theme.surfaceContainerHigh

            readonly property var tabs: {
                var list = [
                    { id: "send", label: "Send", icon: "upload" },
                    { id: "receive", label: "Receive", icon: "download" }
                ];
                // Experimental Device tab: only shown while the "device_tab" experiment is on.
                if (pop.experimentOn("device_tab"))
                    list.push({ id: "device", label: "Device", icon: "devices" });
                list.push({ id: "settings", label: "Settings", icon: "settings" });
                return list;
            }

            Row {
                anchors.fill: parent

                Repeater {
                    model: navBar.tabs

                    delegate: Item {
                        id: navItem
                        property var tab: modelData
                        readonly property bool selected: pop.activeTab === tab.id

                        width: navBar.width / Math.max(1, navBar.tabs.length)
                        height: navBar.height

                        StyledRect {
                            anchors.horizontalCenter: parent.horizontalCenter
                            y: 5
                            width: 54
                            height: 30
                            radius: 15
                            color: navItem.selected ? Theme.secondaryContainer : "transparent"

                            DIcon {
                                anchors.centerIn: parent
                                name: navItem.tab.icon
                                size: 20
                                color: navItem.selected ? Theme.onSecondaryContainer : Theme.surfaceVariantText
                                filled: navItem.selected
                            }

                            StyledRect {
                                visible: navItem.tab.id === "receive" && pop.requests.length > 0
                                anchors.top: parent.top
                                anchors.right: parent.right
                                width: 16
                                height: 16
                                radius: 8
                                color: Theme.error

                                StyledText {
                                    anchors.centerIn: parent
                                    text: String(pop.requests.length)
                                    font.pixelSize: 10
                                    font.weight: Font.Bold
                                    color: Theme.onError
                                }
                            }
                        }

                        StyledText {
                            anchors.horizontalCenter: parent.horizontalCenter
                            anchors.bottom: parent.bottom
                            anchors.bottomMargin: 6
                            text: navItem.tab.label
                            font.pixelSize: 10
                            font.weight: navItem.selected ? Font.DemiBold : Font.Medium
                            color: navItem.selected ? Theme.surfaceText : Theme.surfaceVariantText
                            textFormat: Text.PlainText
                        }

                        MouseArea {
                            anchors.fill: parent
                            cursorShape: Qt.PointingHandCursor
                            onClicked: pop.changeTab(navItem.tab.id)
                        }
                    }
                }
            }
        }
    }
}
