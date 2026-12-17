$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$extractor = Join-Path $root 'scripts/Get-ReleaseNotes.ps1'
if (!(Test-Path -LiteralPath $extractor)) { throw 'Missing version-section changelog extractor' }
$fixture = Join-Path ([IO.Path]::GetTempPath()) ('classtick-notes-test-' + [guid]::NewGuid().ToString('N'))
function Expect-Failure([scriptblock]$Action, [string]$Message) {
    $failed = $false
    try { & $Action | Out-Null } catch { $failed = $true }
    if (!$failed) { throw $Message }
}
try {
    New-Item -ItemType Directory -Path (Join-Path $fixture 'scripts') -Force | Out-Null
    Copy-Item -LiteralPath $extractor -Destination (Join-Path $fixture 'scripts/Get-ReleaseNotes.ps1')
    [IO.File]::WriteAllText((Join-Path $fixture 'gradle.properties'), "appVersionName=1.2.3`nappVersionCode=7`n")
    $path = Join-Path $fixture 'CHANGELOG.md'
    $markdown = @'
# Changelog

Introduction must not appear in the release body.

## [Unreleased]
- Pending change.

## [1.2.30] - 2026-12-17
- Different version.

## [1.2.3] - 2026-12-17

### ✨ Changelog

- **Current** change.

```markdown
## [1.2.3]
This is a code example, not a duplicate section.
```

## [1.2.2]
- Old change.
'@
    [IO.File]::WriteAllText($path, $markdown)
    $script = Join-Path $fixture 'scripts/Get-ReleaseNotes.ps1'
    $notes = & $script
    if (!$notes.StartsWith('### ✨ Changelog') -or !$notes.Contains('**Current** change.') -or !$notes.Contains('This is a code example')) { throw 'Current version Markdown not preserved' }
    foreach ($excluded in @('Introduction must','Pending change','Different version','Old change')) {
        if ($notes.Contains($excluded)) { throw "Unexpected changelog content: $excluded" }
    }
    [IO.File]::WriteAllText($path, $markdown.Replace("`n", "`r`n"))
    if ((& $script) -cne $notes) { throw 'CRLF changelog extraction differs from LF' }
    $output = Join-Path $fixture 'release-notes.md'
    & $script -OutputPath $output
    if ([IO.File]::ReadAllText($output) -cne $notes) { throw 'File and pipeline release notes differ' }
    Expect-Failure { & $script -VersionName '9.9.9' } 'Missing version was accepted'
    Expect-Failure { & $script -VersionName 'Unreleased' } 'Unreleased was accepted as a release version'
    [IO.File]::WriteAllText($path, "## [1.2.3]`n`n## [1.2.2]`n- Older.`n")
    Expect-Failure { & $script } 'Empty matching section was accepted'
    [IO.File]::WriteAllText($path, "## [1.2.3]`n- First.`n## [1.2.3]`n- Duplicate.`n")
    Expect-Failure { & $script } 'Duplicate matching section was accepted'
    Write-Output 'Version-section changelog extraction tests passed'
} finally {
    # Only remove the absolute GUID-named directory created above by this test.
    if (Test-Path -LiteralPath $fixture) { Remove-Item -LiteralPath $fixture -Recurse -Force }
}
