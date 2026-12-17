[CmdletBinding()]
param(
    [string]$VersionName,
    [int]$VersionCode,
    [switch]$DryRun,
    [switch]$Publish
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
function Invoke-ReleaseGit {
    $result = & git -C $root @args
    if ($LASTEXITCODE -ne 0) { throw "git command failed: $args" }
    return $result
}
$propertiesPath = Join-Path $root 'gradle.properties'
$text = [IO.File]::ReadAllText($propertiesPath)
$currentName = [regex]::Match($text, '(?m)^appVersionName=([^\r\n]+)').Groups[1].Value
$currentCode = [int][regex]::Match($text, '(?m)^appVersionCode=(\d+)').Groups[1].Value
if (!$currentName -or $currentCode -lt 1) { throw 'Missing app version in gradle.properties' }
$changing = $PSBoundParameters.ContainsKey('VersionName') -or $PSBoundParameters.ContainsKey('VersionCode')
if (!$VersionName) { $VersionName = $currentName }
if (!$VersionCode) { $VersionCode = $currentCode }
if ($VersionName -notmatch '^\d+\.\d+(?:\.\d+)?$') { throw 'VersionName must be a stable numeric version such as 1.2.0' }
if ($VersionCode -lt 1 -or ($changing -and $VersionCode -le $currentCode)) { throw 'VersionCode must increase' }
if ($Publish -and $changing) { throw 'Set the version first, commit it, then invoke -Publish without version arguments' }
$tag = "v$VersionName"
if ($DryRun) {
    Write-Output "Dry run: $tag (versionCode $VersionCode). No files, tags or remotes changed."
    return
}
if ($changing) {
    $text = [regex]::Replace($text, '(?m)^appVersionName=[^\r\n]+', "appVersionName=$VersionName")
    $text = [regex]::Replace($text, '(?m)^appVersionCode=\d+', "appVersionCode=$VersionCode")
    [IO.File]::WriteAllText($propertiesPath, $text, [Text.UTF8Encoding]::new($false))
    Write-Output "Version updated to $VersionName ($VersionCode). Review and commit before -Publish."
    return
}
if (!$Publish) { throw 'Choose -DryRun, version arguments, or explicit -Publish' }
if (Invoke-ReleaseGit status --porcelain) { throw 'Commit or stash tracked and untracked changes before publishing' }
& (Join-Path $PSScriptRoot 'Get-ReleaseNotes.ps1') | Out-Null
$branch = Invoke-ReleaseGit branch --show-current
if (!$branch) { throw 'Publishing requires a branch' }
$tags = @(Invoke-ReleaseGit tag --list $tag)
if ($tags.Count -gt 0) { throw "Tag already exists: $tag" }
$remoteTags = @(Invoke-ReleaseGit ls-remote --tags origin "refs/tags/$tag")
if ($remoteTags.Count -gt 0) { throw "Remote tag already exists: $tag" }
# Require monotonically increasing version codes across previously published tags.
$allTags = @(Invoke-ReleaseGit tag --list 'v*')
foreach ($oldTag in $allTags) {
    $old = & git -C $root show "${oldTag}:gradle.properties" 2>$null
    if ($LASTEXITCODE -eq 0) {
        $match = [regex]::Match(($old -join "`n"), '(?m)^appVersionCode=(\d+)')
        if ($match.Success -and [int]$match.Groups[1].Value -ge $VersionCode) { throw "VersionCode must exceed $oldTag" }
    }
}
Invoke-ReleaseGit tag -a $tag -m "ClassTick $VersionName" | Out-Null
try { Invoke-ReleaseGit push --atomic origin "HEAD:refs/heads/$branch" "refs/tags/$tag" | Out-Null }
catch { throw "Push failed. Local tag $tag is retained for inspection. $($_.Exception.Message)" }
Write-Output "Published tag $tag; GitHub Actions will validate signing secrets, build and publish the release."
