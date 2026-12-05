param(
    [string]$GitHubUrl = "https://github.com/rivendeniz/Riven-Android.git",
    [string]$Tag = "v1.1.0"
)
$ErrorActionPreference = "Continue"
Set-Location -Path $PSScriptRoot

if (-not (Get-Command git -ErrorAction SilentlyContinue)) { Write-Host "Git bulunamadi: https://git-scm.com/" -ForegroundColor Red; exit 1 }
if (-not (Test-Path ".git")) { git init }
if (-not (git config user.name))  { git config user.name "rivendeniz" }
if (-not (git config user.email)) { git config user.email "rivendeniz@users.noreply.github.com" }
git rm -r --cached .idea -q 2>$null
git branch -M main
git add -A
git diff --cached --quiet
if ($LASTEXITCODE -ne 0) { git commit -m "Fix CI build: Android SDK setup, Gradle config, missing classes/resources, push script" }

git remote remove origin 2>$null
git remote add origin $GitHubUrl

git rebase --abort 2>$null
git merge --abort 2>$null
git push -u origin main
if ($LASTEXITCODE -ne 0) {
    Write-Host "Push reddedildi, uzak gecmis yerel dosyalarla birlestiriliyor..." -ForegroundColor Yellow
    git fetch origin main
    git merge -s ours --allow-unrelated-histories -m "Merge remote history, keep fixed local files" origin/main
    if ($LASTEXITCODE -ne 0) { exit 1 }
    git push -u origin main
    if ($LASTEXITCODE -ne 0) { exit 1 }
}
if (-not $Tag.StartsWith("v")) { $Tag = "v$Tag" }
if ($true) {
    git tag -f -a $Tag -m "Release $Tag"
    git push origin $Tag --force
}
Write-Host "Basarili! https://github.com/rivendeniz/Riven-Android/actions" -ForegroundColor Green
