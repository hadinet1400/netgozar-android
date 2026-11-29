!include "LogicLib.nsh"

!macro customInit
  UserInfo::GetAccountType
  Pop $0
  ${If} $0 != "admin"
    MessageBox MB_OK|MB_ICONSTOP "NetGozar requires Administrator rights to manage DNS, firewall, Kill Switch and system proxy.$\r$\n$\r$\nClose this dialog, then right-click the installer and choose Run as administrator."
    Quit
  ${EndIf}
!macroend

!macro customInstall
  DetailPrint "NetGozar: writing registry keys..."
  WriteRegStr HKLM "Software\NetGozar" "InstallDir" "$INSTDIR"
  WriteRegStr HKLM "Software\NetGozar" "Version" "${VERSION}"
  WriteRegStr HKLM "Software\NetGozar" "Publisher" "NetGozar"
!macroend

!macro customUnInstall
  DetailPrint "NetGozar: removing registry keys..."
  DeleteRegKey HKLM "Software\NetGozar"
!macroend