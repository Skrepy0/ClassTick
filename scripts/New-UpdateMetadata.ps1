[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Apk,
    [string]$OutputDirectory = 'release-output',
    [string]$ReleaseNotesPath
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$props = [IO.File]::ReadAllText((Join-Path $root 'gradle.properties'))
$version = [regex]::Match($props, '(?m)^appVersionName=([^\r\n]+)').Groups[1].Value
$code = [int][regex]::Match($props, '(?m)^appVersionCode=(\d+)').Groups[1].Value
if (!$version -or $code -lt 1) { throw 'Invalid version properties' }
$file = Get-Item -LiteralPath $Apk
if ($file.Length -lt 1) { throw 'Empty APK' }
if ($ReleaseNotesPath) {
    if (!(Test-Path -LiteralPath $ReleaseNotesPath -PathType Leaf)) {
        throw "Release notes file not found: $ReleaseNotesPath"
    }
    $releaseNotes = [IO.File]::ReadAllText((Get-Item -LiteralPath $ReleaseNotesPath).FullName)
} else {
    $releaseNotes = & (Join-Path $PSScriptRoot 'Get-ReleaseNotes.ps1') -VersionName $version
}
if ([string]::IsNullOrWhiteSpace($releaseNotes)) { throw 'Release notes file must not be empty' }
if ([Text.Encoding]::UTF8.GetByteCount($releaseNotes) -gt 49152) { throw 'Release notes exceed 48 KiB' }
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
$name = "ClassTick-$version.apk"
$target = Join-Path $OutputDirectory $name
Copy-Item -LiteralPath $file.FullName -Destination $target
$metadata = @{
    versionName = $version; versionCode = $code; minSdk = 26
    tag = "v$version"; releaseNotes = $releaseNotes
    apkName = $name; size = $file.Length
    sha256 = (Get-FileHash -Algorithm SHA256 -LiteralPath $target).Hash.ToLowerInvariant()
} | ConvertTo-Json
if ([Text.Encoding]::UTF8.GetByteCount($metadata) -gt 65536) { throw 'Update metadata exceeds 64 KiB' }
[IO.File]::WriteAllText((Join-Path $OutputDirectory 'update.json'), $metadata, [Text.UTF8Encoding]::new($false))
