# Distribution & Release Guide — Ramji Live App

This guide covers building, signing, verifying, and releasing **Ramji Live App** (`com.ramjilive.app`) from Windows PowerShell and GitHub Actions.

## 1. UTF-8 Without BOM & LF Line Endings (Windows PowerShell Rule)

Windows PowerShell 5.1 `Set-Content -Encoding UTF8` writes a UTF-8 BOM and CRLF newlines, which can break Gradle/XML/YAML parsers. Always write files with UTF-8 (no BOM) and LF (`\n`):

```powershell
# Safe helper to write UTF-8 without BOM and LF newlines
function Write-Utf8Lf {
    param([string]$Path, [string]$Content)
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    $lf = $Content -replace "`r`n", "`n"
    [System.IO.File]::WriteAllText((Resolve-Path -LiteralPath $Path -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Path -ErrorAction SilentlyContinue) ?? $Path, $lf, $utf8NoBom)
}

# Verify git preserves LF
git config core.autocrlf false
git config core.eol lf
```

## 2. Generate a Release Keystore (One-Time)

```powershell
keytool -genkeypair `
  -v `
  -keystore ramji-live-release.jks `
  -keyalg RSA `
  -keysize 2048 `
  -validity 10000 `
  -alias ramji_live_key
```

Convert the keystore to Base64 for GitHub Actions secret `KEYSTORE_BASE64`:

```powershell
$bytes = [System.IO.File]::ReadAllBytes(".
amji-live-release.jks")
[System.Convert]::ToBase64String($bytes) | Set-Clipboard
Write-Host "Base64 keystore copied to clipboard."
```

Add these repository secrets in GitHub (**Settings -> Secrets and variables -> Actions**):

| Secret Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64 string from clipboard |
| `KEYSTORE_PASSWORD` | Your keystore password |
| `KEY_ALIAS` | `ramji_live_key` |
| `KEY_PASSWORD` | Your key password |
| `YOUTUBE_OAUTH_CLIENT_ID` | *(Optional)* Google Cloud OAuth 2.0 Android/Desktop client ID |

> If keystore secrets are omitted, `.github/workflows/build-release.yml` automatically falls back to debug-signing `app-release.apk` so CI never fails.

## 3. Push & Trigger GitHub Release

```powershell
git init
git add .
git commit -m "Initial release: Ramji Live App v1.0.0"
git branch -M main
git remote add origin https://github.com/<your-username>/ramji-live-app.git
git push -u origin main

# Tag to publish GitHub Release with app-release.apk + app-release.apk.sha256
git tag v1.0.0
git push origin v1.0.0
```

## 4. Enable GitHub Pages Download Portal (`docs/index.html`)

1. Open repository **Settings -> Pages**.
2. Set **Source** to **Deploy from a branch**.
3. Select branch `main` and folder `/docs`, then click **Save**.

## 5. Verify APK SHA-256 & Install on Lenovo Legion Tab via ADB

```powershell
# Verify downloaded APK checksum
$actual = (Get-FileHash .pp-release.apk -Algorithm SHA256).Hash.ToLower()
$expected = (Get-Content .pp-release.apk.sha256).Split(" ")[0].ToLower()
if ($actual -eq $expected) {
    Write-Host "SHA-256 VERIFIED: $actual" -ForegroundColor Green
} else {
    throw "SHA-256 MISMATCH! Expected $expected but got $actual"
}

# Install over USB debugging on Lenovo Legion Tab
adb devices
adb install -r .pp-release.apk

# Optional: grant overlay permission via ADB for faster first-run setup
adb shell appops set com.ramjilive.app SYSTEM_ALERT_WINDOW allow
```
