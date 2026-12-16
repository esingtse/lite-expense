<#
.SYNOPSIS
Publish a signed APK for the in-app updater.

.DESCRIPTION
Copies the release APK into dist/ and sync-server/update/, then writes
version.json (versionCode, versionName, size, sha256) that the app reads from
GET /api/version. Run this after bumping versionCode/versionName and building
the release APK.

.EXAMPLE
powershell -ExecutionPolicy Bypass -File scripts\publish-update.ps1 -VersionCode 44 -VersionName 1.6.6 -Notes "支持应用内更新"
#>
param(
    [Parameter(Mandatory = $true)][int]$VersionCode,
    [Parameter(Mandatory = $true)][string]$VersionName,
    [string]$Apk,
    [string]$Notes = "",
    [string]$NotesFile = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (-not $Apk) { $Apk = Join-Path $root "app\build\outputs\apk\release\app-release.apk" }
if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }
# Windows PowerShell 5.1 会把命令行里的中文按 ANSI 解码，备注建议用 UTF-8 文件传入
if ($NotesFile) {
    $Notes = [System.IO.File]::ReadAllText($NotesFile, [System.Text.UTF8Encoding]::new($false)).Trim()
}

$dist = Join-Path $root "dist"
$update = Join-Path $root "sync-server\update"
New-Item -ItemType Directory -Force -Path $dist, $update | Out-Null

Copy-Item $Apk (Join-Path $dist "jizhang-$VersionName.apk") -Force
Copy-Item $Apk (Join-Path $dist "jizhang.apk") -Force
Copy-Item $Apk (Join-Path $update "jizhang.apk") -Force

$apkFile = Get-Item (Join-Path $update "jizhang.apk")
$hash = (Get-FileHash $apkFile.FullName -Algorithm SHA256).Hash.ToLower()
$manifest = [ordered]@{
    versionCode = $VersionCode
    versionName = $VersionName
    apk = "jizhang.apk"
    size = $apkFile.Length
    sha256 = $hash
    notes = $Notes
}
$json = $manifest | ConvertTo-Json
foreach ($dir in @($dist, $update)) {
    $path = Join-Path $dir "version.json"
    [System.IO.File]::WriteAllText($path, $json, [System.Text.UTF8Encoding]::new($false))
}

Write-Host "Published v$VersionName ($VersionCode), $($apkFile.Length) bytes"
Write-Host "Manifest: $update\version.json"
Write-Host "Next: sync sync-server/update/ to the server (mounted at /update) and restart the container."
