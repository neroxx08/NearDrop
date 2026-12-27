import QtQuick
import qs.Common
import qs.DCommon.Widgets
import qs.Modules.Plugins

PluginComponent {
    id: root

    layerNamespacePlugin: "neardrop"
    property var popoutService: null

    readonly property string pluginVersion: "1.5.1-beta.9"
    readonly property int servicePort: {
        var p = parseInt(String(pluginData.port || "8787"), 10);
        return (p > 0 && p < 65536) ? p : 8787;
    }
    readonly property string apiBase: "http://127.0.0.1:" + servicePort + "/v1/admin"

    readonly property bool starsEnabled: pluginData.islandStars !== false
    readonly property var appearanceInfo: status.appearance || ({})
    readonly property real starDensity: Math.max(0.2, Math.min(1.8, Number(appearanceInfo.stars) || 1.0))
    readonly property real starSpeed: Math.max(0.4, Math.min(2.0, Number(appearanceInfo.speed) || 1.0))
    readonly property real appearCorners: Math.max(0.0, Math.min(1.0, Number(appearanceInfo.corners !== undefined && appearanceInfo.corners !== null ? appearanceInfo.corners : 0.5)))
    readonly property bool appearGlow: appearanceInfo.glow !== false
    readonly property bool appearMotion: appearanceInfo.motion !== false
    readonly property bool appearTrail: appearanceInfo.trail !== false
    readonly property color appearAccent: {
        var h = appearanceInfo.accent_hue;
        if (h !== null && h !== undefined && !isNaN(Number(h)))
            return Qt.hsla(Number(h) / 360, 0.62, 0.62, 1);
        return Theme.primary;
    }

    // Self update state (automatic; the widget never reloads or destroys itself)
    property string updatePhase: "idle"
    property real updateStartedAt: 0
    property string updateTarget: ""
    property string previousResult: ""
    property int updateRun: 0
    property real nextCheckAt: 0
    property bool updateAccepted: false
    property string updateFailure: ""
    property bool autoReloadTried: false
    property int sendOpenTick: 0
    readonly property bool updateInProgress: updatePhase === "checking" || updatePhase === "installing"
    readonly property var pluginInfo: status.plugin || ({})
    readonly property bool pluginMismatch: hasStatus && online && (pluginInfo.complete === false || (!!pluginInfo.version && String(pluginInfo.version) !== pluginVersion))
    readonly property bool canAutoUpdate: hasStatus && online && !receivingNow && !sendingNow && !sendWaitingNow && !prepareActive && !requestList.length && !stagedList.length
    readonly property bool updateSpinning: updatePhase === "checking" || updatePhase === "installing"
    readonly property string updateLabel: {
        switch (updatePhase) {
        case "checking":
            return "Updating…";
        case "installing":
            return updateAccepted ? "Upgrading…" : "Updating…";
        case "done":
            return "Update OK";
        case "error":
            return "Update Error";
        default:
            return "";
        }
    }

    // State from neardropd (/v1/admin/status and /v1/admin/nearby)
    property var status: ({})
    // First-run device check: capabilities reported by the service.
    property var capabilitiesData: ({})
    property bool capabilitiesLoading: false
    property string capabilitiesError: ""
    readonly property bool capabilitiesChecked: !!(status.capabilities && status.capabilities.checked === true)
    property var nearby: []
    property bool nearbyBusy: false
    property bool pollBusy: false
    property bool watchBusy: false
    property bool online: true
    property bool hasStatus: false
    property string notice: ""
    property real nowSec: Date.now() / 1000
    property string autoOpenedSig: ""

    // ------------------------------------------------------------------
    // Derived status
    // ------------------------------------------------------------------

    readonly property var transferInfo: status.transfer || ({})
    readonly property var sendInfo: status.send || ({})
    readonly property var lastDoneInfo: status.last_done || ({})
    readonly property var requestList: {
        var list = status.requests;
        if (list && list.length !== undefined)
            return list;
        return status.request ? [status.request] : [];
    }
    readonly property var stagedList: status.staged || []
    readonly property var prepareInfo: status.prepare || ({})
    readonly property bool receivingNow: transferInfo.active === true
    readonly property bool sendingNow: sendInfo.active === true
    readonly property bool sendWaitingNow: sendInfo.waiting === true
    readonly property bool doneFresh: Number(lastDoneInfo.at || 0) > 0 && (nowSec - Number(lastDoneInfo.at)) < 4.5
    readonly property bool sentFresh: sendInfo.done === true && Number(sendInfo.finished_at || 0) > 0 && (nowSec - Number(sendInfo.finished_at)) < 4.5
    readonly property bool sendErrorFresh: !!sendInfo.error && Number(sendInfo.finished_at || 0) > 0 && (nowSec - Number(sendInfo.finished_at)) < 6
    readonly property bool sendDeniedNow: sendErrorFresh && /declined|denied|refus/i.test(String(sendInfo.error || ""))
    readonly property bool prepareActive: prepareInfo.active === true
    readonly property bool offline: hasStatus && !online

    readonly property int transferPercent: {
        if (!receivingNow)
            return 0;
        var p = transferInfo.overall_percent;
        if (p === null || p === undefined)
            p = transferInfo.percent;
        return Math.round(Math.max(0, Math.min(100, Number(p) || 0)));
    }
    readonly property int sendPercent: Math.round(Math.max(0, Math.min(100, Number(sendInfo.percent) || 0)))

    // Short bar state: NearDrop, Receiving 42%, ?, Received, ...
    readonly property string activity: {
        if (offline)
            return "offline";
        if (receivingNow)
            return "receiving";
        if (sendingNow)
            return sendWaitingNow ? "waiting" : "sending";
        if (requestList.length > 0)
            return "request";
        if (sendDeniedNow)
            return "denied";
        if (sendErrorFresh)
            return "error";
        if (sentFresh)
            return "sent";
        if (doneFresh)
            return "received";
        if (stagedList.length > 0)
            return "ready";
        if (prepareActive)
            return "prepare";
        return "idle";
    }

    readonly property string stateIcon: {
        switch (activity) {
        case "offline":
            return "cloud_off";
        case "receiving":
        case "sending":
            return "sync";
        case "waiting":
            return "schedule";
        case "request":
            return "notifications";
        case "error":
            return "error";
        case "denied":
            return "block";
        case "sent":
        case "received":
            return "check_circle";
        case "ready":
            return "inbox";
        case "prepare":
            return "phone_android";
        default:
            return "send";
        }
    }

    readonly property string stateKey: activity + "|" + stateText

    readonly property string stateText: {
        switch (activity) {
        case "offline":
            return "Offline";
        case "receiving":
            return "Receiving " + transferPercent + "%";
        case "sending":
            return "Sending " + sendPercent + "%";
        case "waiting":
            return "Waiting";
        case "request":
            return "NearDrop request";
        case "error":
            return "Failed";
        case "denied":
            return "Denied";
        case "sent":
            return "Sent";
        case "received":
            return "Received";
        case "ready":
            return stagedList.length + " ready";
        case "prepare":
            return "Ready";
        default:
            return "NearDrop";
        }
    }

    readonly property color stateAccent: {
        switch (activity) {
        case "offline":
            return Theme.onSurfaceVariant;
        case "error":
            return Theme.error;
        case "denied":
            return Theme.warning;
        case "sent":
        case "received":
            return Theme.success;
        case "waiting":
            return Theme.warning;
        case "request":
            return "#FFFFFF";
        default:
            return Theme.primary;
        }
    }

    readonly property bool stateBlink: activity === "request"
    readonly property bool stateBusy: activity === "receiving" || activity === "sending"
    readonly property bool stateAttention: activity === "request" || activity === "ready" || activity === "waiting"
    readonly property bool stateActive: activity === "receiving" || activity === "sending" || activity === "request" || activity === "sent" || activity === "received" || activity === "ready" || activity === "denied"

    // Bar pill state: update phases reuse the same pill, so the widget never
    // has to replace itself while a transfer or an update is running.
    readonly property bool pillUpdating: updateLabel.length > 0
    readonly property string pillIcon: !pillUpdating ? stateIcon : (updatePhase === "error" ? "error" : updatePhase === "done" ? "check_circle" : "sync")
    // Bar theme: surfaceText is dark on light bars and light on dark bars.
    readonly property bool barIsLight: {
        var c = Theme.surfaceText || "#FFFFFF";
        return (0.299 * c.r + 0.587 * c.g + 0.114 * c.b) > 0.55;
    }
    // Closed pill: the NearDrop logo mark (transparent background) for idle and request.
    readonly property string pillLogoSource: barIsLight
        ? Qt.resolvedUrl("assets/NearDropLogoDark.png")
        : Qt.resolvedUrl("assets/NearDropLogo.png")
    // Dark mark drawn on the white request flash.
    readonly property string pillFlashLogoSource: Qt.resolvedUrl("assets/NearDropLogoDark.png")
    readonly property color pillInk: barIsLight ? "#0F141C" : "#FFFFFF"
    readonly property string pillIconSource: !pillUpdating && (activity === "idle" || activity === "request") ? pillLogoSource : ""
    readonly property string pillLabel: pillUpdating ? updateLabel : stateText
    readonly property color pillAccent: !pillUpdating
        ? (stateBlink ? "#FFFFFF" : stateAccent)
        : (updatePhase === "error" ? Theme.error : updatePhase === "done" ? Theme.success : Theme.primary)
    readonly property bool pillBlink: stateBlink && !pillUpdating
    readonly property bool pillBusy: stateBusy || (pillUpdating && updateSpinning)
    readonly property bool pillAttention: stateAttention || (pillUpdating && !updateSpinning)
    readonly property bool pillActive: stateActive || updatePhase === "done" || updatePhase === "error"
    readonly property string pillStateKey: stateKey + "|" + updatePhase + "|" + updateAccepted

    // Keep the pill inside the bar thickness even with large font scales.
    readonly property real pillIconPx: Math.max(12, Math.min(Number(root.iconSize) || 16, 18))
    readonly property real pillTextPx: Math.max(10, Math.min(Number(root.textSize) || 12, 13))

    // ------------------------------------------------------------------
    // Timers
    // ------------------------------------------------------------------

    // Event watch: the widget keeps one long-poll request open and the service
    // answers as soon as the state changes. There is no refresh every second.
    Timer {
        id: watchRetry
        interval: 40
        repeat: false
        onTriggered: root.watchStatus()
    }

    Timer {
        id: automaticCheck
        interval: 15000
        repeat: true
        running: true
        onTriggered: root.autoUpdateTick()
    }

    Timer {
        id: resultTimer
        interval: root.updatePhase === "error" ? 8500 : 4500
        repeat: false
        onTriggered: {
            if (root.updatePhase === "done" || root.updatePhase === "error")
                root.updatePhase = "idle";
        }
    }

    Timer {
        id: installDeadline
        interval: 180000
        repeat: false
        onTriggered: {
            if (root.updatePhase === "installing")
                root.finishUpdate(false, "Could not confirm the update after 3 minutes. Check the service and the widget files.");
        }
    }

    Timer {
        id: installStep
        interval: 850
        repeat: false
        onTriggered: root.startInstall()
    }

    // After an update, if the DMS hot reload failed while installing, the old widget asks
    // for one more reload once the service and plugin files agree on the new version.
    Timer {
        id: staleReloadTimer
        interval: 1800
        repeat: false
        onTriggered: root.autoReloadStaleWidget()
    }

    Timer {
        id: autoOpenTimer
        interval: 180
        repeat: false
        onTriggered: {
            if (!root.interactionActive && root.online)
                root.triggerPopout();
        }
    }

    Timer {
        id: clockTimer
        interval: 1000
        repeat: true
        running: true
        onTriggered: root.nowSec = Date.now() / 1000
    }

    Timer {
        id: noticeTimer
        interval: 6500
        repeat: false
        onTriggered: root.notice = ""
    }

    onNoticeChanged: {
        if (notice.length === 0)
            noticeTimer.stop();
    }

    onSurfaceLiveChanged: {
        if (surfaceLive)
            refreshStatus();
    }

    onInteractionActiveChanged: {
        if (interactionActive)
            refreshStatus();
    }

    onPluginDataChanged: refreshStatus()

    Component.onCompleted: {
        refreshStatus();
        watchStatus();
    }

    // ------------------------------------------------------------------
    // HTTP helpers (neardropd admin API on loopback)
    // ------------------------------------------------------------------

    // A QML timer per request guarantees one answer and a deadline, even if the
    // service restarts while installing and the XHR never completes.
    Component {
        id: deadlineFactory
        Timer { repeat: false }
    }

    function requestJson(method, path, payload, callback, timeoutMs) {
        var xhr = new XMLHttpRequest();
        var timer = deadlineFactory.createObject(root, { interval: timeoutMs || 3500 });
        var ended = false;
        function finish(code, body, cancel) {
            if (ended)
                return;
            ended = true;
            timer.stop();
            timer.destroy();
            if (cancel) {
                try {
                    xhr.abort();
                } catch (ignored) {
                }
            }
            callback(code, body);
        }
        timer.triggered.connect(function() {
            finish(0, null, true);
        });
        try {
            xhr.open(method, root.apiBase + path, true);
            var hasBody = payload !== undefined && payload !== null;
            if (hasBody)
                xhr.setRequestHeader("Content-Type", "application/json");
            xhr.onreadystatechange = function() {
                if (ended || xhr.readyState !== XMLHttpRequest.DONE)
                    return;
                var data = null;
                try {
                    data = JSON.parse(xhr.responseText);
                } catch (e) {
                    data = null;
                }
                finish(xhr.status || 0, data, false);
            };
            timer.start();
            xhr.send(hasBody ? JSON.stringify(payload) : null);
        } catch (e) {
            finish(0, null, true);
        }
    }

    function friendlyError(data, code) {
        if (code === 0)
            return "NearDrop service is offline.";
        var err = data && (data.error || data.message) ? String(data.error || data.message) : "";
        switch (err) {
        case "device_not_found":
            return "Phone not found. Keep NearDrop open on the phone and on the same Wi-Fi.";
        case "already_sending":
            return "A send is already running.";
        case "airdrop_off":
            return "Turn AirDrop on first.";
        case "airdrop_unavailable":
            return (data && data.message) ? String(data.message) : "AirDrop is not available on this PC.";
        case "airdrop_busy":
            return (data && data.message) ? String(data.message) : "AirDrop is busy. Try again.";
        case "bad_files":
            return "Add at least one file or folder first.";
        case "file_not_found":
            return "One of these files no longer exists.";
        case "blocked":
            return "This device is blocked.";
        case "bad_name":
            return "Enter a PC name.";
        case "no_update":
            return "No update is available.";
        case "already_installing":
            return "An update is already installing.";
        case "receive_dir_failed":
            return "Could not use this save folder.";
        case "folder_not_writable":
            return "This folder is not writable.";
        case "loopback_only":
            return "Local request refused.";
        }
        if (err.length > 0)
            return err.charAt(0).toUpperCase() + err.slice(1) + (err.endsWith(".") ? "" : ".");
        return "NearDrop service answered " + code + ".";
    }

    function setNotice(text) {
        notice = String(text || "");
        if (notice.length > 0)
            noticeTimer.restart();
    }

    function applyStatus(data) {
        // The long-poll adds a helper flag that /status does not have: drop it so
        // the change check below compares the same shape.
        if (data && data.wait_changed !== undefined)
            delete data.wait_changed;
        nowSec = Date.now() / 1000;
        online = true;
        hasStatus = true;
        // Reassign the status only when it really changed: a fresh object every
        // update would rebuild every list (Repeaters) and swallow clicks.
        var changed = true;
        try {
            changed = JSON.stringify(data) !== JSON.stringify(root.status || {});
        } catch (e) {
            changed = true;
        }
        if (changed) {
            status = data;
            applyStagedAutoOpen(data.staged || []);
        }
        // Also run when the status is identical: the install result can
        // arrive without any other field changing.
        handleAfterStatus(data);
        scheduleStaleReload();
    }

    function refreshStatus() {
        if (pollBusy)
            return;
        pollBusy = true;
        requestJson("GET", "/status", null, function(code, data) {
            pollBusy = false;
            if (code === 200 && data && data.ok) {
                applyStatus(data);
            } else {
                online = false;
                hasStatus = true;
            }
        }, 3000);
    }

    // Long-poll: one request stays open and the service answers when the state
    // changes (incoming request, transfer progress, update result...). Idle
    // time costs no request, so the widget no longer refreshes every second.
    function watchStatus() {
        if (watchBusy)
            return;
        watchBusy = true;
        requestJson("GET", "/wait?timeout=20", null, function(code, data) {
            watchBusy = false;
            if (code === 200 && data && data.ok) {
                applyStatus(data);
                watchRetry.interval = 30;
            } else {
                online = false;
                hasStatus = true;
                watchRetry.interval = 2500;
            }
            watchRetry.restart();
        }, 30000);
    }

    // Device check (capabilities): GET runs a fresh check, POST marks it as done.
    function loadCapabilities() {
        capabilitiesLoading = true;
        capabilitiesError = "";
        requestJson("GET", "/capabilities", null, function(code, data) {
            capabilitiesLoading = false;
            if (code === 200 && data && data.ok) {
                capabilitiesData = data;
            } else {
                capabilitiesData = ({});
                capabilitiesError = code === 0
                    ? "NearDrop service is offline. Start it, then tap Retry."
                    : "Could not read the PC capabilities.";
            }
        }, 8000);
    }

    function finishCapabilities() {
        requestJson("POST", "/capabilities", { "done": true }, function(code, data) {
            if (code === 200 && data && data.ok)
                refreshStatus();
        }, 4000);
    }

    // Keeps the widget, the service and the plugin files in sync after updates.
    function normalizeVersion(value) {
        return String(value || "").trim().replace(/^v(?=\d)/i, "");
    }

    function deferUpdate() {
        ++updateRun;
        installStep.stop();
        installDeadline.stop();
        updatePhase = "idle";
        nextCheckAt = Date.now() + 60000;
    }

    function finishUpdate(ok, detail) {
        ++updateRun;
        installStep.stop();
        installDeadline.stop();
        updatePhase = ok ? "done" : "error";
        updateFailure = ok ? "" : detail;
        nextCheckAt = Date.now() + (ok ? 21600000 : 1800000);
        setNotice(detail);
        resultTimer.restart();
        if (ok)
            scheduleStaleReload();
    }

    // The service and plugin files are on one version, but this loaded widget is older:
    // ask DMS once to hot-reload the plugin so the new widget files are loaded.
    function scheduleStaleReload() {
        if (autoReloadTried || updateInProgress || staleReloadTimer.running)
            return;
        var files = normalizeVersion(pluginInfo.version);
        var svc = normalizeVersion(status.version);
        if (pluginInfo.complete === true && files.length > 0 && files === svc && normalizeVersion(pluginVersion) !== files)
            staleReloadTimer.restart();
    }

    function autoReloadStaleWidget() {
        if (autoReloadTried || updateInProgress)
            return;
        var files = normalizeVersion(pluginInfo.version);
        var svc = normalizeVersion(status.version);
        if (!(pluginInfo.complete === true && files.length > 0 && files === svc && normalizeVersion(pluginVersion) !== files))
            return;
        autoReloadTried = true;
        requestJson("POST", "/plugin/reload", {}, function(code, data) {}, 10000);
    }

    function autoUpdateTick() {
        if (updatePhase !== "idle")
            return;
        if (!hasStatus || !online) {
            refreshStatus();
            return;
        }
        if (Date.now() < nextCheckAt)
            return;
        if (!canAutoUpdate)
            return;
        updateNow(true);
    }

    function startInstall() {
        if (updatePhase !== "checking")
            return;
        if (!canAutoUpdate) {
            deferUpdate();
            return;
        }
        installUpdateInternal();
    }

    function handleAfterStatus(data) {
        if (updatePhase !== "installing")
            return;
        var info = data.update || {};
        var last = info.last || {};
        var plugin = data.plugin || {};
        var fresh = Number(last.at || 0) >= Math.floor(updateStartedAt)
            && JSON.stringify(last) !== previousResult;
        var serviceVersion = normalizeVersion(data.version);
        var filesReady = plugin.complete === true && normalizeVersion(plugin.version) === serviceVersion;
        var targetReady = updateTarget !== "" && serviceVersion === updateTarget;
        // The target service and widget files are in place: the update is done, even when
        // the installer log lost its result line (for example after the service restart).
        if (filesReady && targetReady) {
            if (fresh && last.running === false && last.ok === false) {
                finishUpdate(false, "Installation failed: " + String(last.error || "check the service logs."));
                return;
            }
            finishUpdate(true, "NearDrop " + serviceVersion + " installed. Service and widget files are up to date; the new widget loads when DMS reloads the plugin.");
            return;
        }
        if (fresh && last.running === false && last.ok === false) {
            finishUpdate(false, "Installation failed: " + String(last.error || "check the service logs."));
            return;
        }
        if (info.installing === true || last.running === true) {
            updateAccepted = true;
            return;
        }
    }

    function applyStagedAutoOpen(list) {
        var parts = [];
        for (var i = 0; i < list.length; i++)
            parts.push(String(list[i].path || ""));
        var sig = parts.join("|");
        if (sig.length === 0) {
            autoOpenedSig = "";
            return;
        }
        if (sig !== autoOpenedSig && !root.interactionActive) {
            autoOpenedSig = sig;
            autoOpenTimer.restart();
        }
    }

    function refreshNearby() {
        if (nearbyBusy)
            return;
        nearbyBusy = true;
        requestJson("GET", "/nearby?refresh=1", null, function(code, data) {
            nearbyBusy = false;
            if (code === 200 && data && data.ok) {
                var devices = data.devices || [];
                var same = false;
                try {
                    same = JSON.stringify(devices) === JSON.stringify(root.nearby || []);
                } catch (e) {
                    same = false;
                }
                if (!same)
                    nearby = devices;
            }
        }, 5000);
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    function queuePaths(paths) {
        if (!paths || paths.length === 0)
            return;
        requestJson("POST", "/queue", { paths: paths }, function(code, data) {
            if (code === 200 && data && data.ok) {
                setNotice("");
                refreshStatus();
                refreshNearby();
                root.sendOpenTick = root.sendOpenTick + 1;
                if (!root.interactionActive)
                    root.triggerPopout();
            } else {
                setNotice(friendlyError(data, code));
                root.sendOpenTick = root.sendOpenTick + 1;
                if (!root.interactionActive)
                    root.triggerPopout();
            }
        }, 6000);
    }

    function dropPaths(urls) {
        var out = [];
        if (!urls)
            return out;
        for (var i = 0; i < urls.length; i++) {
            var raw = String(urls[i] || "");
            var path = "";
            if (raw.indexOf("file://") === 0) {
                path = raw.substring(7);
                if (path.indexOf("localhost/") === 0)
                    path = path.substring(10);
                try {
                    path = decodeURIComponent(path);
                } catch (e) {
                }
            } else if (raw.charAt(0) === "/") {
                path = raw;
            }
            if (path.length > 0)
                out.push(path);
        }
        return out;
    }

    function handleDropUrls(urls) {
        if (updatePhase === "checking" || updatePhase === "installing") {
            setNotice("Wait for the update to finish before adding files.");
            return;
        }
        var paths = dropPaths(urls);
        if (paths.length > 0)
            queuePaths(paths);
    }

    function resolveRequest(id, decision) {
        requestJson("POST", "/request", { id: id, decision: decision }, function(code, data) {
            if (code === 200 && data && data.ok) {
                refreshStatus();
                refreshNearby();
            } else {
                setNotice(friendlyError(data, code));
            }
        });
    }

    function setTrust(deviceId, name, kind, decision) {
        requestJson("POST", "/trust", {
            device_id: deviceId,
            name: name || "",
            kind: kind || "android",
            decision: decision
        }, function(code, data) {
            if (code === 200 && data && data.ok) {
                var next = JSON.parse(JSON.stringify(root.status || {}));
                next.trusted = data.trusted || [];
                next.blocked = data.blocked || [];
                root.status = next;
                refreshStatus();
                refreshNearby();
            } else {
                setNotice(friendlyError(data, code));
            }
        });
    }

    function sendTo(deviceId) {
        if (!deviceId)
            return;
        requestJson("POST", "/send", { device_id: deviceId, staged: true }, function(code, data) {
            if (code === 200 && data && data.ok) {
                setNotice("");
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
                refreshStatus();
            }
        }, 6000);
    }

    function setAirDrop(on, minutes) {
        requestJson("POST", "/airdrop", { on: !!on, minutes: minutes || 15 }, function(code, data) {
            if (code === 200 && data && data.ok) {
                setNotice("");
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
                refreshStatus();
            }
        }, 6000);
    }

    function pickFiles() {
        requestJson("POST", "/pick_files", {}, function(code, data) {
            if (code === 200 && data && data.ok) {
                if (!data.cancelled && data.paths && data.paths.length > 0)
                    queuePaths(data.paths);
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 200000);
    }

    function pickSendFolder() {
        requestJson("POST", "/pick_send_folder", {}, function(code, data) {
            if (code === 200 && data && data.ok) {
                if (!data.cancelled && data.paths && data.paths.length > 0)
                    queuePaths(data.paths);
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 200000);
    }

    function removeStaged(path) {
        requestJson("POST", "/queue", { remove: path }, function(code, data) {
            if (code === 200 && data && data.ok)
                refreshStatus();
            else
                setNotice(friendlyError(data, code));
        });
    }

    function clearStaged() {
        requestJson("POST", "/queue", { clear: true }, function(code, data) {
            if (code === 200 && data && data.ok) {
                autoOpenedSig = "";
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
            }
        });
    }

    function openPath(path) {
        requestJson("POST", "/open", path ? { path: path } : {}, function(code, data) {
            if (code !== 200 || !data || !data.ok)
                setNotice(friendlyError(data, code));
        }, 6000);
    }

    function renamePc(name) {
        if (!name)
            return;
        requestJson("POST", "/name", { name: name }, function(code, data) {
            if (code === 200 && data && data.ok) {
                setNotice("PC name updated.");
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
            }
        });
    }

    function pickReceiveFolder() {
        requestJson("POST", "/pick_folder", {}, function(code, data) {
            if (code === 200 && data && data.ok) {
                if (!data.cancelled) {
                    setNotice("Save folder updated.");
                    refreshStatus();
                }
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 200000);
    }

    function checkUpdate() {
        if (updateInProgress)
            return;
        updatePhase = "checking";
        requestJson("POST", "/update/check", {}, function(code, data) {
            updatePhase = "idle";
            if (code === 200 && data && data.ok) {
                var next = JSON.parse(JSON.stringify(root.status || {}));
                next.update = data.update || {};
                root.status = next;
                if (data.update && data.update.error)
                    setNotice("Update check failed: " + data.update.error);
                else if (data.update && data.update.available)
                    setNotice("NearDrop " + data.update.latest + " is available. Tap Update now.");
                else
                    setNotice("NearDrop is up to date.");
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 20000);
    }

    // Beta channel: off = stable releases only (pre-releases are ignored).
    function setUpdateBeta(enabled) {
        if (updateInProgress)
            return;
        requestJson("POST", "/update/beta", { enabled: enabled === true }, function(code, data) {
            if (code === 200 && data && data.ok) {
                var next = JSON.parse(JSON.stringify(root.status || {}));
                next.update = data.update || {};
                root.status = next;
                nextCheckAt = 0;
                setNotice(enabled === true
                    ? "Beta channel on: beta releases are now offered."
                    : "Stable channel: beta releases are ignored.");
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 20000);
    }

    // Experimental features (Labs): off by default behind a master switch.
    function setExperimental(enabled) {
        requestJson("POST", "/experimental", { enabled: enabled === true }, function(code, data) {
            if (code === 200 && data && data.ok) {
                var next = JSON.parse(JSON.stringify(root.status || {}));
                next.experiments = data.experiments || {};
                root.status = next;
                setNotice(enabled === true
                    ? "Experimental features on. Turn on the ones you want to test."
                    : "Experimental features off.");
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 20000);
    }

    function setExperiment(experimentId, enabled) {
        requestJson("POST", "/experiment", { id: experimentId, enabled: enabled === true }, function(code, data) {
            if (code === 200 && data && data.ok) {
                var next = JSON.parse(JSON.stringify(root.status || {}));
                next.experiments = data.experiments || {};
                root.status = next;
                setNotice(enabled === true ? "Experiment on: " + experimentId : "Experiment off: " + experimentId);
                refreshStatus();
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 20000);
    }

    // Appearance: accent hue, corner roundness, stars, motion, star trails.
    function setAppearance(patch) {
        if (!patch || typeof patch !== "object")
            return;
        var next = JSON.parse(JSON.stringify(root.status || {}));
        var cur = next.appearance || ({});
        for (var key in patch)
            cur[key] = patch[key];
        next.appearance = cur;
        root.status = next;
        requestJson("POST", "/appearance", patch, function(code, data) {
            if (code === 200 && data && data.ok) {
                var latest = JSON.parse(JSON.stringify(root.status || {}));
                latest.appearance = data.appearance || latest.appearance || {};
                root.status = latest;
            } else {
                setNotice(friendlyError(data, code));
            }
        }, 10000);
    }

    // Self update: check, download, install service + widget files.
    // The button calls updateNow(); automaticCheck calls updateNow(true).
    function updateNow(fromTimer) {
        if (updateInProgress)
            return;
        if (!canAutoUpdate) {
            setNotice(online ? "Update postponed: a transfer or queue is in progress." : friendlyError(null, 0));
            return;
        }
        resultTimer.stop();
        updatePhase = "checking";
        updateAccepted = false;
        updateFailure = "";
        updateTarget = "";
        var run = ++updateRun;
        requestJson("POST", "/update/check", {}, function(code, data) {
            if (run !== root.updateRun || root.updatePhase !== "checking")
                return;
            if (code !== 200 || !data || !data.ok || !data.update) {
                finishUpdate(false, friendlyError(data, code));
                return;
            }
            var info = data.update;
            if (info.error) {
                finishUpdate(false, "Update check failed: " + String(info.error));
                return;
            }
            if (info.installing === true) {
                deferUpdate();
                return;
            }
            if (info.available !== true) {
                nextCheckAt = Date.now() + 21600000;
                updatePhase = "idle";
                if (!fromTimer)
                    setNotice("NearDrop is up to date.");
                return;
            }
            updateTarget = normalizeVersion(info.latest);
            if (!updateTarget || updateTarget === normalizeVersion(root.status.version)) {
                nextCheckAt = Date.now() + 21600000;
                updatePhase = "idle";
                if (!fromTimer)
                    setNotice("NearDrop is up to date.");
                return;
            }
            installStep.restart();
        }, 20000);
    }

    function installUpdateInternal() {
        if (updatePhase !== "checking" || !updateTarget)
            return;
        var info = status.update || {};
        if (!canAutoUpdate || info.installing === true) {
            deferUpdate();
            return;
        }
        previousResult = JSON.stringify(info.last || {});
        updateStartedAt = Date.now() / 1000;
        updatePhase = "installing";
        installDeadline.restart();
        var run = updateRun;
        requestJson("POST", "/update/install", {}, function(code, data) {
            if (run !== root.updateRun || root.updatePhase !== "installing")
                return;
            // A dropped connection is expected: the service restarts while installing.
            // Do not send the POST again; wait for the confirmation in /status.
            if (code === 0 || (code === 200 && data && data.ok)) {
                updateAccepted = true;
                refreshStatus();
                return;
            }
            finishUpdate(false, friendlyError(data, code));
        }, 120000);
    }

    // Manual only (Reload button / mismatch banner). Automatic updates never call
    // this: the widget must not destroy itself while an update is running.
    function requestPluginReload(reason) {
        if (updateInProgress)
            return;
        requestJson("POST", "/plugin/reload", {}, function(code, data) {
            if (code === 200 && data && data.ok)
                setNotice("NearDrop widget reloaded.");
            else
                setNotice("Reload failed. Run: dms ipc call plugins reload nearDrop");
        }, 15000);
    }

    // ------------------------------------------------------------------
    // Bar pills
    // ------------------------------------------------------------------

    horizontalBarPill: Component {
        NearDropPill {
            vertical: false
            iconPx: root.pillIconPx
            textPx: root.pillTextPx
            iconName: root.pillIcon
            iconSource: root.pillIconSource
            flashIconSource: root.pillFlashLogoSource
            inkColor: root.pillInk
            label: root.pillLabel
            accentColor: root.pillAccent
            blink: root.pillBlink
            busy: root.pillBusy
            attention: root.pillAttention
            active: root.pillActive
            stateKey: root.pillStateKey

            onUrlsDropped: urls => root.handleDropUrls(urls)
        }
    }

    verticalBarPill: Component {
        NearDropPill {
            vertical: true
            iconPx: root.pillIconPx
            textPx: root.pillTextPx
            iconName: root.pillIcon
            iconSource: root.pillIconSource
            flashIconSource: root.pillFlashLogoSource
            inkColor: root.pillInk
            label: root.pillLabel
            accentColor: root.pillAccent
            blink: root.pillBlink
            busy: root.pillBusy
            attention: root.pillAttention
            active: root.pillActive
            stateKey: root.pillStateKey

            onUrlsDropped: urls => root.handleDropUrls(urls)
        }
    }

    // ------------------------------------------------------------------
    // Popout: one stacked-card view
    // ------------------------------------------------------------------

    popoutContent: Component {
        NearDropPopout {
            status: root.status
            nowSec: root.nowSec
            nearby: root.nearby
            nearbyBusy: root.nearbyBusy
            online: root.online
            notice: root.notice
            updatePhase: root.updatePhase
            sendOpenTick: root.sendOpenTick
            starsEnabled: root.starsEnabled
            starDensity: root.starDensity
            starSpeed: root.starSpeed
            appearGlow: root.appearGlow
            appearMotion: root.appearMotion
            appearTrail: root.appearTrail
            cornerAmount: root.appearCorners
            accentColor: root.appearAccent
            viewportHeight: 500

            onResolveRequest: (id, decision) => root.resolveRequest(id, decision)
            onTrustDevice: (deviceId, name, kind, decision) => root.setTrust(deviceId, name, kind, decision)
            onSendTo: deviceId => root.sendTo(deviceId)
            onSetAirDrop: (on, minutes) => root.setAirDrop(on, minutes)
            onRefresh: {
                root.refreshStatus();
                root.refreshNearby();
            }
            onRefreshNearby: root.refreshNearby()
            onPickFiles: root.pickFiles()
            onPickSendFolder: root.pickSendFolder()
            onRemoveStaged: path => root.removeStaged(path)
            onClearStaged: root.clearStaged()
            onOpenPath: path => root.openPath(path)
            onRenamePc: name => root.renamePc(name)
            onPickReceiveFolder: root.pickReceiveFolder()
            onCheckUpdate: root.checkUpdate()
            onUpdateNow: root.updateNow()
            onSetUpdateBeta: enabled => root.setUpdateBeta(enabled)
            onSetExperimental: enabled => root.setExperimental(enabled)
            onSetExperiment: (experimentId, enabled) => root.setExperiment(experimentId, enabled)
            onSetAppearance: patch => root.setAppearance(patch)
            onReloadPlugin: root.requestPluginReload("manual")
            onDismissNotice: root.setNotice("")
            capabilitiesData: root.capabilitiesData
            capabilitiesLoading: root.capabilitiesLoading
            capabilitiesError: root.capabilitiesError
            capabilitiesChecked: root.capabilitiesChecked
            onLoadCapabilities: root.loadCapabilities()
            onFinishCapabilities: root.finishCapabilities()
        }
    }

    popoutWidth: 420
    popoutHeight: 596

}
