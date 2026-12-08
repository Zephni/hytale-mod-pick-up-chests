param(
    [string]$ServerJar = "$env:APPDATA\Hytale\install\release\package\game\latest\Server\HytaleServer.jar",
    [string]$CheckServerJar = "$env:APPDATA\Hytale\install\pre-release\package\game\latest\Server\HytaleServer.jar",
    [string]$AssetsZip,
    [switch]$Test,
    [switch]$NoInstall
)

# One universal JAR for Hytale 0.7.x and 0.8.0-pre.7+. Version-specific constructors are resolved at
# runtime (BlockEventCompat). The JAR is compiled against -ServerJar; if -CheckServerJar exists, the
# sources are also compiled against it so API drift between the two versions fails the build.

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Get-ServerVersion([string]$Jar) {
    $archive = [IO.Compression.ZipFile]::OpenRead($Jar)
    try {
        $entry = $archive.GetEntry("META-INF/MANIFEST.MF")
        if (-not $entry) { throw "The server JAR $Jar has no version manifest." }
        $reader = [IO.StreamReader]::new($entry.Open())
        try { $manifest = $reader.ReadToEnd() } finally { $reader.Dispose() }
    } finally {
        $archive.Dispose()
    }
    if ($manifest -notmatch '(?m)^Implementation-Version: ((\d+\.\d+\.\d+)(-pre\.(\d+))?)\r?$') {
        throw "$Jar has no supported version. Supply a Hytale 0.7.x or 0.8.x server."
    }
    $label = $Matches[1]
    $version = [version]$Matches[2]
    $pre = if ($Matches[4]) { [int]$Matches[4] } else { [int]::MaxValue }
    $supported = ($version -ge [version]"0.7.0" -and $version -lt [version]"0.8.0" -and $pre -eq [int]::MaxValue) -or
        ($version -ge [version]"0.8.0" -and $version -lt [version]"0.9.0" -and
            -not ($version -eq [version]"0.8.0" -and $pre -lt 7))
    if (-not $supported) {
        throw "This mod targets Hytale >=0.7.0 <0.8.0 || >=0.8.0-pre.7 <0.9.0 (found $label in $Jar)."
    }
    return $label
}

if (-not (Test-Path -LiteralPath $ServerJar -PathType Leaf)) {
    throw "HytaleServer.jar not found. Supply -ServerJar with the path to a Hytale 0.7.x or 0.8.x server."
}
$ServerJar = (Resolve-Path -LiteralPath $ServerJar).Path
$serverLabel = Get-ServerVersion $ServerJar
foreach ($tool in "java", "javac", "jar") {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        throw "Install a JDK 25 and put its bin directory on PATH (missing: $tool)."
    }
}

$build = Join-Path $PSScriptRoot "build"
$classes = Join-Path $build "classes"
$null = New-Item -ItemType Directory -Force -Path $classes
$sources = @(Get-ChildItem (Join-Path $PSScriptRoot "src\main\java") -Recurse -Filter "*.java" |
    ForEach-Object FullName)
Write-Host "Compiling against Hytale $serverLabel"
& javac --release 25 -Xlint:all -classpath $ServerJar -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw "Java compilation failed." }

if ($CheckServerJar -and (Test-Path -LiteralPath $CheckServerJar -PathType Leaf)) {
    $CheckServerJar = (Resolve-Path -LiteralPath $CheckServerJar).Path
    if ($CheckServerJar -ne $ServerJar) {
        $checkLabel = Get-ServerVersion $CheckServerJar
        $checkClasses = Join-Path $build "check-classes"
        if (Test-Path -LiteralPath $checkClasses) { Remove-Item -LiteralPath $checkClasses -Recurse -Force }
        Write-Host "Verifying sources also compile against Hytale $checkLabel"
        & javac --release 25 -Xlint:all -classpath $CheckServerJar -d $checkClasses @sources
        if ($LASTEXITCODE -ne 0) { throw "Java compilation against $CheckServerJar failed." }
        Remove-Item -LiteralPath $checkClasses -Recurse -Force
    }
}

Copy-Item (Join-Path $PSScriptRoot "src\main\resources\*") $classes -Recurse -Force
& java (Join-Path $PSScriptRoot "tools\GenerateFilledChestIcon.java") `
    (Join-Path $classes "Common\Icons\PickUpChests\FilledChest.png")
if ($LASTEXITCODE -ne 0) { throw "Filled chest icon generation failed." }
$version = (Get-Content -Raw (Join-Path $PSScriptRoot "src\main\resources\manifest.json") | ConvertFrom-Json).Version
$output = Join-Path $build "PickUpChestsAndStuff-$version.jar"
& jar --create --file $output -C $classes .
if ($LASTEXITCODE -ne 0) { throw "JAR packaging failed." }

if ($Test) {
    $testClasses = Join-Path $build "test-classes"
    if (Test-Path -LiteralPath $testClasses) { Remove-Item -LiteralPath $testClasses -Recurse -Force }
    $null = New-Item -ItemType Directory -Force -Path $testClasses
    $tests = @(Get-ChildItem (Join-Path $PSScriptRoot "src\test\java") -Recurse -Filter "*.java" |
        ForEach-Object FullName)
    & javac --release 25 -classpath "$ServerJar;$classes" -d $testClasses @tests
    if ($LASTEXITCODE -ne 0) { throw "Test compilation failed." }
    if (-not $AssetsZip) {
        $AssetsZip = Join-Path (Split-Path (Split-Path $ServerJar -Parent) -Parent) "Assets.zip"
    }
    if (-not (Test-Path -LiteralPath $AssetsZip -PathType Leaf)) {
        throw "Assets.zip not found. Supply -AssetsZip with the path to your installed game assets."
    }
    $AssetsZip = (Resolve-Path -LiteralPath $AssetsZip).Path
    $testServer = Join-Path $build "test-server"
    $testMods = Join-Path $testServer "mods"
    $null = New-Item -ItemType Directory -Force -Path $testMods
    Copy-Item "$classes\*" $testClasses -Recurse -Force
    Copy-Item (Join-Path $PSScriptRoot "src\test\resources\manifest.json") "$testClasses\manifest.json" -Force
    & jar --create --file "$testMods\PickUpChests-Test.jar" -C $testClasses .
    if ($LASTEXITCODE -ne 0) { throw "Test JAR packaging failed." }
    $result = Join-Path $testServer "result.txt"
    if (Test-Path -LiteralPath $result) { Remove-Item -LiteralPath $result }
    Push-Location $testServer
    # The server logs to stderr; don't let Windows PowerShell treat that as a terminating error.
    $ErrorActionPreference = "Continue"
    try {
        & java --enable-native-access=ALL-UNNAMED -Xmx2G -ea "-Dpickupchests.testResult=$result" -jar $ServerJar `
            --assets $AssetsZip --bind 127.0.0.1:0 --auth-mode offline --disable-sentry --disable-file-watcher `
            --disable-cpb-build --boot-command stop *> "test-server.log"
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $result)) {
            throw "Native server tests failed on Hytale $serverLabel. See $testServer\test-server.log."
        }
        Write-Host "[$serverLabel] $(Get-Content -LiteralPath $result -Raw)"
    } finally {
        Pop-Location
        $ErrorActionPreference = "Stop"
    }
}

Write-Host "Built $output"
if ($NoInstall) { return }

if (-not $env:APPDATA) {
    throw "APPDATA is not set; cannot locate the local Hytale Mods directories."
}
# Release loads mods from UserData\Mods (keep the CurseForge-tracked file name there);
# the pre-release patchline loads them from data\pre-release\Mods. Other PickUpChests JARs in
# those folders would clash on plugin ID, so they are backed up to build\old-installed and removed.
$backup = Join-Path $build "old-installed"
$targets = @(Join-Path $env:APPDATA "Hytale\UserData\Mods")
$preReleaseMods = Join-Path $env:APPDATA "Hytale\data\pre-release\Mods"
if (Test-Path -LiteralPath (Split-Path $preReleaseMods -Parent)) { $targets += $preReleaseMods }
foreach ($mods in $targets) {
    $null = New-Item -ItemType Directory -Force -Path $mods
    $installed = Join-Path $mods (Split-Path $output -Leaf)
    foreach ($old in @(Get-ChildItem -LiteralPath $mods -Filter "PickUpChests*.jar" -File)) {
        $null = New-Item -ItemType Directory -Force -Path $backup
        $patchline = if ($mods -eq $preReleaseMods) { "pre-release" } else { "release" }
        $saved = Join-Path $backup "$patchline-$($old.Name)"
        if (-not (Test-Path -LiteralPath $saved)) {
            # Keep the first backup (the originally installed JAR); later builds don't overwrite it.
            Copy-Item -LiteralPath $old.FullName -Destination $saved
        }
        if ($old.FullName -eq $installed) { continue }
        Remove-Item -LiteralPath $old.FullName
        Write-Host "Removed $($old.FullName) (backed up to $backup)"
    }
    Copy-Item -LiteralPath $output -Destination $installed -Force
    Write-Host "Installed $installed"
}