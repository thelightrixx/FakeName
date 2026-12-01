#Requires -Version 5.1
[CmdletBinding(PositionalBinding=$false)]
param(
    [string]$MavenPath = '',
    [switch]$Offline,
    [Parameter(Position=0, ValueFromRemainingArguments=$true)][string[]]$MavenArguments = @()
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
function Get-ArchiveHash {
    param([string]$Path, [ValidateSet('SHA256','SHA512')][string]$Algorithm)
    $stream = [IO.File]::OpenRead($Path)
    $hash = [Security.Cryptography.HashAlgorithm]::Create($Algorithm)
    try { return [BitConverter]::ToString($hash.ComputeHash($stream)).Replace('-', '').ToLowerInvariant() }
    finally { $hash.Dispose(); $stream.Dispose() }
}
$projectRoot = Split-Path -Parent $PSScriptRoot
$previousJava = $env:JAVA_HOME
Push-Location -LiteralPath $projectRoot
try {
    # Bisherige Aufrufe bleiben gültig; ein Build ändert niemals die Version.
    $MavenArguments = @($MavenArguments | Where-Object { $_ -notmatch '^(nobump|no-bump|ci|--ci)$' })
    foreach ($argument in $MavenArguments) {
        if ($argument -match '(?i)^-D.*(skip|surefire|failsafe|maven\.test|failIfNoTests)|^-D(test|it\.test)=' -or
            $argument -cnotmatch '^(-D[^=\s]+(?:=.*)?|-U|-o|-e|-X|--update-snapshots|--offline|--errors|--debug)$') {
            throw "Dieser Build führt alle Tests aus. Eigene Maven-Ziele bitte direkt aufrufen: $argument"
        }
    }
    $java = Get-Command java -ErrorAction Stop
    $javaExecutable = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { $java.Source }
    $javaHome = Split-Path -Parent (Split-Path -Parent $javaExecutable)
    if (!(Test-Path -LiteralPath (Join-Path $javaHome 'bin/javac.exe'))) { throw 'Ein vollständiges JDK 25 oder neuer wird benötigt.' }
    $javaVersion = (& $javaExecutable --version | Out-String)
    if ($javaVersion -notmatch '(?:openjdk|java) (?<major>\d+)' -or [int]$Matches.major -lt 25) {
        throw 'Paper/Purpur 26.1 und dieser Build benötigen Java 25 oder neuer.'
    }
    $env:JAVA_HOME = $javaHome
    if (!$MavenPath) {
        $maven = Get-Command mvn -ErrorAction SilentlyContinue
        if ($maven) { $MavenPath = $maven.Source }
    }
    if (!$MavenPath) {
        $tools = Join-Path $projectRoot '.tools'
        $MavenPath = Join-Path $tools 'apache-maven-3.9.11/bin/mvn.cmd'
        if (!(Test-Path -LiteralPath $MavenPath)) {
            if ($Offline) { throw 'Maven fehlt. Den ersten Build ohne -Offline starten.' }
            New-Item -ItemType Directory -Path $tools -Force | Out-Null
            $archive = Join-Path $tools 'apache-maven-3.9.11-bin.zip'
            Invoke-WebRequest -UseBasicParsing -Uri 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip' -OutFile $archive -TimeoutSec 120
            $sha512 = '03e2d65d4483a3396980629f260e25cac0d8b6f7f2791e4dc20bc83f9514db8d0f05b0479e699a5f34679250c49c8e52e961262ded468a20de0be254d8207076'
            if ((Get-ArchiveHash $archive SHA512) -cne $sha512) { throw 'Die Prüfsumme des Maven-Downloads stimmt nicht.' }
            Expand-Archive -LiteralPath $archive -DestinationPath $tools -Force
        }
    }
    [xml]$pom = Get-Content -LiteralPath 'pom.xml' -Raw -Encoding UTF8
    $version = [string]$pom.project.version
    if ($version -cnotmatch '^v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$') { throw 'Die Version muss vMajor.Minor.Patch entsprechen.' }
    $arguments = @('-B', '-ntp')
    if ($Offline) { $arguments += '-o' }
    $arguments += @('clean', 'verify') + $MavenArguments
    & $MavenPath @arguments
    if ($LASTEXITCODE -ne 0) { throw 'Der Maven-Build ist fehlgeschlagen.' }

    $jarName = ([string]$pom.project.build.finalName).Replace('${project.version}', $version) + '.jar'
    $jar = Join-Path $projectRoot "target/$jarName"
    if (!(Test-Path -LiteralPath $jar)) { throw "Die Plugin-JAR fehlt: $jarName" }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($jar)
    try {
        $entry = $zip.GetEntry('plugin.yml')
        if (!$entry) { throw 'Die JAR enthält keine plugin.yml.' }
        $reader = New-Object IO.StreamReader($entry.Open())
        try { $metadata = $reader.ReadToEnd() } finally { $reader.Dispose() }
        if ($metadata -notmatch ('(?m)^version: [\x27\x22]?' + [regex]::Escape($version) + '[\x27\x22]?\s*$') -or
            $metadata -notmatch '(?m)^api-version: [\x27\x22]?26\.1[\x27\x22]?\s*$' -or
            $metadata -notmatch '(?m)^main: ([\w.]+)\s*$') { throw 'Version, Server-API oder Hauptklasse in der JAR sind ungültig.' }
        $mainEntry = $Matches[1].Replace('.', '/') + '.class'
        if (!$zip.GetEntry($mainEntry) -or !$zip.GetEntry('META-INF/LICENSE')) { throw 'Hauptklasse oder Lizenz fehlen in der JAR.' }
    } finally { $zip.Dispose() }

    $dist = [IO.Path]::GetFullPath((Join-Path $projectRoot 'dist'))
    if ($dist -ne ($projectRoot + [IO.Path]::DirectorySeparatorChar + 'dist') -or
        ((Test-Path -LiteralPath $dist) -and ((Get-Item -LiteralPath $dist).Attributes -band [IO.FileAttributes]::ReparsePoint))) {
        throw 'Der Ausgabeordner muss dist innerhalb des Projekts sein und darf keine Verknüpfung sein.'
    }
    if (Test-Path -LiteralPath $dist) { Remove-Item -LiteralPath $dist -Recurse -Force }
    New-Item -ItemType Directory -Path $dist | Out-Null
    Copy-Item -LiteralPath $jar -Destination (Join-Path $dist $jarName)
    $hash = Get-ArchiveHash $jar SHA256
    [IO.File]::WriteAllText((Join-Path $dist 'SHA256SUMS.txt'), "$hash  $jarName`n", (New-Object Text.UTF8Encoding($false)))
    Write-Host "Fertig: dist/$jarName und SHA256SUMS.txt. Version unverändert: $version"
} finally {
    Pop-Location
    $env:JAVA_HOME = $previousJava
}
