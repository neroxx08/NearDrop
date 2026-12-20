import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Settings tab: searchable categories (This PC, Personalization, About & version,
// Sharing & trust, Experimental Features). The About & version card holds the
// NearDrop mark, the current version and a big Check updates button, followed by
// a collapsible "Update and version settings" dropdown for beta, reload and feedback.
Item {
    id: tab
    property var popout: null
    property bool versionSettingsOpen: false
    property string query: ""
    // Device id waiting for the second tap on "Confirm block".
    property string confirmBlockId: ""

    readonly property var safeStatus: popout ? popout.safeStatus : ({})
    readonly property var trustList: popout ? popout.trustList : []
    readonly property var blockedList: popout ? popout.blockedList : []
    readonly property var updateInfo: popout ? popout.updateInfo : ({})
    readonly property var updateLast: popout ? popout.updateLast : ({})
    readonly property var pluginInfo: popout ? popout.pluginInfo : ({})
    readonly property bool online: popout ? popout.online !== false : false
    readonly property bool active: popout ? popout.activeTab === "settings" : false
    readonly property string updatePhase: popout ? popout.updatePhase : "idle"
    readonly property bool updateBusy: popout ? popout.updateBusy : false
    readonly property bool updateInstalling: popout ? popout.updateInstalling : false
    readonly property bool pluginMismatch: popout ? popout.pluginMismatch : false
    readonly property bool canSaveName: popout ? popout.canSaveName : false
    readonly property bool experimentalOn: popout ? (popout.experiments || ({})).enabled === true : false
    readonly property var experimentItems: popout ? ((popout.experiments || ({})).items || []) : []
    readonly property bool betaVersion: popout ? popout.isBetaVersion() === true : false
    readonly property string feedbackNote: popout ? (popout.feedbackNote || "") : ""
    readonly property string versionText: popout && popout.version ? String(popout.version) : ""
    readonly property string updateSummary: popout ? popout.updateText() : ""
    readonly property bool updateHasError: !!(updateInfo.error || (updateLast && updateLast.ok === false && updateLast.error) || updatePhase === "error")

    // Personalization (daemon appearance via popout.appearanceInfo)
    readonly property var appearanceInfo: popout ? (popout.appearanceInfo || ({})) : ({})
    readonly property string accentId: String(appearanceInfo.accent || "ocean")
    readonly property var customHue: appearanceInfo.accent_hue
    readonly property bool hasCustomHue: customHue !== null && customHue !== undefined && !isNaN(Number(customHue))
    readonly property real hueValue: hasCustomHue ? Math.max(0, Math.min(360, Number(customHue))) : 197
    readonly property real starsValue: Math.max(0.3, Math.min(1.5, Number(appearanceInfo.stars !== undefined && appearanceInfo.stars !== null ? appearanceInfo.stars : 1.0)))
    readonly property real speedValue: Math.max(0.5, Math.min(1.6, Number(appearanceInfo.speed !== undefined && appearanceInfo.speed !== null ? appearanceInfo.speed : 1.0)))
    readonly property real cornersValue: Math.max(0.0, Math.min(1.0, Number(appearanceInfo.corners !== undefined && appearanceInfo.corners !== null ? appearanceInfo.corners : 0.5)))
    readonly property bool glowOn: appearanceInfo.glow !== false
    readonly property bool motionOn: appearanceInfo.motion !== false
    readonly property bool trailOn: appearanceInfo.trail !== false
    readonly property bool tabAnimOn: appearanceInfo.tab_animation !== false
    readonly property var accentPresets: [
        { id: "ocean", label: "Ocean", color: "#4CC5F2" },
        { id: "violet", label: "Violet", color: "#9678FF" },
        { id: "emerald", label: "Emerald", color: "#3DDC84" },
        { id: "sunset", label: "Sunset", color: "#FF8A65" }
    ]
    readonly property var hueSwatches: [0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330]

    function applyAppearance(patch) {
        if (tab.popout && patch && typeof patch === "object")
            tab.popout.updateAppearance(patch);
    }

    function stepAppearance(key, delta, low, high) {
        var cur = key === "stars" ? tab.starsValue : (key === "speed" ? tab.speedValue : tab.cornersValue);
        var next = Math.round(Math.max(low, Math.min(high, cur + delta)) * 100) / 100;
        var patch = {};
        patch[key] = next;
        tab.applyAppearance(patch);
    }

    onActiveChanged: {
        if (!active) {
            versionSettingsOpen = false;
            confirmBlockId = "";
        }
    }

    readonly property string updateLogTail: {
        var logText = tab.updateLast && tab.updateLast.log ? String(tab.updateLast.log) : "";
        if (logText.length === 0)
            return "";
        var rows = logText.replace(/\r/g, "").split("\n");
        return rows.slice(Math.max(0, rows.length - 4)).join("\n");
    }

    onTrustListChanged: confirmBlockId = ""

    function matches(keywords) {
        var q = String(tab.query || "").trim().toLowerCase();
        if (q.length === 0)
            return true;
        var hay = keywords.toLowerCase();
        var words = q.split(/\s+/);
        for (var i = 0; i < words.length; i++) {
            if (words[i].length > 0 && hay.indexOf(words[i]) < 0)
                return false;
        }
        return true;
    }

    readonly property bool showThisPc: matches("this pc name address port service widget save folder receive folder change open folder computer device")
    readonly property bool showUpdates: matches("about updates update version beta channel check install upgrade release feedback bug report near drop info what's new whats new automatic reload widget device capabilities compatibility check wifi direct nfc haptics protocols")
    readonly property bool showPersonalization: matches("personalization appearance accent color colour hue spectrum stars speed animation animations corners roundness glow motion reduce motion trails trail tab animation custom theme")
    readonly property bool showTrusted: matches("trusted trust devices whitelist allow untrust block")
    readonly property bool showBlocked: matches("blocked blacklist unblock devices")
    readonly property bool showExperiments: matches("experimental features labs tests device tab science")
    readonly property bool anyVisible: showThisPc || showUpdates || showPersonalization || showTrusted || showBlocked || showExperiments

    // ------------------------------------------------------------------
    // Main settings list (searchable categories)
    // ------------------------------------------------------------------

    DFlickable {
        id: scroller
        anchors.fill: parent
        clip: true
        contentWidth: width
        contentHeight: col.implicitHeight + Theme.spacingS
        showScrollBar: true

        Column {
            id: col
            width: scroller.width - Theme.spacingS
            spacing: Theme.spacingM

            StyledText {
                width: parent.width
                text: "Settings"
                font.pixelSize: Theme.fontSizeXL
                font.weight: Font.DemiBold
                color: Theme.surfaceText
            }

            DTextField {
                width: parent.width
                text: tab.query
                placeholderText: "Search settings"
                onTextEdited: {
                    if (text !== tab.query)
                        tab.query = text;
                }
            }

            StyledText {
                visible: !tab.anyVisible
                width: parent.width
                text: "No setting matches \"" + tab.query + "\". Try: updates, trust, folder, labs."
                font.pixelSize: Theme.fontSizeSmall
                color: Theme.surfaceVariantText
                wrapMode: Text.WordWrap
            }

            // ----------------------------------------------------------
            // This PC: name, address, save folder
            // ----------------------------------------------------------
            StyledText {
                visible: tab.showThisPc
                width: parent.width
                text: "This PC"
                font.pixelSize: Theme.fontSizeSmall
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            DCard {
                visible: tab.showThisPc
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
                            text: tab.online ? "Online" : "Offline"
                            color: tab.online ? Theme.secondaryContainer : Theme.errorContainer
                            textColor: tab.online ? Theme.onSecondaryContainer : Theme.onErrorContainer
                        }
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DTextField {
                            Layout.fillWidth: true
                            text: tab.popout ? tab.popout.nameDraft : ""
                            placeholderText: "PC name"
                            maximumLength: 48
                            onTextEdited: {
                                if (tab.popout && text !== tab.popout.nameDraft) {
                                    tab.popout.nameDraft = text;
                                    tab.popout.nameDirty = true;
                                }
                            }
                            onEditingFinished: {
                                if (tab.popout)
                                    tab.popout.saveName();
                            }
                        }
                        DButton {
                            text: "Save"
                            iconName: "check"
                            variant: "filled"
                            buttonHeight: 42
                            enabled: tab.canSaveName
                            onClicked: {
                                if (tab.popout)
                                    tab.popout.saveName();
                            }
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
                                text: tab.popout && tab.popout.addresses.length > 0 ? tab.popout.addresses.join(", ") + ":" + tab.popout.port : "No Wi-Fi address (port " + (tab.popout ? tab.popout.port : 8787) + ")"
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
                                text: "Service"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: tab.versionText.length > 0 ? "NearDrop " + tab.versionText : "Unknown"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                            }
                        }
                        RowLayout {
                            width: parent.width
                            spacing: Theme.spacingS

                            StyledText {
                                Layout.preferredWidth: 76
                                text: "Widget"
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: tab.pluginInfo.version
                                    ? "Plugin v" + tab.pluginInfo.version + (tab.pluginInfo.complete === false ? " (incomplete: run ./install.sh plugin)" : "")
                                    : "Plugin files not found"
                                font.pixelSize: Theme.fontSizeSmall
                                color: tab.pluginMismatch ? Theme.error : Theme.surfaceText
                                wrapMode: Text.WordWrap
                            }
                        }
                    }

                    // Plugin files and service do not match (half-updated plugin)
                    StyledRect {
                        visible: tab.pluginMismatch
                        width: parent.width
                        height: pluginWarnRow.implicitHeight + Theme.spacingM * 2
                        radius: tab.popout ? tab.popout.cornerRadiusL : Theme.cornerRadiusL
                        color: Theme.errorContainer

                        RowLayout {
                            id: pluginWarnRow
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingS

                            DIcon {
                                name: "warning"
                                size: 18
                                color: Theme.onErrorContainer
                            }
                            StyledText {
                                Layout.fillWidth: true
                                text: "Widget files and service versions differ. Reload the widget, or run ./install.sh plugin if files are missing."
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.onErrorContainer
                                wrapMode: Text.WordWrap
                            }
                            DButton {
                                text: "Reload"
                                iconName: "restart_alt"
                                variant: "tonal"
                                buttonHeight: 32
                                onClicked: {
                                    if (tab.popout)
                                        tab.popout.reloadPlugin();
                                }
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
                            text: tab.popout && tab.popout.receiveDir ? tab.popout.receiveDir : "—"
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
                            onClicked: {
                                if (tab.popout)
                                    tab.popout.pickReceiveFolder();
                            }
                        }
                        DButton {
                            Layout.fillWidth: true
                            text: "Open folder"
                            iconName: "folder_open"
                            variant: "outlined"
                            buttonHeight: 36
                            onClicked: {
                                if (tab.popout)
                                    tab.popout.openPath("");
                            }
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Star animations can be turned on or off in DMS Settings → Plugins → NearDrop."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }
                }
            }

            // ----------------------------------------------------------
            // Personalization: accent, hue, stars, speed, corners, effects
            // ----------------------------------------------------------
            StyledText {
                visible: tab.showPersonalization
                width: parent.width
                text: "Personalization"
                font.pixelSize: Theme.fontSizeSmall
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            DCard {
                visible: tab.showPersonalization
                width: parent.width
                pad: Theme.spacingL
                height: personalizationBody.implicitHeight + pad * 2

                Column {
                    id: personalizationBody
                    width: parent.width
                    spacing: Theme.spacingM

                    StyledText {
                        width: parent.width
                        text: "Accent presets"
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.surfaceVariantText
                    }

                    GridLayout {
                        width: parent.width
                        columns: 2
                        columnSpacing: Theme.spacingS
                        rowSpacing: Theme.spacingS

                        Repeater {
                            model: tab.accentPresets

                            delegate: DButton {
                                Layout.fillWidth: true
                                text: modelData.label
                                iconName: "palette"
                                variant: !tab.hasCustomHue && tab.accentId === modelData.id ? "filled" : "tonal"
                                buttonHeight: 34
                                enabled: tab.online
                                onClicked: tab.applyAppearance({ "accent": modelData.id, "accent_hue": null })
                            }
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Custom accent color"
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.surfaceVariantText
                    }

                    RowLayout {
                        width: parent.width
                        spacing: 4

                        Repeater {
                            model: tab.hueSwatches

                            delegate: Rectangle {
                                Layout.preferredWidth: 20
                                Layout.preferredHeight: 20
                                radius: 10
                                color: Qt.hsla(Number(modelData) / 360, 0.62, 0.62, 1)
                                border.width: tab.hasCustomHue && Math.abs(tab.hueValue - Number(modelData)) < 4 ? 2 : 0
                                border.color: Theme.surfaceText

                                MouseArea {
                                    anchors.fill: parent
                                    cursorShape: Qt.PointingHandCursor
                                    onClicked: tab.applyAppearance({ "accent_hue": Number(modelData) })
                                }
                            }
                        }
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        Rectangle {
                            Layout.preferredWidth: 22
                            Layout.preferredHeight: 22
                            radius: 11
                            color: Qt.hsla(tab.hueValue / 360, 0.62, 0.62, 1)
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Hue · " + Math.round(tab.hueValue) + "°" + (tab.hasCustomHue ? " (custom)" : " (preset)")
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceText
                        }
                        DButton {
                            text: "−"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.applyAppearance({ "accent_hue": (Math.round(tab.hueValue) - 15 + 360) % 360 })
                        }
                        DButton {
                            text: "+"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.applyAppearance({ "accent_hue": (Math.round(tab.hueValue) + 15) % 360 })
                        }
                    }

                    DButton {
                        width: parent.width
                        visible: tab.hasCustomHue
                        text: "Use preset accent color"
                        iconName: "restart_alt"
                        variant: "outlined"
                        buttonHeight: 32
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "accent_hue": null })
                    }

                    StyledText {
                        width: parent.width
                        text: "Stars"
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.surfaceVariantText
                    }
                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS
                        StyledText {
                            Layout.fillWidth: true
                            text: "Density · " + tab.starsValue.toFixed(1)
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceText
                        }
                        DButton {
                            text: "−"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.stepAppearance("stars", -0.1, 0.3, 1.5)
                        }
                        DButton {
                            text: "+"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.stepAppearance("stars", 0.1, 0.3, 1.5)
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Animation speed"
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.surfaceVariantText
                    }
                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS
                        StyledText {
                            Layout.fillWidth: true
                            text: "Speed · " + tab.speedValue.toFixed(1) + "×"
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceText
                        }
                        DButton {
                            text: "−"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.stepAppearance("speed", -0.1, 0.5, 1.6)
                        }
                        DButton {
                            text: "+"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.stepAppearance("speed", 0.1, 0.5, 1.6)
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Corner roundness"
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.surfaceVariantText
                    }
                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS
                        StyledText {
                            Layout.fillWidth: true
                            text: "Roundness · " + Math.round(tab.cornersValue * 100) + "%"
                            font.pixelSize: Theme.fontSizeSmall
                            color: Theme.surfaceText
                        }
                        DButton {
                            text: "−"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.stepAppearance("corners", -0.1, 0.0, 1.0)
                        }
                        DButton {
                            text: "+"
                            variant: "tonal"
                            buttonHeight: 32
                            minimumWidth: 34
                            enabled: tab.online
                            onClicked: tab.stepAppearance("corners", 0.1, 0.0, 1.0)
                        }
                    }

                    DButton {
                        width: parent.width
                        text: "Glow effects: " + (tab.glowOn ? "on" : "off")
                        iconName: tab.glowOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 34
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "glow": !tab.glowOn })
                    }
                    DButton {
                        width: parent.width
                        text: "Animations: " + (tab.motionOn ? "on" : "off")
                        iconName: tab.motionOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 34
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "motion": !tab.motionOn })
                    }
                    DButton {
                        width: parent.width
                        text: "Star trails: " + (tab.trailOn ? "on" : "off")
                        iconName: tab.trailOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 34
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "trail": !tab.trailOn })
                    }
                    DButton {
                        width: parent.width
                        text: "Tab animation: " + (tab.tabAnimOn ? "on" : "off")
                        iconName: tab.tabAnimOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 34
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "tab_animation": !tab.tabAnimOn })
                    }

                    StyledText {
                        width: parent.width
                        text: "Animations off shows static cards and no drifting stars. Settings sync with neardropd, so the Android app and widget keep one shared appearance."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }
                }
            }

            // ----------------------------------------------------------
            // About & version: logo, version, big Check updates button,
            // then a collapsible "Update and version settings" dropdown
            // ----------------------------------------------------------
            StyledText {
                visible: tab.showUpdates
                width: parent.width
                text: "About & version"
                font.pixelSize: Theme.fontSizeSmall
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            DCard {
                visible: tab.showUpdates
                width: parent.width
                pad: Theme.spacingL
                height: versionCardBody.implicitHeight + pad * 2

                Column {
                    id: versionCardBody
                    width: parent.width
                    spacing: Theme.spacingM

                    // NearDrop mark: round badge with the send arrow
                    Item {
                        width: parent.width
                        height: 68

                        StyledRect {
                            anchors.centerIn: parent
                            width: 60
                            height: 60
                            radius: 30
                            color: Theme.primaryContainer

                            DIcon {
                                anchors.centerIn: parent
                                name: "send"
                                size: 30
                                color: Theme.onPrimaryContainer
                                filled: true
                            }
                        }
                    }

                    StyledText {
                        width: parent.width
                        horizontalAlignment: Text.AlignHCenter
                        text: "NearDrop"
                        font.pixelSize: Theme.fontSizeXL
                        font.weight: Font.DemiBold
                        color: Theme.surfaceText
                    }

                    StyledText {
                        width: parent.width
                        horizontalAlignment: Text.AlignHCenter
                        text: "Version " + (tab.versionText.length > 0 ? tab.versionText : "unknown")
                        font.pixelSize: Theme.fontSizeMedium
                        color: Theme.surfaceVariantText
                    }

                    StyledText {
                        width: parent.width
                        horizontalAlignment: Text.AlignHCenter
                        text: (tab.updateInfo.beta === true ? "Beta channel" : "Stable channel")
                            + (tab.pluginInfo.version ? " · Widget " + String(tab.pluginInfo.version) : "")
                        font.pixelSize: Theme.fontSizeSmall
                        font.weight: Font.Medium
                        color: Theme.primary
                    }

                    StyledText {
                        width: parent.width
                        text: tab.updateSummary
                        font.pixelSize: Theme.fontSizeSmall
                        color: tab.updateHasError ? Theme.error : Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    // Big primary button: check for a new release right now.
                    DButton {
                        width: parent.width
                        text: tab.updateBusy ? (tab.updatePhase === "checking" ? "Checking…" : "Updating…") : "Check updates"
                        iconName: "refresh"
                        variant: "filled"
                        buttonHeight: 46
                        busy: tab.updateBusy
                        enabled: tab.online && !tab.updateBusy
                        onClicked: {
                            if (tab.popout)
                                tab.popout.checkUpdate();
                        }
                    }

                    // Reopen the device capability check (loading + summary with Done).
                    DButton {
                        width: parent.width
                        text: "Device capabilities"
                        iconName: "devices"
                        variant: "outlined"
                        buttonHeight: 40
                        enabled: tab.online
                        onClicked: {
                            if (tab.popout)
                                tab.popout.openDeviceCheck();
                        }
                    }

                    // One-click update: download, install service + plugin files, reload widget.
                    DButton {
                        visible: tab.updateInfo.available === true
                        width: parent.width
                        text: tab.updateBusy
                            ? (tab.updatePhase === "reloading" ? "Reloading widget…" : "Updating…")
                            : "Update to v" + (tab.updateInfo.latest || "")
                        iconName: "system_update_alt"
                        variant: "filled"
                        buttonHeight: 44
                        enabled: tab.online && !tab.updateBusy
                        onClicked: {
                            if (tab.popout)
                                tab.popout.updateNow();
                        }
                    }

                    // Collapsible dropdown: "Update and version settings" (collapsed by default).
                    StyledRect {
                        width: parent.width
                        height: 40
                        radius: tab.popout ? tab.popout.cornerRadiusSmall : Theme.cornerRadiusSmall
                        color: Theme.chipSurface

                        RowLayout {
                            anchors.fill: parent
                            anchors.leftMargin: Theme.spacingM
                            anchors.rightMargin: Theme.spacingS
                            spacing: Theme.spacingS

                            StyledText {
                                Layout.fillWidth: true
                                text: "Update and version settings"
                                font.pixelSize: Theme.fontSizeMedium
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                                elide: Text.ElideRight
                            }
                            Item {
                                Layout.preferredWidth: 20
                                Layout.preferredHeight: 20
                                rotation: tab.versionSettingsOpen ? 180 : 0
                                Behavior on rotation {
                                    NumberAnimation { duration: tab.motionOn ? 180 : 0; easing.type: Easing.OutCubic }
                                }

                                DIcon {
                                    anchors.centerIn: parent
                                    name: "expand_more"
                                    size: 20
                                    color: Theme.surfaceVariantText
                                }
                            }
                        }

                        MouseArea {
                            anchors.fill: parent
                            cursorShape: Qt.PointingHandCursor
                            onClicked: tab.versionSettingsOpen = !tab.versionSettingsOpen
                        }
                    }

                    Item {
                        width: parent.width
                        clip: true
                        visible: height > 0
                        height: tab.versionSettingsOpen ? versionSettingsBody.implicitHeight : 0
                        Behavior on height {
                            NumberAnimation { duration: tab.motionOn ? 200 : 0; easing.type: Easing.OutCubic }
                        }

                        Column {
                            id: versionSettingsBody
                            width: parent.width
                            spacing: Theme.spacingM

                            // Beta channel: off = stable releases only.
                            DButton {
                                width: parent.width
                                text: tab.updateInfo.beta === true
                                    ? "Receive beta versions: on"
                                    : "Receive beta versions: off"
                                iconName: "science"
                                variant: tab.updateInfo.beta === true ? "tonal" : "outlined"
                                buttonHeight: 40
                                enabled: tab.online && !tab.updateBusy
                                onClicked: {
                                    if (tab.popout)
                                        tab.popout.setUpdateBeta(!(tab.updateInfo.beta === true));
                                }
                            }

                            StyledText {
                                width: parent.width
                                text: "Beta versions may be unstable or crash (pre-release or -beta / -rc tags). Off: only stable releases."
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                                wrapMode: Text.WordWrap
                            }

                            StyledText {
                                width: parent.width
                                text: "Updates come from GitHub releases. Nothing is downloaded until you tap Update to vX."
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                                wrapMode: Text.WordWrap
                            }

                            DButton {
                                width: parent.width
                                text: "Reload widget"
                                iconName: "restart_alt"
                                variant: "outlined"
                                buttonHeight: 36
                                enabled: tab.online && !tab.updateBusy
                                onClicked: {
                                    if (tab.popout)
                                        tab.popout.reloadPlugin();
                                }
                            }

                            // Beta feedback: opens a prefilled GitHub issue. Nothing is sent without the user.
                            DButton {
                                width: parent.width
                                visible: tab.betaVersion || tab.updateInfo.beta === true
                                text: "Send beta feedback"
                                iconName: "bug_report"
                                variant: "tonal"
                                buttonHeight: 36
                                enabled: tab.popout !== null
                                onClicked: {
                                    if (tab.popout)
                                        tab.popout.sendBetaFeedback();
                                }
                            }

                            StyledText {
                                width: parent.width
                                visible: tab.feedbackNote.length > 0
                                text: tab.feedbackNote
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.primary
                                wrapMode: Text.WordWrap
                            }

                            StyledText {
                                width: parent.width
                                visible: tab.updateLogTail.length > 0
                                text: "Installer log:\n" + tab.updateLogTail
                                font.pixelSize: Theme.fontSizeSmall
                                color: tab.updateLast && tab.updateLast.ok === false ? Theme.error : Theme.surfaceVariantText
                                wrapMode: Text.WrapAnywhere
                            }
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Share files, photos and text in a tap, on Wi-Fi or with NFC. No account, no cloud, no cable."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    StyledText {
                        width: parent.width
                        text: "Service version " + (tab.versionText.length > 0 ? tab.versionText : "unknown")
                            + " · Widget version " + (tab.pluginInfo.version ? String(tab.pluginInfo.version) : "unknown")
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    StyledText {
                        width: parent.width
                        text: "Made by neroxx08 · github.com/neroxx08/NearDrop"
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WrapAnywhere
                    }
                }
            }

            // ----------------------------------------------------------
            // Sharing & trust: trusted and blocked devices
            // ----------------------------------------------------------
            StyledText {
                visible: tab.showTrusted || tab.showBlocked
                width: parent.width
                text: "Sharing & trust"
                font.pixelSize: Theme.fontSizeSmall
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            DCard {
                visible: tab.showTrusted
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
                            visible: tab.trustList.length > 0
                            text: String(tab.trustList.length)
                            color: Theme.secondaryContainer
                            textColor: Theme.onSecondaryContainer
                        }
                    }

                    StyledText {
                        visible: tab.trustList.length === 0
                        width: parent.width
                        text: "No trusted devices yet. Always trust a request or trust a nearby phone to let it send without asking."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    StyledText {
                        visible: tab.trustList.length > 0
                        width: parent.width
                        text: "Trusted devices can send files to this PC without asking. Block stops a device completely."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Column {
                        visible: tab.trustList.length > 0
                        width: parent.width
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.trustList

                            delegate: StyledRect {
                                id: trustedRow
                                property var dev: modelData
                                readonly property bool confirming: tab.confirmBlockId === String(dev.id || "")

                                width: parent.width
                                height: trustedLayout.implicitHeight + Theme.spacingM * 2
                                radius: tab.popout ? tab.popout.cornerRadiusL : Theme.cornerRadiusL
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
                                        radius: tab.popout ? tab.popout.cornerRadiusM : Theme.cornerRadiusM
                                        color: Theme.secondaryContainer

                                        DIcon {
                                            anchors.centerIn: parent
                                            name: tab.popout ? tab.popout.kindIcon(trustedRow.dev.kind) : "phone_android"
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
                                            text: tab.popout ? tab.popout.trustDetail(trustedRow.dev) : ""
                                            font.pixelSize: Theme.fontSizeSmall
                                            color: Theme.surfaceVariantText
                                            elide: Text.ElideRight
                                            wrapMode: Text.NoWrap
                                        }
                                    }
                                    DButton {
                                        text: trustedRow.confirming ? "Cancel" : "Untrust"
                                        variant: "tonal"
                                        buttonHeight: 32
                                        enabled: tab.online
                                        onClicked: {
                                            if (trustedRow.confirming) {
                                                tab.confirmBlockId = "";
                                            } else if (tab.popout) {
                                                tab.popout.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "untrust");
                                            }
                                        }
                                    }
                                    DButton {
                                        text: trustedRow.confirming ? "Confirm block" : "Block"
                                        variant: "outlined"
                                        danger: true
                                        buttonHeight: 32
                                        enabled: tab.online
                                        onClicked: {
                                            if (trustedRow.confirming) {
                                                tab.confirmBlockId = "";
                                                if (tab.popout)
                                                    tab.popout.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "block");
                                            } else {
                                                tab.confirmBlockId = String(trustedRow.dev.id || "");
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            DCard {
                visible: tab.showBlocked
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
                            visible: tab.blockedList.length > 0
                            text: String(tab.blockedList.length)
                            color: Theme.errorContainer
                            textColor: Theme.onErrorContainer
                        }
                    }

                    StyledText {
                        visible: tab.blockedList.length === 0
                        width: parent.width
                        text: "No blocked devices. Blocked devices cannot send anything to this PC."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Column {
                        visible: tab.blockedList.length > 0
                        width: parent.width
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.blockedList

                            delegate: StyledRect {
                                id: blockedRow
                                property var dev: modelData

                                width: parent.width
                                height: blockedLayout.implicitHeight + Theme.spacingM * 2
                                radius: tab.popout ? tab.popout.cornerRadiusL : Theme.cornerRadiusL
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
                                        radius: tab.popout ? tab.popout.cornerRadiusM : Theme.cornerRadiusM
                                        color: Theme.errorContainer

                                        DIcon {
                                            anchors.centerIn: parent
                                            name: tab.popout ? tab.popout.kindIcon(blockedRow.dev.kind) : "phone_android"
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
                                            text: (tab.popout ? tab.popout.kindLabel(blockedRow.dev.kind) : "") + (Number(blockedRow.dev.blocked_at) > 0 && tab.popout ? " · blocked " + tab.popout.relTime(blockedRow.dev.blocked_at) : "")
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
                                        enabled: tab.online
                                        onClicked: {
                                            if (tab.popout)
                                                tab.popout.trustDevice(blockedRow.dev.id, blockedRow.dev.name || "", blockedRow.dev.kind || "android", "unblock");
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ----------------------------------------------------------
            // Experimental features (Labs): off by default
            // ----------------------------------------------------------
            StyledText {
                visible: tab.showExperiments
                width: parent.width
                text: "Experimental"
                font.pixelSize: Theme.fontSizeSmall
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            DCard {
                visible: tab.showExperiments
                width: parent.width
                pad: Theme.spacingL
                height: experimentsBody.implicitHeight + pad * 2

                Column {
                    id: experimentsBody
                    width: parent.width
                    spacing: Theme.spacingM

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DIcon {
                            name: "science"
                            size: 20
                            color: Theme.primary
                        }
                        StyledText {
                            Layout.fillWidth: true
                            text: "Experimental Features"
                            font.pixelSize: Theme.fontSizeLarge
                            font.weight: Font.Medium
                            color: Theme.surfaceText
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "These features may be unstable and cause crashes. Off by default."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    DButton {
                        width: parent.width
                        text: tab.experimentalOn ? "Experimental features: on" : "Experimental features: off"
                        iconName: tab.experimentalOn ? "toggle_on" : "toggle_off"
                        variant: tab.experimentalOn ? "tonal" : "filled"
                        buttonHeight: 38
                        enabled: tab.online
                        onClicked: {
                            if (tab.popout)
                                tab.popout.setExperimental(!tab.experimentalOn);
                        }
                    }

                    Repeater {
                        model: tab.experimentalOn ? tab.experimentItems : []

                        delegate: Column {
                            id: expItem
                            property var exp: modelData

                            width: parent.width
                            spacing: Theme.spacingS

                            StyledRect {
                                width: parent.width
                                height: 1
                                color: Theme.chipSurface
                            }

                            StyledText {
                                width: parent.width
                                text: expItem.exp.name + (expItem.exp.remote_disabled === true ? " (turned off remotely)" : "")
                                font.pixelSize: Theme.fontSizeMedium
                                font.weight: Font.Medium
                                color: Theme.surfaceText
                                wrapMode: Text.WordWrap
                            }

                            StyledText {
                                width: parent.width
                                text: expItem.exp.remote_disabled === true
                                    ? "Turned off remotely for now."
                                    : (expItem.exp.description || "")
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceVariantText
                                wrapMode: Text.WordWrap
                            }

                            DButton {
                                width: parent.width
                                text: (expItem.exp.enabled === true ? "Enable " + expItem.exp.name + ": on" : "Enable " + expItem.exp.name + ": off")
                                iconName: expItem.exp.enabled === true ? "toggle_on" : "toggle_off"
                                variant: "tonal"
                                buttonHeight: 34
                                enabled: tab.online && expItem.exp.remote_disabled !== true
                                onClicked: {
                                    if (tab.popout)
                                        tab.popout.setExperiment(expItem.exp.id, expItem.exp.enabled !== true);
                                }
                            }

                            StyledText {
                                width: parent.width
                                visible: (expItem.exp.known_bugs || []).length > 0
                                text: "Known bugs"
                                font.pixelSize: Theme.fontSizeSmall
                                font.weight: Font.DemiBold
                                color: Theme.surfaceVariantText
                            }

                            Repeater {
                                model: expItem.exp.known_bugs || []

                                delegate: StyledText {
                                    width: parent.width
                                    text: "• " + modelData
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                    wrapMode: Text.WordWrap
                                }
                            }

                            DButton {
                                width: parent.width
                                text: "Report a bug"
                                iconName: "bug_report"
                                variant: "outlined"
                                buttonHeight: 34
                                enabled: tab.popout !== null
                                onClicked: {
                                    if (tab.popout)
                                        tab.popout.reportExperiment(expItem.exp.id);
                                }
                            }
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
