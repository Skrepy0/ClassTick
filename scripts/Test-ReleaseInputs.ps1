[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Tag,
    [string]$KeystorePath,
    [switch]$CheckVersionOnly
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$props = [IO.File]::ReadAllText((Join-Path $root 'gradle.properties'))
$version = [regex]::Match($props, '(?m)^appVersionName=([^\r\n]+)').Groups[1].Value
$code = [regex]::Match($props, '(?m)^appVersionCode=(\d+)').Groups[1].Value
if ($version -notmatch '^\d+\.\d+(?:\.\d+)?$' -or !$code -or [int]$code -lt 1 -or $Tag -cne "v$version") {
    throw 'Release tag must match the version in gradle.properties'
}
if ($CheckVersionOnly) { return }
if (!$KeystorePath) { throw 'KeystorePath is required for signing preflight' }
foreach ($name in @('CLASSTICK_KEYSTORE_BASE64','CLASSTICK_STORE_PASSWORD','CLASSTICK_KEY_ALIAS','CLASSTICK_KEY_PASSWORD')) {
    if (![Environment]::GetEnvironmentVariable($name)) { throw "Missing signing secret: $name" }
}
$bytes = [Convert]::FromBase64String($env:CLASSTICK_KEYSTORE_BASE64)
if ($bytes.Length -eq 0) { throw 'Empty signing keystore' }
[IO.File]::WriteAllBytes($KeystorePath, $bytes)
