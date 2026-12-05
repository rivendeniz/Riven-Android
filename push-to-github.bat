@echo off
chcp 65001 >nul
setlocal EnableDelayedExpansion
title Riven Android - GitHub Push

set "REPO=https://github.com/rivendeniz/Riven-Android.git"
set "BRANCH=main"

rem --- Bu dosyayi proje klasorune (gradlew'in oldugu yer) koy ve calistir ---
cd /d "%~dp0"
if not exist "gradlew" (
  echo [HATA] Bu dosya proje klasorunde degil. gradlew bulunamadi.
  echo Dosyayi RivenAmethyst klasorunun icine kopyala ve tekrar calistir.
  pause & exit /b 1
)

where git >nul 2>nul
if errorlevel 1 (
  echo [HATA] Git kurulu degil. https://git-scm.com/download/win adresinden kur.
  pause & exit /b 1
)

rem --- Onceki surumu goster ---
set "LAST="
if exist ".git" (
  for /f "delims=" %%t in ('git describe --tags --abbrev^=0 2^>nul') do set "LAST=%%t"
)
echo.
echo ==== Riven Android ====
if defined LAST (echo Son surum: !LAST!) else (echo Henuz surum etiketi yok.)
echo.
set "VER="
set /p "VER=Yeni surum numarasi (ornek 2.5.0): "
if "!VER!"=="" (echo Surum bos olamaz. & pause & exit /b 1)
if /i "!VER:~0,1!"=="v" set "VER=!VER:~1!"
echo !VER!| findstr /r "^[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*$" >nul
if errorlevel 1 (
  echo [HATA] Surum 1.2.3 bicininde olmali.
  pause & exit /b 1
)
set "TAG=v!VER!"

set "MSG="
set /p "MSG=Commit mesaji (bos birakirsan 'Riven Android !VER!'): "
if "!MSG!"=="" set "MSG=Riven Android !VER!"

echo.
echo Repo   : %REPO%
echo Dal    : %BRANCH%
echo Etiket : !TAG!
echo Mesaj  : !MSG!
echo.
set /p "OK=Devam edilsin mi? (E/H): "
if /i not "!OK!"=="E" (echo Iptal edildi. & pause & exit /b 0)

rem --- git hazirligi ---
if not exist ".git" (
  git init || goto :fail
)
git checkout -B %BRANCH% >nul 2>nul
git remote get-url origin >nul 2>nul
if errorlevel 1 (
  git remote add origin %REPO% || goto :fail
) else (
  git remote set-url origin %REPO% || goto :fail
)

rem Kullanici adi / e-posta tanimli degilse sor
for /f "delims=" %%u in ('git config user.name 2^>nul') do set "GUN=%%u"
if not defined GUN (
  set /p "GUN=Git kullanici adin: "
  git config user.name "!GUN!"
)
for /f "delims=" %%u in ('git config user.email 2^>nul') do set "GEM=%%u"
if not defined GEM (
  set /p "GEM=Git e-posta adresin: "
  git config user.email "!GEM!"
)

rem Buyuk push (190 MB) icin ayarlar
git config http.postBuffer 1048576000
git config http.version HTTP/1.1
git config core.autocrlf false

rem --- Satir sonu duzeltmesi: .sh ve gradlew LF olmali (CRLF Linux'ta "$'\r': command not found" hatasi verir) ---
if not exist ".gitattributes" (
  > ".gitattributes" echo * text=auto
  >> ".gitattributes" echo *.sh text eol=lf
  >> ".gitattributes" echo gradlew text eol=lf
  >> ".gitattributes" echo *.bat text eol=crlf
)
powershell -NoProfile -Command "Get-ChildItem -Path 'scripts\*.sh','gradlew' | ForEach-Object { $t=[IO.File]::ReadAllText($_.FullName).Replace([string][char]13,''); [IO.File]::WriteAllText($_.FullName,$t,(New-Object System.Text.UTF8Encoding($false))) }"

rem --- commit ---
git add -A || goto :fail
git add --renormalize . >nul 2>nul
git update-index --chmod=+x gradlew >nul 2>nul
for %%f in (scripts\*.sh) do git update-index --chmod=+x "%%f" >nul 2>nul
git commit -m "!MSG!" >nul 2>nul
if errorlevel 1 (
  echo Degisiklik yok ya da commit atlandi, mevcut hali gonderilecek.
)

rem --- etiket (varsa yeniden olustur) ---
git rev-parse -q --verify "refs/tags/!TAG!" >nul 2>nul
if not errorlevel 1 (
  set /p "RE=!TAG! etiketi zaten var. Uzerine yazilsin mi? (E/H): "
  if /i not "!RE!"=="E" (echo Iptal edildi. & pause & exit /b 0)
  git tag -d "!TAG!" >nul
  set "FORCETAG=1"
)
git tag -a "!TAG!" -m "Riven Android !VER!" || goto :fail

rem --- push ---
echo.
echo Gonderiliyor... (ilk seferde GitHub giris penceresi acilabilir, 190 MB oldugu icin bekle)
echo Yetki hatasi alirsan: GitHub - Settings - Developer settings - Personal access tokens ile "repo" yetkili token olustur, sifre yerine onu yaz.
git push -u origin %BRANCH%
if errorlevel 1 (
  echo.
  echo Normal push reddedildi (repoda baska dosyalar olabilir).
  set /p "FP=Repodaki her seyin uzerine yazilsin mi? (E/H): "
  if /i "!FP!"=="E" (
    git push -u origin %BRANCH% --force || goto :fail
  ) else (
    echo Iptal edildi. & pause & exit /b 1
  )
)
if defined FORCETAG (
  git push origin "!TAG!" --force || goto :fail
) else (
  git push origin "!TAG!" || goto :fail
)

echo.
echo ==== TAMAM ====
echo Surum !TAG! gonderildi. APK'yi su adresten indir:
echo https://github.com/rivendeniz/Riven-Android/actions
echo (Actions - "Riven Android APK" - son calisma - Artifacts - Riven-Android-debug)
echo.
start "" "https://github.com/rivendeniz/Riven-Android/actions"
pause
exit /b 0

:fail
echo.
echo [HATA] Bir adim basarisiz oldu. Yukaridaki mesaji kontrol et.
pause
exit /b 1
