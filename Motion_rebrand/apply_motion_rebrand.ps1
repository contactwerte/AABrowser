# Motion rebrand patch - run from the ROOT of your local repository (the folder with settings.gradle.kts),
# on branch Trial_claude:   powershell -ExecutionPolicy Bypass -File <path>\apply_motion_rebrand.ps1
$ErrorActionPreference = 'Stop'
$payload = Join-Path $PSScriptRoot 'payload'
$ok = $false
try {
    if (-not (Test-Path 'settings.gradle.kts') -or -not (Test-Path 'app\build.gradle.kts')) {
        throw "Run this script from the repository root (folder containing settings.gradle.kts)."
    }
    if (-not (Test-Path $payload)) { throw "payload folder not found next to the script." }

    Write-Host "1/3 Removing old package folders (com/kododake) ..." -ForegroundColor Cyan
    foreach ($set in 'main','automotive','standard','test','androidTest') {
        $p = "app\src\$set\java\com\kododake"
        if (Test-Path $p) { Remove-Item $p -Recurse -Force }
        $c = "app\src\$set\java\com"
        if ((Test-Path $c) -and -not (Get-ChildItem $c -Force)) { Remove-Item $c -Force }
    }

    Write-Host "2/3 Removing donation assets, unused quick-link icons, samples and docs ..." -ForegroundColor Cyan
    $remove = @(
        'samples', 'docs',
        'app\src\main\assets\bmc-qr-code.png', 'app\src\main\assets\white-button.png', 'app\src\main\assets\bmc-logo.svg',
        'app\src\main\res\drawable\bitcoin_qr.png', 'app\src\main\res\drawable\bmc_qr_code.png',
        'app\src\main\res\drawable\white_button.png', 'app\src\main\res\drawable\ic_bmc_logo.xml',
        'app\src\main\java\com\kododake',
        'app\src\main\res\drawable-nodpi\quicklink_claro_tv_mais.png', 'app\src\main\res\drawable-nodpi\quicklink_crunchyroll.png',
        'app\src\main\res\drawable-nodpi\quicklink_globoplay.png', 'app\src\main\res\drawable-nodpi\quicklink_youtube_kids.png'
    )
    foreach ($r in $remove) { if (Test-Path $r) { Remove-Item $r -Recurse -Force } }

    Write-Host "3/3 Copying updated sources ..." -ForegroundColor Cyan
    Copy-Item -Path (Join-Path $payload '*') -Destination '.' -Recurse -Force
    Get-ChildItem -Path $payload -Force -Filter '.*' | ForEach-Object { Copy-Item $_.FullName -Destination '.' -Recurse -Force }

    $left = Get-ChildItem -Recurse -File -Include *.kt,*.xml,*.kts | Where-Object { $_.FullName -notmatch '\\(build|\.gradle|\.git)\\' } |
        Select-String -Pattern 'com\.kododake\.aabrowser|com\.carlosrpg' -List
    if ($left) { $left | ForEach-Object { Write-Host "  leftover: $($_.Path)" -ForegroundColor Yellow }; throw "Old package names still present." }
    $ok = $true
}
catch { Write-Host "ERROR: $($_.Exception.Message)" -ForegroundColor Red }
Write-Host ''
if ($ok) { Write-Host 'SUCCESS - commit and push on Trial_claude, then run Build Motion AAB.' -ForegroundColor Green }
else { Write-Host 'FAILED - nothing was committed; fix the error above and run again (or: git checkout . ; git clean -fd).' -ForegroundColor Red }
Write-Host 'Press any key to close...'
[void][System.Console]::ReadKey($true)
