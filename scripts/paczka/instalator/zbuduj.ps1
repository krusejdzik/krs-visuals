# Sklada KRS-Visuals.exe kompilatorem, ktory jest w kazdym Windowsie (.NET Framework 4.8). Uruchamia go paczka.py.
param([Parameter(Mandatory)][string]$Zip, [Parameter(Mandatory)][string]$Meta, [Parameter(Mandatory)][string]$Info, [Parameter(Mandatory)][string]$Out)
$ErrorActionPreference = 'Stop'
$net = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319"
$fonts = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\krsvisuals\font')).Path
$list = @("/res:$Zip,wersja.zip", "/res:$Meta,wersja.txt")
foreach ($f in 'Okno.xaml', 'tlo.jpg', 'logo.png', 'ikona.png', 'film.mp4') { $list += "/res:$PSScriptRoot\$f,$f" }
foreach ($f in 'poppins_medium.ttf', 'poppins_semibold.ttf') { $list += "/res:$fonts\$f,$f" }
foreach ($d in 'WPF\PresentationFramework.dll', 'WPF\PresentationCore.dll', 'WPF\WindowsBase.dll', 'System.Xaml.dll', 'System.Web.Extensions.dll', 'System.IO.Compression.dll', 'System.IO.Compression.FileSystem.dll') { $list += "/r:$net\$d" }
& "$net\csc.exe" /nologo /target:winexe /platform:anycpu /optimize+ /codepage:65001 /warnaserror+ "/win32icon:$PSScriptRoot\ikona.ico" "/win32manifest:$PSScriptRoot\app.manifest" "/out:$Out" $list "$PSScriptRoot\Program.cs" "$PSScriptRoot\Ruch.cs" "$PSScriptRoot\Jezyk.cs" "$PSScriptRoot\Instalacja.cs" $Info
if ($LASTEXITCODE -ne 0) { throw 'Kompilacja nie powiodla sie' }
