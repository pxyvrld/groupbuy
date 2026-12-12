<#
.SYNOPSIS
Benchmark of the radius search (docs/benchmark.md): database, environment, runner.

.DESCRIPTION
1. Starts the db container of docker-compose.yml with the port of docker-compose.dev.yml
   (127.0.0.1:5432) and creates the groupbuy_bench database if it does not exist.
2. Writes the hardware part of results/environment.txt (processor, RAM, disk, system, power,
   Docker, WSL); the runner appends the software part.
3. Runs the backend with the bench profile (Maven, fixed heap); the runner loads the data,
   measures M1-M3, writes results/ and plans/ and ends.
Parameters left out keep the defaults of application-bench.yml (the full plan of docs/benchmark.md).

.EXAMPLE
.\bench\run.ps1
.EXAMPLE
.\bench\run.ps1 -Scenarios S2 -Sizes 1000,10000 -Measurements 5 -OutputDir C:\tmp\bench-check
#>
[CmdletBinding()]
param(
    [ValidateSet('S1', 'S2')][string[]]$Scenarios,
    [int[]]$Sizes,
    [double[]]$Radii,
    [ValidateSet('M1', 'M2', 'M3')][string[]]$Methods,
    [int]$Warmup = -1,
    [int]$Measurements = -1,
    [int[]]$ExplainSizes,
    [string]$OutputDir,
    [switch]$NoAccuracy,
    [string]$Heap = '4g'
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$benchDb = 'groupbuy_bench'
$started = Get-Date

function Read-DotEnv([string]$path) {
    $values = @{}
    if (Test-Path $path) {
        foreach ($line in Get-Content $path) {
            if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
                $values[$Matches[1]] = $Matches[2].Trim()
            }
        }
    }
    return $values
}

function Get-Setting($dotEnv, [string]$name, [string]$default) {
    if ($dotEnv.ContainsKey($name) -and $dotEnv[$name]) { return $dotEnv[$name] }
    return $default
}

# Output of a native command with stderr as text; in Windows PowerShell 5.1 redirected stderr
# would otherwise become an error record and stop the script.
function Invoke-Quiet([scriptblock]$command) {
    $ErrorActionPreference = 'Continue'
    & $command 2>&1 | ForEach-Object { "$_" }
}

# Native command that must succeed; its stderr (docker compose progress) is not an error.
function Invoke-Checked([string]$what, [scriptblock]$command) {
    $ErrorActionPreference = 'Continue'
    & $command
    if ($LASTEXITCODE -ne 0) { throw "$what failed (exit code $LASTEXITCODE)" }
}

function Format-Bytes([double]$bytes) {
    return ('{0:N1} GB' -f ($bytes / 1GB))
}

$dotEnv = Read-DotEnv (Join-Path $repo '.env')
$dbUser = Get-Setting $dotEnv 'POSTGRES_USER' 'groupbuy'
$dbPassword = Get-Setting $dotEnv 'POSTGRES_PASSWORD' 'groupbuy'
$dbPort = Get-Setting $dotEnv 'DB_PORT' '5432'

if ($OutputDir) {
    $outputPath = [System.IO.Path]::GetFullPath($OutputDir)
} else {
    $outputPath = Join-Path $repo 'bench'
}
$resultsPath = Join-Path $outputPath 'results'
New-Item -ItemType Directory -Force $resultsPath | Out-Null

# 1. Database ---------------------------------------------------------------------------------
Write-Host "Starting the database container (127.0.0.1:$dbPort)..."
Push-Location $repo
try {
    Invoke-Checked 'docker compose up' { docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --wait db }

    $exists = Invoke-Checked 'Query of the database server' {
        docker compose exec -T db psql -U $dbUser -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$benchDb'"
    }
    if ("$exists".Trim() -ne '1') {
        Write-Host "Creating database $benchDb..."
        Invoke-Checked "CREATE DATABASE $benchDb" {
            docker compose exec -T db psql -U $dbUser -d postgres -c "CREATE DATABASE $benchDb"
        }
    }

    $others = Invoke-Checked 'docker ps' { docker ps --format '{{.Names}}' } | Where-Object { $_ -notmatch '-db-\d+$' }
    if ($others) {
        Write-Warning ("Other containers are running and share the machine with the measurement: " + ($others -join ', '))
    }
} finally {
    Pop-Location
}

# 2. Hardware part of environment.txt -------------------------------------------------------------
Write-Host 'Recording the environment...'
$env:WSL_UTF8 = '1'
$lines = New-Object System.Collections.Generic.List[string]
$lines.Add('# Srodowisko pomiarowe (docs/benchmark.md, rozdzial 7)')
$lines.Add("Data: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')")
$lines.Add('')
$lines.Add('## Sprzet i system (run.ps1)')

foreach ($cpu in Get-CimInstance Win32_Processor) {
    $lines.Add("Procesor: $($cpu.Name.Trim()), rdzenie $($cpu.NumberOfCores), watki $($cpu.NumberOfLogicalProcessors), taktowanie bazowe $($cpu.MaxClockSpeed) MHz")
}

$memoryTypes = @{ 20 = 'DDR'; 21 = 'DDR2'; 24 = 'DDR3'; 26 = 'DDR4'; 34 = 'DDR5'; 35 = 'LPDDR5' }
$modules = @(Get-CimInstance Win32_PhysicalMemory)
$totalRam = ($modules | Measure-Object -Property Capacity -Sum).Sum
$lines.Add("RAM: $(Format-Bytes $totalRam), moduly: $($modules.Count)")
foreach ($module in $modules) {
    $type = $memoryTypes[[int]$module.SMBIOSMemoryType]
    if (-not $type) { $type = "typ SMBIOS $($module.SMBIOSMemoryType)" }
    $lines.Add("  $(Format-Bytes $module.Capacity) $type, $($module.ConfiguredClockSpeed) MT/s (maks. $($module.Speed)), $($module.Manufacturer) $("$($module.PartNumber)".Trim())")
}

foreach ($disk in Get-PhysicalDisk) {
    $lines.Add("Dysk: $($disk.FriendlyName), $($disk.MediaType), $($disk.BusType), $(Format-Bytes $disk.Size)")
}

$os = Get-CimInstance Win32_OperatingSystem
$release = Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion'
$lines.Add("System: $($os.Caption) $($release.DisplayVersion), kompilacja $($os.BuildNumber).$($release.UBR)")

$battery = Get-CimInstance Win32_Battery
if ($battery) {
    $lines.Add("Zasilanie: bateria obecna, status $($battery.BatteryStatus) (2 = zasilanie sieciowe)")
} else {
    $lines.Add('Zasilanie: sieciowe (brak baterii)')
}
# powercfg prints the plan name in the OEM code page; the GUID of the built-in plans is unambiguous.
$planNames = @{
    '381b4222-f694-41f0-9685-ff5bb260df2e' = 'Balanced (zrownowazony)'
    '8c5e7fda-e8bf-4a96-9a85-a6e23a8c635c' = 'High performance (wysoka wydajnosc)'
    'e9a42b02-d5df-448d-aa00-03f14749eb61' = 'Ultimate performance (najwyzsza wydajnosc)'
    'a1841308-3541-4fab-bc81-f71556f20b4a' = 'Power saver (oszczedzanie energii)'
}
$planGuid = ([regex]::Match("$(powercfg /getactivescheme)", '[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}')).Value
$planName = $planNames[$planGuid]
if (-not $planName) { $planName = 'plan wlasny' }
$lines.Add("Plan zasilania: $planName, GUID $planGuid")

$dockerDesktop = Invoke-Quiet { docker version --format '{{.Server.Platform.Name}}' }
$dockerEngine = Invoke-Quiet { docker version --format '{{.Server.Version}}' }
$dockerInfo = Invoke-Quiet { docker info --format '{{.NCPU}}|{{.MemTotal}}|{{.OperatingSystem}}|{{.KernelVersion}}' }
$infoParts = "$dockerInfo".Split('|')
$lines.Add("Docker: $dockerDesktop, silnik $dockerEngine")
$lines.Add("Maszyna wirtualna Dockera: procesory $($infoParts[0]), RAM $(Format-Bytes ([double]$infoParts[1])), $($infoParts[2]), jadro $($infoParts[3])")
$image = Invoke-Quiet { docker inspect --format '{{index .RepoDigests 0}}' postgis/postgis:16-3.4 }
$lines.Add("Obraz bazy: $image")

# WSL_UTF8 makes wsl print UTF-8 instead of UTF-16.
$consoleEncoding = [Console]::OutputEncoding
[Console]::OutputEncoding = [Text.Encoding]::UTF8
try {
    $wslVersion = Invoke-Quiet { wsl --version } | Where-Object { $_ } | Select-Object -First 2
} finally {
    [Console]::OutputEncoding = $consoleEncoding
}
if ($wslVersion) { $lines.Add("WSL: $($wslVersion -join '; ')") }
$wslConfig = Join-Path $env:USERPROFILE '.wslconfig'
if (Test-Path $wslConfig) {
    $lines.Add('Limity WSL (.wslconfig):')
    foreach ($line in Get-Content $wslConfig) { if ($line.Trim()) { $lines.Add("  $line") } }
} else {
    $lines.Add('Limity WSL: brak .wslconfig, wartosci domyslne WSL 2 (pamiec 50% RAM hosta, wszystkie procesory)')
}

$java = (Invoke-Quiet { java -version }) -join '; '
$lines.Add("Java (host): $java")

[System.IO.File]::WriteAllLines((Join-Path $resultsPath 'environment.txt'), $lines, (New-Object System.Text.UTF8Encoding $false))

# 3. Runner ---------------------------------------------------------------------------------------
# Parameters go to Spring Boot as environment variables (relaxed binding), so paths with spaces
# and lists need no quoting through mvnw.cmd. Only the given parameters are set.
$benchEnv = @{
    'DB_PORT'                 = $dbPort
    'POSTGRES_USER'           = $dbUser
    'POSTGRES_PASSWORD'       = $dbPassword
    'BENCH_DB'                = $benchDb
    'BENCH_OUTPUTDIR'         = $outputPath
    'LOGGING_FILE_NAME'       = (Join-Path $resultsPath 'run.log')
}
if ($Scenarios) { $benchEnv['BENCH_SCENARIOS'] = $Scenarios -join ',' }
if ($Sizes) { $benchEnv['BENCH_SIZES'] = $Sizes -join ',' }
if ($Radii) { $benchEnv['BENCH_RADIIKM'] = ($Radii | ForEach-Object { $_.ToString([Globalization.CultureInfo]::InvariantCulture) }) -join ',' }
if ($Methods) { $benchEnv['BENCH_METHODS'] = $Methods -join ',' }
if ($Warmup -ge 0) { $benchEnv['BENCH_WARMUP'] = "$Warmup" }
if ($Measurements -ge 0) { $benchEnv['BENCH_MEASUREMENTS'] = "$Measurements" }
if ($ExplainSizes) { $benchEnv['BENCH_EXPLAINSIZES'] = $ExplainSizes -join ',' }
if ($NoAccuracy) { $benchEnv['BENCH_ACCURACY'] = 'false' }

$previous = @{}
foreach ($name in $benchEnv.Keys) {
    $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
    [Environment]::SetEnvironmentVariable($name, $benchEnv[$name], 'Process')
}

Write-Host "Running the benchmark, results in $outputPath ..."
Push-Location (Join-Path $repo 'backend')
try {
    $ErrorActionPreference = 'Continue'
    & .\mvnw.cmd -q spring-boot:run '-Dspring-boot.run.profiles=bench' "-Dspring-boot.run.jvmArguments=-Xms$Heap -Xmx$Heap"
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
    foreach ($name in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process')
    }
}

$elapsed = (Get-Date) - $started
Write-Host ("Finished with exit code {0} after {1:hh\:mm\:ss}" -f $exitCode, $elapsed)
exit $exitCode
