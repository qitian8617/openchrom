; HW-2000 + CtrlPanel. Default install is C:\HW-2000. Do not point this at D:\HWGMP.
; Fill staging\hw from an existing vendor setup or install, and staging\panel from the win-x86 build.
; See HOWTO.txt. This script does not compile itself.
#define HwSource "staging\hw"
#define PanelDir "staging\panel"

[Setup]
AppName=HW-2000
AppVerName=HW-2000
DefaultDirName=C:\HW-2000
DefaultGroupName=HW-2000色谱工作站
Compression=zip/1
SolidCompression=no
DisableProgramGroupPage=yes
DisableReadyPage=yes
OutputDir=output
OutputBaseFilename=setup
ArchitecturesAllowed=x86 x64
ArchitecturesInstallIn64BitMode=x64
[Icons]
Name: {userappdata}\Microsoft\Internet Explorer\Quick Launch\HW-2000色谱工作站; Filename: {app}\program\HW.exe; IconIndex: 0
Name: {userdesktop}\HW-2000色谱工作站; Filename: {app}\program\HW.exe; IconIndex: 0
[Files]
Source: "{#HwSource}\ChromResults.mdb"; DestDir: {app}\program; Flags: onlyifdoesntexist
Source: "{#HwSource}\Cj60lib.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Cj60libd.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\demo(氨基酸).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(白酒).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(白酒毛细柱).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(变压器油CO、CH4等).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(变压器油H2).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(复杂农药残留).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(化工制苯).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(炼厂气).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(炼油厂PONA分析).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(凝胶).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(农药生产).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(平行样1).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(平行样2).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(平行样3).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(汽油模拟蒸馏).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(如何制定时间表中的多种谱图局部处理方案).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(室内空气TVOC).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(水样酸根离子).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(天然气).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(烟草水份).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(烟碱).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(药品).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(液化气).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\demo(造纸).hw"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HW.cnt"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HW.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\Hw.hlp"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HWComp.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HWFrequence.txt"; DestDir: {app}\program; Flags: onlyifdoesntexist
Source: "{#HwSource}\HWgram.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HWMakeSound.txt"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\HWNormal.dot"; DestDir: {app}\program; Flags: sharedfile
Source: "{#HwSource}\HWPolar.txt"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\HWPRINT.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HWSmooth.txt"; DestDir: {app}\program; Flags: sharedfile
Source: "{#HwSource}\HWUserManual.doc"; DestDir: {app}\help; Flags: ignoreversion
Source: "{#HwSource}\Mfc42.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Mfc42d.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Mfcd42d.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Mfco42d.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Msvcp60.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Msvcrt.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Msvcrtd.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\netcdf.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Odbc32.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Odbccp32.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Odbcint.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Odbcji32.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Odbcjt32.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\Odbctl32.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\QianpuInpros.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\ss32x25.ocx"; DestDir: {sys}; Flags: regserver sharedfile
Source: "{#HwSource}\sys.reg"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\报表生成器报告.xls"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\色谱分析结果.mdb"; DestDir: {app}\program; Flags: onlyifdoesntexist
Source: "{#HwSource}\自定义报表.xls"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\Ac6654.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\HWSendData.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\HWSendData.dll"; DestDir: "{app}\program"; Flags: ignoreversion
Source: "{#HwSource}\Rockey2.dll"; DestDir: {sys}; Flags: sharedfile
Source: "{#HwSource}\CDS_USER.mdb"; DestDir: {app}\program; Flags: onlyifdoesntexist uninsneveruninstall
Source: "{#HwSource}\UserManager.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\ncgen.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\ncdump.exe"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\“报告头”关键词.tab"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\Sequence.txt"; DestDir: {app}\program; Flags: ignoreversion
Source: "{#HwSource}\HWWindowNumberOnStartup.txt"; DestDir: {sys}; Flags: sharedfile

[Registry]
Root: HKLM; Subkey: "software\microsoft\windows\currentversion\app paths\hw.exe"; ValueType: string; ValueName: ""; ValueData: "{app}\program\hw.exe"
Root: HKLM; Subkey: "software\microsoft\windows\currentversion\app paths\hw.exe"; ValueType: string; ValueName: "Path"; ValueData: "{app}\program"
Root: HKCR; Subkey: "HW.Document\shell\open\command"; ValueType: string; ValueName: ""; ValueData: "{app}\program\hw.exe ""%1"""

Source: "{#HwSource}\hw.reg"; DestDir: "{app}\program"; Flags: ignoreversion skipifsourcedoesntexist
Source: "{#PanelDir}\*"; DestDir: "{app}\program"; Excludes: "*.pdb,*.xml"; Flags: ignoreversion

[Run]
Filename: "{win}\regedit.exe"; Parameters: "/s ""{app}\program\hw.reg"""; Flags: runhidden waituntilterminated skipifdoesntexist     
