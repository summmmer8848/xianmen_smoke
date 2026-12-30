param([string]$Project=(Get-Location).Path,[string]$Output=$PSScriptRoot)
$ErrorActionPreference='Stop'
$jdk="$env:APPDATA\modmind\build-jdks\temurin-21-windows-x64\bin"
$a="$Project\build\moddev\artifacts"
$ctm=Join-Path $Output 'ContinuityNeoForge-3.0.15+1.21.1.jar'
if(!(Test-Path -LiteralPath $ctm)){$ctm=Join-Path $Project 'pack\mods\ContinuityNeoForge-3.0.15+1.21.1.jar'}
$bundle=[IO.Compression.ZipFile]::OpenRead((Join-Path $Project 'pack\mods\sodium-neoforge-0.8.15-mc1.21.1.jar'))
$sodium=Join-Path $Output 'sodium-compile.jar'
try {
  $inner=$bundle.Entries|Where-Object { $_.FullName -like 'META-INF/jarjar/net.caffeinemc.sodium-*-mod.jar' }
  [IO.Compression.ZipFileExtensions]::ExtractToFile($inner,$sodium,$true)
} finally { $bundle.Dispose() }
$cp=(@("$a\neoforge-21.1.268-merged.jar",$ctm,$sodium)+(Get-ChildItem "$env:APPDATA\modmind\minecraft-runtime\game\libraries" -Recurse -Filter '*.jar').FullName) -join ';'
$classes=Join-Path $Output ('classes-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes | Out-Null
& "$jdk\javac.exe" -proc:none -sourcepath $classes "-J-Duser.language=en" -encoding UTF-8 --release 21 -classpath $cp -d $classes (Get-ChildItem "$PSScriptRoot\src" -Filter '*.java').FullName
if($LASTEXITCODE){throw 'compilation failed'}
& "$jdk\jar.exe" --create --file "$Output\HanArtCompat-1.21.1-1.0.0.jar" -C $classes . -C "$PSScriptRoot\resources" .
if($LASTEXITCODE){throw 'packaging failed'}
