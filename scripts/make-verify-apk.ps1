# 生成用于应用商店「开发者身份验证」的空包，支持两种方式：
# 1. 平台要求上传自己的空包时：本地生成同包名、同签名的空包；
# 2. 平台下发空包（OppoSignVerify.apk）时：用 -TemplateApk 传入，只做签名。
# 用法：powershell -ExecutionPolicy Bypass -File scripts\make-verify-apk.ps1 [-TemplateApk 路径]
param(
    [string]$OutFile = "build\verify\jizhang-verify.apk",
    [string]$TemplateApk = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Set-Location $root

function Read-LocalProps([string]$path) {
    $map = @{}
    if (-not (Test-Path $path)) { return $map }
    foreach ($line in Get-Content $path) {
        if ($line -match '^\s*#' -or $line -notmatch '=') { continue }
        $idx = $line.IndexOf('=')
        $key = $line.Substring(0, $idx).Trim()
        $value = $line.Substring($idx + 1).Trim()
        $map[$key] = $value
    }
    return $map
}

$props = Read-LocalProps (Join-Path $root "local.properties")
$sdk = $props["sdk.dir"]
if (-not $sdk) { $sdk = $env:ANDROID_HOME }
if (-not $sdk) { throw "找不到 Android SDK：请检查 local.properties 的 sdk.dir" }
$sdk = $sdk -replace '\\\\', '\' -replace '\\:', ':'

$buildTools = Get-ChildItem (Join-Path $sdk "build-tools") -Directory |
    Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
$platforms = Get-ChildItem (Join-Path $sdk "platforms") -Directory |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $buildTools -or -not $platforms) { throw "缺少 build-tools 或 platforms" }

$aapt2 = Join-Path $buildTools.FullName "aapt2.exe"
$zipalign = Join-Path $buildTools.FullName "zipalign.exe"
$apksigner = Join-Path $buildTools.FullName "apksigner.bat"
$androidJar = Join-Path $platforms.FullName "android.jar"

$storeFile = $props["release.storeFile"]
$storePass = $props["release.storePassword"]
$keyAlias = $props["release.keyAlias"]
$keyPass = $props["release.keyPassword"]
if (-not $storeFile -or -not $storePass -or -not $keyAlias) {
    throw "local.properties 缺少 release.storeFile / release.storePassword / release.keyAlias"
}

$applicationId = "com.esing.jizhang"
$versionCode = (Select-String -Path "app\build.gradle.kts" -Pattern 'versionCode\s*=\s*(\d+)').Matches[0].Groups[1].Value
$versionName = (Select-String -Path "app\build.gradle.kts" -Pattern 'versionName\s*=\s*"([^"]+)"').Matches[0].Groups[1].Value

$work = Join-Path $root "build\verify"
New-Item -ItemType Directory -Force $work | Out-Null
$manifest = Join-Path $work "AndroidManifest.xml"
$unsigned = Join-Path $work "unsigned.apk"
$aligned = Join-Path $work "aligned.apk"

if ($TemplateApk) {
    # 平台下发的空包只需追加签名，包名等保持原样
    $aligned = (Resolve-Path $TemplateApk).Path
} else {
    @"
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$applicationId">
    <application android:hasCode="false" />
</manifest>
"@ | Set-Content -Encoding utf8 $manifest

    & $aapt2 link -o $unsigned --manifest $manifest -I $androidJar `
        --min-sdk-version 26 --target-sdk-version 36 `
        --version-code $versionCode --version-name $versionName
    if ($LASTEXITCODE -ne 0) { throw "aapt2 链接失败" }

    & $zipalign -f 4 $unsigned $aligned
    if ($LASTEXITCODE -ne 0) { throw "zipalign 失败" }
}

$outPath = Join-Path $root $OutFile
New-Item -ItemType Directory -Force (Split-Path -Parent $outPath) | Out-Null
& $apksigner sign --ks $storeFile --ks-key-alias $keyAlias `
    --ks-pass "pass:$storePass" --key-pass "pass:$keyPass" `
    --out $outPath $aligned
if ($LASTEXITCODE -ne 0) { throw "apksigner 签名失败" }

$size = (Get-Item $outPath).Length
$hash = (Get-FileHash $outPath -Algorithm SHA256).Hash.ToLower()
$aaptPackage = ""
if ($TemplateApk) {
    $badging = & $aapt2 dump badging $aligned | Select-String -Pattern "package: name='([^']+)'"
    if ($badging) { $aaptPackage = $badging.Matches[0].Groups[1].Value }
}
Write-Output "已生成：$outPath"
if ($TemplateApk) {
    Write-Output "来源：平台下发空包（包名保持 $aaptPackage）"
} else {
    Write-Output "包名：$applicationId"
    Write-Output "版本：$versionName ($versionCode)"
}
Write-Output "大小：$size 字节（$([math]::Round($size / 1KB, 1)) KB）"
Write-Output "SHA-256：$hash"
& $apksigner verify --print-certs $outPath | Select-String -Pattern "Signer #1 certificate SHA-256"
