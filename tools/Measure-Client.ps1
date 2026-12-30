# Read-only performance sampling. No process control, window access, or network calls.
param(
    [ValidateRange(3,1800)][int]$Seconds = 120,
    [ValidateRange(0,2147483647)][int]$GameId = 0,
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '../build/diagnostics')
)
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
$file = Join-Path $OutputDirectory ('client-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff') + '.csv')
$clock = [Diagnostics.Stopwatch]::StartNew()
$previous = @{}
$threads = [Environment]::ProcessorCount
do {
    $system = Get-CimInstance Win32_PerfFormattedData_PerfOS_Processor -Filter "Name='_Total'"
    $memory = Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory
    $disk = Get-CimInstance Win32_PerfFormattedData_PerfDisk_PhysicalDisk -Filter "Name='_Total'" -ErrorAction SilentlyContinue
    $engines = Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine -Filter "Name LIKE '%engtype_3D'" -ErrorAction SilentlyContinue
    $clients = @(Get-Process -Name java,javaw -ErrorAction SilentlyContinue | Where-Object { !$GameId -or $_.Id -eq $GameId })
    $time = Get-Date -Format 'yyyy-MM-dd HH:mm:ss.fff'
    $elapsed = $clock.Elapsed.TotalSeconds
    if (!$clients.Count) { $clients = @($null) }
    foreach ($client in $clients) {
        $cpu = $null
        $gpu = $null
        $ws = $null
        if ($client) {
            $idGame = $client.Id
            $last = $previous[$idGame]
            $total = $client.CPU
            if ($last -and $total -ge $last.cpu -and $elapsed -gt $last.at) {
                $cpu = [math]::Round(100 * ($total - $last.cpu) / ($elapsed - $last.at) / $threads, 1)
            }
            $previous[$idGame] = @{cpu=$total; at=$elapsed}
            $gpu = ($engines | Where-Object { $_.Name -like "pid_${idGame}_*" } |
                Measure-Object -Property UtilizationPercentage -Maximum).Maximum
            $ws = [math]::Round($client.WorkingSet64 / 1MB)
        }
        [pscustomobject]@{
            LocalTime=$time
            JavaPID=$client.Id
            JavaCpuPct=$cpu
            SystemCpuPct=$system.PercentProcessorTime
            Java3DPeakPct=$gpu
            WorkingSetMiB=$ws
            AvailableMiB=$memory.AvailableMBytes
            SystemPagesInPerSec=$memory.PagesInputPersec
            SystemDiskQueue=$disk.CurrentDiskQueueLength
            SystemDiskWriteBytesPerSec=$disk.DiskWriteBytesPersec
        } | Export-Csv -LiteralPath $file -NoTypeInformation -Encoding UTF8 -Append
    }
    Start-Sleep -Milliseconds 800
} while ($clock.Elapsed.TotalSeconds -lt $Seconds)
Write-Output $file
