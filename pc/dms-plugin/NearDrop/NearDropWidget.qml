import QtQuick
import QtQuick.Shapes
import Quickshell
import qs.Common
import qs.Services
import qs.Widgets
import qs.Modules.Plugins

/*
 * NearDrop bar widget for DankMaterialShell / Dux Shell (1.0.1).
 *
 * Everything lives in the widget popout:
 *   Receive  - live ring, speed/size, recent files
 *   Send     - pick nearby Android phones, choose files (picker or drag & drop),
 *              starry send animation, live progress
 *   Devices  - pairing code, PC name, paired phones
 *   Settings - PC name/code/save folder/service, paired phones, in-app update,
 *              appearance (theme, accent, animation speed, star density)
 *
 * Performance: the status poll writes each value only when it changes, so
 * bindings and list delegates are not rebuilt on every poll. Rings are drawn
 * with Qt Quick Shapes (GPU) and progress animates locally with a
 * NumberAnimation. The send stars are a small Canvas that only repaints while
 * a send is active.
 */
PluginComponent {
    id: root

    property var popoutService: null

    readonly property string portText: (pluginData && pluginData.port) ? String(pluginData.port) : "8787"
    readonly property string baseUrl: "http://127.0.0.1:" + root.portText
    readonly property bool calm: Theme.reduceMotion === true
    readonly property color ink: {
        if (root.themeName === "dark") return "#eef3fb";
        if (root.themeName === "light") return "#0f1722";
        return Theme.surfaceText;
    }
    readonly property color muted: {
        if (root.themeName === "dark") return "#a9b4c4";
        if (root.themeName === "light") return "#51607a";
        return Theme.surfaceVariantText !== undefined ? Theme.surfaceVariantText : Qt.rgba(0.65, 0.69, 0.76, 1);
    }
    readonly property color card: {
        if (root.themeName === "dark") return "#171d27";
        if (root.themeName === "light") return "#ffffff";
        return Theme.surfaceContainerHigh !== undefined ? Theme.surfaceContainerHigh : Theme.surfaceContainer;
    }
    readonly property color cardInner: {
        if (root.themeName === "dark") return "#10151d";
        if (root.themeName === "light") return "#eef2f8";
        return Theme.surfaceContainer !== undefined ? Theme.surfaceContainer : Theme.surfaceContainerHigh;
    }
    readonly property color accent: {
        if (root.accentName === "violet") return "#9678ff";
        if (root.accentName === "emerald") return "#3ddc84";
        if (root.accentName === "sunset") return "#ff8a65";
        if (root.accentName === "ocean") return "#4cc5f2";
        return Theme.primary;
    }
    readonly property color accentInk: (root.accentName === "emerald" || root.accentName === "sunset" || root.accentName === "ocean") ? "#08121a" : "#ffffff"
    readonly property color danger: "#ff8f87"
    readonly property color okColor: "#3ddc84"

    // ------------------------------------------------------------------
    // State written only when values change
    // ------------------------------------------------------------------
    property bool online: false
    property string pcName: "This PC"
    property string pairCode: "------"
    property string addressText: "no Wi-Fi address"
    property string receiveDir: ""
    property string versionText: "1.0.1"
    property var devices: []
    property string devicesSig: ""
    property var recent: []
    property string recentSig: ""
    property var transfer: ({})
    property string transferSig: ""
    property var lastDone: ({})
    property string lastDoneKey: ""
    property bool showDone: false
    property int uiTab: 0
    property real percentTarget: 0
    property real shownPercent: 0
    property int pollFailures: 0
    property bool pollBusy: false
    property int postSeq: 0
    property string actionMsg: ""
    property bool actionOk: true
    property bool copied: false
    property bool editingName: false
    property bool nameErr: false
    property string nameMsg: ""
    property string nameDraft: ""
    property string pendingUnpairId: ""
    property real donePulse: 0
    property real doneFlash: 0
    property real liveGlow: 0

    // Appearance (stored by neardropd, shared with the receive overlay)
    property string themeName: "dark"
    property string accentName: "ocean"
    property real animSpeed: 1.0
    property real starDensity: 1.0
    property bool updateAvailable: false
    property string updateLatest: ""
    property string updateError: ""
    property string updateSize: ""
    property bool updateChecking: false
    property bool updateInstalling: false
    property string updateCheckedText: ""
    property string updateSig: ""
    property var prepare: ({})
    property string prepareSig: ""
    property var sendJob: ({})
    property string sendSig: ""
    property var nearby: []
    property string nearbySig: ""
    property string nearbyTargetId: ""
    property var sendFiles: []
    property string sendFilesSig: ""
    property real sendPercentTarget: 0
    property real sendShownPercent: 0
    property bool nearbyBusy: false
    property real starTick: 0

    readonly property bool receiving: root.online && root.transfer.active === true
    readonly property bool sending: root.online && root.sendJob.active === true
    readonly property bool preparing: root.online && root.prepare.active === true
    readonly property int activeTab: root.uiTab
    readonly property var sendTarget: {
        for (let i = 0; i < root.nearby.length; i++) {
            if (root.nearby[i].id === root.nearbyTargetId) return root.nearby[i];
        }
        return null;
    }
    readonly property bool receiving: root.online && root.transfer.active === true
    readonly property var recentList: root.recent.slice(0, 6)
    readonly property string pillDoneText: {
        const n = root.lastDone.count || 1;
        return n === 1 ? "Received" : (n + " received");
    }
    readonly property string doneTitle: {
        const n = root.lastDone.count || 1;
        return n === 1 ? "File received" : (n + " files received");
    }
    readonly property string doneSubtitle: {
        if (!root.lastDone || (!root.lastDone.seq && !root.lastDone.at)) return "";
        const parts = [];
        if (root.lastDone.from) parts.push("From " + root.lastDone.from);
        if (root.lastDone.bytes > 0) parts.push(root.formatSize(root.lastDone.bytes));
        if (root.lastDone.duration > 0) parts.push(root.formatDuration(root.lastDone.duration));
        return parts.join(" · ");
    }
    readonly property string heroPercentText: root.receiving ? (Math.round(root.shownPercent) + "%") : (root.showDone ? String(root.lastDone.count || 1) : "Ready")
    readonly property string heroLabelText: root.receiving
        ? (root.transfer.total > 1 ? ((root.transfer.index || 1) + " of " + root.transfer.total) : "Receiving")
        : (root.showDone ? ((root.lastDone.count || 1) === 1 ? "file" : "files") : "Waiting for phone")
    readonly property string sendTitle: {
        if (root.sending) return "Sending to " + (root.sendJob.to || "phone");
        if (root.sendJob.done === true && !root.sendJob.active) return "Files sent";
        return "Send to a phone";
    }
    readonly property string sendSubtitle: {
        if (root.sendJob.active === true) return (root.sendJob.file || "Sending…");
        if (root.sendJob.error) return String(root.sendJob.error);
        if (root.sendJob.done === true) {
            const n = root.sendJob.total || root.sendFiles.length || 1;
            return n === 1 ? "1 file delivered to " + (root.sendJob.to || "phone") : (n + " files delivered to " + (root.sendJob.to || "phone"));
        }
        return root.sendTarget ? ("Ready to send to " + (root.sendTarget.name || "Android")) : "Pick a nearby Android phone, then add files";
    }
    readonly property string updateStatusText: {
        if (root.updateInstalling) return "Installing NearDrop " + (root.updateLatest || "") + "… the service restarts shortly.";
        if (root.updateChecking) return "Checking for updates…";
        if (root.updateError !== "") return "Update check failed: " + root.updateError;
        if (root.updateAvailable) return "NearDrop " + root.updateLatest + " is available" + (root.updateSize !== "" ? (" (" + root.updateSize + ")") : "") + ".";
        if (root.updateCheckedText !== "") return "NearDrop " + root.versionText + " is up to date · checked " + root.updateCheckedText;
        return "Automatic check runs when the service starts (cached for 24 h).";
    }

    // ------------------------------------------------------------------
    // Formatting
    // ------------------------------------------------------------------
    function rgba(color, alpha) {
        const c = (typeof color === "string") ? Qt.color(color) : color;
        const a = (alpha === undefined) ? ((c && c.a !== undefined) ? c.a : 1) : alpha;
        const r = Math.round(Math.max(0, Math.min(1, c.r)) * 255);
        const g = Math.round(Math.max(0, Math.min(1, c.g)) * 255);
        const b = Math.round(Math.max(0, Math.min(1, c.b)) * 255);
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
    function shortPath(text) {
        const s = String(text || "");
        return s.length > 36 ? "…" + s.slice(-35) : s;
    }
    function baseName(path) {
        const s = String(path || "");
        const parts = s.split("/");
        return parts[parts.length - 1] || s;
    }
    function urlToPath(u) {
        let s = String(u || "");
        if (s.indexOf("file://") === 0) {
            s = s.slice(7);
            try { s = decodeURIComponent(s); } catch (e) {}
        }
        return s;
    }
    function themeLabel(v) {
        if (v === "light") return "Light";
        if (v === "system") return "System";
        return "Dark";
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
        xhr.timeout = 1500;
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

    function refresh() {
        if (root.pollBusy) return;
        root.pollBusy = true;
        root.request("GET", "/v1/admin/status", null, function(data, code) {
            root.pollBusy = false;
            if (code === 200 && data && data.ok) {
                root.pollFailures = 0;
                if (!root.online) root.online = true;
                root.applyStatus(data);
            } else {
                root.pollFailures += 1;
                if (root.pollFailures >= 2 && root.online) {
                    root.online = false;
                    root.transfer = ({});
                    root.transferSig = "";
                    root.percentTarget = 0;
                    percentAnim.stop();
                    root.shownPercent = 0;
                    root.showDone = false;
                }
            }
        });
    }

    function setPercent(value) {
        const v = Math.max(0, Math.min(100, Number(value || 0)));
        if (Math.abs(v - root.percentTarget) < 0.02 && Math.abs(v - root.shownPercent) < 0.6) return;
        root.percentTarget = v;
        if (root.calm) {
            percentAnim.stop();
            root.shownPercent = v;
            return;
        }
        percentAnim.stop();
        percentAnim.from = root.shownPercent;
        percentAnim.to = v;
        percentAnim.duration = Math.max(130, Math.min(340, 160 + Math.abs(v - root.shownPercent) * 6));
        percentAnim.restart();
    }

    function setSendPercent(value) {
        const v = Math.max(0, Math.min(100, Number(value || 0)));
        if (Math.abs(v - root.sendPercentTarget) < 0.02 && Math.abs(v - root.sendShownPercent) < 0.6) return;
        root.sendPercentTarget = v;
        if (root.calm) {
            sendPercentAnim.stop();
            root.sendShownPercent = v;
            return;
        }
        sendPercentAnim.stop();
        sendPercentAnim.from = root.sendShownPercent;
        sendPercentAnim.to = v;
        sendPercentAnim.duration = Math.max(120, Math.min(320, 150 + Math.abs(v - root.sendShownPercent) * 5));
        sendPercentAnim.restart();
    }

    function applyStatus(data) {
        const name = data.name ? String(data.name) : "This PC";
        if (name !== root.pcName) root.pcName = name;
        const code = data.code ? String(data.code) : "------";
        if (code !== root.pairCode) root.pairCode = code;
        const addr = (data.addresses && data.addresses.length > 0) ? data.addresses.join(", ") : "no Wi-Fi address";
        if (addr !== root.addressText) root.addressText = addr;
        const dir = data.receive_dir ? String(data.receive_dir) : "";
        if (dir !== root.receiveDir) root.receiveDir = dir;
        const ver = data.version ? String(data.version) : "1.0.0";
        if (ver !== root.versionText) root.versionText = ver;

        const devs = data.devices || [];
        let dsig = "";
        for (let i = 0; i < devs.length; i++) {
            dsig += (devs[i].id || "") + "|" + (devs[i].name || "") + "|" + (devs[i].paired_at || 0) + ";";
        }
        if (dsig !== root.devicesSig) {
            root.devicesSig = dsig;
            root.devices = devs;
            if (root.pendingUnpairId !== "" && !devs.some(function(d) { return d.id === root.pendingUnpairId; })) {
                root.pendingUnpairId = "";
            }
        }

        const rec = data.recent || [];
        let rsig = "";
        for (let j = 0; j < rec.length; j++) {
            rsig += (rec[j].path || "") + "|" + (rec[j].at || 0) + "|" + (rec[j].size || 0) + ";";
        }
        if (rsig !== root.recentSig) {
            root.recentSig = rsig;
            root.recent = rec;
        }

        const t = data.transfer || {};
        const tsig = [
            t.active ? 1 : 0,
            t.file || "",
            t.index || 0,
            t.total || 0,
            Math.round(Number(t.received || 0) / 8192),
            t.size || 0,
            Math.round(Number(t.speed || 0) / 8192),
            t.from || "",
            (typeof t.overall_percent === "number") ? t.overall_percent : "n"
        ].join("|");
        if (tsig !== root.transferSig) {
            root.transferSig = tsig;
            root.transfer = t;
        }

        if (t.active === true) {
            let pct = 0;
            if (typeof t.overall_percent === "number" && isFinite(t.overall_percent)) pct = t.overall_percent;
            else if (t.size > 0 && typeof t.percent === "number" && isFinite(t.percent)) pct = t.percent;
            root.setPercent(pct);
        } else if (root.percentTarget !== 0) {
            root.setPercent(0);
        }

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
                doneHideTimer.restart();
                if (!root.calm) {
                    donePulseAnim.stop();
                    doneFlashAnim.stop();
                    root.donePulse = 0;
                    root.doneFlash = 0;
                    donePulseAnim.restart();
                    doneFlashAnim.restart();
                }
            }
        }

        const ap = data.appearance || {};
        const theme = ap.theme ? String(ap.theme) : "dark";
        if (theme !== root.themeName) root.themeName = theme;
        const accent = ap.accent ? String(ap.accent) : "ocean";
        if (accent !== root.accentName) root.accentName = accent;
        const spd = Number(ap.speed || 1.0);
        if (isFinite(spd) && Math.abs(spd - root.animSpeed) > 0.001) root.animSpeed = spd;
        const stars = Number(ap.stars || 1.0);
        if (isFinite(stars) && Math.abs(stars - root.starDensity) > 0.001) root.starDensity = stars;

        const up = data.update || {};
        const usig = [
            up.available ? 1 : 0,
            up.latest || "",
            up.error || "",
            up.size || 0,
            up.checking ? 1 : 0,
            up.installing ? 1 : 0,
            up.checked_at ? Math.round(up.checked_at) : 0
        ].join("|");
        if (usig !== root.updateSig) {
            root.updateSig = usig;
            const wasChecking = root.updateChecking;
            root.updateAvailable = up.available === true;
            root.updateLatest = up.latest ? String(up.latest) : "";
            root.updateError = up.error ? String(up.error) : "";
            root.updateSize = up.size > 0 ? root.formatSize(up.size) : "";
            root.updateChecking = up.checking === true;
            if (root.updateChecking && !wasChecking && root.actionMsg === "Checking for updates…") {
                root.flashAction("Checking for updates…", true);
            }
            if (!root.updateChecking && wasChecking) {
                if (root.updateAvailable) root.flashAction("NearDrop " + root.updateLatest + " is available.", true);
                else if (root.updateError !== "") root.flashAction("Update check failed.", false);
                else root.flashAction("NearDrop is up to date.", true);
            }
            root.updateInstalling = up.installing === true;
            root.updateCheckedText = up.checked_at > 0 ? root.formatTime(up.checked_at) : "";
        }

        const pr = data.prepare || {};
        const psig = [pr.active ? 1 : 0, pr.device_id || "", pr.name || "", Math.round(Number(pr.since || 0) * 10)].join("|");
        if (psig !== root.prepareSig) {
            root.prepareSig = psig;
            root.prepare = pr;
        }

        const sj = data.send || {};
        const sgsig = [
            sj.active ? 1 : 0,
            sj.done ? 1 : 0,
            sj.error || "",
            sj.file || "",
            sj.index || 0,
            sj.total || 0,
            Math.round(Number(sj.sent || 0) / 8192),
            sj.total_bytes || 0,
            Math.round(Number(sj.percent || 0) * 2),
            sj.to || ""
        ].join("|");
        if (sgsig !== root.sendSig) {
            root.sendSig = sgsig;
            const wasSending = root.sendJob.active === true;
            root.sendJob = sj;
            if (wasSending && sj.active !== true && sj.done === true && root.sendFiles.length > 0) {
                root.sendFiles = [];
            }
        }
        if (sj.active === true) {
            root.setSendPercent(Number(sj.percent || 0));
        } else if (sj.done === true) {
            root.setSendPercent(100);
        } else if (root.sendPercentTarget !== 0 || root.sendShownPercent !== 0) {
            root.setSendPercent(0);
        }
        root.starTick = root.starTick + 1;
    }

    function post(path, payload, onOk, failMsg) {
        root.postSeq += 1;
        root.request("POST", path, payload || ({}), function(data, code) {
            if (code === 200 && data && data.ok) {
                if (onOk) onOk(data);
            } else {
                let msg = failMsg || "Action failed.";
                if (data && data.error) msg += " (" + data.error + ")";
                root.flashAction(msg, false);
            }
        });
    }

    function flashAction(message, ok) {
        root.actionMsg = message;
        root.actionOk = ok !== false;
        actionMsgTimer.restart();
    }

    function copyText(text) {
        Quickshell.execDetached(["dms", "cl", "copy", String(text || "")]);
    }
    function copyCode() {
        if (root.pairCode !== "------") {
            root.copyText(root.pairCode);
            root.copied = true;
            copiedTimer.restart();
        }
    }
    function newCode() {
        root.post("/v1/admin/code", {}, function(data) {
            if (data.code) root.pairCode = String(data.code);
            root.flashAction("New pair code ready.", true);
        }, "Could not generate a new code.");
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
            root.nameErr = false;
            root.nameMsg = "";
            return;
        }
        root.post("/v1/admin/name", { "name": name }, function(data) {
            root.pcName = data.name ? String(data.name) : name;
            root.editingName = false;
            root.nameErr = false;
            root.nameMsg = "";
            root.flashAction("PC renamed.", true);
        }, "Could not rename this PC.");
    }
    function requestUnpair(device) {
        if (!device || !device.id) return;
        if (root.pendingUnpairId !== device.id) {
            root.pendingUnpairId = device.id;
            unpairTimer.restart();
            return;
        }
        root.pendingUnpairId = "";
        const id = device.id;
        root.post("/v1/admin/unpair", { "id": id }, function() {
            const next = root.devices.filter(function(d) { return d.id !== id; });
            root.devices = next;
            root.devicesSig = "";
            root.flashAction("Removed " + (device.name || "phone") + ".", true);
        }, "Could not unpair this phone.");
    }
    function openFolder() {
        if (root.receiveDir) Quickshell.execDetached(["xdg-open", root.receiveDir]);
    }
    function openPath(path) {
        if (path) Quickshell.execDetached(["xdg-open", String(path)]);
    }
    function beginRename() {
        root.nameDraft = root.pcName;
        root.nameErr = false;
        root.nameMsg = "";
        root.editingName = true;
    }

    // ---- Appearance --------------------------------------------------
    function setAppearance(key, value) {
        const payload = {};
        payload[key] = value;
        if (key === "theme") root.themeName = String(value);
        else if (key === "accent") root.accentName = String(value);
        else if (key === "speed") root.animSpeed = Number(value);
        else if (key === "stars") root.starDensity = Number(value);
        root.request("POST", "/v1/admin/appearance", payload, function(data, code) {
            if (code === 200 && data && data.ok) {
                root.applyAppearanceFromServer(data.appearance);
            } else {
                root.flashAction("Could not save appearance.", false);
            }
        });
    }
    function applyAppearanceFromServer(ap) {
        if (!ap) return;
        if (ap.theme) root.themeName = String(ap.theme);
        if (ap.accent) root.accentName = String(ap.accent);
        if (isFinite(Number(ap.speed))) root.animSpeed = Number(ap.speed);
        if (isFinite(Number(ap.stars))) root.starDensity = Number(ap.stars);
    }

    // ---- Updates -----------------------------------------------------
    function checkUpdate() {
        if (root.updateChecking) return;
        root.updateChecking = true;
        root.updateError = "";
        root.flashAction("Checking for updates…", true);
        root.request("POST", "/v1/admin/update/check", {}, function(data, code) {
            if (code === 200 && data && data.ok) {
                const up = data.update || {};
                root.updateAvailable = up.available === true;
                root.updateLatest = up.latest ? String(up.latest) : "";
                root.updateError = up.error ? String(up.error) : "";
                root.updateSize = up.size > 0 ? root.formatSize(up.size) : "";
                root.updateChecking = up.checking === true;
                root.updateInstalling = up.installing === true;
                root.updateCheckedText = up.checked_at > 0 ? root.formatTime(up.checked_at) : "";
                root.updateSig = "";
                if (root.updateChecking) root.flashAction("Checking for updates…", true);
                else if (root.updateError !== "") root.flashAction("Update check failed: " + root.updateError, false);
                else if (root.updateAvailable) root.flashAction("NearDrop " + root.updateLatest + " is available.", true);
                else root.flashAction("NearDrop is up to date.", true);
            } else {
                root.updateChecking = false;
                root.updateError = (data && data.error) ? String(data.error) : "network error";
                root.flashAction("Update check failed.", false);
            }
        });
    }
    function installUpdate() {
        if (root.updateInstalling || !root.updateAvailable) return;
        root.updateInstalling = true;
        root.flashAction("Installing update…", true);
        root.request("POST", "/v1/admin/update/install", {}, function(data, code) {
            if (code === 200 && data && data.ok) {
                root.updateInstalling = true;
                root.flashAction("Installing NearDrop " + (data.version || "") + "…", true);
            } else {
                root.updateInstalling = false;
                let msg = "Could not install the update.";
                if (data && data.error) msg += " (" + data.error + ")";
                root.flashAction(msg, false);
            }
        });
    }

    // ---- Send --------------------------------------------------------
    function refreshNearby() {
        if (root.nearbyBusy || !root.online) return;
        root.nearbyBusy = true;
        root.request("GET", "/v1/admin/nearby?refresh=1", null, function(data, code) {
            root.nearbyBusy = false;
            if (code === 200 && data && data.ok) {
                const list = data.devices || [];
                let sig = "";
                for (let i = 0; i < list.length; i++) {
                    sig += (list[i].id || "") + "|" + (list[i].name || "") + "|" + (list[i].host || "") + "|" + (list[i].port || 0) + "|" + (list[i].token || "").slice(0, 8) + ";";
                }
                if (sig !== root.nearbySig) {
                    root.nearbySig = sig;
                    root.nearby = list;
                }
                let keep = false;
                for (let k = 0; k < list.length; k++) {
                    if (list[k].id === root.nearbyTargetId) keep = true;
                }
                if (!keep) {
                    root.nearbyTargetId = list.length === 1 ? list[0].id : "";
                }
            }
        });
    }
    function chooseTarget(device) {
        if (!device || !device.id) return;
        root.nearbyTargetId = String(device.id);
    }
    function addSendPaths(paths) {
        const next = root.sendFiles.slice(0);
        for (let i = 0; i < paths.length; i++) {
            const p = String(paths[i] || "").trim();
            if (p !== "" && next.indexOf(p) === -1) next.push(p);
        }
        root.sendFiles = next;
    }
    function addDroppedPaths(paths) {
        const clean = [];
        for (let i = 0; i < paths.length; i++) {
            const p = root.urlToPath(paths[i]).trim();
            if (p !== "") clean.push(p);
        }
        if (clean.length > 0) {
            root.addSendPaths(clean);
            root.flashAction(clean.length + (clean.length === 1 ? " file added." : " files added."), true);
        }
    }
    function pickFiles() {
        root.post("/v1/admin/pick_files", {}, function(data) {
            const paths = data.paths || [];
            if (paths.length > 0) {
                root.addSendPaths(paths);
                root.flashAction(paths.length + (paths.length === 1 ? " file added." : " files added."), true);
            }
        }, "Could not open the file picker.");
    }
    function pickFolder() {
        root.post("/v1/admin/pick_folder", {}, function(data) {
            if (data.cancelled) return;
            if (data.receive_dir) root.receiveDir = String(data.receive_dir);
            root.flashAction("Save folder updated.", true);
        }, "Could not open the folder picker.");
    }
    function removeSendFile(index) {
        const next = root.sendFiles.slice(0);
        next.splice(index, 1);
        root.sendFiles = next;
    }
    function clearSendFiles() {
        root.sendFiles = [];
    }
    function startSend() {
        if (root.sending) return;
        if (!root.sendTarget) {
            root.flashAction("Pick a phone first.", false);
            return;
        }
        if (root.sendFiles.length === 0) {
            root.flashAction("Add at least one file.", false);
            return;
        }
        const dev = root.sendTarget;
        root.post("/v1/admin/send", { files: root.sendFiles.slice(0), device: dev }, function(data) {
            root.flashAction("Sending " + root.sendFiles.length + (root.sendFiles.length === 1 ? " file to " : " files to ") + (dev.name || "phone") + "…", true);
        }, "Could not start the send.");
    }
    function openSendPage() {
        root.uiTab = 1;
        root.refreshNearby();
    }

    onReceivingChanged: {
        if (root.receiving) {
            root.showDone = false;
        }
    }

    // ------------------------------------------------------------------
    // Timers and animations
    // ------------------------------------------------------------------
    Timer {
        id: pollTimer
        interval: (root.receiving || root.sending || root.preparing) ? 160 : (root.activeTab === 2 ? 900 : 1200)
        repeat: true
        running: true
        triggeredOnStart: true
        onTriggered: root.refresh()
    }
    Timer {
        id: nearbyTimer
        interval: 2600
        repeat: true
        running: root.online && root.activeTab === 1 && !root.calm
        triggeredOnStart: true
        onTriggered: root.refreshNearby()
    }
    Timer {
        id: starsTimer
        interval: 40
        repeat: true
        running: root.sending && root.activeTab === 1 && !root.calm
        onTriggered: root.starTick = root.starTick + 1
    }
    onUiTabChanged: {
        if (root.uiTab === 1 && root.online) root.refreshNearby();
    }
    onOnlineChanged: {
        if (root.online && root.activeTab === 1) root.refreshNearby();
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
    Timer {
        id: unpairTimer
        interval: 2600
        onTriggered: root.pendingUnpairId = ""
    }

    NumberAnimation {
        id: percentAnim
        target: root
        property: "shownPercent"
        easing.type: Easing.OutCubic
    }
    NumberAnimation {
        id: sendPercentAnim
        target: root
        property: "sendShownPercent"
        easing.type: Easing.OutCubic
    }
    NumberAnimation {
        id: donePulseAnim
        target: root
        property: "donePulse"
        from: 0
        to: 1
        duration: 760
        easing.type: Easing.OutCubic
    }
    NumberAnimation {
        id: doneFlashAnim
        target: root
        property: "doneFlash"
        from: 0.28
        to: 0
        duration: 780
        easing.type: Easing.OutCubic
    }
    SequentialAnimation {
        loops: Animation.Infinite
        running: root.receiving && !root.calm
        NumberAnimation { target: root; property: "liveGlow"; from: 0; to: 1; duration: 760; easing.type: Easing.InOutSine }
        NumberAnimation { target: root; property: "liveGlow"; from: 1; to: 0; duration: 760; easing.type: Easing.InOutSine }
    }

    // ------------------------------------------------------------------
    // Reusable components
    // ------------------------------------------------------------------
    component PillButton: Rectangle {
        id: btn
        property string label: ""
        property bool primary: false
        property bool compact: false
        signal clicked()
        implicitHeight: compact ? 32 : 38
        implicitWidth: btnRow.implicitWidth + (compact ? 22 : 30)
        radius: height / 2
        color: btn.primary ? root.accent : root.rgba(root.ink, mouse.containsMouse ? 0.12 : 0.06)
        border.width: 1
        border.color: btn.primary ? root.rgba(root.ink, 0.22) : root.rgba(root.ink, 0.12)
        scale: mouse.pressed ? 0.97 : 1.0
        Behavior on scale { NumberAnimation { duration: 90 } }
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

    component ChoiceChip: Rectangle {
        id: chip
        property string label: ""
        property bool selected: false
        signal clicked()
        implicitWidth: chipLabel.implicitWidth + 26
        implicitHeight: 32
        radius: 16
        color: chip.selected ? root.rgba(root.accent, 0.22) : root.rgba(root.ink, 0.06)
        border.width: 1
        border.color: chip.selected ? root.rgba(root.accent, 0.55) : root.rgba(root.ink, 0.10)
        Behavior on color { ColorAnimation { duration: 140 } }
        StyledText {
            id: chipLabel
            anchors.centerIn: parent
            text: chip.label
            color: chip.selected ? root.accent : root.ink
            font.pixelSize: Theme.fontSizeSmall
            font.weight: chip.selected ? Font.Bold : Font.Medium
        }
        MouseArea {
            anchors.fill: parent
            cursorShape: Qt.PointingHandCursor
            onClicked: chip.clicked()
        }
    }

    component SectionTitle: StyledText {
        text: ""
        color: root.accent
        font.pixelSize: 10
        font.weight: Font.Bold
        font.letterSpacing: 1.2
    }

    component InfoRow: Row {
        property string k: ""
        property string v: ""
        width: parent ? parent.width : 0
        spacing: 8
        StyledText {
            text: k
            width: 96
            color: root.muted
            font.pixelSize: Theme.fontSizeSmall
            elide: Text.ElideRight
        }
        StyledText {
            text: v
            width: Math.max(10, parent.width - 104)
            color: root.ink
            font.pixelSize: Theme.fontSizeSmall
            wrapMode: Text.WrapAnywhere
        }
    }

    component ProgressRing: Shape {
        id: ring
        property real value: 0
        property real thickness: 5
        property color trackColor: root.rgba(root.ink, 0.10)
        property color fillColor: root.accent
        property real inset: 2
        width: 40
        height: 40
        antialiasing: true
        layer.enabled: true
        layer.samples: 4
        readonly property real arcRadius: Math.max(1, Math.min(width, height) / 2 - thickness / 2 - inset)
        ShapePath {
            strokeColor: ring.trackColor
            strokeWidth: ring.thickness
            fillColor: "transparent"
            capStyle: ShapePath.RoundCap
            PathAngleArc {
                centerX: ring.width / 2
                centerY: ring.height / 2
                radiusX: ring.arcRadius
                radiusY: ring.arcRadius
                startAngle: 0
                sweepAngle: 360
            }
        }
        ShapePath {
            strokeColor: ring.value > 0.004 ? ring.fillColor : "transparent"
            strokeWidth: ring.thickness
            fillColor: "transparent"
            capStyle: ShapePath.RoundCap
            PathAngleArc {
                centerX: ring.width / 2
                centerY: ring.height / 2
                radiusX: ring.arcRadius
                radiusY: ring.arcRadius
                startAngle: -90
                sweepAngle: 360 * Math.max(0.002, Math.min(1, ring.value))
            }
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
                    : (root.showDone ? root.rgba(root.okColor, 0.5) : root.rgba(root.ink, 0.12))
                Behavior on width { NumberAnimation { duration: 160; easing.type: Easing.OutCubic } }
                Behavior on border.color { ColorAnimation { duration: 200 } }

                Rectangle {
                    anchors.left: parent.left
                    anchors.top: parent.top
                    anchors.bottom: parent.bottom
                    width: Math.min(parent.width * 0.6, 88)
                    radius: parent.radius
                    visible: root.receiving || root.showDone
                    gradient: Gradient {
                        orientation: Gradient.Horizontal
                        GradientStop {
                            position: 0.0
                            color: root.rgba(root.receiving ? root.accent : root.okColor, root.receiving ? 0.24 : 0.14)
                        }
                        GradientStop { position: 1.0; color: root.rgba(root.accent, 0.0) }
                    }
                }
                Rectangle {
                    anchors.fill: parent
                    radius: parent.radius
                    color: root.okColor
                    opacity: root.doneFlash * 0.45
                }
                Rectangle {
                    visible: root.updateAvailable && !root.updateInstalling
                    width: 8
                    height: 8
                    radius: 4
                    color: "#ff5a5a"
                    border.width: 1.5
                    border.color: root.card
                    anchors.right: parent.right
                    anchors.top: parent.top
                    anchors.rightMargin: 1
                    anchors.topMargin: 1
                    z: 5
                }

                Row {
                    id: hRow
                    anchors.centerIn: parent
                    spacing: 6

                    Item {
                        width: 20
                        height: 20
                        anchors.verticalCenter: parent.verticalCenter

                        ProgressRing {
                            anchors.fill: parent
                            visible: root.receiving || root.showDone
                            thickness: 2.2
                            inset: 1.5
                            value: root.receiving ? root.shownPercent / 100 : (root.showDone ? 1 : 0)
                            fillColor: (root.showDone && !root.receiving) ? root.okColor : root.accent
                        }
                        DankIcon {
                            anchors.centerIn: parent
                            name: root.receiving ? "arrow_downward" : (root.showDone ? "check" : "send")
                            size: 11
                            color: root.receiving ? root.accent : (root.showDone ? root.okColor : root.ink)
                        }
                    }
                    StyledText {
                        anchors.verticalCenter: parent.verticalCenter
                        visible: root.receiving
                        text: Math.round(root.shownPercent) + "%"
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
                    : (root.showDone ? root.rgba(root.okColor, 0.5) : root.rgba(root.ink, 0.12))
                Behavior on height { NumberAnimation { duration: 160; easing.type: Easing.OutCubic } }

                Rectangle {
                    anchors.fill: parent
                    radius: parent.radius
                    color: root.okColor
                    opacity: root.doneFlash * 0.45
                }

                Column {
                    id: vCol
                    anchors.centerIn: parent
                    spacing: 2

                    Item {
                        width: 20
                        height: 20
                        anchors.horizontalCenter: parent.horizontalCenter

                        ProgressRing {
                            anchors.fill: parent
                            visible: root.receiving || root.showDone
                            thickness: 2.2
                            inset: 1.5
                            value: root.receiving ? root.shownPercent / 100 : (root.showDone ? 1 : 0)
                            fillColor: (root.showDone && !root.receiving) ? root.okColor : root.accent
                        }
                        DankIcon {
                            anchors.centerIn: parent
                            name: root.receiving ? "arrow_downward" : (root.showDone ? "check" : "send")
                            size: 11
                            color: root.receiving ? root.accent : (root.showDone ? root.okColor : root.ink)
                        }
                    }
                    StyledText {
                        anchors.horizontalCenter: parent.horizontalCenter
                        visible: root.receiving
                        text: Math.round(root.shownPercent) + "%"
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
    popoutWidth: 440
    popoutHeight: 700

    popoutContent: Component {
        PopoutComponent {
            id: pop
            headerText: "NearDrop"
            detailsText: !root.online
                ? "Service offline"
                : (root.preparing
                    ? (root.pcName + " · Ready to receive…")
                    : (root.receiving
                        ? (root.pcName + " · receiving from " + (root.transfer.from || "phone"))
                        : (root.sending
                            ? (root.pcName + " · sending to " + (root.sendJob.to || "phone"))
                            : (root.pcName + " · " + root.addressText))))

            Item {
                id: ui
                width: parent.width
                height: Math.max(440, root.popoutHeight - pop.headerHeight - pop.detailsHeight - 46)

                // ---------------- Offline ----------------
                Rectangle {
                    visible: !root.online
                    anchors.left: parent.left
                    anchors.right: parent.right
                    anchors.top: parent.top
                    height: offlineCol.implicitHeight + 44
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
                            width: (tabBar.width - 6) / 4
                            radius: height / 2
                            x: 3 + root.activeTab * ((tabBar.width - 6) / 4)
                            color: root.rgba(root.accent, 0.22)
                            border.width: 1
                            border.color: root.rgba(root.accent, 0.4)
                            Behavior on x { NumberAnimation { duration: 220; easing.type: Easing.OutCubic } }
                        }
                        Row {
                            x: 3
                            width: tabBar.width - 6
                            height: tabBar.height
                            Repeater {
                                model: ["Receive", "Send", "Devices", "Settings"]
                                Item {
                                    width: (tabBar.width - 6) / 4
                                    height: tabBar.height
                                    StyledText {
                                        id: tabLabel
                                        anchors.centerIn: parent
                                        text: modelData
                                        color: root.activeTab === index ? root.accent : root.muted
                                        font.pixelSize: Theme.fontSizeSmall
                                        font.weight: root.activeTab === index ? Font.Bold : Font.Medium
                                        Behavior on color { ColorAnimation { duration: 150 } }
                                    }
                                    Rectangle {
                                        visible: modelData === "Settings" && root.updateAvailable && !root.updateInstalling
                                        width: 7
                                        height: 7
                                        radius: 3.5
                                        color: "#ff5a5a"
                                        anchors.left: tabLabel.right
                                        anchors.leftMargin: 3
                                        anchors.top: tabLabel.top
                                        anchors.topMargin: -1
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
                                    height: 296
                                    radius: 22
                                    color: root.card
                                    border.width: 1
                                    border.color: root.receiving
                                        ? root.rgba(root.accent, 0.40)
                                        : (root.showDone ? root.rgba(root.okColor, 0.30) : root.rgba(root.ink, 0.09))
                                    clip: true
                                    Behavior on border.color { ColorAnimation { duration: 220 } }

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
                                        color: root.okColor
                                        opacity: root.doneFlash
                                    }

                                    Column {
                                        anchors.horizontalCenter: parent.horizontalCenter
                                        anchors.top: parent.top
                                        anchors.topMargin: 14
                                        spacing: 4

                                        Item {
                                            width: 164
                                            height: 164
                                            anchors.horizontalCenter: parent.horizontalCenter

                                            // Tick dots around the ring (static, cheap)
                                            Repeater {
                                                model: 44
                                                Rectangle {
                                                    readonly property real ang: index * Math.PI * 2 / 44
                                                    width: index % 4 === 0 ? 2.4 : 1.7
                                                    height: width
                                                    radius: width / 2
                                                    x: 82 + Math.cos(ang) * 79 - width / 2
                                                    y: 82 + Math.sin(ang) * 79 - height / 2
                                                    color: root.rgba(root.ink, index % 4 === 0 ? 0.30 : 0.14)
                                                }
                                            }
                                            // Live soft glow ring
                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 150
                                                height: 150
                                                radius: 75
                                                color: "transparent"
                                                border.width: 1.5
                                                border.color: root.rgba(root.accent, 0.35)
                                                visible: root.receiving
                                                opacity: 0.2 + 0.7 * root.liveGlow
                                            }
                                            // Done pulse ring
                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 138
                                                height: 138
                                                radius: 69
                                                color: "transparent"
                                                border.width: 2
                                                border.color: root.okColor
                                                visible: root.showDone && !root.receiving && root.donePulse < 0.99
                                                opacity: Math.max(0, 0.8 * (1 - root.donePulse))
                                                scale: 0.82 + 0.42 * root.donePulse
                                            }
                                            ProgressRing {
                                                anchors.centerIn: parent
                                                width: 138
                                                height: 138
                                                thickness: 6
                                                inset: 2
                                                trackColor: root.rgba(root.ink, 0.10)
                                                value: root.receiving ? root.shownPercent / 100 : (root.showDone ? 1 : 0)
                                                fillColor: (root.showDone && !root.receiving) ? root.okColor : root.accent
                                            }
                                            Column {
                                                anchors.centerIn: parent
                                                spacing: 0
                                                DankIcon {
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    name: root.receiving ? "arrow_downward" : (root.showDone ? "check" : "wifi")
                                                    size: 28
                                                    color: root.receiving ? root.accent : (root.showDone ? root.okColor : root.muted)
                                                }
                                                StyledText {
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    text: root.heroPercentText
                                                    color: root.ink
                                                    font.pixelSize: root.receiving || root.showDone ? 28 : 18
                                                    font.weight: Font.Bold
                                                }
                                                StyledText {
                                                    anchors.horizontalCenter: parent.horizontalCenter
                                                    text: root.heroLabelText
                                                    color: root.muted
                                                    font.pixelSize: Theme.fontSizeSmall
                                                }
                                            }
                                        }

                                        StyledText {
                                            width: 320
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
                                            width: 330
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.receiving
                                                ? (root.transfer.file || "Incoming file…")
                                                : (root.showDone ? root.doneSubtitle : "Open NearDrop on Android and send files to this PC.")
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
                                        onClicked: root.openFolder()
                                        Row {
                                            spacing: 6
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "folder_open"; size: 16; color: root.ink }
                                            StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Show in folder"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium }
                                        }
                                    }
                                    PillButton {
                                        width: (parent.width - 8) / 2
                                        primary: true
                                        onClicked: root.openSendPage()
                                        Row {
                                            spacing: 6
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "upload"; size: 16; color: root.accentInk }
                                            StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Send files"; color: root.accentInk; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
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
                                    model: root.recentList
                                    delegate: Rectangle {
                                        required property var modelData
                                        width: receiveCol.width
                                        height: 54
                                        radius: 16
                                        color: fileMouse.containsMouse ? root.rgba(root.ink, 0.09) : root.rgba(root.ink, 0.045)
                                        border.width: 1
                                        border.color: root.rgba(root.ink, 0.06)
                                        Behavior on color { ColorAnimation { duration: 120 } }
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

                        // ================= SEND =================
                        Flickable {
                            id: sendPage
                            anchors.fill: parent
                            visible: root.activeTab === 1
                            contentWidth: width
                            contentHeight: sendCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds

                            Column {
                                id: sendCol
                                width: sendPage.width
                                spacing: 12

                                // Starry send animation card (drag & drop target)
                                Rectangle {
                                    id: sendCard
                                    width: parent.width
                                    height: 246
                                    radius: 22
                                    color: root.cardInner
                                    border.width: dropArea.containsDrag ? 2 : 1
                                    border.color: dropArea.containsDrag
                                        ? root.accent
                                        : (root.sending ? root.rgba(root.accent, 0.45) : (root.sendJob.done === true && !root.sendJob.active ? root.rgba(root.okColor, 0.35) : root.rgba(root.ink, 0.09)))
                                    clip: true
                                    Behavior on border.color { ColorAnimation { duration: 200 } }

                                    // Stars drawn only while sending (or on the sent screen).
                                    Canvas {
                                        id: sendStars
                                        anchors.fill: parent
                                        visible: root.sending || (root.sendJob.done === true && !root.sendJob.active)
                                        opacity: root.sending || (root.sendJob.done === true && !root.sendJob.active) ? 1 : 0
                                        property real ticker: root.starTick + root.sendShownPercent * 0.01 + root.animSpeed + root.starDensity + (root.accentName === "ocean" ? 0 : (root.accentName === "violet" ? 1 : (root.accentName === "emerald" ? 2 : 3)))
                                        onTickerChanged: requestPaint()
                                        onWidthChanged: requestPaint()
                                        onHeightChanged: requestPaint()
                                        onPaint: {
                                            var ctx = getContext("2d");
                                            var w = width;
                                            var h = height;
                                            ctx.clearRect(0, 0, w, h);
                                            var accentHex = root.accentName === "violet" ? "#9678ff"
                                                : (root.accentName === "emerald" ? "#3ddc84"
                                                : (root.accentName === "sunset" ? "#ff8a65" : "#4cc5f2"));
                                            var glow = ctx.createLinearGradient(0, h, 0, 0);
                                            glow.addColorStop(0, root.rgba(accentHex, 0.16));
                                            glow.addColorStop(0.65, root.rgba(accentHex, 0.03));
                                            glow.addColorStop(1, root.rgba(accentHex, 0));
                                            ctx.fillStyle = glow;
                                            ctx.fillRect(0, 0, w, h);
                                            var count = Math.round(52 * Math.max(0.3, Math.min(1.5, root.starDensity)));
                                            var t = Number(root.starTick) * 0.045 * root.animSpeed;
                                            var c = ctx;
                                            for (var i = 0; i < count; i++) {
                                                var sx = Math.abs(Math.sin((i + 1) * 12.9898) * 43758.5453) % 1;
                                                var sp = Math.abs(Math.sin((i + 1) * 78.233) * 12345.678) % 1;
                                                var rr = 0.7 + (Math.abs(Math.sin((i + 1) * 3.17) * 99.13) % 1) * 1.7;
                                                var gold = i % 3 === 0;
                                                var sa = 0.35 + (Math.abs(Math.sin((i + 1) * 9.71) * 17.3) % 1) * 0.55;
                                                var phase = (sp + t * (0.22 + sx * 0.6)) % 1.0;
                                                var x = sx * w + Math.sin(t * 0.8 + i * 0.7) * 14 * phase;
                                                var y = h - phase * h * 1.05;
                                                var a = Math.pow(Math.sin(phase * Math.PI), 0.7) * sa * (0.65 + 0.35 * Math.sin(t * 3 + i));
                                                c.globalAlpha = Math.max(0, Math.min(1, a));
                                                c.fillStyle = gold ? "#f5cd82" : accentHex;
                                                c.beginPath();
                                                c.arc(x, y, rr, 0, Math.PI * 2);
                                                c.fill();
                                                c.globalAlpha = Math.max(0, Math.min(1, a * 0.35));
                                                c.fillRect(x - 0.5, y + rr, 1, Math.min(16, phase * h * 0.25));
                                            }
                                            c.globalAlpha = 1;
                                        }
                                    }

                                    Column {
                                        anchors.centerIn: parent
                                        width: parent.width - 40
                                        spacing: 5
                                        DankIcon {
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            name: root.sending ? "upload" : ((root.sendJob.done === true && !root.sendJob.active) ? "check_circle" : "north")
                                            size: 26
                                            color: root.sending ? root.accent : ((root.sendJob.done === true && !root.sendJob.active) ? root.okColor : root.muted)
                                        }
                                        StyledText {
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            text: root.sending
                                                ? (Math.round(root.sendShownPercent) + "%")
                                                : ((root.sendJob.done === true && !root.sendJob.active) ? "Sent" : "Drop files here")
                                            color: root.ink
                                            font.pixelSize: 25
                                            font.weight: Font.Bold
                                        }
                                        StyledText {
                                            width: parent.width
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.sendTitle
                                            color: root.ink
                                            font.pixelSize: Theme.fontSizeMedium
                                            font.weight: Font.Bold
                                            elide: Text.ElideRight
                                        }
                                        StyledText {
                                            width: parent.width
                                            horizontalAlignment: Text.AlignHCenter
                                            text: root.sendSubtitle
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                            elide: Text.ElideRight
                                        }
                                        Rectangle {
                                            visible: root.sending || (root.sendJob.done === true && !root.sendJob.active)
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            width: 240
                                            height: 6
                                            radius: 3
                                            color: root.rgba(root.ink, 0.12)
                                            Rectangle {
                                                width: parent.width * Math.max(0, Math.min(1, root.sendShownPercent / 100))
                                                height: parent.height
                                                radius: 3
                                                color: (root.sendJob.done === true && !root.sendJob.active) ? root.okColor : root.accent
                                            }
                                        }
                                        StyledText {
                                            visible: dropArea.containsDrag
                                            anchors.horizontalCenter: parent.horizontalCenter
                                            text: "Release to add these files"
                                            color: root.accent
                                            font.pixelSize: Theme.fontSizeSmall
                                            font.weight: Font.Bold
                                        }
                                    }

                                    DropArea {
                                        id: dropArea
                                        anchors.fill: parent
                                        onDropped: function(drop) {
                                            if (drop.hasUrls) {
                                                const urls = [];
                                                for (let i = 0; i < drop.urls.length; i++) urls.push(String(drop.urls[i]));
                                                root.addDroppedPaths(urls);
                                            }
                                        }
                                    }
                                }

                                // Files to send
                                Rectangle {
                                    width: parent.width
                                    height: filesCol.implicitHeight + 28
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: filesCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 14
                                        anchors.rightMargin: 14
                                        spacing: 8
                                        Item {
                                            width: parent.width
                                            height: 28
                                            Row {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 6
                                                DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "attach_file"; size: 16; color: root.accent }
                                                SectionTitle { anchors.verticalCenter: parent.verticalCenter; text: "FILES TO SEND" }
                                            }
                                            Row {
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 8
                                                StyledText {
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    text: root.sendFiles.length > 0 ? (root.sendFiles.length + (root.sendFiles.length === 1 ? " file" : " files")) : ""
                                                    color: root.muted
                                                    font.pixelSize: 11
                                                }
                                                PillButton {
                                                    visible: root.sendFiles.length > 0 && !root.sending
                                                    compact: true
                                                    onClicked: root.clearSendFiles()
                                                    StyledText { text: "Clear"; color: root.muted; font.pixelSize: 11; font.weight: Font.Medium }
                                                }
                                            }
                                        }
                                        Row {
                                            spacing: 8
                                            PillButton {
                                                compact: true
                                                primary: true
                                                onClicked: root.pickFiles()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "add"; size: 15; color: root.accentInk }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Add files"; color: root.accentInk; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
                                                }
                                            }
                                            StyledText {
                                                anchors.verticalCenter: parent.verticalCenter
                                                text: "or drag & drop files on the card above"
                                                color: root.muted
                                                font.pixelSize: 11
                                            }
                                        }
                                        StyledText {
                                            visible: root.sendFiles.length === 0
                                            width: parent.width
                                            text: "No files selected yet."
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                        }
                                        Repeater {
                                            model: root.sendFiles
                                            delegate: Rectangle {
                                                required property string modelData
                                                required property int index
                                                width: filesCol.width
                                                height: 40
                                                radius: 12
                                                color: root.rgba(root.ink, 0.045)
                                                Row {
                                                    anchors.fill: parent
                                                    anchors.leftMargin: 10
                                                    anchors.rightMargin: 6
                                                    spacing: 8
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "description"; size: 16; color: root.accent }
                                                    StyledText {
                                                        width: parent.width - 70
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        text: root.baseName(modelData)
                                                        color: root.ink
                                                        font.pixelSize: Theme.fontSizeSmall
                                                        elide: Text.ElideMiddle
                                                    }
                                                    MouseArea {
                                                        visible: !root.sending
                                                        anchors.right: parent.right
                                                        anchors.rightMargin: 4
                                                        width: 26
                                                        height: 26
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        cursorShape: Qt.PointingHandCursor
                                                        onClicked: root.removeSendFile(index)
                                                        DankIcon { anchors.centerIn: parent; name: "close"; size: 15; color: root.muted }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Nearby phones
                                Rectangle {
                                    width: parent.width
                                    height: phonesCol.implicitHeight + 28
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: phonesCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 14
                                        anchors.rightMargin: 14
                                        spacing: 8
                                        Item {
                                            width: parent.width
                                            height: 30
                                            Row {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 6
                                                DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "smartphone"; size: 16; color: root.accent }
                                                SectionTitle { anchors.verticalCenter: parent.verticalCenter; text: "NEARBY PHONES" }
                                            }
                                            PillButton {
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                compact: true
                                                onClicked: root.refreshNearby()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "refresh"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: root.nearbyBusy ? "Scanning…" : "Scan"; color: root.ink; font.pixelSize: 11; font.weight: Font.Medium }
                                                }
                                            }
                                        }
                                        StyledText {
                                            visible: root.nearby.length === 0
                                            width: parent.width
                                            text: root.nearbyBusy
                                                ? "Looking for Android phones on this Wi-Fi network…"
                                                : "No phone found. Open NearDrop on Android, allow local discovery, then tap Scan."
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                        Repeater {
                                            model: root.nearby
                                            delegate: Rectangle {
                                                required property var modelData
                                                width: phonesCol.width
                                                height: 52
                                                radius: 14
                                                color: root.nearbyTargetId === modelData.id ? root.rgba(root.accent, 0.14) : root.rgba(root.ink, 0.045)
                                                border.width: 1
                                                border.color: root.nearbyTargetId === modelData.id ? root.rgba(root.accent, 0.5) : root.rgba(root.ink, 0.06)
                                                Behavior on color { ColorAnimation { duration: 130 } }
                                                Row {
                                                    anchors.fill: parent
                                                    anchors.leftMargin: 12
                                                    anchors.rightMargin: 8
                                                    spacing: 10
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "smartphone"; size: 19; color: root.accent }
                                                    Column {
                                                        width: parent.width - 104
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        spacing: 1
                                                        StyledText { width: parent.width; text: modelData.name || "Android"; color: root.ink; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Medium; elide: Text.ElideRight }
                                                        StyledText { width: parent.width; text: (modelData.host || "") + ":" + (modelData.port || 0); color: root.muted; font.pixelSize: 11; elide: Text.ElideRight }
                                                    }
                                                    PillButton {
                                                        anchors.right: parent.right
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        compact: true
                                                        primary: root.nearbyTargetId === modelData.id
                                                        onClicked: root.chooseTarget(modelData)
                                                        StyledText {
                                                            text: root.nearbyTargetId === modelData.id ? "Selected" : "Select"
                                                            color: root.nearbyTargetId === modelData.id ? root.accentInk : root.ink
                                                            font.pixelSize: 11
                                                            font.weight: root.nearbyTargetId === modelData.id ? Font.Bold : Font.Medium
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                PillButton {
                                    width: parent.width
                                    primary: root.sendTarget !== null && root.sendFiles.length > 0 && !root.sending
                                    onClicked: root.startSend()
                                    opacity: (root.sendTarget !== null && root.sendFiles.length > 0 && !root.sending) ? 1.0 : 0.55
                                    Row {
                                        spacing: 6
                                        DankIcon {
                                            anchors.verticalCenter: parent.verticalCenter
                                            name: root.sending ? "hourglass_top" : "send"
                                            size: 16
                                            color: (root.sendTarget !== null && root.sendFiles.length > 0 && !root.sending) ? root.accentInk : root.ink
                                        }
                                        StyledText {
                                            anchors.verticalCenter: parent.verticalCenter
                                            text: root.sending
                                                ? "Sending…"
                                                : (root.sendTarget !== null && root.sendFiles.length > 0
                                                    ? ("Send " + root.sendFiles.length + (root.sendFiles.length === 1 ? " file to " : " files to ") + (root.sendTarget.name || "phone"))
                                                    : "Pick a phone and files")
                                            color: (root.sendTarget !== null && root.sendFiles.length > 0 && !root.sending) ? root.accentInk : root.ink
                                            font.pixelSize: Theme.fontSizeSmall
                                            font.weight: Font.Bold
                                        }
                                    }
                                }
                                StyledText {
                                    width: parent.width
                                    text: "The phone must be paired with this PC or visible in the Android Local screen. Sending uses the same Wi-Fi network."
                                    color: root.muted
                                    font.pixelSize: 11
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        // ================= DEVICES =================
                        Flickable {
                            id: devicesPage
                            anchors.fill: parent
                            visible: root.activeTab === 2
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
                                                        font.family: "monospace"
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
                                        InfoRow { k: "Save folder"; v: root.shortPath(root.receiveDir) }
                                        Item { width: 1; height: 2 }
                                        Row {
                                            spacing: 8
                                            visible: !root.editingName
                                            PillButton {
                                                compact: true
                                                onClicked: root.beginRename()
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
                                                width: parent.width - 124
                                                height: 36
                                                radius: 10
                                                color: root.rgba("#000000", 0.25)
                                                border.width: 1
                                                border.color: root.rgba(root.accent, 0.4)
                                                TextInput {
                                                    id: nameInput
                                                    focus: root.editingName && root.activeTab === 2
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
                                            color: root.nameErr ? root.danger : root.okColor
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
                                                width: parent.width - 128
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
                                            onClicked: root.requestUnpair(modelData)
                                            StyledText {
                                                text: root.pendingUnpairId === modelData.id ? "Confirm?" : "Unpair"
                                                color: root.danger
                                                font.pixelSize: 11
                                                font.weight: Font.Medium
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ================= SETTINGS =================
                        Flickable {
                            id: settingsPage
                            anchors.fill: parent
                            visible: root.activeTab === 3
                            contentWidth: width
                            contentHeight: settingsCol.height
                            clip: true
                            boundsBehavior: Flickable.StopAtBounds

                            Column {
                                id: settingsCol
                                width: settingsPage.width
                                spacing: 12

                                // ---- In-app update ----
                                Rectangle {
                                    id: updateCard
                                    width: parent.width
                                    height: updateCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: (root.updateAvailable && !root.updateInstalling)
                                        ? root.rgba("#ff5a5a", 0.45)
                                        : root.rgba(root.ink, 0.08)
                                    Column {
                                        id: updateCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 8
                                        Item {
                                            width: parent.width
                                            height: 26
                                            Row {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 6
                                                DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "system_update"; size: 17; color: root.updateAvailable ? "#ff7a7a" : root.accent }
                                                SectionTitle { anchors.verticalCenter: parent.verticalCenter; text: "UPDATES" }
                                            }
                                            Row {
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 5
                                                Rectangle {
                                                    visible: root.updateAvailable && !root.updateInstalling
                                                    width: 7
                                                    height: 7
                                                    radius: 3.5
                                                    color: "#ff5a5a"
                                                    anchors.verticalCenter: parent.verticalCenter
                                                }
                                                StyledText {
                                                    anchors.verticalCenter: parent.verticalCenter
                                                    text: "NearDrop " + root.versionText
                                                    color: root.muted
                                                    font.pixelSize: 11
                                                }
                                            }
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: root.updateStatusText
                                            color: root.updateError !== "" ? root.danger : root.ink
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                        Row {
                                            spacing: 8
                                            PillButton {
                                                compact: true
                                                primary: !root.updateAvailable
                                                onClicked: root.checkUpdate()
                                                opacity: root.updateChecking ? 0.6 : 1.0
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "refresh"; size: 14; color: !root.updateAvailable ? root.accentInk : root.ink }
                                                    StyledText {
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        text: root.updateChecking ? "Checking…" : "Check now"
                                                        color: !root.updateAvailable ? root.accentInk : root.ink
                                                        font.pixelSize: Theme.fontSizeSmall
                                                        font.weight: Font.Bold
                                                    }
                                                }
                                            }
                                            PillButton {
                                                visible: root.updateAvailable
                                                compact: true
                                                primary: true
                                                onClicked: root.installUpdate()
                                                opacity: root.updateInstalling ? 0.6 : 1.0
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "download"; size: 14; color: root.accentInk }
                                                    StyledText {
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        text: root.updateInstalling ? "Installing…" : ("Install update" + (root.updateLatest !== "" ? " " + root.updateLatest : ""))
                                                        color: root.accentInk
                                                        font.pixelSize: Theme.fontSizeSmall
                                                        font.weight: Font.Bold
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // ---- PC settings ----
                                Rectangle {
                                    width: parent.width
                                    height: settingsPcCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: settingsPcCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 8
                                        Row {
                                            spacing: 6
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "computer"; size: 17; color: root.accent }
                                            SectionTitle { anchors.verticalCenter: parent.verticalCenter; text: "THIS PC" }
                                        }
                                        Item {
                                            width: parent.width
                                            height: 28
                                            StyledText {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                text: root.pcName
                                                color: root.ink
                                                font.pixelSize: Theme.fontSizeMedium
                                                font.weight: Font.Bold
                                                elide: Text.ElideRight
                                                width: parent.width - 112
                                            }
                                            PillButton {
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                compact: true
                                                visible: !root.editingName
                                                onClicked: root.beginRename()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "edit"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Rename"; color: root.ink; font.pixelSize: 11; font.weight: Font.Medium }
                                                }
                                            }
                                        }
                                        Row {
                                            spacing: 8
                                            visible: root.editingName
                                            Rectangle {
                                                width: parent.width - 124
                                                height: 36
                                                radius: 10
                                                color: root.rgba("#000000", 0.25)
                                                border.width: 1
                                                border.color: root.rgba(root.accent, 0.4)
                                                TextInput {
                                                    id: settingsNameInput
                                                    focus: root.editingName && root.activeTab === 3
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
                                                StyledText { text: "Save"; color: root.accentInk; font.pixelSize: Theme.fontSizeSmall; font.weight: Font.Bold }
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
                                            color: root.nameErr ? root.danger : root.okColor
                                            font.pixelSize: 11
                                        }

                                        // Pair code
                                        Row {
                                            spacing: 10
                                            Rectangle {
                                                height: 34
                                                width: codeText.implicitWidth + 24
                                                radius: 10
                                                color: root.rgba(root.accent, 0.12)
                                                border.width: 1
                                                border.color: root.rgba(root.accent, 0.26)
                                                StyledText {
                                                    id: codeText
                                                    anchors.centerIn: parent
                                                    text: root.pairCode
                                                    color: root.ink
                                                    font.pixelSize: 18
                                                    font.weight: Font.Bold
                                                    font.family: "monospace"
                                                }
                                            }
                                            PillButton {
                                                compact: true
                                                primary: true
                                                onClicked: root.copyCode()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: root.copied ? "check" : "content_copy"; size: 14; color: root.accentInk }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: root.copied ? "Copied" : "Copy code"; color: root.accentInk; font.pixelSize: 11; font.weight: Font.Bold }
                                                }
                                            }
                                            PillButton {
                                                compact: true
                                                onClicked: root.newCode()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "refresh"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "New code"; color: root.ink; font.pixelSize: 11; font.weight: Font.Medium }
                                                }
                                            }
                                        }

                                        // Save folder
                                        Row {
                                            width: parent.width
                                            spacing: 8
                                            Column {
                                                width: parent.width - 160
                                                spacing: 1
                                                StyledText { text: "SAVE FOLDER"; color: root.muted; font.pixelSize: 10; font.weight: Font.Bold; font.letterSpacing: 1.0 }
                                                StyledText { width: parent.width; text: root.shortPath(root.receiveDir); color: root.ink; font.pixelSize: Theme.fontSizeSmall; elide: Text.ElideMiddle }
                                            }
                                            PillButton {
                                                compact: true
                                                onClicked: root.pickFolder()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "drive_folder_upload"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Change"; color: root.ink; font.pixelSize: 11; font.weight: Font.Medium }
                                                }
                                            }
                                            PillButton {
                                                compact: true
                                                onClicked: root.openFolder()
                                                Row {
                                                    spacing: 5
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "folder_open"; size: 14; color: root.ink }
                                                    StyledText { anchors.verticalCenter: parent.verticalCenter; text: "Open"; color: root.ink; font.pixelSize: 11; font.weight: Font.Medium }
                                                }
                                            }
                                        }

                                        InfoRow { k: "Address"; v: root.addressText }
                                        InfoRow { k: "Service"; v: "NearDrop " + root.versionText + " · port " + root.portText }
                                    }
                                }

                                // ---- Appearance ----
                                Rectangle {
                                    width: parent.width
                                    height: lookCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: lookCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 10
                                        Row {
                                            spacing: 6
                                            DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "palette"; size: 17; color: root.accent }
                                            SectionTitle { anchors.verticalCenter: parent.verticalCenter; text: "APPEARANCE" }
                                        }
                                        StyledText {
                                            text: "THEME"
                                            color: root.muted
                                            font.pixelSize: 10
                                            font.weight: Font.Bold
                                            font.letterSpacing: 1.0
                                        }
                                        Row {
                                            spacing: 8
                                            Repeater {
                                                model: [
                                                    { label: "Dark", value: "dark" },
                                                    { label: "Light", value: "light" },
                                                    { label: "System", value: "system" }
                                                ]
                                                ChoiceChip {
                                                    label: modelData.label
                                                    selected: root.themeName === modelData.value
                                                    onClicked: root.setAppearance("theme", modelData.value)
                                                }
                                            }
                                        }
                                        StyledText {
                                            text: "ACCENT"
                                            color: root.muted
                                            font.pixelSize: 10
                                            font.weight: Font.Bold
                                            font.letterSpacing: 1.0
                                        }
                                        Row {
                                            spacing: 12
                                            Repeater {
                                                model: [
                                                    { label: "Ocean", value: "ocean", color: "#4cc5f2" },
                                                    { label: "Violet", value: "violet", color: "#9678ff" },
                                                    { label: "Emerald", value: "emerald", color: "#3ddc84" },
                                                    { label: "Sunset", value: "sunset", color: "#ff8a65" }
                                                ]
                                                Column {
                                                    spacing: 4
                                                    Rectangle {
                                                        width: 32
                                                        height: 32
                                                        radius: 16
                                                        anchors.horizontalCenter: parent.horizontalCenter
                                                        color: modelData.color
                                                        border.width: root.accentName === modelData.value ? 2.5 : 1
                                                        border.color: root.accentName === modelData.value ? root.ink : root.rgba(root.ink, 0.2)
                                                        Rectangle {
                                                            visible: root.accentName === modelData.value
                                                            anchors.centerIn: parent
                                                            width: 10
                                                            height: 10
                                                            radius: 5
                                                            color: "#08121a"
                                                        }
                                                        MouseArea {
                                                            anchors.fill: parent
                                                            cursorShape: Qt.PointingHandCursor
                                                            onClicked: root.setAppearance("accent", modelData.value)
                                                        }
                                                    }
                                                    StyledText {
                                                        anchors.horizontalCenter: parent.horizontalCenter
                                                        text: modelData.label
                                                        color: root.accentName === modelData.value ? root.ink : root.muted
                                                        font.pixelSize: 10
                                                        font.weight: root.accentName === modelData.value ? Font.Bold : Font.Normal
                                                    }
                                                }
                                            }
                                        }
                                        StyledText {
                                            text: "ANIMATION SPEED"
                                            color: root.muted
                                            font.pixelSize: 10
                                            font.weight: Font.Bold
                                            font.letterSpacing: 1.0
                                        }
                                        Row {
                                            spacing: 8
                                            Repeater {
                                                model: [
                                                    { label: "Slow", value: 0.7 },
                                                    { label: "Normal", value: 1.0 },
                                                    { label: "Fast", value: 1.4 }
                                                ]
                                                ChoiceChip {
                                                    label: modelData.label
                                                    selected: Math.abs(Number(root.animSpeed) - Number(modelData.value)) < 0.06
                                                    onClicked: root.setAppearance("speed", modelData.value)
                                                }
                                            }
                                        }
                                        StyledText {
                                            text: "STARS"
                                            color: root.muted
                                            font.pixelSize: 10
                                            font.weight: Font.Bold
                                            font.letterSpacing: 1.0
                                        }
                                        Row {
                                            spacing: 8
                                            Repeater {
                                                model: [
                                                    { label: "Few", value: 0.6 },
                                                    { label: "Normal", value: 1.0 },
                                                    { label: "Many", value: 1.4 }
                                                ]
                                                ChoiceChip {
                                                    label: modelData.label
                                                    selected: Math.abs(Number(root.starDensity) - Number(modelData.value)) < 0.06
                                                    onClicked: root.setAppearance("stars", modelData.value)
                                                }
                                            }
                                        }
                                        StyledText {
                                            width: parent.width
                                            text: "Theme, accent, animation speed and star density apply to the receive overlay (Ready to receive…, stars, accent) and to this widget's animations."
                                            color: root.muted
                                            font.pixelSize: 11
                                            wrapMode: Text.WordWrap
                                        }
                                    }
                                }

                                // ---- Paired phones ----
                                Rectangle {
                                    width: parent.width
                                    height: pairedCol.implicitHeight + 30
                                    radius: 20
                                    color: root.card
                                    border.width: 1
                                    border.color: root.rgba(root.ink, 0.08)
                                    Column {
                                        id: pairedCol
                                        anchors.left: parent.left
                                        anchors.right: parent.right
                                        anchors.verticalCenter: parent.verticalCenter
                                        anchors.leftMargin: 16
                                        anchors.rightMargin: 16
                                        spacing: 8
                                        Item {
                                            width: parent.width
                                            height: 26
                                            Row {
                                                anchors.left: parent.left
                                                anchors.verticalCenter: parent.verticalCenter
                                                spacing: 6
                                                DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "smartphone"; size: 16; color: root.accent }
                                                SectionTitle { anchors.verticalCenter: parent.verticalCenter; text: "PAIRED PHONES" }
                                            }
                                            StyledText {
                                                anchors.right: parent.right
                                                anchors.verticalCenter: parent.verticalCenter
                                                text: root.devices.length > 0 ? (root.devices.length + " paired") : ""
                                                color: root.muted
                                                font.pixelSize: 11
                                            }
                                        }
                                        StyledText {
                                            visible: root.devices.length === 0
                                            width: parent.width
                                            text: "No phone paired yet. Enter the code above in the Android app (Settings → Devices → Pair a PC), or open the Devices tab."
                                            color: root.muted
                                            font.pixelSize: Theme.fontSizeSmall
                                            wrapMode: Text.WordWrap
                                        }
                                        Repeater {
                                            model: root.devices
                                            delegate: Rectangle {
                                                required property var modelData
                                                width: pairedCol.width
                                                height: 44
                                                radius: 12
                                                color: root.rgba(root.ink, 0.045)
                                                Row {
                                                    anchors.fill: parent
                                                    anchors.leftMargin: 10
                                                    anchors.rightMargin: 6
                                                    spacing: 8
                                                    DankIcon { anchors.verticalCenter: parent.verticalCenter; name: "smartphone"; size: 17; color: root.accent }
                                                    StyledText {
                                                        width: parent.width - 120
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        text: (modelData.name || "Phone") + (modelData.paired_at ? (" · paired " + root.formatTime(modelData.paired_at)) : "")
                                                        color: root.ink
                                                        font.pixelSize: Theme.fontSizeSmall
                                                        elide: Text.ElideRight
                                                    }
                                                    PillButton {
                                                        anchors.right: parent.right
                                                        anchors.verticalCenter: parent.verticalCenter
                                                        compact: true
                                                        onClicked: root.requestUnpair(modelData)
                                                        StyledText {
                                                            text: root.pendingUnpairId === modelData.id ? "Confirm?" : "Unpair"
                                                            color: root.danger
                                                            font.pixelSize: 11
                                                            font.weight: Font.Medium
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                StyledText {
                                    width: parent.width
                                    text: "Tip: while files arrive the bar pill shows a live ring and percent; when the batch finishes it turns into a green check for a few seconds. Escape closes the receive overlay. The CLI fallback is neardropctl (status, code, folder, check-update)."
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
