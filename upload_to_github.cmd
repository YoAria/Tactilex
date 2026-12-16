@echo off
title TactileX - Push to GitHub (CMD)
echo ========================================================
echo   TactileX Android Project - GitHub Auto-Push (CMD)
echo ========================================================
echo.
set /p REPO_URL="Paste your empty GitHub repo URL (e.g. https://github.com/USER/TactileX.git): "
if "%REPO_URL%"=="" (
    echo [ERROR] Repository URL cannot be empty!
    pause
    exit /b 1
)
echo.
echo [1/5] Initializing Git repository...
git init
git branch -M main

echo [2/5] Staging all TactileX project files...
git add .

echo [3/5] Creating initial commit...
git commit -m "Initial commit: TactileX Android 16 Expressive Haptics & Live Updates"

echo [4/5] Linking remote origin...
git remote remove origin 2>nul
git remote add origin %REPO_URL%

echo [5/5] Pushing to GitHub...
git push -u origin main

echo.
echo ========================================================
echo   DONE! Open GitHub -> Actions tab to download your APK!
echo ========================================================
pause
