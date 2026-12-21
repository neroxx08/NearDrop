import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Settings page: Android-like menu, each row opens a sub-page
// (This PC, Trusted & blocked, Appearance, Updates, Labs, About).
Item {
    id: tab
    property var popout: null
    property string page: ""
    // Device id waiting for the second tap on "Confirm block".
    property string confirmBlockId: ""
    property bool versionSettingsOpen: false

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
    readonly property real cardRadiusL: popout ? popout.cornerRadiusL : Theme.cornerRadiusL
    readonly property real cardRadiusM: popout ? popout.cornerRadiusM : Theme.cornerRadiusM
    readonly property bool hasUpdate: updateInfo.available === true && !updateBusy

    // PC check
    readonly property var capabilitiesData: popout ? (popout.capabilitiesData || ({})) : ({})
    readonly property bool capabilitiesLoading: popout ? popout.capabilitiesLoading === true : false
    readonly property string capabilitiesError: popout ? (popout.capabilitiesError || "") : ""
    readonly property var checkItems: capabilitiesData && capabilitiesData.items ? capabilitiesData.items : []

    // Appearance (daemon appearance via popout.appearanceInfo)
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

    function pageTitle() {
        switch (page) {
        case "pc": return "This PC";
        case "trust": return "Trusted & blocked";
        case "appearance": return "Appearance";
        case "updates": return "Updates";
        case "labs": return "Labs";
        case "about": return "About";
        default: return "Settings";
        }
    }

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

    readonly property string updateLogTail: {
        var logText = tab.updateLast && tab.updateLast.log ? String(tab.updateLast.log) : "";
        if (logText.length === 0)
            return "";
        var rows = logText.replace(/\r/g, "").split("\n");
        return rows.slice(Math.max(0, rows.length - 4)).join("\n");
    }

    onActiveChanged: {
        if (!active) {
            page = "";
            confirmBlockId = "";
            versionSettingsOpen = false;
        }
    }

    onTrustListChanged: confirmBlockId = ""

    // Small reusable menu row with icon, title, subtitle and chevron.
    component NavRow: StyledRect {
        id: row
        property string title: ""
        property string subtitle: ""
        property string iconName: "settings"
        property string badge: ""
        signal activated()

        width: parent ? parent.width : 0
        height: 62
        radius: Theme.cornerRadiusL
        color: Theme.chipSurface

        RowLayout {
            anchors.fill: parent
            anchors.leftMargin: Theme.spacingM
            anchors.rightMargin: Theme.spacingS
            spacing: Theme.spacingM

            StyledRect {
                Layout.preferredWidth: 38
                Layout.preferredHeight: 38
                radius: 19
                color: Theme.secondaryContainer

                DIcon {
                    anchors.centerIn: parent
                    name: row.iconName
                    size: 20
                    color: Theme.onSecondaryContainer
                }
            }
            Column {
                Layout.fillWidth: true
                spacing: 1

                StyledText {
                    width: parent.width
                    text: row.title
                    font.pixelSize: Theme.fontSizeMedium
                    font.weight: Font.Medium
                    color: Theme.surfaceText
                    elide: Text.ElideRight
                    wrapMode: Text.NoWrap
                }
                StyledText {
                    width: parent.width
                    visible: text.length > 0
                    text: row.subtitle
                    font.pixelSize: Theme.fontSizeSmall
                    color: Theme.surfaceVariantText
                    elide: Text.ElideRight
                    wrapMode: Text.NoWrap
                }
            }
            StyledText {
                visible: row.badge.length > 0
                text: row.badge
                font.pixelSize: Theme.fontSizeSmall
                font.weight: Font.DemiBold
                color: Theme.primary
            }
            DIcon {
                name: "chevron_right"
                size: 20
                color: Theme.surfaceVariantText
            }
        }

        MouseArea {
            anchors.fill: parent
            cursorShape: Qt.PointingHandCursor
            onClicked: row.activated()
        }
    }

    // ------------------------------------------------------------------
    // Main settings menu
    // ------------------------------------------------------------------

    DFlickable {
        id: mainScroller
        visible: tab.page === ""
        anchors.fill: parent
        clip: true
        contentWidth: width
        contentHeight: mainCol.implicitHeight + Theme.spacingS
        showScrollBar: true

        Column {
            id: mainCol
            width: mainScroller.width - Theme.spacingS
            spacing: Theme.spacingS

            StyledText {
                width: parent.width
                text: "Settings"
                font.pixelSize: Theme.fontSizeXL
                font.weight: Font.DemiBold
                color: Theme.surfaceText
            }

            StyledText {
                width: parent.width
                text: "GENERAL"
                font.pixelSize: 11
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            NavRow {
                title: "This PC"
                subtitle: tab.popout ? tab.popout.addressText() : ""
                iconName: "computer"
                onActivated: tab.page = "pc"
            }

            NavRow {
                title: "Trusted & blocked"
                subtitle: tab.trustList.length + " trusted · " + tab.blockedList.length + " blocked"
                iconName: "verified_user"
                onActivated: tab.page = "trust"
            }

            StyledText {
                width: parent.width
                text: "PERSONALIZATION"
                font.pixelSize: 11
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            NavRow {
                title: "Appearance"
                subtitle: "Accent color, corners, stars and animations"
                iconName: "palette"
                onActivated: tab.page = "appearance"
            }

            StyledText {
                width: parent.width
                text: "APP"
                font.pixelSize: 11
                font.weight: Font.DemiBold
                color: Theme.surfaceVariantText
            }

            NavRow {
                title: "Updates"
                subtitle: "Version " + (tab.versionText.length > 0 ? tab.versionText : "unknown")
                    + (tab.updateInfo.available === true ? " · update available" : "")
                iconName: "system_update_alt"
                badge: tab.updateInfo.available === true ? "NEW" : ""
                onActivated: tab.page = "updates"
            }

            NavRow {
                title: "Labs"
                subtitle: "Experimental features, off by default"
                iconName: "science"
                onActivated: tab.page = "labs"
            }

            NavRow {
                title: "About"
                subtitle: "Version " + (tab.versionText.length > 0 ? tab.versionText : "unknown")
                iconName: "info"
                onActivated: tab.page = "about"
            }

            Item {
                width: 1
                height: Theme.spacingXS
            }
        }
    }

    // ------------------------------------------------------------------
    // Sub-pages
    // ------------------------------------------------------------------

    Item {
        visible: tab.page !== ""
        anchors.fill: parent

        RowLayout {
            id: subHeader
            anchors.top: parent.top
            anchors.left: parent.left
            anchors.right: parent.right
            spacing: Theme.spacingXS

            DButton {
                text: ""
                iconName: "arrow_back"
                variant: "text"
                buttonHeight: 34
                minimumWidth: 36
                maximumWidth: 40
                tooltipText: "Back"
                onClicked: tab.page = ""
            }
            StyledText {
                Layout.fillWidth: true
                text: tab.pageTitle()
                font.pixelSize: Theme.fontSizeXL
                font.weight: Font.DemiBold
                color: Theme.surfaceText
                elide: Text.ElideRight
            }
        }

        DFlickable {
            id: subScroller
            anchors.top: subHeader.bottom
            anchors.left: parent.left
            anchors.right: parent.right
            anchors.bottom: parent.bottom
            anchors.topMargin: Theme.spacingS
            clip: true
            contentWidth: width
            contentHeight: subCol.implicitHeight + Theme.spacingS
            showScrollBar: true

            Column {
                id: subCol
                width: subScroller.width - Theme.spacingS
                spacing: Theme.spacingM

                // ------------------------------------------------------
                // This PC
                // ------------------------------------------------------
                Column {
                    visible: tab.page === "pc"
                    width: parent.width
                    spacing: Theme.spacingM

                    StyledText {
                        width: parent.width
                        text: "NAME"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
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

                    StyledText {
                        width: parent.width
                        text: "THIS PC"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    StyledRect {
                        width: parent.width
                        height: infoCol.implicitHeight + Theme.spacingM * 2
                        radius: tab.cardRadiusL
                        color: Theme.chipSurface

                        Column {
                            id: infoCol
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingS

                            StyledText {
                                width: parent.width
                                text: "Address: " + (tab.popout && tab.popout.addresses.length > 0
                                    ? tab.popout.addresses.join(", ") + ":" + tab.popout.port
                                    : "no Wi-Fi address (port " + (tab.popout ? tab.popout.port : 8787) + ")")
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                                wrapMode: Text.WrapAnywhere
                            }
                            StyledText {
                                width: parent.width
                                text: "Service: " + (tab.versionText.length > 0 ? "NearDrop " + tab.versionText : "unknown")
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                            }
                            StyledText {
                                width: parent.width
                                text: "Widget: " + (tab.pluginInfo.version
                                    ? "v" + tab.pluginInfo.version + (tab.pluginInfo.complete === false ? " (files missing: run ./install.sh plugin)" : "")
                                    : "plugin files not found")
                                font.pixelSize: Theme.fontSizeSmall
                                color: tab.pluginMismatch ? Theme.error : Theme.surfaceText
                                wrapMode: Text.WordWrap
                            }
                        }
                    }

                    StyledText {
                        visible: tab.pluginMismatch
                        width: parent.width
                        text: "Widget files and service versions differ. Reload the widget from Updates, or run ./install.sh plugin."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.error
                        wrapMode: Text.WordWrap
                    }

                    StyledText {
                        width: parent.width
                        text: "SAVE FOLDER"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    StyledText {
                        width: parent.width
                        text: tab.popout && tab.popout.receiveDir.length > 0 ? tab.popout.receiveDir : "Default Pictures folder"
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceText
                        wrapMode: Text.WrapAnywhere
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DButton {
                            Layout.fillWidth: true
                            text: "Change folder"
                            iconName: "folder"
                            variant: "tonal"
                            buttonHeight: 40
                            enabled: tab.online
                            onClicked: tab.popout.pickReceiveFolder()
                        }
                        DButton {
                            Layout.fillWidth: true
                            text: "Open folder"
                            iconName: "folder_open"
                            variant: "tonal"
                            buttonHeight: 40
                            enabled: tab.online
                            onClicked: tab.popout.openPath("")
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "PC CHECK"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    StyledText {
                        width: parent.width
                        text: tab.capabilitiesError.length > 0
                            ? tab.capabilitiesError
                            : (tab.checkItems.length > 0
                                ? "NearDrop will use the protocols this PC supports."
                                : "Check what this PC can do (Wi-Fi, Wi-Fi Direct, clipboard and more).")
                        font.pixelSize: Theme.fontSizeSmall
                        color: tab.capabilitiesError.length > 0 ? Theme.error : Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Repeater {
                        model: tab.checkItems

                        delegate: RowLayout {
                            property var item: modelData
                            width: parent.width
                            spacing: Theme.spacingS

                            DIcon {
                                Layout.preferredWidth: 18
                                Layout.preferredHeight: 18
                                name: item.ok ? "check_circle" : (item.optional ? "info" : "error")
                                size: 18
                                color: item.ok ? Theme.success : (item.optional ? Theme.surfaceVariantText : Theme.error)
                                filled: item.ok
                            }
                            Column {
                                Layout.fillWidth: true
                                spacing: 1

                                StyledText {
                                    width: parent.width
                                    text: item.label || item.id || ""
                                    font.pixelSize: Theme.fontSizeSmall
                                    font.weight: Font.Medium
                                    color: Theme.surfaceText
                                    elide: Text.ElideRight
                                }
                                StyledText {
                                    width: parent.width
                                    visible: text.length > 0
                                    text: item.detail || ""
                                    font.pixelSize: Theme.fontSizeSmall
                                    color: Theme.surfaceVariantText
                                    wrapMode: Text.WordWrap
                                }
                            }
                        }
                    }

                    DButton {
                        width: parent.width
                        text: tab.capabilitiesLoading ? "Checking…" : "Run check"
                        iconName: "devices"
                        variant: "tonal"
                        buttonHeight: 40
                        busy: tab.capabilitiesLoading
                        enabled: tab.online && !tab.capabilitiesLoading
                        onClicked: if (tab.popout) tab.popout.loadCapabilities()
                    }
                }

                // ------------------------------------------------------
                // Trusted & blocked
                // ------------------------------------------------------
                Column {
                    visible: tab.page === "trust"
                    width: parent.width
                    spacing: Theme.spacingM

                    StyledText {
                        width: parent.width
                        text: "TRUSTED DEVICES"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    StyledText {
                        visible: tab.trustList.length === 0
                        width: parent.width
                        text: "No trusted device. Always trust a request to let that device send without asking."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Repeater {
                        model: tab.trustList

                        delegate: StyledRect {
                            id: trustedRow
                            property var dev: modelData
                            readonly property bool confirming: tab.confirmBlockId === String(dev.id || "")

                            width: subCol.width
                            height: trustedLayout.implicitHeight + Theme.spacingM * 2
                            radius: tab.cardRadiusL
                            color: Theme.chipSurface

                            RowLayout {
                                id: trustedLayout
                                x: Theme.spacingM
                                y: Theme.spacingM
                                width: parent.width - Theme.spacingM * 2
                                spacing: Theme.spacingS

                                StyledRect {
                                    Layout.preferredWidth: 36
                                    Layout.preferredHeight: 36
                                    radius: 18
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
                                    }
                                    StyledText {
                                        width: parent.width
                                        text: tab.popout ? tab.popout.trustDetail(trustedRow.dev) : ""
                                        font.pixelSize: Theme.fontSizeSmall
                                        color: Theme.surfaceVariantText
                                        elide: Text.ElideRight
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
                                    text: trustedRow.confirming ? "Confirm" : "Block"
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

                    StyledText {
                        width: parent.width
                        text: "BLOCKED DEVICES"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    StyledText {
                        visible: tab.blockedList.length === 0
                        width: parent.width
                        text: "No blocked device. Blocked devices cannot send anything to this PC."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    Repeater {
                        model: tab.blockedList

                        delegate: StyledRect {
                            id: blockedRow
                            property var dev: modelData

                            width: subCol.width
                            height: 58
                            radius: tab.cardRadiusL
                            color: Theme.chipSurface

                            RowLayout {
                                anchors.fill: parent
                                anchors.leftMargin: Theme.spacingM
                                anchors.rightMargin: Theme.spacingS
                                spacing: Theme.spacingS

                                DIcon {
                                    name: "block"
                                    size: 18
                                    color: Theme.error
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
                                    }
                                    StyledText {
                                        width: parent.width
                                        text: tab.popout ? tab.popout.kindLabel(blockedRow.dev.kind) : ""
                                        font.pixelSize: Theme.fontSizeSmall
                                        color: Theme.surfaceVariantText
                                        elide: Text.ElideRight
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

                // ------------------------------------------------------
                // Appearance
                // ------------------------------------------------------
                Column {
                    visible: tab.page === "appearance"
                    width: parent.width
                    spacing: Theme.spacingM

                    StyledText {
                        width: parent.width
                        text: "ACCENT COLOR"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingM

                        Repeater {
                            model: tab.accentPresets

                            delegate: Item {
                                property var preset: modelData
                                readonly property bool selected: !tab.hasCustomHue && tab.accentId === preset.id

                                Layout.preferredWidth: 42
                                Layout.preferredHeight: 42

                                StyledRect {
                                    anchors.centerIn: parent
                                    width: 42
                                    height: 42
                                    radius: 21
                                    color: parent.selected ? Theme.surfaceText : "transparent"
                                }
                                StyledRect {
                                    anchors.centerIn: parent
                                    width: 32
                                    height: 32
                                    radius: 16
                                    color: preset.color
                                }
                                MouseArea {
                                    anchors.fill: parent
                                    cursorShape: Qt.PointingHandCursor
                                    onClicked: {
                                        if (tab.popout)
                                            tab.applyAppearance({ "accent": preset.id, "accent_hue": null });
                                    }
                                }
                            }
                        }
                        Item { Layout.fillWidth: true }
                    }

                    Grid {
                        columns: 6
                        spacing: Theme.spacingS

                        Repeater {
                            model: tab.hueSwatches

                            delegate: Item {
                                property int hue: modelData
                                readonly property bool selected: tab.hasCustomHue && Math.abs(tab.hueValue - hue) < 1

                                width: 36
                                height: 36

                                StyledRect {
                                    anchors.centerIn: parent
                                    width: 34
                                    height: 34
                                    radius: 17
                                    color: Qt.hsla(parent.hue / 360, 0.62, 0.62, 1)

                                    DIcon {
                                        anchors.centerIn: parent
                                        visible: parent.parent.selected
                                        name: "check"
                                        size: 16
                                        color: "#FFFFFF"
                                    }
                                }
                                MouseArea {
                                    anchors.fill: parent
                                    cursorShape: Qt.PointingHandCursor
                                    onClicked: tab.applyAppearance({ "accent_hue": parent.hue })
                                }
                            }
                        }
                    }

                    StyledText {
                        width: parent.width
                        text: "Custom accent" + (tab.hasCustomHue ? " · " + Math.round(tab.hueValue) + "°" : "")
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                    }

                    DButton {
                        width: parent.width
                        visible: tab.hasCustomHue
                        text: "Use preset accent color"
                        iconName: "restart_alt"
                        variant: "outlined"
                        buttonHeight: 34
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "accent_hue": null })
                    }

                    StyledText {
                        width: parent.width
                        text: "STARS AND SHAPE"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        StyledText {
                            Layout.fillWidth: true
                            text: "Stars density · " + tab.starsValue.toFixed(1)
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

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        StyledText {
                            Layout.fillWidth: true
                            text: "Animation speed · " + tab.speedValue.toFixed(1) + "×"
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

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        StyledText {
                            Layout.fillWidth: true
                            text: "Corner roundness · " + Math.round(tab.cornersValue * 100) + "%"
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

                    StyledText {
                        width: parent.width
                        text: "EFFECTS"
                        font.pixelSize: 11
                        font.weight: Font.DemiBold
                        color: Theme.surfaceVariantText
                    }

                    DButton {
                        width: parent.width
                        text: "Glow effects: " + (tab.glowOn ? "on" : "off")
                        iconName: tab.glowOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 36
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "glow": !tab.glowOn })
                    }
                    DButton {
                        width: parent.width
                        text: "Animations: " + (tab.motionOn ? "on" : "off")
                        iconName: tab.motionOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 36
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "motion": !tab.motionOn })
                    }
                    DButton {
                        width: parent.width
                        text: "Star trails: " + (tab.trailOn ? "on" : "off")
                        iconName: tab.trailOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 36
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "trail": !tab.trailOn })
                    }
                    DButton {
                        width: parent.width
                        text: "Tab animation: " + (tab.tabAnimOn ? "on" : "off")
                        iconName: tab.tabAnimOn ? "toggle_on" : "toggle_off"
                        variant: "tonal"
                        buttonHeight: 36
                        enabled: tab.online
                        onClicked: tab.applyAppearance({ "tab_animation": !tab.tabAnimOn })
                    }

                    StyledText {
                        width: parent.width
                        text: "Settings sync with neardropd, so the Android app and widget keep one shared appearance."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }
                }

                // ------------------------------------------------------
                // Updates
                // ------------------------------------------------------
                Column {
                    visible: tab.page === "updates"
                    width: parent.width
                    spacing: Theme.spacingM

                    StyledRect {
                        width: parent.width
                        height: updCol.implicitHeight + Theme.spacingM * 2
                        radius: tab.cardRadiusL
                        color: Theme.chipSurface

                        Column {
                            id: updCol
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingS

                            StyledText {
                                width: parent.width
                                text: "NearDrop " + (tab.versionText.length > 0 ? tab.versionText : "unknown")
                                font.pixelSize: Theme.fontSizeLarge
                                font.weight: Font.DemiBold
                                color: Theme.surfaceText
                            }
                            StyledText {
                                width: parent.width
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
                        }
                    }

                    DButton {
                        width: parent.width
                        text: tab.updateBusy ? (tab.updatePhase === "checking" ? "Checking…" : "Updating…") : "Check updates"
                        iconName: "refresh"
                        variant: "filled"
                        buttonHeight: 46
                        busy: tab.updateBusy
                        enabled: tab.online && !tab.updateBusy
                        onClicked: if (tab.popout) tab.popout.checkUpdate()
                    }

                    DButton {
                        visible: tab.hasUpdate
                        width: parent.width
                        text: "Update to v" + (tab.updateInfo.latest || "")
                        iconName: "system_update_alt"
                        variant: "filled"
                        buttonHeight: 44
                        enabled: tab.online && !tab.updateBusy
                        onClicked: if (tab.popout) tab.popout.updateNow()
                    }

                    DButton {
                        width: parent.width
                        text: tab.updateInfo.beta === true ? "Receive beta versions: on" : "Receive beta versions: off"
                        iconName: "science"
                        variant: tab.updateInfo.beta === true ? "tonal" : "outlined"
                        buttonHeight: 38
                        enabled: tab.online && !tab.updateBusy
                        onClicked: if (tab.popout) tab.popout.setUpdateBeta(!(tab.updateInfo.beta === true))
                    }

                    StyledText {
                        width: parent.width
                        text: "Beta versions may be unstable (pre-release or -beta tags). Off: only stable releases. NearDrop installs new versions by itself when no transfer or queue is running."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    RowLayout {
                        width: parent.width
                        spacing: Theme.spacingS

                        DButton {
                            Layout.fillWidth: true
                            text: "Reload widget"
                            iconName: "restart_alt"
                            variant: "outlined"
                            buttonHeight: 36
                            enabled: tab.online && !tab.updateBusy
                            onClicked: if (tab.popout) tab.popout.reloadPlugin()
                        }
                        DButton {
                            Layout.fillWidth: true
                            visible: tab.betaVersion || tab.updateInfo.beta === true
                            text: "Beta feedback"
                            iconName: "bug_report"
                            variant: "tonal"
                            buttonHeight: 36
                            enabled: tab.popout !== null
                            onClicked: if (tab.popout) tab.popout.sendBetaFeedback()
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

                // ------------------------------------------------------
                // Labs
                // ------------------------------------------------------
                Column {
                    visible: tab.page === "labs"
                    width: parent.width
                    spacing: Theme.spacingM

                    StyledText {
                        width: parent.width
                        text: "These features may be unstable. Experimental features are off by default."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    DButton {
                        width: parent.width
                        text: tab.experimentalOn ? "Experimental features: on" : "Experimental features: off"
                        iconName: tab.experimentalOn ? "toggle_on" : "toggle_off"
                        variant: tab.experimentalOn ? "tonal" : "filled"
                        buttonHeight: 40
                        enabled: tab.online
                        onClicked: if (tab.popout) tab.popout.setExperimental(!tab.experimentalOn)
                    }

                    Repeater {
                        model: tab.experimentalOn ? tab.experimentItems : []

                        delegate: StyledRect {
                            id: expItem
                            property var exp: modelData

                            width: subCol.width
                            height: expCol.implicitHeight + Theme.spacingM * 2
                            radius: tab.cardRadiusL
                            color: Theme.chipSurface

                            Column {
                                id: expCol
                                x: Theme.spacingM
                                y: Theme.spacingM
                                width: parent.width - Theme.spacingM * 2
                                spacing: Theme.spacingS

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
                                Repeater {
                                    model: expItem.exp.known_bugs || []

                                    delegate: StyledText {
                                        width: expCol.width
                                        text: "• " + modelData
                                        font.pixelSize: Theme.fontSizeSmall
                                        color: Theme.surfaceVariantText
                                        wrapMode: Text.WordWrap
                                    }
                                }
                                RowLayout {
                                    width: parent.width
                                    spacing: Theme.spacingS

                                    DButton {
                                        Layout.fillWidth: true
                                        text: expItem.exp.enabled === true ? "On" : "Off"
                                        iconName: expItem.exp.enabled === true ? "toggle_on" : "toggle_off"
                                        variant: "tonal"
                                        buttonHeight: 34
                                        enabled: tab.online && expItem.exp.remote_disabled !== true
                                        onClicked: if (tab.popout) tab.popout.setExperiment(expItem.exp.id, expItem.exp.enabled !== true)
                                    }
                                    DButton {
                                        Layout.fillWidth: true
                                        text: "Report a bug"
                                        iconName: "bug_report"
                                        variant: "outlined"
                                        buttonHeight: 34
                                        enabled: tab.popout !== null
                                        onClicked: if (tab.popout) tab.popout.reportExperiment(expItem.exp.id)
                                    }
                                }
                            }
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
                }

                // ------------------------------------------------------
                // About
                // ------------------------------------------------------
                Column {
                    visible: tab.page === "about"
                    width: parent.width
                    spacing: Theme.spacingM

                    Item {
                        width: parent.width
                        height: 76

                        Image {
                            anchors.centerIn: parent
                            width: 64
                            height: 64
                            source: Qt.resolvedUrl("NearDropIcon.png")
                            sourceSize.width: 128
                            sourceSize.height: 128
                            fillMode: Image.PreserveAspectFit
                            smooth: true
                            mipmap: true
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
                            + " · " + (tab.updateInfo.beta === true ? "Beta channel" : "Stable channel")
                        font.pixelSize: Theme.fontSizeMedium
                        color: Theme.surfaceVariantText
                    }

                    StyledText {
                        width: parent.width
                        horizontalAlignment: Text.AlignHCenter
                        text: "Share files, photos and text in a tap, on Wi-Fi or with NFC. No account, no cloud, no cable."
                        font.pixelSize: Theme.fontSizeSmall
                        color: Theme.surfaceVariantText
                        wrapMode: Text.WordWrap
                    }

                    StyledRect {
                        width: parent.width
                        height: aboutCol.implicitHeight + Theme.spacingM * 2
                        radius: tab.cardRadiusL
                        color: Theme.chipSurface

                        Column {
                            id: aboutCol
                            x: Theme.spacingM
                            y: Theme.spacingM
                            width: parent.width - Theme.spacingM * 2
                            spacing: Theme.spacingXS

                            StyledText {
                                width: parent.width
                                text: "Service version " + (tab.versionText.length > 0 ? tab.versionText : "unknown")
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
                                wrapMode: Text.WordWrap
                            }
                            StyledText {
                                width: parent.width
                                text: "Widget version " + (tab.pluginInfo.version ? String(tab.pluginInfo.version) : "unknown")
                                font.pixelSize: Theme.fontSizeSmall
                                color: Theme.surfaceText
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
                }

                Item {
                    width: 1
                    height: Theme.spacingXS
                }
            }
        }
    }
}
