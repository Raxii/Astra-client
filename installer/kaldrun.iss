; Instalador de Windows. Lo compila scripts\installer.ps1, que define AppName, AppDir, AppVersion, Source y Output.
; Se instala sólo para el usuario actual: no necesita permisos de administrador ni deja servicios ni tareas.

[Setup]
; Identifica la aplicación ante Windows: no se debe cambiar nunca, o las actualizaciones se instalarían aparte.
AppId={{6E0C2C0B-6E0B-4C6E-9C53-5B0B6E5B7A41}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher={#AppName}
VersionInfoVersion={#AppVersion}
DefaultDirName={localappdata}\Programs\{#AppName}
DisableProgramGroupPage=yes
DisableDirPage=auto
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.17763
OutputDir={#Output}
OutputBaseFilename={#AppName}-{#AppVersion}-instalador
SetupIconFile=kaldrun.ico
UninstallDisplayIcon={app}\{#AppName}.exe
UninstallDisplayName={#AppName}
LicenseFile=..\LICENSE
InfoBeforeFile=aviso.txt
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"
Name: "en"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; Flags: unchecked

[InstallDelete]
; Una actualización no debe mezclar bibliotecas de dos versiones.
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"
; Hasta la 0.7.0 se llamaba ASTRAL. Sólo si esa versión está en esta carpeta: otro programa podría usar el mismo nombre.
Type: files; Name: "{autoprograms}\ASTRAL.lnk"; Check: HasPreviousName
Type: files; Name: "{autodesktop}\ASTRAL.lnk"; Check: HasPreviousName
Type: files; Name: "{app}\ASTRAL.exe"

[Files]
Source: "{#Source}\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppName}.exe"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppName}.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppName}.exe"; Description: "{cm:LaunchProgram,{#AppName}}"; Flags: nowait postinstall skipifsilent

[CustomMessages]
es.DeleteData=¿Eliminar también tus datos de {#AppName}?%n%nSe borrarán de forma definitiva %1 mundos, además de perfiles, mods, texturas, skins, capturas y el juego descargado. Otras instalaciones de Minecraft no se tocan.%n%nSí: eliminar todo.%nNo: conservar los datos en %2.
en.DeleteData=Also delete your {#AppName} data?%n%nThis permanently removes %1 worlds, plus profiles, mods, resource packs, skins, screenshots and the downloaded game. Other Minecraft installations are not touched.%n%nYes: delete everything.%nNo: keep the data in %2.
es.Locked=No se pudo eliminar todo. Cierra Minecraft y {#AppName} y vuelve a intentarlo:%n%n%1
en.Locked=Some files could not be deleted. Close Minecraft and {#AppName} and try again:%n%n%1
es.Open={#AppName} está abierto. Ciérralo para poder desinstalarlo.
en.Open={#AppName} is open. Close it to uninstall it.
es.Left=La desinstalación no es completa. Quedan archivos en:%n%1
en.Left=The uninstall is not complete. Files remain in:%n%1

[Code]
function HasPreviousName: Boolean;
begin
  Result := FileExists(ExpandConstant('{app}\ASTRAL.exe'));
end;

function DataFolder: String;
begin
  Result := GetEnv('LOCALAPPDATA') + '\{#AppDir}';
end;

{ Carpetas dentro de Game\profiles\<perfil>\saves. }
function CountWorlds: Integer;
var
  Profiles, Worlds: TFindRec;
  Base: String;
begin
  Result := 0;
  Base := DataFolder + '\Game\profiles\';
  if FindFirst(Base + '*', Profiles) then
  try
    repeat
      if (Profiles.Attributes and FILE_ATTRIBUTE_DIRECTORY <> 0) and (Profiles.Name <> '.') and (Profiles.Name <> '..') then
        if FindFirst(Base + Profiles.Name + '\saves\*', Worlds) then
        try
          repeat
            if (Worlds.Attributes and FILE_ATTRIBUTE_DIRECTORY <> 0) and (Worlds.Name <> '.') and (Worlds.Name <> '..') then
              Result := Result + 1;
          until not FindNext(Worlds);
        finally
          FindClose(Worlds);
        end;
    until not FindNext(Profiles);
  finally
    FindClose(Profiles);
  end;
end;

{ Windows no deja abrir para escritura un programa en marcha. }
function IsRunning: Boolean;
var
  Stream: TFileStream;
begin
  Result := False;
  if FileExists(ExpandConstant('{app}\{#AppName}.exe')) then
  try
    Stream := TFileStream.Create(ExpandConstant('{app}\{#AppName}.exe'), fmOpenReadWrite or fmShareExclusive);
    Stream.Free;
  except
    Result := True;
  end;
end;

function InitializeUninstall: Boolean;
begin
  Result := True;
  while Result and IsRunning do
    Result := SuppressibleMsgBox(CustomMessage('Open'), mbError, MB_RETRYCANCEL, IDCANCEL) = IDRETRY;
end;

function AskedOnCommandLine: Boolean;
var
  I: Integer;
begin
  Result := False;
  for I := 1 to ParamCount do
    if CompareText(ParamStr(I), '/BORRARDATOS') = 0 then
      Result := True;
end;

{ El borrado lo hace el propio programa, que comprueba cada ruta y nunca sale de su carpeta. }
procedure CleanData;
var
  Code: Integer;
  Report: String;
  Text: AnsiString;
  Retry: Boolean;
begin
  Report := ExpandConstant('{tmp}\limpieza.txt');
  repeat
    Retry := False;
    Text := '';
    if Exec(ExpandConstant('{app}\{#AppName}.exe'), '--clean-data "' + Report + '"', '', SW_HIDE, ewWaitUntilTerminated, Code) and (Code = 0) then
      Exit;
    LoadStringFromFile(Report, Text);
    Text := UTF8Decode(Copy(Text, 1, 1500));
    Retry := SuppressibleMsgBox(FmtMessage(CustomMessage('Locked'), [String(Text)]), mbError, MB_RETRYCANCEL, IDCANCEL) = IDRETRY;
  until not Retry;
end;

procedure CurUninstallStepChanged(Step: TUninstallStep);
var
  Delete: Boolean;
begin
  if (Step = usUninstall) and DirExists(DataFolder) then
  begin
    { En modo silencioso se conservan, salvo que se pida expresamente. }
    Delete := AskedOnCommandLine;
    if not Delete and not UninstallSilent then
      Delete := MsgBox(FmtMessage(CustomMessage('DeleteData'), [IntToStr(CountWorlds), DataFolder]), mbConfirmation, MB_YESNO or MB_DEFBUTTON2) = IDYES;
    if Delete then
    begin
      CleanData;
      if DirExists(DataFolder) then
        SuppressibleMsgBox(FmtMessage(CustomMessage('Left'), [DataFolder]), mbError, MB_OK, IDOK);
    end;
  end;
end;
