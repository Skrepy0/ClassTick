$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
& (Join-Path $PSScriptRoot 'ReleaseNotes.Tests.ps1')
if (!$?) { throw 'Version-section release notes tests failed' }
$script = Join-Path $root 'scripts/release.ps1'
$before = [IO.File]::ReadAllText((Join-Path $root 'gradle.properties'))
$preflight = Join-Path $root 'scripts/Test-ReleaseInputs.ps1'
if (!(Test-Path $preflight)) { throw 'Missing signing preflight script' }
try { & $preflight -Tag 'invalid' -CheckVersionOnly; throw 'Invalid release tag accepted' }
catch { if ($_.Exception.Message -eq 'Invalid release tag accepted') { throw } }
& $script -DryRun
if (!$?) { throw 'Dry run failed' }
if ($before -cne [IO.File]::ReadAllText((Join-Path $root 'gradle.properties'))) { throw 'Dry run modified version properties' }
try { & $script -VersionName '../bad' -VersionCode 2 -DryRun; throw 'Invalid name accepted' }
catch { if ($_.Exception.Message -eq 'Invalid name accepted') { throw } }
try { & $script -VersionName '1.1' -VersionCode 1 -DryRun; throw 'Non-increasing code accepted' }
catch { if ($_.Exception.Message -eq 'Non-increasing code accepted') { throw } }
$fixture = Join-Path ([IO.Path]::GetTempPath()) ("classtick-release-test-" + [guid]::NewGuid().ToString('N'))
try {
    New-Item -ItemType Directory (Join-Path $fixture 'scripts') -Force | Out-Null
    Copy-Item $script (Join-Path $fixture 'scripts/release.ps1')
    Copy-Item (Join-Path $root 'scripts/New-UpdateMetadata.ps1') (Join-Path $fixture 'scripts/New-UpdateMetadata.ps1')
    Copy-Item (Join-Path $root 'scripts/Get-ReleaseNotes.ps1') (Join-Path $fixture 'scripts/Get-ReleaseNotes.ps1')
    Copy-Item $preflight (Join-Path $fixture 'scripts/Test-ReleaseInputs.ps1')
    Copy-Item (Join-Path $root 'gradle.properties') (Join-Path $fixture 'gradle.properties')
    $props = Join-Path $fixture 'gradle.properties'
    & git -C $fixture init --quiet
    if ($LASTEXITCODE -ne 0) { throw 'Cannot initialize isolated script test repository' }
    $dirtyRejected = $false
    try { & (Join-Path $fixture 'scripts/release.ps1') -Publish }
    catch { $dirtyRejected = $_.Exception.Message -eq 'Commit or stash tracked and untracked changes before publishing' }
    if (!$dirtyRejected) { throw 'Publishing did not correctly reject an uncommitted working tree' }
    $oldCode = [int][regex]::Match($before, '(?m)^appVersionCode=(\d+)').Groups[1].Value
    & (Join-Path $fixture 'scripts/release.ps1') -VersionName '9.9.9' -VersionCode ($oldCode + 1)
    $changed = [IO.File]::ReadAllText($props)
    if ($changed -notmatch '(?m)^appVersionName=9\.9\.9\r?$' -or $changed -notmatch "(?m)^appVersionCode=$($oldCode + 1)\r?$") { throw 'Version update failed' }
    $changedRest = ($changed -replace '(?m)^appVersionName=[^\r\n]+', 'VERSION') -replace '(?m)^appVersionCode=\d+', 'CODE'
    $originalRest = ($before -replace '(?m)^appVersionName=[^\r\n]+', 'VERSION') -replace '(?m)^appVersionCode=\d+', 'CODE'
    if ($changedRest -cne $originalRest) { throw 'Unrelated Gradle properties changed' }
    $apk = Join-Path $fixture 'test.apk'
    [IO.File]::WriteAllBytes($apk, [byte[]](97,98,99))
    $changelogPath = Join-Path $fixture 'CHANGELOG.md'
    $defaultNotes = "### Changelog`n`n- Use standalone release metadata.`n"
    $changelogText = "# Changelog`n`n## [Unreleased]`n- Not released yet.`n`n## [9.9.9] - 2026-12-17`n`n" + $defaultNotes + "`n## [9.9.8]`n- Old changes.`n"
    [IO.File]::WriteAllText($changelogPath, $changelogText, [Text.UTF8Encoding]::new($false))
    $output = Join-Path $fixture 'out'
    & (Join-Path $fixture 'scripts/New-UpdateMetadata.ps1') -Apk $apk -OutputDirectory $output
    $metadata = Get-Content (Join-Path $output 'update.json') -Raw | ConvertFrom-Json
    if ($metadata.versionName -cne '9.9.9' -or $metadata.versionCode -ne ($oldCode + 1) -or $metadata.size -ne 3 -or $metadata.minSdk -ne 26 -or
        $metadata.apkName -cne 'ClassTick-9.9.9.apk' -or $metadata.sha256 -cne 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad') { throw 'Metadata mismatch' }
    if (!(Test-Path (Join-Path $output $metadata.apkName))) { throw 'Missing copied APK' }
    if ($metadata.releaseNotes -cne $defaultNotes) { throw 'Default release notes must come from root CHANGELOG.md' }
    $notesPath = Join-Path $fixture 'notes.md'
    $notesText = "## Changelog`n`n- **Fix** update checks.`n"
    [IO.File]::WriteAllText($notesPath, $notesText, [Text.UTF8Encoding]::new($false))
    & (Join-Path $fixture 'scripts/New-UpdateMetadata.ps1') -Apk $apk -OutputDirectory $output -ReleaseNotesPath $notesPath
    $withNotes = Get-Content (Join-Path $output 'update.json') -Raw | ConvertFrom-Json
    if ($withNotes.releaseNotes -cne $notesText -or $withNotes.tag -cne 'v9.9.9') { throw 'Release notes missing from standalone metadata' }
    [IO.File]::WriteAllText($changelogPath, " `n`r`n", [Text.UTF8Encoding]::new($false))
    try {
        & (Join-Path $fixture 'scripts/New-UpdateMetadata.ps1') -Apk $apk -OutputDirectory $output
        throw 'Empty changelog accepted'
    } catch { if ($_.Exception.Message -eq 'Empty changelog accepted') { throw } }
    [IO.File]::WriteAllText($changelogPath, $changelogText, [Text.UTF8Encoding]::new($false))
    $preflightCopy = Join-Path $fixture 'scripts/Test-ReleaseInputs.ps1'
    & $preflightCopy -Tag 'v9.9.9' -CheckVersionOnly
    $names = @('CLASSTICK_KEYSTORE_BASE64','CLASSTICK_STORE_PASSWORD','CLASSTICK_KEY_ALIAS','CLASSTICK_KEY_PASSWORD')
    $saved = @{}
    try {
        foreach ($name in $names) {
            $saved[$name] = [Environment]::GetEnvironmentVariable($name)
            [Environment]::SetEnvironmentVariable($name, $null)
        }
        $key = Join-Path $fixture 'release.jks'
        try { & $preflightCopy -Tag 'v9.9.9' -KeystorePath $key; throw 'Missing secrets accepted' }
        catch { if ($_.Exception.Message -eq 'Missing secrets accepted') { throw } }
        if (Test-Path $key) { throw 'Keystore written with missing signing inputs' }
        foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, 'test-only') }
        [Environment]::SetEnvironmentVariable('CLASSTICK_KEYSTORE_BASE64', [Convert]::ToBase64String([byte[]](1,2,3)))
        & $preflightCopy -Tag 'v9.9.9' -KeystorePath $key
        if ((Get-Item $key).Length -ne 3) { throw 'Keystore decode mismatch' }
        try { & $preflightCopy -Tag 'v9.9.8' -CheckVersionOnly; throw 'Mismatched tag accepted' }
        catch { if ($_.Exception.Message -eq 'Mismatched tag accepted') { throw } }
    } finally {
        foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $saved[$name]) }
    }
} finally {
    # This absolute GUID-named directory is created by this test only.
    if (Test-Path -LiteralPath $fixture) { Remove-Item -LiteralPath $fixture -Recurse -Force }
}
Write-Output 'Release version, dry-run, metadata and validation tests passed'
