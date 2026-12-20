pragma Singleton
import QtQuick

// Shared between every NearDrop widget instance (bar, dock, multi-monitor).
// Only the first instance owns the Hyper Island overlay window.
QtObject {
    property bool islandClaimed: false
    property string islandOwner: ""
}
