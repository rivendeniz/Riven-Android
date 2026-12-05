@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

set "GITHUB_URL=https://github.com/rivendeniz/Riven-Android.git"
set "BRANCH=main"

echo ============================================================
echo  Riven Amethyst Android - GitHub Push
echo ============================================================
echo.

echo [1/6] Git kontrol ediliyor...
git --version >nul 2>&1
if errorlevel 1 (
    echo HATA: Git bulunamadi. https://git-scm.com/ adresinden kurun.
    goto :fail
)

echo [2/6] Repo hazirlaniyor...
if not exist ".git" git init
if exist ".git\index.lock" del /f /q ".git\index.lock" >nul 2>&1
git config user.name >nul 2>&1 || git config user.name "rivendeniz"
git config user.email >nul 2>&1 || git config user.email "rivendeniz@users.noreply.github.com"
git config core.autocrlf true
git rm -r --cached .idea -q >nul 2>&1
git rebase --abort >nul 2>&1
git merge --abort >nul 2>&1
git branch -M %BRANCH%

echo [3/6] Dosyalar ekleniyor ve commit atiliyor...
git add -A
git diff --cached --quiet
if errorlevel 1 (
    git commit -m "Fix CI build: Android SDK setup, Gradle config, missing classes/resources, push script"
    if errorlevel 1 goto :fail
) else (
    echo Commit edilecek yeni degisiklik yok.
)

echo [4/6] GitHub remote ayarlaniyor...
git remote remove origin >nul 2>&1
git remote add origin %GITHUB_URL%
echo origin = %GITHUB_URL%

echo.
echo [5/6] Release surumu
set "TAG="
set /p TAG="Surum tag'i (Enter = v1.1.0): "
if "%TAG%"=="" set "TAG=v1.1.0"
if /i not "%TAG:~0,1%"=="v" set "TAG=v%TAG%"
echo Release olusturulacak: %TAG%

echo.
echo [6/6] Push ediliyor...
git push -u origin %BRANCH%
if errorlevel 1 (
    echo.
    echo Push reddedildi. Uzak gecmis alinip yerel dosyalarla birlestiriliyor...
    echo Cakisma durumunda YEREL ^(duzeltilmis^) dosyalar kazanir.
    git fetch origin %BRANCH%
    if errorlevel 1 goto :fail
    git merge -s ours --allow-unrelated-histories -m "Merge remote history, keep fixed local files" origin/%BRANCH%
    if errorlevel 1 goto :fail
    git push -u origin %BRANCH%
    if errorlevel 1 goto :fail
)

git tag -f -a %TAG% -m "Release %TAG%"
git push origin %TAG% --force
if errorlevel 1 goto :fail

echo.
echo ============================================================
echo  BASARILI!
echo  Release build basladi (~5-10 dk). APK burada cikacak:
echo  https://github.com/rivendeniz/Riven-Android/releases
echo  Build durumu: https://github.com/rivendeniz/Riven-Android/actions
echo ============================================================
pause
exit /b 0

:fail
echo.
echo ============================================================
echo  HATA olustu. Yukaridaki mesaji kontrol edin.
echo  - Sifre sorarsa: GitHub Personal Access Token kullanin
echo    (Settings ^> Developer settings ^> Tokens, "repo" yetkisi)
echo  - Repo adini kontrol edin: %GITHUB_URL%
echo ============================================================
pause
exit /b 1
