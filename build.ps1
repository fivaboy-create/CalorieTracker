param([switch]$Mirror)
$ErrorActionPreference = "Stop"
$project = $PSScriptRoot
# Windows Java argument files can misinterpret non-ASCII classpaths.
if ($project -match '[^\x00-\x7F]') {
    $hash = [System.Security.Cryptography.SHA256]::Create()
    $id = [BitConverter]::ToString($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes($project))).Substring(0,17)
    $link = Join-Path $env:TEMP "CalorieTracker-$id"
    if (!(Test-Path -LiteralPath $link)) {
        New-Item -ItemType Junction -Path $link -Target $project | Out-Null
    }
    $item = Get-Item -LiteralPath $link
    if ($item.LinkType -ne "Junction" -or $item.Target -notcontains $project) { throw "Unexpected build path: $link" }
    $project = $link
}
$oldMirror = $env:TRACKER_MIRROR
Push-Location -LiteralPath $project
try {
    if ($Mirror) { $env:TRACKER_MIRROR = '1' }
    & .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed ($LASTEXITCODE)" }
} finally {
    $env:TRACKER_MIRROR = $oldMirror
    Pop-Location
}
