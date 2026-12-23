#define MyAppName "Control PC"
#define MyAppVersion "0.1.0"
#define MyAppId "ControlPc-43e21578c21a46669688ed69829f5924"

[Setup]
AppId={#MyAppId}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppName}
DefaultDirName={autopf}\{#MyAppName}
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
DisableDirPage=no
PrivilegesRequired=admin
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.22000
AppMutex=ControlPc.DesktopAgent
CloseApplications=yes
CloseApplicationsFilter=*.exe
RestartApplications=no
OutputDir=..\artifacts\installer
OutputBaseFilename=ControlPc-Setup-{#MyAppVersion}
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
UninstallDisplayName={#MyAppName}
UninstallDisplayIcon={app}\Agent\ControlPc.DesktopAgent.exe
SetupLogging=yes
SetupIconFile=..\src\pc\DesktopAgent\Assets\ControlPc.ico
UninstallLogging=yes
VersionInfoVersion=0.1.0.0
VersionInfoProductName={#MyAppName}
VersionInfoDescription=Instalador de {#MyAppName}

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Files]
Source: "scripts\ControlPc.InstallActions.ps1"; DestDir: "{tmp}"; Flags: dontcopy
Source: "scripts\ControlPc.InstallActions.ps1"; DestDir: "{app}\Installer"; Flags: ignoreversion
Source: "..\artifacts\publish\Agent\*"; DestDir: "{app}\Agent"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "..\artifacts\publish\SensorService\*"; DestDir: "{app}\SensorService"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "..\artifacts\publish\CleanupHelper\*"; DestDir: "{app}\CleanupHelper"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\Agent\ControlPc.DesktopAgent.exe"; WorkingDir: "{app}\Agent"
Name: "{group}\Desinstalar {#MyAppName}"; Filename: "{uninstallexe}"

[InstallDelete]
; El inicio con Windows ahora se controla desde la app y se guarda en HKCU\Run.
Type: files; Name: "{commonstartup}\{#MyAppName}.lnk"

[Code]
function InitializeSetup(): Boolean;
var
  PawnIOPath: String;
begin
  Result := True;
  if not RegQueryStringValue(HKLM64, 'SYSTEM\CurrentControlSet\Services\PawnIO', 'ImagePath', PawnIOPath) then
  begin
    if SuppressibleMsgBox(
      'No se ha detectado PawnIO. El servicio de sensores funcionará con cobertura reducida.' + #13#10 +
      'Instala PawnIO 2.2.0.0 si quieres la cobertura completa.' + #13#10#13#10 +
      '¿Quieres continuar con la instalación?',
      mbConfirmation, MB_YESNO, IDYES) = IDNO then
      Result := False;
  end;
end;

function RunActionScript(
  const ActionName, ScriptFile, InstallDir: String;
  var ErrorText: String): Boolean;
var
  PowerShellPath, Parameters: String;
  ResultCode: Integer;
  Executed: Boolean;
  Output: TExecOutput;
  StdOutLines, StdErrLines: TArrayOfString;
  I, LineCount, FirstLine: Integer;
begin
  ErrorText := '';
  PowerShellPath := ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe');
  Parameters := '-NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "' + ScriptFile +
    '" -Action ' + ActionName + ' -InstallDir "' + InstallDir + '"';
  Executed := False;

  try
    Executed := ExecAndCaptureOutput(PowerShellPath, Parameters, '', SW_SHOWNORMAL,
      ewWaitUntilTerminated, ResultCode, Output);
  except
    Log('No se pudo ejecutar el script de acciones: ' + GetExceptionMessage);
    Result := False;
    Exit;
  end;

  StdOutLines := Output.StdOut;
  StdErrLines := Output.StdErr;
  for I := 0 to GetArrayLength(StdOutLines) - 1 do
    Log('PowerShell stdout: ' + StdOutLines[I]);
  for I := 0 to GetArrayLength(StdErrLines) - 1 do
    Log('PowerShell stderr: ' + StdErrLines[I]);

  if not Executed then
  begin
    ErrorText := 'No se pudo iniciar Windows PowerShell.';
    Result := False;
    Exit;
  end;

  Result := ResultCode = 0;
  if not Result then
  begin
    ErrorText := 'Código de salida: ' + IntToStr(ResultCode) + '.';
    if GetArrayLength(StdErrLines) > 0 then
    begin
      LineCount := GetArrayLength(StdErrLines);
      FirstLine := LineCount - 8;
      if FirstLine < 0 then
        FirstLine := 0;
      for I := FirstLine to LineCount - 1 do
      begin
        if ErrorText <> '' then
          ErrorText := ErrorText + #13#10;
        ErrorText := ErrorText + StdErrLines[I];
      end;
    end
    else if GetArrayLength(StdOutLines) > 0 then
    begin
      LineCount := GetArrayLength(StdOutLines);
      FirstLine := LineCount - 8;
      if FirstLine < 0 then
        FirstLine := 0;
      for I := FirstLine to LineCount - 1 do
      begin
        if ErrorText <> '' then
          ErrorText := ErrorText + #13#10;
        ErrorText := ErrorText + StdOutLines[I];
      end;
    end;
  end;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  ErrorText, LogPath: String;
begin
  Result := '';
  NeedsRestart := False;

  try
    ExtractTemporaryFile('ControlPc.InstallActions.ps1');
  except
    Result := 'No se pudo extraer el script de instalación: ' + GetExceptionMessage;
    Exit;
  end;

  if not RunActionScript(
    'PrepareInstall',
    ExpandConstant('{tmp}\ControlPc.InstallActions.ps1'),
    ExpandConstant('{app}'),
    ErrorText) then
  begin
    LogPath := ExpandConstant('{log}');
    Result := 'No se pudo preparar la instalación de los servicios y las reglas de firewall.' + #13#10 +
      ErrorText;
    if LogPath <> '' then
      Result := Result + #13#10 + 'Registro: ' + LogPath;
  end;
end;

procedure CurStepChanged(CurStep: TSetupStep);
var
  ErrorText, LogPath: String;
begin
  if CurStep = ssPostInstall then
  begin
    if not RunActionScript(
      'Install',
      ExpandConstant('{app}\Installer\ControlPc.InstallActions.ps1'),
      ExpandConstant('{app}'),
      ErrorText) then
    begin
      LogPath := ExpandConstant('{log}');
      if LogPath <> '' then
        ErrorText := ErrorText + #13#10 + #13#10 + 'Registro: ' + LogPath;
      SuppressibleMsgBox(
        'No se pudieron configurar los servicios o la regla de firewall.' + #13#10 +
        'Los archivos se copiaron, pero Control PC no quedará instalado correctamente.' + #13#10#13#10 +
        ErrorText + #13#10#13#10 +
        'Puedes volver a ejecutar el instalador como administrador.',
        mbError, MB_OK, IDOK);
    end;
  end;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  ErrorText, LogPath: String;
begin
  if CurUninstallStep = usUninstall then
  begin
    if not RunActionScript(
      'Uninstall',
      ExpandConstant('{app}\Installer\ControlPc.InstallActions.ps1'),
      ExpandConstant('{app}'),
      ErrorText) then
    begin
      LogPath := ExpandConstant('{log}');
      if LogPath <> '' then
        ErrorText := ErrorText + #13#10 + #13#10 + 'Registro: ' + LogPath;
      SuppressibleMsgBox(
        'No se pudieron retirar los servicios o las reglas de firewall de Control PC.' + #13#10 +
        'La desinstalación se detendrá para no dejar el equipo a medias.' + #13#10#13#10 +
        ErrorText + #13#10#13#10 +
        'Puedes volver a intentarlo desde Programas y características.',
        mbError, MB_OK, IDOK);
      Abort;
    end;

    // Mismo valor que registra la app en AgentDefaults.StartupRegistryValueName.
    RegDeleteValue(
      HKCU,
      'Software\Microsoft\Windows\CurrentVersion\Run',
      'Control PC');
  end;
end;
