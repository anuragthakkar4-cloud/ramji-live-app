# Apni Stream (2026 Version) — Setup & Push Helper (Strictly uses I:\ drive)
param(
    [string]$TargetDir = "I:\ApniStream",
    [string]$VersionTag = "v2.0.0"
)

if (-not (Test-Path "I:\")) {
    throw "I:\ drive not found! Connect or verify your I: drive first."
}

Write-Host "Using strictly: $TargetDir" -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path $TargetDir | Out-Null

# Copy everything from current extracted folder into I:\ApniStream
$SourceDir = Split-Path -Parent $MyInvocation.MyCommand.Path
if ($SourceDir -ne $TargetDir) {
    Copy-Item -Path "$SourceDir\*" -Destination $TargetDir -Recurse -Force
}

Set-Location $TargetDir
git config core.autocrlf false
git config core.eol lf

if (-not (Test-Path ".git")) {
    git init
    git branch -M main
    git remote add origin https://anuragthakkar4-cloud@github.com/anuragthakkar4-cloud/ramji-live-app.git
}

git add .
git commit -m "Release Apni Stream 2026 ($VersionTag) - APK + Windows EXE"
Write-Host "Ready in $TargetDir! Now push with your fresh GitHub token:" -ForegroundColor Green
Write-Host "  `$t = Read-Host 'Token'"
Write-Host "  git push `"https://anuragthakkar4-cloud:`$t@github.com/anuragthakkar4-cloud/ramji-live-app.git`" main"
Write-Host "  git tag $VersionTag"
Write-Host "  git push `"https://anuragthakkar4-cloud:`$t@github.com/anuragthakkar4-cloud/ramji-live-app.git`" $VersionTag"
