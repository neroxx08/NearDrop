; NearDrop for Windows - NSIS installer
;
; Built on Linux with makensis (see build-installer.sh). Compile-time defines:
;   PAYLOAD_DIR  folder holding python/, app/, redist/ (default: payload)
;   OUT_FILE     Setup.exe to write (default: build\NearDrop-Windows-2.0.0-beta.1-Setup.exe)
;
; Silent install:  Setup.exe /S            (installs NearDrop + NekoDrop component)
;                  Setup.exe /S /SKIPNEKO  (installs NearDrop only)

Unicode true

!include "MUI2.nsh"
!include "LogicLib.nsh"
!include "FileFunc.nsh"
!include "x64.nsh"
!include "StrFunc.nsh"
${StrStr}

!define APP_NAME "NearDrop"
!define APP_VERSION "2.0.0-beta.1"
!define APP_PUBLISHER "neroxx08"
!define APP_URL "https://github.com/neroxx08/NearDrop"
!define NEKO_VERSION "3.7.4"
!define NEKO_URL "https://github.com/zheznanohana/nekodrop/releases/latest"
!define UNINST_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\NearDrop"

!ifndef PAYLOAD_DIR
  !define PAYLOAD_DIR "payload"
!endif
!ifndef OUT_FILE
  !define OUT_FILE "build\NearDrop-Windows-${APP_VERSION}-Setup.exe"
!endif

Name "${APP_NAME} ${APP_VERSION}"
OutFile "${OUT_FILE}"
InstallDir "$PROGRAMFILES64\${APP_NAME}"
InstallDirRegKey HKLM "Software\${APP_NAME}" "InstallDir"
RequestExecutionLevel admin
BrandingText "${APP_NAME} ${APP_VERSION}"
ShowInstDetails show
ShowUninstDetails show

VIProductVersion "2.0.0.1"
VIAddVersionKey /LANG=1033 "ProductName" "NearDrop"
VIAddVersionKey /LANG=1033 "ProductVersion" "2.0.0-beta.1"
VIAddVersionKey /LANG=1033 "FileVersion" "2.0.0.1"
VIAddVersionKey /LANG=1033 "FileDescription" "NearDrop Setup"
VIAddVersionKey /LANG=1033 "CompanyName" "neroxx08"
VIAddVersionKey /LANG=1033 "LegalCopyright" "GPL-3.0"

; --- Interface ---------------------------------------------------------------

!define MUI_ABORTWARNING
; MUI2 joins MUI_FINISHPAGE_RUN and its parameters without quoting the
; parameters, so a path with spaces (Program Files) breaks. Use a function.
!define MUI_FINISHPAGE_RUN
!define MUI_FINISHPAGE_RUN_TEXT "Start NearDrop now"
!define MUI_FINISHPAGE_RUN_FUNCTION StartNearDrop
!define MUI_FINISHPAGE_LINK "NearDrop on GitHub"
!define MUI_FINISHPAGE_LINK_LOCATION "${APP_URL}"
!define MUI_LICENSEPAGE_TEXT_TOP "NearDrop is free software under the GNU General Public License v3.0. Third-party notices are installed with the app."

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "${PAYLOAD_DIR}/app/LICENSE-GPL-3.0.txt"
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "English"

; --- Helpers -----------------------------------------------------------------

!macro StopNearDrop
  ; Stop the tray app + service running from this install dir (pythonw.exe holds
  ; python312.dll, so files cannot be replaced while it runs).
  InitPluginsDir
  FileOpen $0 "$PLUGINSDIR\stop.ps1" w
  ; Only python/pythonw from this install folder: the Setup or uninstaller itself must not match.
  FileWrite $0 "Get-CimInstance Win32_Process -Filter 'Name=''pythonw.exe'' OR Name=''python.exe''' | Where-Object { $$_.ExecutablePath -like '*$INSTDIR*' -or $$_.CommandLine -like '*$INSTDIR*' } | ForEach-Object { Stop-Process -Id $$_.ProcessId -Force -ErrorAction SilentlyContinue }$\r$\n"
  FileClose $0
  nsExec::ExecToLog 'powershell -NoProfile -ExecutionPolicy Bypass -File "$PLUGINSDIR\stop.ps1"'
  Sleep 800
  Delete "$PLUGINSDIR\stop.ps1"
!macroend

Function StartNearDrop
  Exec '"$INSTDIR\python\pythonw.exe" "$INSTDIR\app\neardrop_win.py"'
FunctionEnd

; --- Sections ----------------------------------------------------------------

Section "NearDrop (required)" SecMain
  SectionIn RO
  SetOutPath "$INSTDIR"

  !insertmacro StopNearDrop

  SetOutPath "$INSTDIR\python"
  File /r "${PAYLOAD_DIR}/python/*"

  SetOutPath "$INSTDIR\app"
  File /r "${PAYLOAD_DIR}/app/*"

  SetOutPath "$INSTDIR\redist"
  File "${PAYLOAD_DIR}/redist/nekodrop-LICENSE.txt"
  File "${PAYLOAD_DIR}/redist/README.txt"

  ; Start menu and desktop shortcuts (pythonw.exe: no console window).
  CreateDirectory "$SMPROGRAMS\NearDrop"
  CreateShortcut "$SMPROGRAMS\NearDrop\NearDrop.lnk" "$INSTDIR\python\pythonw.exe" \
    '"$INSTDIR\app\neardrop_win.py"' "$INSTDIR\app\icon.ico" 0 SW_SHOWNORMAL "" "NearDrop"
  CreateShortcut "$DESKTOP\NearDrop.lnk" "$INSTDIR\python\pythonw.exe" \
    '"$INSTDIR\app\neardrop_win.py"' "$INSTDIR\app\icon.ico" 0 SW_SHOWNORMAL "" "NearDrop"

  ; Start with Windows (for every user of this PC).
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Run" "NearDrop" \
    '"$INSTDIR\python\pythonw.exe" "$INSTDIR\app\neardrop_win.py"'

  ; Windows Firewall: let the tray app receive from phones on the local network
  ; (NearDrop TCP/UDP 8787, AirDrop TCP 8771 on the AWDL adapter).
  nsExec::ExecToLog 'netsh advfirewall firewall delete rule name="NearDrop"'
  nsExec::ExecToLog 'netsh advfirewall firewall add rule name="NearDrop" dir=in action=allow program="$INSTDIR\python\pythonw.exe" enable=yes profile=any'

  WriteUninstaller "$INSTDIR\uninstall.exe"
  CreateShortcut "$SMPROGRAMS\NearDrop\Uninstall NearDrop.lnk" "$INSTDIR\uninstall.exe"

  WriteRegStr HKLM "Software\${APP_NAME}" "InstallDir" "$INSTDIR"
  WriteRegStr HKLM "${UNINST_KEY}" "DisplayName" "${APP_NAME} ${APP_VERSION}"
  WriteRegStr HKLM "${UNINST_KEY}" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKLM "${UNINST_KEY}" "Publisher" "${APP_PUBLISHER}"
  WriteRegStr HKLM "${UNINST_KEY}" "URLInfoAbout" "${APP_URL}"
  WriteRegStr HKLM "${UNINST_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKLM "${UNINST_KEY}" "DisplayIcon" "$INSTDIR\app\icon.ico"
  WriteRegStr HKLM "${UNINST_KEY}" "UninstallString" '"$INSTDIR\uninstall.exe"'
  WriteRegStr HKLM "${UNINST_KEY}" "QuietUninstallString" '"$INSTDIR\uninstall.exe" /S'
  WriteRegDWORD HKLM "${UNINST_KEY}" "NoModify" 1
  WriteRegDWORD HKLM "${UNINST_KEY}" "NoRepair" 1
SectionEnd

Section "AirDrop radio (NekoDrop ${NEKO_VERSION})" SecNeko
  DetailPrint "Installing NekoDrop ${NEKO_VERSION} (AirDrop radio, separate GPL-2.0 program)..."
  InitPluginsDir
  File /oname=$PLUGINSDIR\nekodrop-setup.exe "${PAYLOAD_DIR}/redist/nekodrop-${NEKO_VERSION}-setup.exe"
  ExecWait '"$PLUGINSDIR\nekodrop-setup.exe" /VERYSILENT /SUPPRESSMSGBOXES /NORESTART' $0
  ${If} $0 != 0
    DetailPrint "NekoDrop Setup exited with code $0. AirDrop will need NekoDrop: ${NEKO_URL}"
  ${Else}
    DetailPrint "NekoDrop ${NEKO_VERSION} installed."
    DetailPrint "AirDrop: open NekoDrop once, choose On demand (or Concurrent) as AirDrop mode, and turn its own Allow receiving off."
  ${EndIf}
  Delete "$PLUGINSDIR\nekodrop-setup.exe"
SectionEnd

!insertmacro MUI_FUNCTION_DESCRIPTION_BEGIN
  !insertmacro MUI_DESCRIPTION_TEXT ${SecMain} "NearDrop tray app, background service, AirDrop protocol, Start menu shortcut and firewall rule. Works with the NearDrop Android app and (with NekoDrop) with iPhone, iPad and Mac."
  !insertmacro MUI_DESCRIPTION_TEXT ${SecNeko} "Installs NekoDrop ${NEKO_VERSION}, the separate GPL-2.0 program whose radio gives Windows PCs AirDrop (AWDL) on supported Wi-Fi cards. Not needed for phone <-> PC transfers with the NearDrop Android app. Skipped with /SKIPNEKO."
!insertmacro MUI_FUNCTION_DESCRIPTION_END

; .onInit is below the sections so ${SecNeko} (a compile-time section index) is known.
Function .onInit
  ${IfNot} ${RunningX64}
    MessageBox MB_OK|MB_ICONSTOP "NearDrop needs 64-bit Windows (Windows 10 or 11)."
    Abort
  ${EndIf}
  SetRegView 64

  ; /SKIPNEKO leaves the bundled NekoDrop radio installer out (silent installs too).
  ${GetParameters} $R0
  ${StrStr} $R1 $R0 "/SKIPNEKO"
  StrCmp $R1 "" skipneko_done
    SectionSetFlags ${SecNeko} 0
  skipneko_done:
FunctionEnd

; --- Uninstaller -------------------------------------------------------------

Section "Uninstall"
  SetRegView 64

  !insertmacro StopNearDrop

  DeleteRegValue HKLM "Software\Microsoft\Windows\CurrentVersion\Run" "NearDrop"
  DeleteRegKey HKLM "${UNINST_KEY}"
  DeleteRegKey HKLM "Software\${APP_NAME}"
  nsExec::ExecToLog 'netsh advfirewall firewall delete rule name="NearDrop"'

  Delete "$DESKTOP\NearDrop.lnk"
  Delete "$SMPROGRAMS\NearDrop\NearDrop.lnk"
  Delete "$SMPROGRAMS\NearDrop\Uninstall NearDrop.lnk"
  RMDir "$SMPROGRAMS\NearDrop"

  ; User data stays: %APPDATA%\NearDrop (settings) and the save folder.
  ; NekoDrop stays installed; remove it from Windows Settings > Apps if wanted.
  RMDir /r "$INSTDIR\python"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\redist"
  Delete "$INSTDIR\uninstall.exe"
  RMDir "$INSTDIR"
SectionEnd
