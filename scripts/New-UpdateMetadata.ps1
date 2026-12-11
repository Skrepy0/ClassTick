[CmdletBinding()]
param([Parameter(Mandatory)][string]$Apk, [string]$OutputDirectory = 'release-output')
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$props = [IO.File]::ReadAllText((Join-Path $root 'gradle.properties'))
$version = [regex]::Match($props, '(?m)^appVersionName=([^\r\n]+)').Groups[1].Value
$code = [int][regex]::Match($props, '(?m)^appVersionCode=(\d+)').Groups[1].Value
if (!$version -or $code -lt 1) { throw 'Invalid version properties' }
$file = Get-Item -LiteralPath $Apk
if ($file.Length -lt 1) { throw 'Empty APK' }
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
$name = "ClassTick-$version.apk"
$target = Join-Path $OutputDirectory $name
Copy-Item -LiteralPath $file.FullName -Destination $target
@{
    versionName = $version; versionCode = $code; minSdk = 26
    apkName = $name; size = $file.Length
    sha256 = (Get-FileHash -Algorithm SHA256 -LiteralPath $target).Hash.ToLowerInvariant()
} | ConvertTo-Json | Set-Content -Encoding utf8NoBOM (Join-Path $OutputDirectory 'update.json')
