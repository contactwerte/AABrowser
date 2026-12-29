@echo off
setlocal
set "ROADLUMA_EXPORT_BAT=%~f0"
set "ROADLUMA_EXPORT_ROOT=%~dp0"
powershell.exe -NoLogo -NoProfile -Command "$ErrorActionPreference='Stop'; $s=[IO.File]::ReadAllText($env:ROADLUMA_EXPORT_BAT); $m=':__ROADLUMA_'+'POWERSHELL__'; $i=$s.IndexOf($m,[StringComparison]::Ordinal); if($i -lt 0){throw 'Script marker missing'}; & ([ScriptBlock]::Create($s.Substring($i+$m.Length)))"
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" echo FAILED - see error above.
echo.
pause
exit /b %RESULT%
:__ROADLUMA_POWERSHELL__
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath($env:ROADLUMA_EXPORT_ROOT)
$base = $root.TrimEnd([char]92, [char]47)
if (!(Test-Path -LiteralPath (Join-Path $root 'app') -PathType Container) -or
    (!(Test-Path -LiteralPath (Join-Path $root 'settings.gradle') -PathType Leaf) -and
     !(Test-Path -LiteralPath (Join-Path $root 'settings.gradle.kts') -PathType Leaf))) {
    throw 'Copy this BAT into the RoadLumaDHU project root, next to settings.gradle and the app folder.'
}
$skipDirs = @('.git','.gradle','.idea','.kotlin','build','out','node_modules','__pycache__','.venv','venv','backups','secrets','credentials','keystores','captures','.vs')
$extensions = @('.java','.kt','.kts','.gradle','.xml','.properties','.toml','.json','.yaml','.yml','.md','.txt','.html','.htm','.css','.js','.ts','.py','.ps1','.bat','.cmd','.sh','.pro','.cfg','.ini','.csv','.aidl','.svg','.sql','.mf')
$names = @('gradlew','LICENSE','NOTICE','README','Dockerfile','.gitignore','.gitattributes','.editorconfig','.gitmodules')
$excluded = '(?i)(^\.env(?:\.|$)|^local\.properties$|^google-services\.json$|(?:^|[._-])(?:secrets?|credentials?|keystores?|signing|tokens?|api[_-]?keys?|passwords?|service[_-]?accounts?|client[_-]?secrets?)(?:[._-]|$)|\.(?:jks|keystore|p12|pfx|pem|key|der|cer|crt|apk|aab|zip|log)$)'
$secret = '(?i)(AIza[0-9A-Za-z_-]{35}|gh[pousr]_[0-9A-Za-z_]{20,}|github_pat_[0-9A-Za-z_]{20,}|ya29\.[0-9A-Za-z_-]+|(?:(?:api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|store[_-]?password|key[_-]?password|password|authorization)["'']?\s*[:=]\s*["'']?)[^\s"'']{8,})'
$report = Join-Path $root 'ROADLUMA_DHU_SOURCE_EXPORT.txt'
$temp = $report + '.tmp'
$utf8 = New-Object System.Text.UTF8Encoding($false, $true)
$inventory = New-Object 'System.Collections.Generic.List[string]'
$sources = New-Object 'System.Collections.Generic.List[System.IO.FileInfo]'
$stack = New-Object 'System.Collections.Generic.Stack[string]'
$stack.Push($root)
$issues = 0
while ($stack.Count -gt 0) {
    $dir = $stack.Pop()
    try { $items = @(Get-ChildItem -LiteralPath $dir -Force -ErrorAction Stop | Sort-Object Name) }
    catch { $inventory.Add('UNREADABLE DIRECTORY ' + $dir.Substring($base.Length).TrimStart([char]92)); $issues++; continue }
    foreach ($item in $items) {
        $rel = $item.FullName.Substring($base.Length).TrimStart([char]92).Replace('\','/')
        if ($item.LinkType -in @('SymbolicLink','Junction')) { $inventory.Add('SKIP LINK ' + $rel); continue }
        if ($item.PSIsContainer) {
            if ($item.Name -in $skipDirs -or $item.Name -match $excluded) { $inventory.Add('SKIP DIRECTORY ' + $rel) }
            else { $stack.Push($item.FullName) }
            continue
        }
        if ($item.FullName -eq $report -or $item.FullName -eq $temp -or $item.FullName -eq $env:ROADLUMA_EXPORT_BAT) { continue }
        if ($item.Name -match $excluded) { $inventory.Add('SKIP SENSITIVE ' + $rel); continue }
        if ($item.Extension -notin $extensions -and $item.Name -notin $names) { $inventory.Add('NAME ONLY ' + $rel); continue }
        if ($item.Length -gt 2097152) { $inventory.Add('SKIP TEXT OVER 2 MiB ' + $rel); $issues++; continue }
        $inventory.Add('TEXT ' + $rel)
        $sources.Add($item)
    }
}
$writer = $null
$written = 0
$redacted = 0
try {
    $writer = New-Object System.IO.StreamWriter($temp, $false, $utf8)
    $writer.WriteLine('ROADLUMA DHU | SOURCE EXPORT')
    $writer.WriteLine('Generated UTC: ' + [DateTime]::UtcNow.ToString('o'))
    $writer.WriteLine('Working-tree files, including uncommitted changes. Paths relative to project root.')
    $writer.WriteLine('Review for secrets before sharing. Binary files are listed by name only.')
    $writer.WriteLine('=== FILE INVENTORY ===')
    foreach ($line in ($inventory | Sort-Object)) { $writer.WriteLine($line) }
    foreach ($item in ($sources | Sort-Object FullName)) {
        $rel = $item.FullName.Substring($base.Length).TrimStart([char]92).Replace('\','/')
        $writer.WriteLine('')
        $writer.WriteLine('===== BEGIN FILE: ' + $rel + ' =====')
        try {
            $reader = New-Object System.IO.StreamReader($item.FullName, $utf8, $true)
            try { $text = $reader.ReadToEnd() } finally { $reader.Dispose() }
            if ($text.IndexOf([char]0) -ge 0) { throw 'Binary data detected' }
            if ($text -match '-----BEGIN [^-\r\n]*PRIVATE KEY-----') {
                $writer.WriteLine('[CONTENT OMITTED: PRIVATE KEY DETECTED]'); $redacted++
            } else {
                $clean = [regex]::Replace($text, $secret, '[REDACTED]')
                if ($clean -cne $text) { $redacted++ }
                $writer.Write($clean)
                if (!$clean.EndsWith("`n")) { $writer.WriteLine() }
                $written++
            }
        } catch { $writer.WriteLine('[CONTENT OMITTED: FILE UNREADABLE OR NOT UTF TEXT]'); $issues++ }
        $writer.WriteLine('===== END FILE: ' + $rel + ' =====')
    }
    $writer.WriteLine('')
    $writer.WriteLine("SUMMARY: text files exported=$written; redacted or private-key files=$redacted; unreadable or oversized=$issues")
    $writer.Dispose(); $writer = $null
    Move-Item -LiteralPath $temp -Destination $report -Force
} finally {
    if ($null -ne $writer) { $writer.Dispose() }
    if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Force }
}
Write-Host "SUCCESS: $report"
Write-Host "Text files: $written | Redacted: $redacted | Unreadable or oversized: $issues"
Write-Host 'Review the TXT before sharing. Do not commit the export to GitHub.'
