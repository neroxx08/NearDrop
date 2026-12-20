import QtQuick
import QtQuick.Layouts
import qs.Common
import qs.DCommon.Widgets

// Experimental Device tab preview: only shown while the "device_tab" experiment is on.
// Lists trusted and blocked devices with quick actions. Battery level, notifications
// and more device types arrive in a later version.
Item {
    id: tab
    property var popout: null

    readonly property bool active: popout ? popout.activeTab === "device" : false
    readonly property var trustList: popout ? popout.trustList : []
    readonly property var blockedList: popout ? popout.blockedList : []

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
            spacing: Theme.spacingL

        StyledText {
            width: parent.width
            text: "Device"
            font.pixelSize: Theme.fontSizeXL
            font.weight: Font.DemiBold
            color: Theme.surfaceText
        }

        StyledText {
            width: parent.width
            text: "Early preview of the Device tab. Battery level, notifications and more devices arrive in a later version."
            font.pixelSize: Theme.fontSizeSmall
            color: Theme.surfaceVariantText
            wrapMode: Text.WordWrap
        }

        DCard {
            width: parent.width
            pad: Theme.spacingM
            height: expBanner.implicitHeight + pad * 2

            StyledText {
                id: expBanner
                width: parent.width
                text: "Experimental preview — things here may change or break."
                font.pixelSize: Theme.fontSizeSmall
                color: Theme.surfaceVariantText
                wrapMode: Text.WordWrap
            }
        }

        // Trusted devices (whitelist)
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
                        visible: tab.trustList.length > 0
                        text: String(tab.trustList.length)
                        color: Theme.secondaryContainer
                        textColor: Theme.onSecondaryContainer
                    }
                }

                StyledText {
                    visible: tab.trustList.length === 0
                    width: parent.width
                    text: "No trusted device yet. Always trust a request or trust a nearby phone to let it send without asking."
                    font.pixelSize: Theme.fontSizeSmall
                    color: Theme.surfaceVariantText
                    wrapMode: Text.WordWrap
                }

                Repeater {
                    model: tab.trustList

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
                                    name: tab.popout.kindIcon(trustedRow.dev.kind)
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
                                    text: tab.popout.trustDetail(trustedRow.dev)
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
                                onClicked: tab.popout.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "untrust")
                            }
                            DButton {
                                text: "Block"
                                variant: "outlined"
                                danger: true
                                buttonHeight: 32
                                onClicked: tab.popout.trustDevice(trustedRow.dev.id, trustedRow.dev.name || "", trustedRow.dev.kind || "android", "block")
                            }
                        }
                    }
                }
            }
        }

        // Blocked devices (blacklist)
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
                        visible: tab.blockedList.length > 0
                        text: String(tab.blockedList.length)
                        color: Theme.errorContainer
                        textColor: Theme.onErrorContainer
                    }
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
                                    name: tab.popout.kindIcon(blockedRow.dev.kind)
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
                                    text: tab.popout.kindLabel(blockedRow.dev.kind)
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
                                onClicked: tab.popout.trustDevice(blockedRow.dev.id, blockedRow.dev.name || "", blockedRow.dev.kind || "android", "unblock")
                            }
                        }
                    }
                }
            }
        }
    }
}
}
