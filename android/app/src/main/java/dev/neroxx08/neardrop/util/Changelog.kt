package dev.neroxx08.neardrop.util

import dev.neroxx08.neardrop.BuildConfig

/** Changes of one app version, shown in the "What's new" screen. */
data class ReleaseNote(
    val version: String,
    val summary: String,
    val changes: List<String>,
)

/** Bundled list of changes, newest first. */
object Changelog {
    val releases: List<ReleaseNote> = listOf(
        ReleaseNote(
            version = "1.5.0",
            summary = "NearDrop 1.5 adds a send queue with pause, resume and cancel, resumable transfers after a Wi-Fi cut, checks and protocol choice before sending, richer received-file notifications, Your data, a light theme with high contrast, and more Material 3 Expressive motion.",
            changes = listOf(
                "Send queue: Transfers shows every send with pause, resume, cancel, retry, speed and time left. One transfer runs at a time, the next waits its turn.",
                "Resume after a cut: large files now continue where they stopped instead of starting again. Both Android phones and the Linux daemon keep a partial file and the sender resumes from the right offset. Old devices still work normally.",
                "Before sending: NearDrop checks Wi-Fi, the other device, free space and file access, then shows which protocol it will use (Wi-Fi local or Wi-Fi Direct when the Experimental direct link is active). Send stays disabled while a check fails and explains why.",
                "Received-file notification: shows the file name, size and sender, with Open and Hide actions.",
                "Appearance: Colors and Appearance are now one Personalization → Appearance page. Choose System, Dark or Light, accent color, High contrast, corner roundness, and the new Use AMOLED mode switch for a true black dark theme that uses less energy on supported screens. Accent presets and the background slider are removed.",
                "About: a gear button at the top right opens update settings with the Receive beta versions switch. The animated NearDrop app icon replaces the old logo in About only.",
                "About update panel: What's new scrolls inside the panel, so Update now and Update later stay pinned at the bottom.",
                "Your data: new Settings → System → Your data page lists received files, transfer history, temporary files, devices and clipboard data with sizes, a Clear action per category and Clear all data with confirmation.",
                "Material 3 Expressive: buttons can grow with large system fonts, shared motion helpers respect Reduce motion and Lite mode, and the app now has a transfer history in Settings → Your data.",
                "Linux service, CLI and widget 1.5.0: daemon supports resumable uploads (X-NearDrop-Offset and GET /v1/resume), reports resume and free space in /v1/info, and cleans stale .part files.",
                "Stable 1.5.0 follows the 1.5.0-beta.1 beta: resume now asks the receiver for its real partial size, Android 9 works in Your data, cancel stops a pending approval request at once, retrying a multi-file send skips files already delivered, and Wi-Fi Direct is not blocked by the Wi-Fi check.",
                "Version 1.5.0 (Android versionCode 67).",
            ),
        ),
        ReleaseNote(
            version = "1.3.4",
            summary = "NearDrop 1.3.4 gives every Settings page the same clean layout, merges Permissions and Device capabilities into one Status and capabilities page, and puts main actions within thumb reach.",
            changes = listOf(
                "All Settings pages share one layout: the Back button now shows the text Back, the page title sits at the top beside it (no longer below the button), the content scrolls in between, and main action buttons stay pinned at the bottom within thumb reach.",
                "About: the Check update button is pinned at the bottom; the logo, app name, version and build stay at the top. An update still opens the Update available panel with Update now and Update later.",
                "Permissions and Device capabilities are merged into one Settings → Sharing → Status and capabilities page: permissions with live statuses, then device capabilities and the protocols NearDrop uses.",
                "Device capabilities now uses the same cards and row style as the other settings pages, and it is removed from Performance. Performance is now only the Use high refresh rate switch.",
                "Report a problem sits at the bottom of Status and capabilities and now has a new editable Phone model field, prefilled with the detected model, added to the GitHub issue or copied report.",
                "Haptics: Test vibration is pinned at the bottom of the page.",
                "Linux 1.3.4 aligns the service, CLI and widget version with Android 1.3.4 (no Linux feature changes).",
                "Version 1.3.4 (Android versionCode 65; Linux service, CLI and widget 1.3.4).",
            ),
        ),
        ReleaseNote(
            version = "1.3.3",
            summary = "NearDrop 1.3.3 reorganizes Settings into clean full pages with a back button. Personalization gets sub-menus, Performance and About get simpler, and Experimental features and Island get their own pages.",
            changes = listOf(
                "Settings sub-pages now open as full pages with a back button at top left, and the Done buttons are removed from every settings page.",
                "Settings home: Setup guide and Miscellaneous rows removed. New System → Island page (shows This phone doesn't support Island on phones that are not Xiaomi) and System → Experimental features page with a clean Labs layout: master switch, warning, per-feature switches, known bugs and Report a bug.",
                "Personalization is now a sub-menu list: Colors (accent presets, spectrum picker, background level, corner roundness), Haptics (hidden when the phone does not support haptics; moved from the old Motion row), Animations (Star rendering and Other animations) and Effects (Glow and light, Background glow, Tab transitions, Reduce motion).",
                "Performance is concise: only the Use high refresh rate switch with a May use more battery than usual note and a warning before enabling. Profiles and the 60/90/120/144 picker are removed; NearDrop still picks the best profile automatically at first start.",
                "Device capabilities moved to Performance → Device capabilities, with a Report a problem button at the bottom that opens a prefilled GitHub issue with the detected checks.",
                "About is simplified: big NearDrop logo, app name, version and build, and only the Check update button. Auto update, beta toggle, Lite switch, feedback and What's new cards are removed. When an update is available, a bottom panel shows Update available with What's new and two buttons: Update now and Update later.",
                "Linux 1.3.3 aligns the service, CLI and widget version with Android 1.3.3 (no Linux feature changes).",
                "Version 1.3.3 (Android versionCode 64; Linux service, CLI and widget 1.3.3).",
            ),
        ),
        ReleaseNote(
            version = "1.3.2-beta.1",
            summary = "Beta 1.3.2 removes the separate Updates screen, puts Check updates in About / Version, adds the first-run Device check and the first Experimental Wi-Fi Direct feature on Android.",
            changes = listOf(
                "Separate Updates screen and Updates settings row removed on Android and Linux.",
                "About and Version are one card again: animated NearDrop logo, app name, version and build, channel badge and the big Check updates button with live state, progress and Install actions.",
                "New collapsible dropdown Update and version settings under the version card: Receive beta versions, Update automatically, What's new and the release notes (collapsed by default).",
                "Settings search still finds it with about, version, updates, beta, channel, install or What's new.",
                "Bottom navigation: the moving highlight pill and the round press ripple behind the selected tab are removed; the active tab now stands out only by its accent color and size.",
                "New first-run Device check on Android: an M3 Expressive loading screen tests Wi-Fi, Wi-Fi Direct, NFC, haptics, background receiving, battery, storage and display, then shows a full summary and the protocols NearDrop will use, with Done at the bottom. Run it again from Settings → About → Device capabilities.",
                "New Labs experiment on Android: Wi-Fi Direct. Turn it on in Settings → Miscellaneous → Experimental Features, then open Wi-Fi Direct (Experimental) at the bottom of the Send tab to find nearby phones, form a direct link and send over it without a shared Wi-Fi.",
                "Beta build 1.3.2-beta.1 (Android versionCode 63, Linux service, CLI and widget 1.3.2-beta.1)."
            ),
        ),
        ReleaseNote(
            version = "1.3.1",
            summary = "NearDrop 1.3.1 merges About and version into one card and makes the app much more personalizable on Android and Linux, with more animations everywhere.",
            changes = listOf(
                "About + Version merged: one clean card with the animated NearDrop logo, app name, version and build, channel badge plus the Open updates and What's new buttons. Nothing is duplicated anymore.",
                "Android Personalization — Animations: one-tap presets (Expressive, Calm, Instant), Speed, Stars, Suction force, Glow and light, Tab transitions and Reduce motion.",
                "Android Personalization — Appearance: 10 accent presets, the full-spectrum accent picker, Background level (AMOLED to Soft), Corner roundness for cards, buttons and sheets, and Background glow.",
                "More animation: a slow drifting accent aurora behind the app, springy press scale on buttons, a breathing NearDrop logo on About and Updates, and calm fade transitions when Reduce motion is on.",
                "Linux Personalization: new accent_hue, corners, glow, motion, trail and tab_animation appearance settings with a searchable Personalization section in the widget (accent presets and hue, Stars, Speed, Corner roundness, Glow, Animations, Star trails, Tab animation).",
                "Linux animations: animated accent sheen behind the tabs, pulsing glow behind the tab bar, scale and fade tab transitions, corner-following cards, and stars that follow trail / motion / glow.",
                "Linux About & updates: the Updates screen now includes About (description, service and widget versions, credits), so About and version live together.",
                "Version 1.3.1 (Android versionCode 61, Linux service, CLI and widget 1.3.1).",
            ),
        ),
        ReleaseNote(
            version = "1.3.0",
            summary = "NearDrop 1.3.0 makes setup and sharing simpler, adds a dedicated Updates screen on Android and Linux, and fixes the bugs reported since 1.2.6. Wi-Fi Direct comes later in Experimental features.",
            changes = listOf(
                "Get started: a short first-run guide (phone name, background receiving, battery and Wi-Fi) on Android, with a Setup guide entry in Settings → Sharing.",
                "New Updates screen: big NearDrop logo, version, one big Check updates button, beta channel toggle and automatic updates. On Android: Settings → App → Updates; on Linux: Settings → Updates.",
                "Settings are grouped by category on Android (Sharing, Look and feel, System, App) with a search field that finds settings inside each category.",
                "Sending text from Android to a PC now works: NearDrop sends the text to the PC clipboard endpoint (/v1/clip) and the Linux widget shows it in a Text from phone card, with wl-copy, xclip or xsel.",
                "Sharing super easy: NearDrop is discoverable on any tab, received files have an Open button, adding files keeps the previous selection, cancelling tap-to-share keeps your files, and the send animation is shorter.",
                "Linux CLI: neardropctl nearby lists nearby phones, send --to <name|id> sends straight to a phone, and neardropctl clip shows the last text from your phone.",
                "Linux installer: systemd unit uses the real install folder, ufw firewall support and new doctor checks.",
                "Fixes: receiver truncation and archive errors, 4 GiB upload and 8 GiB archive limits, PC to phone resumable retries, 401 handling, Android 13+ notifications, Device tab block confirmation, feedback dialog overflow and Device tab refresh.",
                "The experimental clipboard accessibility service was removed from the app UI and manifest.",
                "Version 1.3.0 (versionCode 60).",
            ),
        ),
        ReleaseNote(
            version = "1.2.6",
            summary = "NearDrop 1.2.6 adds a beta update channel on Android and Linux, Experimental Features (Labs) hidden behind a switch with a crash guard and a remote kill switch, feedback that opens a prefilled GitHub issue, and a first experiment: a Device tab preview.",
            changes = listOf(
                "Beta channel: Settings → About → Receive Beta Version. Beta builds are GitHub pre-releases (tags like android-v1.2.7-beta.1) and are ignored while the option is off; with it on they update like normal releases, and a final stable release always wins.",
                "Experimental Features (Labs): Settings → Miscellaneous → Experimental Features, off by default, with the warning that these features may be unstable and cause crashes.",
                "Kill switch: after 2 startup crashes in a row all experiments turn off automatically with a notice, and a remote experiments.json list can disable an experiment for everyone.",
                "First experiment, Device tab: adds an early Device tab with your trusted and blocked devices and quick actions (Untrust, Block, Unblock).",
                "Feedback: Report a bug on each experiment and Send beta feedback in Settings → About open a prefilled GitHub issue (version, channel, device info) or copy the report to the clipboard. Nothing is sent without your confirmation.",
                "Linux 1.2.6: same beta channel, Experimental Features, Device tab preview and feedback in the service, CLI and widget.",
                "Version 1.2.6 (versionCode 59).",
            ),
        ),
        ReleaseNote(
            version = "1.2.4",
            summary = "NearDrop 1.2.4 makes the Hyper Island request smaller with the official white NearDrop mark and the short \"NearDrop request\" text, spreads the sender and size across both sides, and adds Deny on Android and Linux. Block now appears only when a device sends more than 3 requests in 5 minutes.",
            changes = listOf(
                "Collapsed Hyper Island: official white NearDrop ring and arrow (no blue badge) with the shorter text \"NearDrop request\".",
                "Expanded Hyper Island: the sender and file count sit on the left and the file size on the right, with Allow once / Always trust / Deny pills; Block replaces Deny only when the same device sent more than 3 requests in 5 minutes.",
                "Requests: new Deny button in the Receive tab, NearDrop Lite, the background notification and the Hyper Island on Android, and in the widget Receive tab on Linux. Deny rejects the request without blocking the device.",
                "Block is only offered after more than 3 requests from the same device within 5 minutes, with a \"Sent N requests in 5 minutes\" note; other requests stay Allow once / Always trust / Deny.",
                "Linux 1.2.4 (service, CLI and widget) gets the same Deny button and repeat-request Block rule.",
                "Version 1.2.4 (versionCode 58).",
            ),
        ),
        ReleaseNote(
            version = "1.2.3",
            summary = "NearDrop 1.2.3 refines the Hyper Island request on Xiaomi HyperOS 3 and adds Settings → Miscellaneous → Island: a Hyper Island switch, a Preview button and personalization (accent color, pill style, border, duration and file size).",
            changes = listOf(
                "Collapsed Hyper Island: blue NearDrop badge with a short \"Wants to send 1 file\" message.",
                "Expanded Hyper Island: \"Wants to send …\" headline with the sender and file size, plus Material 3 Expressive pill buttons (filled primary Allow once, tonal Always trust, tonal error Block) with separate light and dark colors.",
                "New Settings → Miscellaneous → Island: turn Hyper Island on or off (greyed out on phones that are not Xiaomi), preview a sample request in the island, and tune the accent color, pill style (Tonal or Solid), accent border, visible duration and file size display. The same options are in NearDrop Lite.",
                "Version 1.2.3 (versionCode 57).",
            ),
        ),
        ReleaseNote(
            version = "1.2.2",
            summary = "NearDrop 1.2.2 brings real Hyper Island support on Xiaomi phones with HyperOS 3: transfer requests, receive progress and received files show in the Super Island, with standard Android notifications as the fallback.",
            changes = listOf(
                "New Hyper Island (Xiaomi Super Island) built with the HyperIsland ToolKit for Xiaomi, Redmi and POCO phones running HyperOS 3.",
                "Incoming requests appear in the Hyper Island with Allow once, Always trust and Block buttons; receiving files show a live percent, progress bar and progress ring; received files show a short confirmation.",
                "Standard Android notifications are still posted and remain the fallback on phones without Hyper Island or on other brands.",
                "Version 1.2.2 (versionCode 56).",
            ),
        ),
        ReleaseNote(
            version = "1.2.0",
            summary = "NearDrop 1.2 replaces pairing with trusted devices: a whitelist (Always trust) and a blacklist (Block), simple requests with Allow once / Always trust / Block, and AirDrop-like sends that remember trusted devices.",
            changes = listOf(
                "Pairing codes are removed. Devices now ask with Allow once / Always trust / Block in the Receive tab, in notifications and on the PC widget.",
                "Trusted devices (whitelist): devices you trust can send files without asking. Manage them in Settings → Devices or via Trust in Add device.",
                "Blocked devices (blacklist): every incoming transfer from a blocked device is refused; unblock it at any time in Settings → Devices.",
                "Nearby devices can be added, trusted or blocked from the new Add device sheet, or by typing a PC address; no pairing code is needed.",
                "Folders sent from a PC are extracted safely into Downloads/NearDrop/<folder>/ on this phone.",
                "The old paired-device list is reset once on update (trust model changed); received files, phone name and settings are kept.",
                "Sending to a trusted PC or Android phone is direct with a saved trust token; unknown devices ask once and then send after Allow once or Always trust.",
                "Version 1.2.0 (versionCode 55).",
            ),
        ),
        ReleaseNote(
            version = "1.0.4",
            summary = "NearDrop 1.0.4 adds a draggable Material 3 Expressive tab selector: the pill follows your finger, snaps to the nearest tab and ticks with haptics. Tapping a tab still works.",
            changes = listOf(
                "New draggable pill tab selector in Material 3 Expressive style: the pill follows your finger, stretches slightly while held, then springs and snaps to the nearest tab.",
                "Haptic feedback: a tick when the drag starts and at each tab crossed, and a confirm when the tab changes.",
                "The Tap-to-share / Local tabs on Send and in the share screen use the draggable selector. Tapping a tab still selects it.",
                "The bottom bar (Send, Receive, Settings) and the NearDrop Lite bottom bar use the same draggable selector: drag across tabs or tap one.",
                "Version 1.0.4 (versionCode 54).",
            ),
        ),
        ReleaseNote(
            version = "1.0.3",
            summary = "HUGE STYLE UPDATE — NearDrop is now a full Material 3 Expressive app. Every screen, button, card, sheet, slider and navigation bar uses the official Material 3 Expressive components, shapes, color roles and spring motion.",
            changes = listOf(
                "HUGE STYLE UPDATE: NearDrop is fully Material 3 Expressive. A new expressive theme (MaterialExpressiveTheme, MotionScheme.expressive, expressive typography and the extended shape scale) drives the whole app.",
                "Navigation bar rebuilt with the official Material 3 Expressive ShortNavigationBar; mode switches use expressive ToggleButton / ButtonGroup controls with shape morphing.",
                "Buttons, cards, chips, lists, dialogs and bottom sheets now use the official Material 3 components: Button, SplitButtonLayout, ElevatedCard, FilterChip/AssistChip, ListItem, ModalBottomSheet and expressive text fields.",
                "Progress and loading use the official wavy progress indicators, LoadingIndicator and decorative MaterialShapes (Sunny, Clover and more).",
                "The old blur, lens refraction and tinted surface settings are completely removed from the app and its settings, along with the third-party backdrop and shape libraries.",
                "Unpaired Allow / Deny, the live Receive card, the background request actions, HyperIsland best-effort payload and all 1.0.2 features are kept.",
                "Version 1.0.3 (versionCode 53).",
            ),
        ),
        ReleaseNote(
            version = "1.0.2",
            summary = "NearDrop 1.0.2 brings unpaired transfers with Allow / Deny, a live receive card, background request actions and a HyperIsland-friendly notification.",
            changes = listOf(
                "Unpaired PCs can now send files to your phone: a Transfer request card appears in Receive (or as a notification with Allow / Deny while NearDrop runs in the background). Paired PCs still send without asking.",
                "New Receive card and background notification with “Receiving… 42%”, the file name, the amount received and the live speed.",
                "Sending to an unpaired PC discovered on the same Wi-Fi now shows “? · Allow on PC” while waiting for Allow on the PC, then uploads without pairing.",
                "Best-effort Xiaomi HyperIsland / focus notification payload on the transfer and status notifications, with the normal Android notification as fallback.",
                "Version 1.0.2 (versionCode 52).",
            ),
        ),
        ReleaseNote(
            version = "1.0.1",
            summary = "NearDrop 1.0.1 adds the Ready to receive signal on the PC and sending files from the PC to the phone. On the PC everything now lives in the DMS widget.",
            changes = listOf(
                "Send → Local: picking a PC immediately shows “Ready to receive…” on the PC overlay, and it fades out when you pick another device, start the send or close the app (2 s heartbeat, 6 s timeout).",
                "PC → phone: the NearDrop DMS widget Send tab finds nearby Android phones on the Wi-Fi, lets you pick files (picker or drag & drop) and sends them to this phone with a starry animation. Accepting incoming PC files needs no setup.",
                "On the PC, the separate GTK settings window is removed: Receive, Send, Devices and Settings (PC name, pair code, save folder, paired phones, appearance and in-app updates) are in the DMS widget; neardropctl stays as the CLI fallback.",
                "PC appearance can be changed from the widget: dark/light/system theme, accent colour, animation speed and star density, shared with the receive overlay.",
                "Version 1.0.1 (versionCode 51).",
                "Everything from 1.0.0 is kept: Ready to send with star suction and liquid Send, liquid Profiles tabs, refresh rate picker and Preview Send button.",
            ),
        ),
        ReleaseNote(
            version = "1.0.0",
            summary = "NearDrop 1.0.0 restarts releases on a clean base: one release for Android (android-v) and one for Linux (linux-v). In-app updates keep working with the new Android tag.",
            changes = listOf(
                "Version 1.0.0 (versionCode 50); Android and Linux releases now use separate tags (android-v and linux-v) and old releases were removed.",
                "Updates: the in-app update check now reads the android-v tag and ignores Linux releases, so Android updates install from inside the app again.",
                "Everything from 0.9.3 is kept: Ready to send with star suction and liquid Send, liquid Profiles tabs, refresh rate picker and Preview Send button.",
            ),
        ),
        ReleaseNote(
            version = "0.9.3",
            summary = "Version aligned with NearDrop PC 0.9.3, now published as its own Android release. The Android app keeps everything from 0.9.2.",
            changes = listOf(
                "Version 0.9.3 (versionCode 49); Android and PC now have separate releases.",
                "Everything from 0.9.2 is kept: Ready to send with star suction and liquid Send, liquid Profiles tabs, refresh rate picker and Preview Send button.",
            ),
        ),
        ReleaseNote(
            version = "0.9.2",
            summary = "Local send is one tap: pick files and the Send tab shows Ready to send with stars on top and a liquid Send button. Performance is simpler, with profiles in liquid tabs and a refresh rate picker for every rate the screen reports. No setup on first start, and Preview sends with a Send button.",
            changes = listOf(
                "Send → Local: after picking files, the tab shows Ready to send, stars rush into the top light, and a liquid Send button plays the file suction animation before sending to your PC.",
                "Performance: Profiles are now liquid tabs (High, Balanced, Low-end) that apply a preset in one tap.",
                "Performance: the 120 Hz switch is replaced by a picker with every refresh rate the screen reports (for example 60, 90 and 120 Hz).",
                "Removed Auto-configure again; profiles and manual changes are enough.",
                "Moved Switch to NearDrop Lite from Performance to Settings → About.",
                "Removed the first-start setup screen and Open setup: NearDrop detects the phone and applies the best profile by itself. Existing refresh rate choices are kept.",
                "Preview in Settings: no more swipe up to send. A Send button plays the suction animation on the sample photo and shows Sent.",
            ),
        ),
        ReleaseNote(
            version = "0.9.0",
            summary = "Settings is rebuilt around five clean categories, with a new Motion panel that reads the phone's vibrator capabilities.",
            changes = listOf(
                "New Settings home: five categories, Personalization, Performance, Motion, Permissions and About, with a cleaner layout and a search bar that filters them.",
                "Personalization: two liquid tabs, Animations (Speed, Stars, Suction force, Preview animation) and Appearance (Accent color, Liquid glass).",
                "Performance: auto-detection, applied profile, Auto-configure again, Profiles, the Liquid glass slider and 120 Hz all in one sheet.",
                "Motion: dedicated haptics panel with the Haptics switch, a strength slider shown only when the phone's vibrator supports amplitude control, a test vibration, and the vibrator capabilities read from the hardware (motor type, strength control, precise haptics, primitives and effects).",
                "About now gathers the version, build number, updates (check, install, size, What's new, beta and automatic updates), credits and the setup shortcut.",
                "Devices (phone name and paired PCs) sit with Permissions.",
            ),
        ),
        ReleaseNote(
            version = "0.8.8",
            summary = "Performance gets liquid tabs with Profiles and a Liquid glass slider, update checks show the download size, and the app is faster.",
            changes = listOf(
                "Performance sheet: new liquid tabs to slide between Performance and Appearance.",
                "Appearance tab: new Profiles section (High performance, Balanced, Low-end) that applies a full preset in one tap, plus a Liquid glass slider from Off to Strong that sets the blur and lens depth across the app.",
                "Updates: an available update now shows its download size, for example Update available: V0.9.0 (Download: 2.9 MB).",
                "Performance: the hardware scan and GPU probe run once and are cached, presets are saved in one write, sliders persist less often while dragging, and the update check downloads a smaller release list.",
            ),
        ),
        ReleaseNote(
            version = "0.8.7",
            summary = "NearDrop Lite is now a mode inside the same app, with no second app to install, and the refresh rate detection now finds high refresh screens.",
            changes = listOf(
                "NearDrop Lite is now a mode of the same app: Settings → Performance → Switch to NearDrop Lite (or Settings → About → Switch to NearDrop in Lite) changes the whole app at once. No download, no install and no uninstall.",
                "Your phone name, paired PCs and settings stay as they are when you switch mode.",
                "The launcher icon and name change with the mode: NearDrop Lite shows the same white icon with a lightning badge.",
                "Low-end setup still suggests Lite mode and switches in one tap.",
                "Fixed: screen refresh rate detection now reads the default display modes and the system peak refresh rate settings (including MIUI/HyperOS), so phones like the Xiaomi 13T show their real maximum instead of 60 Hz.",
                "Removed the separate NearDrop Lite app and its file transfer step.",
            ),
        ),
        ReleaseNote(
            version = "0.8.6",
            summary = "NearDrop tunes itself for your phone, warns before settings that can lag, and comes with a NearDrop Lite app for low-end phones.",
            changes = listOf(
                "Auto setup: NearDrop checks RAM, GPU, CPU cores and screen refresh rate at first start and picks a High, Balanced or Low-end profile. No settings to choose.",
                "Simplified setup screen: shows what was detected and what NearDrop applied, with Continue and Change Settings.",
                "Lag warning: NearDrop asks before you change Liquid glass, Send animation sliders or 120 Hz, and before opening settings from setup.",
                "NearDrop Lite: a separate app with every feature, without liquid glass or animations, auto-tuned for low-end phones. The setup suggests it on low-end devices.",
                "Lite icon: the same white NearDrop icon with a lightning badge.",
                "Switch between NearDrop and NearDrop Lite from Settings or Performance: downloads the other app, installs it, copies your phone name, paired PCs and preferences, opens it and offers to uninstall the old app.",
                "Settings: new Performance section with the detected hardware, the applied profile, Auto-configure again and the Lite switch.",
            ),
        ),
        ReleaseNote(
            version = "0.8.0",
            summary = "Faster liquid glass, an Apply button for the accent color, beta and automatic updates, and a fixed device list.",
            changes = listOf(
                "Accent color: pick any color, then tap Apply to apply it. The preview no longer changes the whole app while you drag.",
                "Liquid glass is lighter: smoother screens and fewer frame drops in Settings and the sheets.",
                "Updates: new Receive Beta Version option to also get beta releases (may be unstable or crash).",
                "Updates: new Update Automatically option. A new release downloads in the background and installs the next time you open NearDrop.",
                "Fixed: your own phone no longer appears in the Android device list, even on cellular data.",
            ),
        ),
        ReleaseNote(
            version = "0.7.9",
            summary = "Any accent color, applied instantly, and an app logo that always stays white.",
            changes = listOf(
                "Accent color: the glass lens now slides across the full color spectrum, so you can pick any color.",
                "The color panel is as thin as the round lens.",
                "The picked color applies instantly: no Apply button and no restart.",
                "The app logo is always white and no longer changes with the accent color.",
            ),
        ),
        ReleaseNote(
            version = "0.7.7",
            summary = "A new liquid glass accent color slider: a color panel with a round glass lens that slides over it.",
            changes = listOf(
                "Accent color: the slider is now a liquid glass panel of colors with a round lens that magnifies the color under it.",
                "Drag the lens or tap a color on the panel; the color still applies the next time you open NearDrop.",
            ),
        ),
        ReleaseNote(
            version = "0.7.6",
            summary = "NearDrop 0.7.6: a maintenance release with the same features and a new version number.",
            changes = listOf(
                "Version 0.7.6 is out.",
            ),
        ),
        ReleaseNote(
            version = "0.7.4",
            summary = "A new accent color slider with more colors, a cleaner Settings page, and an update dot instead of the toast.",
            changes = listOf(
                "Settings is reorganized into clear sections: Appearance, Send animation, Motion, Device and App.",
                "Accent color: a liquid slider plus more colors. Rose, Amber, Mint and Indigo join Ocean, Violet, Emerald and Sunset.",
                "Preview mode is removed: pick a color and tap Apply changes. The new color is used the next time you open NearDrop.",
                "Updates: the startup toasts are removed. When an update is available, the Updates row shows a red dot and Update Available.",
            ),
        ),
        ReleaseNote(
            version = "0.7.3.3",
            summary = "Dark mode only: light mode is removed, so NearDrop always stays dark.",
            changes = listOf(
                "Light mode is removed: NearDrop now always uses the dark theme.",
                "The Dark / Light / System selector is removed from Settings and Setup.",
            ),
        ),
        ReleaseNote(
            version = "0.7.3.2",
            summary = "Fixes for Tap-to-share: a Cancel button, steady photo cards and a reliable Tap-to-share / Local switch.",
            changes = listOf(
                "In-app Tap-to-share: a new Cancel button at the top left closes the screen before sending.",
                "Photo fan: fixed a small jump in the sway animation at the end of each loop, and the cards now resize smoothly when previews finish loading.",
                "Fixed the Tap-to-share / Local switch: the selected tab and the mode now always stay in sync.",
                "Star animation: fixed a small brightness jump when the star loop restarts.",
            ),
        ),
        ReleaseNote(
            version = "0.7.3.1",
            summary = "A cleaner Settings page, a fixed light mode, swipe actions on received files, and a full-screen arrival animation.",
            changes = listOf(
                "The receive animation now plays in true full screen: the status bar and the navigation bar hide while the file lands.",
                "Glass style settings are removed; the Liquid glass switch stays in Settings and in the setup screen to turn the effect off.",
                "Fixed light mode: no more black areas in Settings, on the Apply changes dock or behind the glass surfaces.",
                "Receive: swipe a received file left or right to reveal two icon buttons: Dismiss (keeps the file on the phone) and Delete from device (removes the file).",
                "Send: the main button is now called Pick Files, and the stars appear as soon as files are picked.",
                "In-app share screen: a new Add other files button lets you pick more files before sending.",
                "Settings: Motion (haptics and 120 Hz) and Send animation are now two groups inside Personalization.",
                "At app start, a small toast says Verifying for updates…, then Update Available appears when a newer release exists.",
            ),
        ),
        ReleaseNote(
            version = "0.7.3",
            summary = "A brand-new black liquid glass Settings page, a star animation when a file arrives, and a fixed receive vibration.",
            changes = listOf(
                "Settings is rebuilt from scratch: pure black background with a soft accent light, liquid glass cards, and every option on one page.",
                "Accent color and Dark / Light / System mode are previews: a glass Apply changes button appears at the bottom and saves both. Leaving Settings without Apply cancels the preview.",
                "The background AMOLED / grey slider is removed from Settings and from the setup screen.",
                "New receive animation: when a file arrives, it is ejected from the top light and its stars, both inside the app and over other apps while NearDrop is in the background.",
                "New Receive animation permission in Settings > Permissions: allow Display over other apps to see the animation in the background.",
                "Fixed: the receive vibration played again each time you came back to the Receive tab. It now plays once per new file.",
                "Tap-to-share from another app: the device name text is hidden during the send, so only the photo flying into the stars shows.",
            ),
        ),
        ReleaseNote(
            version = "0.7.1",
            summary = "A redesigned share screen and settings page, with a liquid search bar, more personalization options and a haptic strength setting.",
            changes = listOf(
                "In-app send: the Share button opens a black screen with the star animation. In Tap-to-share, a small hint at the bottom says Simply bring the 2 devices close together.",
                "Sharing from other apps: the screen dims over the app instead of turning black, Ready to send sits at the bottom, and a liquid tab bar switches between Tap-to-share and Local.",
                "In Local mode, a liquid Choose device button fades in above the tab bar and scans Wi-Fi for NearDrop phones and paired PCs.",
                "Settings has a new layout with grouped, compact rows and a liquid search bar to find any setting fast.",
                "Personalization now groups accent color, light or dark mode, background, liquid glass, glass style, send animation and haptic strength in one place.",
                "New Haptic strength slider: make vibrations light or strong, on the Settings page and in the Personalization sheet.",
                "Fixes: no more duplicate empty message in Choose device, better settings search results, and the right device name shows during a Local send.",
            ),
        ),
        ReleaseNote(
            version = "0.5.10",
            summary = "A cleaner Local send screen with photo previews, a Choose device menu, and smoother send animations.",
            changes = listOf(
                "Local mode: stars rise into the top light on the Send tab to show your files are leaving.",
                "Picked files now show centred thumbnails: up to 3 photos, and a +N tile when there are more (4 files show 3 photos and a +1 tile).",
                "New Choose device button at the bottom of the Local Send tab: it opens a sheet listing your paired PCs and the NearDrop phones found on this Wi-Fi. Pick a device and the send starts right away.",
                "Tap-to-share: the animation when you tap Share is smoother, with a soft light pulse, a progress bar and a clean fade for Sharing N files.",
                "The Tap-to-share tab uses the official NFC Forum N-Mark logo.",
                "Haptics are back on buttons, tabs and selections through the Android haptic feedback, with a stronger confirm vibration on every tab and mode change.",
                "The Send and Receive headers are centred, and the Receive tab keeps only the light, stars and Waiting to receive message.",
            ),
        ),
        ReleaseNote(
            version = "0.5.9",
            summary = "A cleaner, centred Send screen, a real NFC logo and reliable tab vibrations.",
            changes = listOf(
                "The Send screen now matches Receive: the title and subtitle are centred, the Pick one or multiple files button is centred, and the small hint under it is gone.",
                "The Tap-to-share button shows a proper NFC “N” logo.",
                "The picked files area is the same for one file or several files: the pick button, the selected files glass card and the Share button stay in the same place.",
                "The Receive tab no longer shows the Tap phones to receive and Listening on Wi-Fi blocks; the centred header and Waiting to receive message sit directly on the star animation.",
                "Haptics now run through the phone vibrator, so every tab and mode change gives a light vibration.",
            ),
        ),
        ReleaseNote(
            version = "0.5.8",
            summary = "A simpler Send screen, stars that flow the other way, and files that shoot out when you share.",
            changes = listOf(
                "New Send screen: one big “Pick one or multiple files” button, the selected files in a glass card, and a Share button that appears as soon as files are picked.",
                "New liquid tabs at the bottom of Send to pick how to share: Tap-to-share (hold two phones together with NFC) or Local (send to a paired PC or another NearDrop phone on the same Wi-Fi).",
                "When you tap Share, the stars burst out of the top light and stream down the screen, as if your files are leaving the phone.",
                "The Receive screen keeps the same top light and stars, but the stars now leave the light and fall toward the bottom of the screen, as if they are coming into the phone.",
            ),
        ),
        ReleaseNote(
            version = "0.5.7",
            summary = "Pick your device in the send flow, liquid pairing and settings, an update toast, a permissions page with background mode, and much more motion.",
            changes = listOf(
                "Nearby AirDrop is removed for now: the Send tab is simpler again and the app no longer asks for Bluetooth or Nearby devices permissions.",
                "New send flow: after you pick files, a liquid dock lets you choose where they go. Liquid tabs switch between PC and Android, the list below shows the devices, and the Cancel button sits right beside the tabs.",
                "You can now select the exact device to send to. The Send button shows its name and turns into a real send when you tap it.",
                "Android phones show up in the Android tab when NearDrop is open on their Receive tab or when their Background mode is on, and both phones are on the same Wi-Fi. The Receive tab now says when your phone is visible to other NearDrop phones.",
                "Pairing a PC has a new liquid look: a pulsing radar while scanning, glass PC cards, a fold-out manual address field and six code boxes that pop as you type, with a shake on a wrong code.",
                "Settings, Devices and Setup are rebuilt with liquid glass tiles, soft colour light drifting behind every screen, breathing icons and a sliding Apply button.",
                "More animation everywhere: tabs slide and fade, sheets reveal their content, send phases cross-fade, the success badge bursts with tiny stars, and the Send flow slides up when it opens.",
                "Fixed the share preview: with many files selected, the fanned stack now shrinks and stays inside the screen edges.",
                "New: when you open NearDrop and a newer release is on GitHub, a small glass toast slides in at the top with a bouncy download badge and the new version. Tap it to open Updates; it hides by itself after a few seconds.",
                "New Permissions tile in Settings: see the live status of background mode, notifications, battery optimization, NFC, install updates, clipboard sync, Wi-Fi and vibration, with one tap to the right Android screen. Statuses refresh when you come back.",
                "New Background mode: turn it on in Settings → Permissions and NearDrop stays ready while the app is in the background, so nearby phones on the same Wi-Fi still see this phone and can send files to it. A small ongoing notification shows the state, and a second notification tells you when a file arrives; tap it to open the Receive tab.",
                "The Permissions page has a new Background section: Background mode (on/off), Notifications (asks for the Android 13+ permission) and Battery optimization (one tap to set NearDrop to Unrestricted).",
                "Dark mode now has a flat black background: the coloured glow behind the screens is gone, so text and glass sit on pure black.",
            ),
        ),
        ReleaseNote(
            version = "0.5.1",
            summary = "See nearby AirDrop devices from the Send tab.",
            changes = listOf(
                "New Nearby AirDrop section on the Send tab: NearDrop scans Bluetooth Low Energy advertisements and lists the Apple devices around, with their AirDrop state, roughly how close they are and what they are doing.",
                "An Apple device shows AirDrop on when its Nearby Info advert says it is receiving AirDrop, or when it sends an AirDrop advert (share sheet open). Otherwise it shows AirDrop off.",
                "On iPhone, set AirDrop to Everyone for 10 minutes to be found, then keep the iPhone close with Bluetooth on.",
                "AirDrop detection is read-only for now: NearDrop shows nearby AirDrop devices but cannot send files to AirDrop yet. Android-to-Android sending, NFC tap and PC sending are unchanged.",
                "The scan only runs while the Send tab is open in the foreground and asks for the Nearby devices permission the first time.",
            ),
        ),
        ReleaseNote(
            version = "0.5.0",
            summary = "Send photos phone to phone with an NFC tap, a fanned photo stack and animated Settings.",
            changes = listOf(
                "New NFC tap between Android phones: open NearDrop on the receiving phone (Receive tab), open Share on the sending phone and hold the two phones together. The sending phone reads the receiver over NFC, then the photos fly over Wi-Fi by themselves.",
                "New tap animation on the sending phone: a glowing NFC burst and a top-light flash while the phones touch, then the photos are pulled into the light without swiping.",
                "The receiving phone saves photos in Pictures/NearDrop, videos in Movies/NearDrop and other files in Download/NearDrop, and shows each arrival with a slide-in card and a preview.",
                "Several photos now appear as a fanned stack of up to 6 cards that turns gently. When there are more than 6, a +X badge shows how many are hidden.",
                "During a send, the cards are pulled into the top light one by one, turning as they go.",
                "Settings tiles animate in one after another, and every option sheet slides and scales in instead of popping up. Back and Done slide it away.",
                "Fixed the Stars slider in Send animation: the value changed but the thumb stayed in the middle. All three sliders now follow your finger.",
                "Both phones must be on the same Wi-Fi network for the phone-to-phone transfer; NFC only shares the address and the session key.",
            ),
        ),
        ReleaseNote(
            version = "0.4.5",
            summary = "Top light with stars, a customizable send animation and a grid Settings screen.",
            changes = listOf(
                "New swipe-to-send animation: a soft light glows from the top edge over the top quarter of the screen, and small stars across the whole width get pulled up into it. The photo is pulled up into the light the same way when you send.",
                "The Receive tab uses the same top light and stars.",
                "New Send animation settings: Speed, Stars (from 12 to 140) and Suction force, with a Preview button that opens a sample photo to try them.",
                "Settings is now a grid of square tiles: Appearance, Send animation, Devices, Experience, Updates and About. Tap a tile to open its options.",
                "Appearance gathers accent color, light or dark mode, background and liquid glass. Updates gathers update checks and What's new. About holds the version, credits and the setup shortcut.",
                "Soft haptic pulses while you drag and the clean bump when the send starts are still there.",
            ),
        ),
        ReleaseNote(
            version = "0.4.2",
            summary = "Swipe-to-send animation, three tabs and a cleaner Settings screen.",
            changes = listOf(
                "New swipe-to-send animation: a wave of light grows from the top of the screen as you drag, bends the content like a liquid lens, and sweeps down with a bright shockwave when you release.",
                "The screen trembles slightly while the swipe is armed, and soft haptic pulses build up with your swipe before one clean bump when the send starts.",
                "The full light-and-lens ripple needs Android 13 or newer. Older phones get a light-only version of the wave, with the same haptics.",
                "The bottom bar now has three tabs: Send, Receive and Settings.",
                "Clipboard is hidden for now. Device management moved into Settings with a Manage devices button: this phone's name, paired PCs, renaming and pairing are all still there.",
                "Settings is grouped into clear sections: Devices, Experience, Appearance, Updates, Setup and About.",
                "Dark / Light / System mode is now picked with a liquid glass tab selector instead of a slider, in Settings and in Setup.",
            ),
        ),
        ReleaseNote(
            version = "0.4.0",
            summary = "SimpleDrop is now NearDrop.",
            changes = listOf(
                "The app is renamed NearDrop, with a new package name (dev.neroxx08.neardrop).",
                "SimpleDrop cannot update in place: uninstall it, install NearDrop, then pair your PC again.",
                "The PC side is renamed too: neardropd, neardropctl and ~/.config/neardrop. Files now go to ~/Pictures/NearDrop.",
                "Android and PC must both run 0.4.0 or newer to talk to each other (new discovery message and HTTP headers).",
            ),
        ),
        ReleaseNote(
            version = "0.3.3-rev5",
            summary = "Update download bar and a smoother app.",
            changes = listOf(
                "New download bar in Settings: see the update download progress and its percentage while the APK downloads.",
                "The download now checks the file size and stops with a clear message if the file is incomplete.",
                "Smoother animations: the halo and the sending dots no longer recompose the screen every frame.",
                "Lighter Settings screen: the Updates section updates on its own while downloading.",
                "File sends report progress less often, so big files keep the screen smooth.",
                "The update download uses a bigger buffer and cleans up a failed download.",
            ),
        ),
        ReleaseNote(
            version = "0.3.3-rev4",
            summary = "Emergency fix: the app stays on your home screen after an update.",
            changes = listOf(
                "Fixed the app disappearing from the home screen after an update from 0.3.3-rev1 or 0.3.3-rev2.",
                "The launcher icon now uses new internal names, so Android never keeps an old disabled state after an update.",
                "The icon switch now always enables the new icon before hiding the old one, and it waits until the app is in the background.",
                "If the app is missing from your home screen right now, install this version from the GitHub release page. Your data is kept.",
            ),
        ),
        ReleaseNote(
            version = "0.3.3-rev3",
            summary = "More physics on the glass, and a tint menu.",
            changes = listOf(
                "Sliders now stretch the cursor toward your finger while you drag, then wobble back into place like jelly.",
                "New Liquid glass settings menu, just below the Liquid glass switch: pick the tint (Smoke, Accent, Blue, Violet, Rose, Mint or Amber).",
                "You can also set the tint strength, from Clear to Strong. The default depth is in the middle.",
                "The tint applies everywhere: cards, buttons, fields and sheets.",
            ),
        ),
        ReleaseNote(
            version = "0.3.3-rev2",
            summary = "Accent colors cleaned up.",
            changes = listOf(
                "Removed AMOLED from Accent color. The accent colors are now Ocean, Violet, Emerald and Sunset.",
                "AMOLED stays available in the Background slider, in dark mode.",
                "Ocean is now the default accent color, and its icon is the default launcher icon.",
                "If you used the old AMOLED accent, the app now uses Ocean.",
            ),
        ),
        ReleaseNote(
            version = "0.3.3-rev1",
            summary = "What's new, revisions and update flow.",
            changes = listOf(
                "New: after an update, the app shows this What's new screen with the real changes of the new version.",
                "New: versions now use revisions, like V0.3.3-rev1. Small updates bump the revision (rev1, rev2…).",
                "New: a What's new button sits next to Check for updates in Settings, so you can read it again anytime.",
                "Update check now compares revisions too, and shows Update available: V0.X.X-revX.",
                "The What's new screen ends with a liquid glass OK button.",
            ),
        ),
        ReleaseNote(
            version = "0.3.2",
            summary = "New logo and dark background slider.",
            changes = listOf(
                "New simple logo: a halo ring with an up arrow, in the real accent color of the theme.",
                "The launcher icon follows the applied theme: AMOLED, Ocean, Violet, Emerald or Sunset.",
                "New Background slider, dark mode only: AMOLED pure black on the left, soft dark grey on the right.",
                "Fix: the app stays open when you apply a new accent color.",
            ),
        ),
        ReleaseNote(
            version = "0.3.1",
            summary = "Simpler and cleaner screens.",
            changes = listOf(
                "New halo with a suction motion: particles and rings spiral into a bright core.",
                "Send: no logo, no frames and no preview card. Destination device button at the bottom.",
                "Receive: simpler halo, no frame and no arrow.",
                "Clipboard: shows Under construction for now.",
                "Devices: simple list of paired PCs and one Pair device button at the bottom.",
                "Settings: all card frames removed.",
            ),
        ),
        ReleaseNote(
            version = "0.3.0",
            summary = "First-run setup.",
            changes = listOf(
                "New Setup screen at first launch: device name, accent color, mode and options.",
                "Setup can be opened again from Settings at any time.",
            ),
        ),
        ReleaseNote(
            version = "0.2.9",
            summary = "Receive tab.",
            changes = listOf(
                "New Receive tab with an animated halo and Waiting to receive.",
                "Five tabs: Send, Receive, Clipboard, Devices and Settings.",
            ),
        ),
    )

    fun forVersion(version: String): ReleaseNote? =
        releases.firstOrNull { it.version.equals(version.trim(), ignoreCase = true) }

    /** Notes for the installed version, or null when this version has none. */
    fun current(): ReleaseNote? = forVersion(BuildConfig.VERSION_NAME)
}
