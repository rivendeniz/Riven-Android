@echo off
chcp 65001 >nul
echo ============================================================
echo  Riven Amethyst Android - GitHub Push Script
echo ============================================================
echo.

set PROJECT_DIR=%~dp0
cd /d "%PROJECT_DIR%"

echo [1/6] Checking git installation...
git --version >nul 2>&1
if errorlevel 1 (
    echo ERROR: Git not found! Install from https://git-scm.com/
    pause
    exit /b 1
)
echo OK

echo.
echo [2/6] Initializing git repository (if needed)...
if not exist ".git" (
    git init
    echo OK - New repository initialized
) else (
    echo OK - Existing repository found
)

echo.
echo [3/6] Adding all files...
git add .
echo OK

echo.
echo [4/6] Creating initial commit...
git status --short
git commit -m "Initial commit: Riven Amethyst Android launcher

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
- ARM64/ARM32 native library support"

echo.
echo [5/6] Setting up GitHub remote...
echo.
echo Enter your GitHub repository URL (e.g., https://github.com/USERNAME/RivenAmethystAndroid.git)
echo Or press Enter if already configured:
set /p GITHUB_URL="GitHub URL: "
if not "%GITHUB_URL%"=="" (
    git remote remove origin 2>nul
    git remote add origin %GITHUB_URL%
    echo Remote 'origin' set to %GITHUB_URL%
) else (
    git remote -v
)

echo.
echo [6/6] Pushing to GitHub...
echo.
echo Choose push method:
echo   1) Push main branch only (for development)
echo   2) Push main + create v1.0.0 tag (triggers release build)
echo   3) Custom tag version
echo.
set /p CHOICE="Choice (1/2/3): "

if "%CHOICE%"=="1" (
    git branch -M main
    git push -u origin main
    echo.
    echo Done! Check GitHub Actions for debug APK build.
) else if "%CHOICE%"=="2" (
    git branch -M main
    git tag -a v1.0.0 -m "Release v1.0.0"
    git push -u origin main --tags
    echo.
    echo Done! Release build triggered. Check GitHub Releases page.
) else if "%CHOICE%"=="3" (
    set /p TAG_VER="Enter version (e.g., v1.0.0): "
    git branch -M main
    git tag -a %TAG_VER% -m "Release %TAG_VER%"
    git push -u origin main --tags
    echo.
    echo Done! Release %TAG_VER% triggered.
) else (
    echo Invalid choice. Pushing main branch only...
    git branch -M main
    git push -u origin main
)

echo.
echo ============================================================
echo  NEXT STEPS:
echo ============================================================
echo 1. Go to your GitHub repo -> Actions tab
echo 2. Watch the build (takes ~5-10 minutes)
echo 3. For releases: check Releases page for APK
echo 4. For debug: check Actions -> Artifacts
echo.
echo NOTE: Native libraries (jniLibs) must be copied from
echo       Amethyst project before build succeeds.
echo       Path: ../Amethyst/Amethyst-Android/app_pojavlauncher/src/main/jniLibs/
echo ============================================================
pause