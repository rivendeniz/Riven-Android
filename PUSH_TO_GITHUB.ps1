<# 
.SYNOPSIS
    Push Riven Amethyst Android to GitHub with automated release
#>

param(
    [Parameter(Mandatory=$false)]
    [string]$GitHubUrl,
    
    [Parameter(Mandatory=$false)]
    [ValidateSet('main', 'tag', 'custom')]
    [string]$Mode = 'main',
    
    [Parameter(Mandatory=$false)]
    [string]$TagVersion
)

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  Riven Amethyst Android - GitHub Push Script" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host ""

$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Definition
Set-Location $ProjectDir

# Check git
try {
    $gitVersion = git --version
    Write-Host "[OK] Git found: $gitVersion" -ForegroundColor Green
} catch {
    Write-Host "[ERROR] Git not found! Install from https://git-scm.com/" -ForegroundColor Red
    exit 1
}

# Init repo if needed
if (-not (Test-Path ".git")) {
    git init
    Write-Host "[OK] New repository initialized" -ForegroundColor Green
} else {
    Write-Host "[OK] Existing repository found" -ForegroundColor Green
}

# Add all files
Write-Host "[1/5] Adding all files..." -ForegroundColor Yellow
git add .
Write-Host "[OK] Files staged" -ForegroundColor Green

# Commit
Write-Host "[2/5] Creating initial commit..." -ForegroundColor Yellow
$commitMsg = @"
Initial commit: Riven Amethyst Android launcher

- Native Minecraft engine (LWJGL 3, SDL, OpenGL ES/Vulkan)
- Riven Launcher web UI (responsive, touch-optimized)
- Microsoft + Offline/Cracked login support
- Fabric/Forge/OptiFine/Vanilla instances
- Modrinth & CurseForge integration
- Touch controls with gyroscope
- 6 themes + customizable UI
- Room database for instances/accounts/settings
- Local HTTP server for web UI
- Background download service
- ARM64/ARM32 native library support
"@
git commit -m $commitMsg
Write-Host "[OK] Commit created" -ForegroundColor Green

# Setup remote
Write-Host "[3/5] Setting up GitHub remote..." -ForegroundColor Yellow
if (-not $GitHubUrl) {
    $GitHubUrl = Read-Host "Enter GitHub repository URL (https://github.com/USER/REPO.git)"
}
if ($GitHubUrl) {
    git remote remove origin 2>$null
    git remote add origin $GitHubUrl
    Write-Host "[OK] Remote 'origin' set to $GitHubUrl" -ForegroundColor Green
} else {
    git remote -v
}

# Determine mode
if (-not $Mode) {
    Write-Host ""
    Write-Host "Choose push mode:" -ForegroundColor Cyan
    Write-Host "  1) main     - Push main branch only (development)"
    Write-Host "  2) tag      - Push main + create v1.0.0 tag (triggers release)"
    Write-Host "  3) custom   - Push main + custom tag version"
    Write-Host ""
    $choice = Read-Host "Choice (1/2/3)"
    switch ($choice) {
        '1' { $Mode = 'main' }
        '2' { $Mode = 'tag' }
        '3' { $Mode = 'custom' }
        default { $Mode = 'main' }
    }
}

# Push
Write-Host "[4/5] Pushing to GitHub..." -ForegroundColor Yellow
git branch -M main

switch ($Mode) {
    'main' {
        Write-Host "Pushing main branch..." -ForegroundColor Cyan
        git push -u origin main
        Write-Host ""
        Write-Host "[SUCCESS] Pushed to main branch!" -ForegroundColor Green
        Write-Host "Check GitHub Actions for debug APK build." -ForegroundColor Cyan
    }
    'tag' {
        $tag = "v1.0.0"
        git tag -a $tag -m "Release $tag"
        git push -u origin main --tags
        Write-Host ""
        Write-Host "[SUCCESS] Released $tag!" -ForegroundColor Green
        Write-Host "Release build triggered. Check GitHub Releases page." -ForegroundColor Cyan
    }
    'custom' {
        if (-not $TagVersion) {
            $TagVersion = Read-Host "Enter version tag (e.g., v1.0.0)"
        }
        if (-not $TagVersion.StartsWith('v')) { $TagVersion = "v$TagVersion" }
        git tag -a $TagVersion -m "Release $TagVersion"
        git push -u origin main --tags
        Write-Host ""
        Write-Host "[SUCCESS] Released $TagVersion!" -ForegroundColor Green
        Write-Host "Release build triggered. Check GitHub Releases page." -ForegroundColor Cyan
    }
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  NEXT STEPS:" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "1. Go to GitHub repo -> Actions tab" -ForegroundColor White
Write-Host "2. Watch build (~5-10 min)" -ForegroundColor White
Write-Host "3. For releases: check Releases page for APK" -ForegroundColor White
Write-Host "4. For debug: check Actions -> Artifacts" -ForegroundColor White
Write-Host ""
Write-Host "IMPORTANT: Native libraries (jniLibs) must be copied from" -ForegroundColor Yellow
Write-Host "Amethyst project before build succeeds:" -ForegroundColor Yellow
Write-Host "  ../Amethyst/Amethyst-Android/app_pojavlauncher/src/main/jniLibs/" -ForegroundColor Yellow
Write-Host "============================================================" -ForegroundColor Cyan