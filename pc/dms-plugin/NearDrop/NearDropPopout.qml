import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets
import qs.Modules.Plugins

// Single scrollable view made of stacked Material 3 Expressive cards (no tabs).
PopoutComponent {
    id: pop

    property var status: ({})
    property var nearby: []
    property bool nearbyBusy: false
    property bool online: true
    property string notice: ""
    property real viewportHeight: 470

    property string nameDraft: ""
    property bool nameDirty: false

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
    signal installUpdate()
    signal dismissNotice()

    readonly property var safeStatus: status || ({})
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
    readonly property var prepareInfo: safeStatus.prepare || ({})
    readonly property string deviceName: safeStatus.name || "NearDrop PC"
    readonly property var addresses: safeStatus.addresses || []
    readonly property string version: safeStatus.version || ""
    readonly property int port: Number(safeStatus.port) || 8787
    readonly property string receiveDir: safeStatus.receive_dir || ""
    readonly property bool receiving: transfer.active === true
    readonly property bool sending: sendJob.active === true
    readonly property bool sendWaiting: sendJob.waiting === true
    readonly property bool hasSendResult: !sending && (sendJob.error || sendJob.done === true)
    readonly property bool updateInstalling: Number(updateInfo.installing_until || 0) > Date.now() / 1000
    readonly property bool updateChecking: updateInfo.checking === true
    readonly property bool canSaveName: nameDirty && nameDraft.trim().length > 0 && nameDraft.trim() !== deviceName

    headerText: "NearDrop"
    detailsText: online
        ? "AirDrop-like transfers between this PC and Android over Wi-Fi."
        : "NearDrop service is offline. Start it with: systemctl --user start neardropd"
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
    }

    onDeviceNameChanged: {
        if (nameDraft.trim() === deviceName) {
            nameDirty = false;
        } else if (!nameDirty) {
            nameDraft = deviceName;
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

    function heroState() {
        if (!online)
            return "offline";
        if (receiving)
            return "receiving";
        if (sending)
            return "sending";
        if (requests.length > 0)
            return "request";
        if (staged.length > 0)
            return "ready";
        if (prepareInfo.active === true)
            return "prepare";
        return "idle";
    }

    function heroIcon() {
        switch (heroState()) {
        case "offline":
            return "cloud_off";
        case "receiving":
            return "download";
        case "sending":
            return "upload";
        case "request":
            return "help";
        case "ready":
            return "inbox";
        case "prepare":
            return "phone_android";
        default:
            return "send";
        }
    }

    function heroTitle() {
        switch (heroState()) {
        case "offline":
            return "Service offline";
        case "receiving":
            return "Receiving from " + (transfer.from || "device");
        case "sending":
            return sendWaiting ? "Waiting for " + (sendJob.to || "phone") : "Sending to " + (sendJob.to || "phone");
        case "request":
            return requests.length === 1 ? "Transfer request" : requests.length + " transfer requests";
        case "ready":
            return staged.length + (staged.length === 1 ? " item ready to send" : " items ready to send");
        case "prepare":
            return "Ready to receive";
        default:
            return "Ready to transfer";
        }
    }

    function heroSubtitle() {
        switch (heroState()) {
        case "offline":
            return "Start the NearDrop service, then tap Refresh. Old paired devices were reset in 1.2.";
        case "receiving":
            return (transfer.file || "Incoming file") + (Number(transfer.total) > 1 ? " · " + (Number(transfer.index) || 1) + " of " + transfer.total : "");
        case "sending":
            return sendWaiting ? "Accept the request on the phone to start the transfer." : (sendJob.file || "Sending file");
        case "request":
            return "An unknown device wants to send files to this PC.";
        case "ready":
            return "Choose a nearby device below, or drop more files on the pill.";
        case "prepare":
            return (prepareInfo.name || "Your phone") + " is getting ready to send.";
        default:
            return addressText();
        }
    }

    function heroIconBg() {
        switch (heroState()) {
        case "offline":
            return Theme.surfaceContainerHigh;
        case "ready":
            return Theme.secondaryContainer;
        default:
            return Theme.primaryContainer;
        }
    }

    function heroIconColor() {
        switch (heroState()) {
        case "offline":
            return Theme.onSurfaceVariant;
        case "receiving":
        case "sending":
            return Theme.primary;
        default:
            return Theme.onPrimaryContainer;
        }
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
        if (updateInstalling)
            return "Installing update… NearDrop will restart.";
        if (updateChecking)
            return "Checking for updates…";
        if (updateInfo.available === true) {
            var size = Number(updateInfo.size) > 0 ? " (" + fmtBytes(updateInfo.size) + ")" : "";
            return "NearDrop " + (updateInfo.latest || "update") + " is available" + size + ".";
        }
        if (updateInfo.error)
            return "Update check failed: " + updateInfo.error;
        if (Number(updateInfo.checked_at) > 0)
            return "NearDrop " + (version || "") + " is up to date.";
        return "NearDrop checks for Linux updates automatically once a day.";
    }

    function saveName() {
        if (!canSaveName)
            return;
        renamePc(nameDraft.trim());
    }

    // ------------------------------------------------------------------
    // Layout: header (from PopoutComponent) + one scrollable stack of cards
    // ------------------------------------------------------------------

    Item {
        width: parent.width
        height: pop.viewportHeight

        DFlickable {
            id: scroller
            anchors.fill: parent
            clip: true
            contentWidth: width
            contentHeight: cards.implicitHeight + Theme.spacingS
            showScrollBar: true

            Column {
                id: cards
                width: scroller.width - Theme.spacingS
                spacing: Theme.spacingM

                // ----------------------------------------------------------
                // 1. Status hero card
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: heroBody.implicitHeight + pad * 2

                    Column {
                        id: heroBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingM

                            StyledRect {
                                Layout.preferredWidth: 44
                                Layout.preferredHeight: 44
                                radius: Theme.cornerRadiusL
                                color: pop.heroIconBg()

                                DIcon {
                                    anchors.centerIn: parent
                                    name: pop.heroIcon()
                                    size: 22
                                    color: pop.heroIconColor()
                                    filled: pop.receiving || pop.sending || pop.requests.length > 0
                                }
                            }

                            Column {
                                Layout.fillWidth: true
                                spacing: 2

                                StyledText {
                                    width: parent.width
                                    text: pop.heroTitle()
                                    font.pixelSize: Theme.fontSizeLarge
                                    font.weight: Font.Medium
                                    color: Theme.surfaceText
                                    elide: Text.ElideRight
                                    wrapMode: Text.NoWrap
                                }
                                StyledText {
                                    width: parent.width
                                    text: pop.heroSubtitle()
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        // Live incoming progress
                        StyledRect {
                            visible: pop.receiving
                            width: parent.width
                            height: heroProgress.implicitHeight + Theme.spacingM * 2
                            radius: Theme.cornerRadiusL
                            color: Theme.primaryContainer

                            Column {
                                id: heroProgress
                                x: Theme.spacingM
                                y: Theme.spacingM
                                width: parent.width - Theme.spacingM * 2
                                spacing: Theme.spacingS

                                RowLayout {
                                    width: parent.width
                                    spacing: Theme.spacingS

                                    StyledText {
                                        Layout.fillWidth: true
                                        text: "Receiving"
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                    }
                                    StyledText {
                                        text: pop.percentText(pop.receivePercent())
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                    }
                                }
                                DLinearProgress {
                                    width: parent.width
                                    value: Math.max(0, Math.min(1, pop.receivePercent() / 100))
                                    thickness: 6
                                    color: Theme.primary
                                    trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                                }
                                StyledText {
                                    width: parent.width
                                    text: pop.receiveDetail()
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.onPrimaryContainer
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        // Live outgoing progress in the hero while sending
                        StyledRect {
                            visible: pop.sending
                            width: parent.width
                            height: heroSend.implicitHeight + Theme.spacingM * 2
                            radius: Theme.cornerRadiusL
                            color: Theme.primaryContainer

                            Column {
                                id: heroSend
                                x: Theme.spacingM
                                y: Theme.spacingM
                                width: parent.width - Theme.spacingM * 2
                                spacing: Theme.spacingS

                                RowLayout {
                                    width: parent.width
                                    spacing: Theme.spacingS

                                    DLoadingIndicator {
                                        visible: pop.sendWaiting
                                        Layout.preferredWidth: 20
                                        Layout.preferredHeight: 20
                                        size: 20
                                        running: visible
                                        color: Theme.primary
                                    }
                                    StyledText {
                                        Layout.fillWidth: true
                                        text: pop.sendWaiting ? "Waiting for approval on the phone" : (pop.sendJob.file || "Sending file")
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                        elide: Text.ElideRight
                                        wrapMode: Text.NoWrap
                                    }
                                    StyledText {
                                        visible: !pop.sendWaiting
                                        text: pop.percentText(pop.sendPercent())
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                    }
                                }
                                DLinearProgress {
                                    visible: !pop.sendWaiting
                                    width: parent.width
                                    value: Math.max(0, Math.min(1, pop.sendPercent() / 100))
                                    thickness: 6
                                    color: Theme.primary
                                    trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                                }
                                StyledText {
                                    width: parent.width
                                    text: pop.sendJobDetail()
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.onPrimaryContainer
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        // Action notice
                        StyledRect {
                            visible: pop.notice.length > 0
                            width: parent.width
                            height: noticeRow.implicitHeight + Theme.spacingS * 2
                            radius: Theme.cornerRadiusM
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
                    }
                }

                // ----------------------------------------------------------
                // 2. Pending requests (Allow once / Always trust / Block)
                // ----------------------------------------------------------
                Repeater {
                    model: pop.requests

                    delegate: DCard {
                        id: requestCard
                        property var req: modelData

                        width: cards.width
                        pad: Theme.spacingL
                        height: reqBody.implicitHeight + pad * 2

                        Column {
                            id: reqBody
                            width: parent.width
                            spacing: Theme.spacingM

                            RowLayout {
                                width: parent.width
                                spacing: Theme.spacingM

                                StyledRect {
                                    Layout.preferredWidth: 40
                                    Layout.preferredHeight: 40
                                    radius: Theme.cornerRadiusM
                                    color: Theme.primaryContainer

                                    DIcon {
                                        anchors.centerIn: parent
                                        name: pop.kindIcon(requestCard.req.kind)
                                        size: 20
                                        color: Theme.onPrimaryContainer
                                    }
                                }

                                Column {
                                    Layout.fillWidth: true
                                    spacing: 2

                                    StyledText {
                                        width: parent.width
                                        text: requestCard.req.name || "Unknown device"
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.surfaceText
                                        elide: Text.ElideRight
                                        wrapMode: Text.NoWrap
                                    }
                                    StyledText {
                                        width: parent.width
                                        text: "Wants to send " + (Number(requestCard.req.files || 1) === 1 ? "1 file" : Number(requestCard.req.files || 1) + " files") + " from " + pop.kindLabel(requestCard.req.kind)
                                        font.pixelSize: Theme.fontSizeSmall
                                        color: Theme.surfaceVariantText
                                        wrapMode: Text.WordWrap
                                    }
                                }
                            }

                            StyledText {
                                width: parent.width
                                visible: text.length > 0
                                text: pop.requestDetail(requestCard.req)
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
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
                                    buttonHeight: 38
                                    onClicked: pop.resolveRequest(requestCard.req.id, "once")
                                }
                                DButton {
                                    text: "Block"
                                    iconName: "block"
                                    variant: "outlined"
                                    danger: true
                                    buttonHeight: 38
                                    onClicked: pop.resolveRequest(requestCard.req.id, "block")
                                }
                            }

                            DButton {
                                width: parent.width
                                text: "Always trust"
                                iconName: "verified_user"
                                variant: "tonal"
                                buttonHeight: 38
                                onClicked: pop.resolveRequest(requestCard.req.id, "trust")
                            }
                        }
                    }
                }

                // ----------------------------------------------------------
                // 3. Send card: staged items + nearby devices
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: sendBody.implicitHeight + pad * 2

                    Column {
                        id: sendBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                name: "upload"
                                size: 20
                                color: Theme.primary
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Send"
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                            }
                            DButton {
                                text: "Refresh"
                                iconName: "refresh"
                                variant: "tonal"
                                buttonHeight: 32
                                busy: pop.nearbyBusy
                                onClicked: pop.refreshNearby()
                            }
                        }

                        // Last / current outgoing transfer summary
                        StyledRect {
                            visible: pop.sending || pop.hasSendResult
                            width: parent.width
                            height: sendStatusBody.implicitHeight + Theme.spacingM * 2
                            radius: Theme.cornerRadiusL
                            color: pop.sendJob.error && !pop.sending ? Theme.errorContainer : (pop.sending ? Theme.primaryContainer : Theme.secondaryContainer)

                            Column {
                                id: sendStatusBody
                                x: Theme.spacingM
                                y: Theme.spacingM
                                width: parent.width - Theme.spacingM * 2
                                spacing: Theme.spacingS

                                RowLayout {
                                    width: parent.width
                                    spacing: Theme.spacingS

                                    DIcon {
                                        name: pop.sendJob.error && !pop.sending ? "error" : (pop.sending ? "upload" : "check_circle")
                                        size: 18
                                        color: pop.sendJob.error && !pop.sending ? Theme.error : (pop.sending ? Theme.primary : Theme.onSecondaryContainer)
                                    }
                                    StyledText {
                                        Layout.fillWidth: true
                                        text: pop.sendJobTitle()
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: pop.sendJob.error && !pop.sending ? Theme.onErrorContainer : (pop.sending ? Theme.onPrimaryContainer : Theme.onSecondaryContainer)
                                        elide: Text.ElideRight
                                        wrapMode: Text.NoWrap
                                    }
                                    StyledText {
                                        visible: pop.sending && !pop.sendWaiting
                                        text: pop.percentText(pop.sendPercent())
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                    }
                                }
                                DLinearProgress {
                                    visible: pop.sending && !pop.sendWaiting
                                    width: parent.width
                                    value: Math.max(0, Math.min(1, pop.sendPercent() / 100))
                                    thickness: 6
                                    color: Theme.primary
                                    trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                                }
                                StyledText {
                                    width: parent.width
                                    visible: text.length > 0
                                    text: pop.sendJobDetail()
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: pop.sendJob.error && !pop.sending ? Theme.onErrorContainer : (pop.sending ? Theme.onPrimaryContainer : Theme.onSecondaryContainer)
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        // Staged files and folders
                        StyledText {
                            width: parent.width
                            visible: pop.staged.length > 0
                            text: "Files to send (" + pop.staged.length + ")"
                            font.pixelSize: Theme.fontSizeSmall
                            font.weight: Font.Medium
                            color: Theme.surfaceVariantText
                        }

                        Column {
                            visible: pop.staged.length > 0
                            width: parent.width
                            spacing: Theme.spacingS

                            Repeater {
                                model: pop.staged

                                delegate: StyledRect {
                                    id: stagedRow
                                    property var item: modelData

                                    width: parent.width
                                    height: 46
                                    radius: Theme.cornerRadiusM
                                    color: Theme.chipSurface

                                    RowLayout {
                                        anchors.fill: parent
                                        anchors.leftMargin: Theme.spacingM
                                        anchors.rightMargin: Theme.spacingXS
                                        spacing: Theme.spacingS

                                        DIcon {
                                            name: stagedRow.item.is_dir ? "folder" : "description"
                                            size: 18
                                            color: Theme.onSurfaceVariant
                                        }
                                        StyledText {
                                            Layout.fillWidth: true
                                            text: stagedRow.item.name || stagedRow.item.path
                                            font.pixelSize: Theme.fontSizeMedium
                                            color: Theme.surfaceText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                        StyledText {
                                            visible: !stagedRow.item.is_dir && Number(stagedRow.item.size) > 0
                                            text: pop.fmtBytes(stagedRow.item.size)
                                            font.pixelSize: Theme.fontSizeSmall
                                            color: Theme.surfaceVariantText
                                        }
                                        DButton {
                                            text: ""
                                            iconName: "close"
                                            variant: "text"
                                            buttonHeight: 32
                                            minimumWidth: 36
                                            maximumWidth: 44
                                            tooltipText: "Remove"
                                            onClicked: pop.removeStaged(stagedRow.item.path)
                                        }
                                    }
                                }
                            }
                        }

                        StyledText {
                            visible: pop.staged.length === 0
                            width: parent.width
                            text: "No files selected. Drop files or folders on the NearDrop pill, use Send with NearDrop in your file manager, or add them here."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DButton {
                                Layout.fillWidth: true
                                text: "Add files"
                                iconName: "note_add"
                                variant: "tonal"
                                buttonHeight: 36
                                onClicked: pop.pickFiles()
                            }
                            DButton {
                                Layout.fillWidth: true
                                text: "Add folder"
                                iconName: "create_new_folder"
                                variant: "tonal"
                                buttonHeight: 36
                                onClicked: pop.pickSendFolder()
                            }
                        }

                        DButton {
                            visible: pop.staged.length > 0
                            width: parent.width
                            text: "Clear list"
                            iconName: "delete_sweep"
                            variant: "text"
                            buttonHeight: 32
                            onClicked: pop.clearStaged()
                        }

                        // Nearby devices
                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            StyledText {
                                Layout.fillWidth: true
                                text: "Nearby devices"
                                font.pixelSize: Theme.fontSizeSmall
                                font.weight: Font.Medium
                                color: Theme.surfaceVariantText
                            }
                            DLoadingIndicator {
                                visible: pop.nearbyBusy
                                Layout.preferredWidth: 18
                                Layout.preferredHeight: 18
                                size: 18
                                running: visible
                            }
                            StyledText {
                                visible: pop.nearbyBusy
                                text: "Scanning…"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                        }

                        StyledText {
                            visible: !pop.nearbyBusy && pop.nearby.length === 0
                            width: parent.width
                            text: pop.online
                                ? "No phones nearby. Open NearDrop on Android, keep both devices on the same Wi-Fi, then tap Refresh."
                                : "NearDrop service is offline."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        Column {
                            visible: pop.nearby.length > 0
                            width: parent.width
                            spacing: Theme.spacingS

                            Repeater {
                                model: pop.nearby

                                delegate: StyledRect {
                                    id: deviceRow
                                    property var dev: modelData

                                    width: parent.width
                                    height: devCol.implicitHeight + Theme.spacingM * 2
                                    radius: Theme.cornerRadiusL
                                    color: Theme.chipSurface

                                    Column {
                                        id: devCol
                                        x: Theme.spacingM
                                        y: Theme.spacingM
                                        width: parent.width - Theme.spacingM * 2
                                        spacing: Theme.spacingS

                                        RowLayout {
                                            width: parent.width
                                            spacing: Theme.spacingS

                                            DIcon {
                                                name: pop.kindIcon(deviceRow.dev.kind)
                                                size: 20
                                                color: Theme.onSurfaceVariant
                                            }
                                            Column {
                                                Layout.fillWidth: true
                                                spacing: 1

                                                StyledText {
                                                    width: parent.width
                                                    text: deviceRow.dev.name || "Device"
                                                    font.pixelSize: Theme.fontSizeMedium
                                                    font.weight: Font.Medium
                                                    color: Theme.surfaceText
                                                    elide: Text.ElideRight
                                                    wrapMode: Text.NoWrap
                                                }
                                                StyledText {
                                                    width: parent.width
                                                    text: (deviceRow.dev.host || "") + ":" + (deviceRow.dev.port || "")
                                                    font.pixelSize: Theme.fontSizeSmall
                                                    color: Theme.surfaceVariantText
                                                    elide: Text.ElideRight
                                                    wrapMode: Text.NoWrap
                                                }
                                            }
                                            DBadge {
                                                visible: deviceRow.dev.trusted === true
                                                text: "Trusted"
                                                color: Theme.secondaryContainer
                                                textColor: Theme.onSecondaryContainer
                                            }
                                            DBadge {
                                                visible: deviceRow.dev.blocked === true
                                                text: "Blocked"
                                                color: Theme.errorContainer
                                                textColor: Theme.onErrorContainer
                                            }
                                        }

                                        RowLayout {
                                            width: parent.width
                                            spacing: Theme.spacingS

                                            DButton {
                                                Layout.fillWidth: true
                                                text: "Send"
                                                iconName: "send"
                                                variant: "filled"
                                                buttonHeight: 34
                                                enabled: pop.staged.length > 0 && !pop.sending
                                                tooltipText: pop.staged.length === 0 ? "Add files or folders first" : ""
                                                onClicked: pop.sendTo(deviceRow.dev.id)
                                            }
                                            DButton {
                                                visible: deviceRow.dev.trusted === true
                                                text: "Untrust"
                                                variant: "tonal"
                                                buttonHeight: 34
                                                onClicked: pop.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "untrust")
                                            }
                                            DButton {
                                                visible: deviceRow.dev.blocked === true
                                                text: "Unblock"
                                                variant: "tonal"
                                                buttonHeight: 34
                                                onClicked: pop.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "unblock")
                                            }
                                            DButton {
                                                visible: deviceRow.dev.trusted !== true && deviceRow.dev.blocked !== true
                                                text: "Trust"
                                                iconName: "verified_user"
                                                variant: "tonal"
                                                buttonHeight: 34
                                                onClicked: pop.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "trust")
                                            }
                                            DButton {
                                                visible: deviceRow.dev.trusted !== true && deviceRow.dev.blocked !== true
                                                text: "Block"
                                                iconName: "block"
                                                variant: "outlined"
                                                danger: true
                                                buttonHeight: 34
                                                onClicked: pop.trustDevice(deviceRow.dev.id, deviceRow.dev.name || "", deviceRow.dev.kind || "android", "block")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ----------------------------------------------------------
                // 4. Receive card: live progress + recent files
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: recvBody.implicitHeight + pad * 2

                    Column {
                        id: recvBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                name: "download"
                                size: 20
                                color: Theme.primary
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Receive"
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                            }
                            DButton {
                                text: "Open folder"
                                iconName: "folder_open"
                                variant: "tonal"
                                buttonHeight: 32
                                onClicked: pop.openPath("")
                            }
                        }

                        StyledRect {
                            visible: pop.receiving
                            width: parent.width
                            height: recvLive.implicitHeight + Theme.spacingM * 2
                            radius: Theme.cornerRadiusL
                            color: Theme.primaryContainer

                            Column {
                                id: recvLive
                                x: Theme.spacingM
                                y: Theme.spacingM
                                width: parent.width - Theme.spacingM * 2
                                spacing: Theme.spacingS

                                RowLayout {
                                    width: parent.width
                                    spacing: Theme.spacingS

                                    DIcon {
                                        name: "download"
                                        size: 18
                                        color: Theme.primary
                                    }
                                    StyledText {
                                        Layout.fillWidth: true
                                        text: pop.transfer.file || "Incoming file"
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                        elide: Text.ElideRight
                                        wrapMode: Text.NoWrap
                                    }
                                    StyledText {
                                        text: pop.percentText(pop.receivePercent())
                                        font.pixelSize: Theme.fontSizeMedium
                                        font.weight: Font.Medium
                                        color: Theme.onPrimaryContainer
                                    }
                                }
                                DLinearProgress {
                                    width: parent.width
                                    value: Math.max(0, Math.min(1, pop.receivePercent() / 100))
                                    thickness: 6
                                    color: Theme.primary
                                    trackColor: Theme.withAlpha(Theme.onPrimaryContainer, 0.18)
                                }
                                StyledText {
                                    width: parent.width
                                    text: pop.receiveDetail()
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.onPrimaryContainer
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }

                        StyledText {
                            visible: !pop.receiving && pop.recentList.length === 0
                            width: parent.width
                            text: "Nothing received yet. Files and folders sent to this PC appear here."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        Column {
                            visible: pop.recentList.length > 0
                            width: parent.width
                            spacing: Theme.spacingS

                            Repeater {
                                model: pop.recentList.slice(0, 6)

                                delegate: StyledRect {
                                    id: recentRow
                                    property var item: modelData

                                    width: parent.width
                                    height: 50
                                    radius: Theme.cornerRadiusM
                                    color: Theme.chipSurface

                                    RowLayout {
                                        anchors.fill: parent
                                        anchors.leftMargin: Theme.spacingM
                                        anchors.rightMargin: Theme.spacingXS
                                        spacing: Theme.spacingS

                                        StyledRect {
                                            Layout.preferredWidth: 32
                                            Layout.preferredHeight: 32
                                            radius: Theme.cornerRadiusS
                                            color: Theme.chipSurfaceNested

                                            DIcon {
                                                anchors.centerIn: parent
                                                name: pop.fileIcon(recentRow.item)
                                                size: 18
                                                color: Theme.onSurfaceVariant
                                            }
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
                                                text: pop.recentDetail(recentRow.item)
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
                                            buttonHeight: 32
                                            minimumWidth: 36
                                            maximumWidth: 44
                                            tooltipText: "Open"
                                            onClicked: pop.openPath(recentRow.item.path || "")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ----------------------------------------------------------
                // 5. Trusted devices (whitelist)
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: trustedBody.implicitHeight + pad * 2

                    Column {
                        id: trustedBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                name: "verified_user"
                                size: 20
                                color: Theme.success
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Trusted devices"
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                            }
                            DBadge {
                                visible: pop.trustList.length > 0
                                text: String(pop.trustList.length)
                                color: Theme.secondaryContainer
                                textColor: Theme.onSecondaryContainer
                            }
                        }

                        StyledText {
                            visible: pop.trustList.length === 0
                            width: parent.width
                            text: "No trusted devices yet. Always trust a request or trust a nearby device to let it send without asking."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        Column {
                            visible: pop.trustList.length > 0
                            width: parent.width
                            spacing: Theme.spacingS

                            Repeater {
                                model: pop.trustList

                                delegate: StyledRect {
                                    id: trustedRow
                                    property var dev: modelData

                                    width: parent.width
                                    height: trustedLayout.implicitHeight + Theme.spacingM * 2
                                    radius: Theme.cornerRadiusL
                                    color: Theme.chipSurface

                                    RowLayout {
                                        id: trustedLayout
                                        x: Theme.spacingM
                                        y: Theme.spacingM
                                        width: parent.width - Theme.spacingM * 2
                                        spacing: Theme.spacingS

                                        StyledRect {
                                            Layout.preferredWidth: 34
                                            Layout.preferredHeight: 34
                                            radius: Theme.cornerRadiusM
                                            color: Theme.secondaryContainer

                                            DIcon {
                                                anchors.centerIn: parent
                                                name: pop.kindIcon(trustedRow.dev.kind)
                                                size: 18
                                                color: Theme.onSecondaryContainer
                                            }
                                        }
                                        Column {
                                            Layout.fillWidth: true
                                            spacing: 1

                                            StyledText {
                                                width: parent.width
                                                text: trustedRow.dev.name || "Device"
                                                font.pixelSize: Theme.fontSizeMedium
                                                font.weight: Font.Medium
                                                color: Theme.surfaceText
                                                elide: Text.ElideRight
                                                wrapMode: Text.NoWrap
                                            }
                                            StyledText {
                                                width: parent.width
                                                text: pop.trustDetail(trustedRow.dev)
                                                font.pixelSize: Theme.fontSizeSmall
                                                color: Theme.surfaceVariantText
                                                elide: Text.ElideRight
                                                wrapMode: Text.NoWrap
                                            }
                                        }
                                        DButton {
                                            text: "Untrust"
                                            variant: "tonal"
                                            buttonHeight: 32
                                            onClicked: pop.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "untrust")
                                        }
                                        DButton {
                                            text: "Block"
                                            variant: "outlined"
                                            danger: true
                                            buttonHeight: 32
                                            onClicked: pop.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "block")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ----------------------------------------------------------
                // 6. Blocked devices (blacklist)
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: blockedBody.implicitHeight + pad * 2

                    Column {
                        id: blockedBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                name: "block"
                                size: 20
                                color: Theme.error
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Blocked devices"
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                            }
                            DBadge {
                                visible: pop.blockedList.length > 0
                                text: String(pop.blockedList.length)
                                color: Theme.errorContainer
                                textColor: Theme.onErrorContainer
                            }
                        }

                        StyledText {
                            visible: pop.blockedList.length === 0
                            width: parent.width
                            text: "No blocked devices. Blocked devices cannot send anything to this PC."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        Column {
                            visible: pop.blockedList.length > 0
                            width: parent.width
                            spacing: Theme.spacingS

                            Repeater {
                                model: pop.blockedList

                                delegate: StyledRect {
                                    id: blockedRow
                                    property var dev: modelData

                                    width: parent.width
                                    height: blockedLayout.implicitHeight + Theme.spacingM * 2
                                    radius: Theme.cornerRadiusL
                                    color: Theme.chipSurface

                                    RowLayout {
                                        id: blockedLayout
                                        x: Theme.spacingM
                                        y: Theme.spacingM
                                        width: parent.width - Theme.spacingM * 2
                                        spacing: Theme.spacingS

                                        StyledRect {
                                            Layout.preferredWidth: 34
                                            Layout.preferredHeight: 34
                                            radius: Theme.cornerRadiusM
                                            color: Theme.errorContainer

                                            DIcon {
                                                anchors.centerIn: parent
                                                name: pop.kindIcon(blockedRow.dev.kind)
                                                size: 18
                                                color: Theme.onErrorContainer
                                            }
                                        }
                                        Column {
                                            Layout.fillWidth: true
                                            spacing: 1

                                            StyledText {
                                                width: parent.width
                                                text: blockedRow.dev.name || "Device"
                                                font.pixelSize: Theme.fontSizeMedium
                                                font.weight: Font.Medium
                                                color: Theme.surfaceText
                                                elide: Text.ElideRight
                                                wrapMode: Text.NoWrap
                                            }
                                            StyledText {
                                                width: parent.width
                                                text: pop.kindLabel(blockedRow.dev.kind) + (Number(blockedRow.dev.blocked_at) > 0 ? " · blocked " + pop.relTime(blockedRow.dev.blocked_at) : "")
                                                font.pixelSize: Theme.fontSizeSmall
                                                color: Theme.surfaceVariantText
                                                elide: Text.ElideRight
                                                wrapMode: Text.NoWrap
                                            }
                                        }
                                        DButton {
                                            text: "Unblock"
                                            variant: "tonal"
                                            buttonHeight: 32
                                            onClicked: pop.trustDevice(blockedRow.dev.id, blockedRow.dev.name || "", blockedRow.dev.kind || "android", "unblock")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ----------------------------------------------------------
                // 7. This PC: name, address, save folder
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: thisPcBody.implicitHeight + pad * 2

                    Column {
                        id: thisPcBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                name: "computer"
                                size: 20
                                color: Theme.primary
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "This PC"
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                            }
                            DBadge {
                                text: pop.online ? "Online" : "Offline"
                                color: pop.online ? Theme.secondaryContainer : Theme.errorContainer
                                textColor: pop.online ? Theme.onSecondaryContainer : Theme.onErrorContainer
                            }
                        }

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DTextField {
                                Layout.fillWidth: true
                                text: pop.nameDraft
                                placeholderText: "PC name"
                                maximumLength: 48
                                onTextEdited: {
                                    if (text !== pop.nameDraft) {
                                        pop.nameDraft = text;
                                        pop.nameDirty = true;
                                    }
                                }
                                onEditingFinished: pop.saveName()
                            }
                            DButton {
                                text: "Save"
                                iconName: "check"
                                variant: "filled"
                                buttonHeight: 42
                                enabled: pop.canSaveName
                                onClicked: pop.saveName()
                            }
                        }
                        StyledText {
                            width: parent.width
                            text: "Name shown on phones and in transfer requests."
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        Column {
                            width: parent.width
                            spacing: Theme.spacingXS

                            RowLayout {
                                width: parent.width
                                spacing: Theme.spacingS

                                StyledText {
                                    Layout.preferredWidth: 76
                                    text: "Address"
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                }
                                StyledText {
                                    Layout.fillWidth: true
                                    text: pop.addresses.length > 0 ? pop.addresses.join(", ") + ":" + pop.port : "No Wi-Fi address (port " + pop.port + ")"
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceText
                                    wrapMode: Text.WrapAnywhere
                                }
                            }
                            RowLayout {
                                width: parent.width
                                spacing: Theme.spacingS

                                StyledText {
                                    Layout.preferredWidth: 76
                                    text: "Version"
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                }
                                StyledText {
                                    Layout.fillWidth: true
                                    text: pop.version ? "NearDrop " + pop.version : "Unknown"
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceText
                                }
                            }
                        }

                        Column {
                            width: parent.width
                            spacing: Theme.spacingXS

                            StyledText {
                                text: "Save folder"
                                font.pixelSize: Theme.fontSizeSmall
                                font.weight: Font.Medium
                                color: Theme.surfaceVariantText
                            }
                            StyledText {
                                width: parent.width
                                text: pop.receiveDir || "—"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                                wrapMode: Text.WrapAnywhere
                            }
                        }

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DButton {
                                Layout.fillWidth: true
                                text: "Change folder"
                                iconName: "folder"
                                variant: "tonal"
                                buttonHeight: 36
                                onClicked: pop.pickReceiveFolder()
                            }
                            DButton {
                                Layout.fillWidth: true
                                text: "Open folder"
                                iconName: "folder_open"
                                variant: "outlined"
                                buttonHeight: 36
                                onClicked: pop.openPath("")
                            }
                        }
                    }
                }

                // ----------------------------------------------------------
                // 8. Updates
                // ----------------------------------------------------------
                DCard {
                    width: parent.width
                    pad: Theme.spacingL
                    height: updatesBody.implicitHeight + pad * 2

                    Column {
                        id: updatesBody
                        width: parent.width
                        spacing: Theme.spacingM

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                name: "system_update"
                                size: 20
                                color: Theme.primary
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Updates"
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                            }
                            StyledText {
                                visible: pop.version.length > 0
                                text: pop.version ? "v" + pop.version : ""
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                        }

                        StyledText {
                            width: parent.width
                            text: pop.updateText()
                            font.pixelSize: Theme.fontSizeSmall
                            color: pop.updateInfo.error ? Theme.error : Theme.surfaceVariantText
                            wrapMode: Text.WordWrap
                        }

                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            DButton {
                                Layout.fillWidth: true
                                text: "Check for updates"
                                iconName: "refresh"
                                variant: "tonal"
                                buttonHeight: 36
                                busy: pop.updateChecking
                                enabled: !pop.updateChecking && !pop.updateInstalling
                                onClicked: pop.checkUpdate()
                            }
                            DButton {
                                visible: pop.updateInfo.available === true && !pop.updateInstalling
                                Layout.fillWidth: true
                                text: "Install " + (pop.updateInfo.latest ? "v" + pop.updateInfo.latest : "update")
                                iconName: "download"
                                variant: "filled"
                                buttonHeight: 36
                                onClicked: pop.installUpdate()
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
}
