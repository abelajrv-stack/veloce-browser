!include "MUI2.nsh"

Name "Veloce Browser 1.2.0"
OutFile "/home/antigravity/veloce-windows/dist/Veloce-Browser-v1.2-Setup.exe"
InstallDir "$LOCALAPPDATA\VeloceBrowser"
InstallDirRegKey HKCU "Software\VeloceBrowser" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
SetCompressorDictSize 32

!define MUI_ICON "/home/antigravity/veloce-windows/src/veloce.ico"
!define MUI_UNICON "/home/antigravity/veloce-windows/src/veloce.ico"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\VeloceBrowser.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Iniciar Veloce Browser ahora"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "Spanish"

Section "Veloce Browser (Gecko 153 ESR — 0% Chromium)" SecMain
  SetOutPath "$INSTDIR"
  File /r "/home/antigravity/veloce-windows/dist/Veloce-Browser-Windows-x64\*.*"
  File "/home/antigravity/veloce-windows/src/veloce.ico"

  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKCU "Software\VeloceBrowser" "InstallDir" "$INSTDIR"

  ; Register in Windows Apps & Features (Add/Remove Programs)
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\VeloceBrowser" "DisplayName" "Veloce Browser"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\VeloceBrowser" "DisplayVersion" "1.2.0"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\VeloceBrowser" "Publisher" "Veloce Open Source Browser"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\VeloceBrowser" "DisplayIcon" "$INSTDIR\veloce.ico"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\VeloceBrowser" "UninstallString" '"$INSTDIR\Uninstall.exe"'

  ; Create Desktop & Start Menu shortcuts with Veloce icon
  CreateShortcut "$DESKTOP\Veloce Browser.lnk" "$INSTDIR\VeloceBrowser.exe" "" "$INSTDIR\veloce.ico" 0
  CreateDirectory "$SMPROGRAMS\Veloce Browser"
  CreateShortcut "$SMPROGRAMS\Veloce Browser\Veloce Browser.lnk" "$INSTDIR\VeloceBrowser.exe" "" "$INSTDIR\veloce.ico" 0
  CreateShortcut "$SMPROGRAMS\Veloce Browser\Instalar Certificado Veloce.lnk" "$INSTDIR\certificado\Instalar-Certificado-Veloce.bat" "" "$INSTDIR\veloce.ico" 0
  CreateShortcut "$SMPROGRAMS\Veloce Browser\Desinstalar Veloce Browser.lnk" "$INSTDIR\Uninstall.exe" "" "$INSTDIR\veloce.ico" 0
SectionEnd

Section "Uninstall"
  Delete "$DESKTOP\Veloce Browser.lnk"
  RMDir /r "$SMPROGRAMS\Veloce Browser"
  RMDir /r "$INSTDIR\runtime"
  RMDir /r "$INSTDIR\bin"
  RMDir /r "$INSTDIR\extension"
  RMDir /r "$INSTDIR\sync"
  RMDir /r "$INSTDIR\certificado"
  Delete "$INSTDIR\VeloceBrowser.exe"
  Delete "$INSTDIR\veloce.ico"
  Delete "$INSTDIR\LEEME.txt"
  Delete "$INSTDIR\SHA256SUMS.txt"
  Delete "$INSTDIR\Uninstall.exe"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\VeloceBrowser"
  DeleteRegKey HKCU "Software\VeloceBrowser"
  DeleteRegKey HKCU "Software\Mozilla\NativeMessagingHosts\veloce_desktop"
SectionEnd
