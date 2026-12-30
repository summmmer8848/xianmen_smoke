#requires -Version 5.1
[CmdletBinding()]
param([string]$PythonPath)
$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
$saves = Join-Path $project '.modmind\minecraft\saves'
$generator = Join-Path $project 'docs\design\qingxi\jiangnan'
if (-not $PythonPath) {
    $PythonPath = Join-Path $env:USERPROFILE '.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe'
    if (-not (Test-Path -LiteralPath $PythonPath)) { $PythonPath = (Get-Command python.exe).Source }
}
$tag = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
$first = -not (Test-Path -LiteralPath (Join-Path $saves 'QingxiJiangnan'))
$folder = if ($first) {'QingxiJiangnan'} else {"QingxiJiangnan-$tag"}
$target = Join-Path $saves $folder
$output = Join-Path $project "build\qingxi-jiangnan\$tag"
if ((Test-Path -LiteralPath $target) -or (Test-Path -LiteralPath $output)) { throw '目标已存在，未写入。' }
$previous = @{}
foreach ($key in 'QINGXI_OUTPUT','QINGXI_SUFFIX','PYTHONDONTWRITEBYTECODE','PYTHONUTF8') { $previous[$key] = [Environment]::GetEnvironmentVariable($key) }
Push-Location -LiteralPath $project
try {
    $env:QINGXI_OUTPUT = $output
    $env:QINGXI_SUFFIX = if ($first) {''} else {" · $tag"}
    $env:PYTHONUTF8 = '1'
    $env:PYTHONDONTWRITEBYTECODE = '1'
    & $PythonPath -u (Join-Path $generator 'world.py')
    if ($LASTEXITCODE -ne 0) { throw '建城校验失败，未安装新存档。' }
    $world = Join-Path $output 'QingxiJiangnan'
    if (-not (Test-Path -LiteralPath (Join-Path $world 'level.dat'))) { throw '存档不完整。' }
    # Renaming a newly verified folder on the same volume is atomic and cannot replace an existing world.
    [System.IO.Directory]::Move($world,$target)
    Write-Output "单人游戏存档 $target"
    Write-Output "街坊图、校验结果和投影 $output"
} finally {
    Pop-Location
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process') }
}

