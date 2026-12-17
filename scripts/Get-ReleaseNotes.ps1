[CmdletBinding()]
param(
    [string]$VersionName,
    [string]$ChangelogPath,
    [string]$OutputPath
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
if (!$VersionName) {
    $versionLine = Get-Content -LiteralPath (Join-Path $root 'gradle.properties') | Where-Object { $_ -cmatch '^appVersionName=' } | Select-Object -First 1
    if (!$versionLine) { throw 'Missing appVersionName in gradle.properties' }
    $VersionName = ($versionLine -split '=', 2)[1].Trim()
}
if ($VersionName -notmatch '^[0-9]+[.][0-9]+(?:[.][0-9]+)?$') { throw 'A stable release version is required' }
if (!$ChangelogPath) { $ChangelogPath = Join-Path $root 'CHANGELOG.md' }
if (!(Test-Path -LiteralPath $ChangelogPath -PathType Leaf)) {
    throw "Changelog file not found: $ChangelogPath"
}
$markdown = [IO.File]::ReadAllText((Get-Item -LiteralPath $ChangelogPath).FullName)
$body = [Collections.Generic.List[string]]::new()
$collect = $false
$matchesFound = 0
$fence = ''
$fenceLength = 0
foreach ($line in $markdown.Replace("`r`n", "`n").Replace("`r", "`n").Split("`n")) {
    if ($fence) {
        if ($collect) { $body.Add($line) }
        $closing = '^ {0,3}' + [regex]::Escape($fence) + '{' + $fenceLength + ',}[ \t]*$'
        if ($line -match $closing) { $fence = '' }
        continue
    }
    if ($line -match '^ {0,3}(`{3,}|~{3,})') {
        $fence = $matches[1].Substring(0, 1)
        $fenceLength = $matches[1].Length
        if ($collect) { $body.Add($line) }
        continue
    }
    if ($line -match '^ {0,3}##(?:[ \t]+|$)') {
        $collect = $false
        if ($line -match '^ {0,3}##[ \t]+\[(?<version>[^\]]+)\](?:[ \t].*)?$') {
            if ($matches.version -ceq $VersionName) {
                $matchesFound++
                if ($matchesFound -gt 1) { throw "Duplicate changelog section: [$VersionName]" }
                $collect = $true
            }
        }
        continue
    }
    if ($collect) { $body.Add($line) }
}
if ($matchesFound -eq 0) { throw "Missing changelog section: [$VersionName]" }
while ($body.Count -gt 0 -and [string]::IsNullOrWhiteSpace($body[0])) { $body.RemoveAt(0) }
while ($body.Count -gt 0 -and [string]::IsNullOrWhiteSpace($body[$body.Count - 1])) { $body.RemoveAt($body.Count - 1) }
if ($body.Count -eq 0) { throw "Empty changelog section: [$VersionName]" }
$notes = ($body -join "`n") + "`n"
if ([Text.Encoding]::UTF8.GetByteCount($notes) -gt 49152) { throw 'Release notes exceed 48 KiB' }
if ($OutputPath) {
    $destination = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath)
    [IO.File]::WriteAllText($destination, $notes, [Text.UTF8Encoding]::new($false))
} else {
    Write-Output $notes
}
