param([Parameter(Mandatory)][string]$Output,[switch]$Run,[switch]$Shaders,[switch]$Pack,[switch]$Instance,[switch]$Capture,
      [int]$Width=1280,[int]$Height=720,[int]$Scale=2,[int]$Fps=60,
      [ValidateSet("play","stress","loss","scene","resume","controls","boss_jiaolong","boss_shanjun")][string]$Mode='play')
$ErrorActionPreference='Stop'
$project=(Resolve-Path -LiteralPath "$PSScriptRoot\..\..").Path
$source="$project\build\libs\xianmen-0.1.0.jar"
$mm="$env:APPDATA\modmind"
$jdk="$mm\build-jdks\temurin-21-windows-x64\bin"
$rt="$mm\minecraft-runtime\game"
$lib="$rt\libraries";$v='neoforge-21.1.268'
$version=Get-Content -LiteralPath "$rt\versions\$v\$v.json" -Raw |ConvertFrom-Json
$base=Get-Content -LiteralPath "$rt\versions\1.21.1\1.21.1.json" -Raw |ConvertFrom-Json
$cp=(($version.libraries+$base.libraries)|ForEach-Object {
    $file="$lib\$($_.downloads.artifact.path)"
    if($_.downloads.artifact.path -and (Test-Path -LiteralPath $file) -and $file -notmatch 'natives-(linux|macos|windows-arm|windows-x86)'){$file}
} | Select-Object -Unique) -join ';'
$neo="$lib\net\neoforged\neoforge\21.1.268\$v"
$compile="$neo-client.jar;$neo-universal.jar;$lib\net\minecraft\client\1.21.1-20240808.144430\client-1.21.1-20240808.144430-srg.jar;$source;$project\libs\modmind\*;$cp"
if(Test-Path -LiteralPath $Output){throw 'Use a new test directory'}
$dst=(New-Item -ItemType Directory -Path $Output).FullName
New-Item -ItemType Directory -Path "$dst\mods","$dst\probe\META-INF","$dst\config" |Out-Null
& "$jdk\javac.exe" --release 21 -encoding UTF-8 -proc:none -d "$dst\probe" -cp $compile "$PSScriptRoot\DuelProbe.java"
if($LASTEXITCODE){throw 'probe compile'}
if(!$Run){'compiled';return}
if($Instance){
    Get-ChildItem -LiteralPath "$project\.modmind\minecraft\mods" -Filter '*.jar' |Where-Object {$_.Name -ne 'modmind-current-project.jar'} | ForEach-Object {Copy-Item -LiteralPath $_.FullName -Destination "$dst\mods"}
}else{
    Get-ChildItem -LiteralPath "$project\libs\modmind","$project\pack\mods" -Filter '*.jar' |Where-Object {$Pack -or $_.Name -notmatch 'DistantHorizons'} | ForEach-Object {Copy-Item -LiteralPath $_.FullName -Destination "$dst\mods"}
}
Copy-Item -LiteralPath $source -Destination "$dst\mods"
Copy-Item -LiteralPath "$project\pack\config\fml.toml" -Destination "$dst\config"
if($Pack -or $Instance){
    Copy-Item -LiteralPath "$project\pack\config\DistantHorizons.toml" -Destination "$dst\config"
    Add-Content -LiteralPath "$dst\config\DistantHorizons.toml" -Value @('','[client.advanced.autoUpdater]','enableAutoUpdater = false') -Encoding utf8NoBOM
}
if($Shaders){
    Copy-Item -LiteralPath "$project\pack\resourcepacks" -Recurse -Destination "$dst\resourcepacks"
    Copy-Item -LiteralPath "$project\pack\config\iris.properties" -Destination "$dst\config"
    New-Item -ItemType Directory -Path "$dst\shaderpacks" |Out-Null
    Copy-Item -Path "$project\pack\shaderpacks\MakeUp-UltraFast-9.6b.zip*" -Destination "$dst\shaderpacks"
}
Copy-Item -LiteralPath "$PSScriptRoot\neoforge.mods.toml" -Destination "$dst\probe\META-INF"
& "$jdk\jar.exe" cf "$dst\mods\xmduelcheck.jar" -C "$dst\probe" .
if($LASTEXITCODE){throw 'probe jar'}
'tutorialStep:none','lang:zh_cn','onboardAccessibility:false','renderDistance:6','simulationDistance:5',"guiScale:$Scale",'pauseOnLostFocus:false','enableVsync:false',"maxFps:$Fps",'soundCategory_master:0.0','skipMultiplayerWarning:true'|Set-Content -Encoding ascii "$dst\options.txt"
if($Shaders){Add-Content -LiteralPath "$dst\options.txt" -Value 'resourcePacks:["vanilla","mod_resources","file/HanArt-Xianmen-64.zip","file/MiSans-Xianmen.zip"]' -Encoding ascii}
$jvm=@($version.arguments.jvm | ForEach-Object { $_.Replace('$'+'{library_directory}',$lib).Replace('$'+'{classpath_separator}',';').Replace('$'+'{version_name}',$v) })
$launch=@('-Xmx4608m','-XX:ActiveProcessorCount=6','-Dfile.encoding=UTF-8',"-Dduel.probe=$Mode","-Dduel.capture=$Capture","-Djava.library.path=$rt\versions\$v\$v-natives")+$jvm+@('-cp',$cp,$version.mainClass,'--username','DuelCheck','--accessToken','0','--version',$v,'--gameDir','.','--assetsDir',"$rt\assets",'--assetIndex',$base.assetIndex.id,'--width',"$Width",'--height',"$Height")+$version.arguments.game
$launch|ForEach-Object {'"'+$_.Replace('\','/')+'"'}|Set-Content -Encoding utf8NoBOM "$dst\launch.txt"
$proc=Start-Process -FilePath "$jdk\java.exe" -ArgumentList '@launch.txt' -WorkingDirectory $dst -WindowStyle Hidden -RedirectStandardOutput "$dst\output.log" -RedirectStandardError "$dst\error.log" -PassThru
"Isolated trial $Mode pid=$($proc.Id)"
if(!$proc.WaitForExit(330000)){ $proc.Kill();throw 'Trial timed out' }
Get-Content "$dst\error.log" -Tail 5
Select-String -Path "$dst\output.log" -Pattern 'DUEL ' | Select-Object -Last 24 | ForEach-Object {$_.Line}
if($proc.ExitCode -ne 0 -or !(Select-String -Path "$dst\output.log" -Pattern 'DUEL COMPLETE' -Quiet)){Get-Content "$dst\output.log" -Tail 9;throw 'Trial failed'}
